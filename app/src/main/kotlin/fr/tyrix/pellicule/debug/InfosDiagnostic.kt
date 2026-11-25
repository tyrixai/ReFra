/*
 * ============================================================
 * Fichier   : InfosDiagnostic.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Collecte les informations affichées par l'écran Diagnostic et jointes à l'export
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-25 v002 : révision, mode léger, fluidité
 * ============================================================
 */

package fr.tyrix.pellicule.debug

import android.Manifest
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.format.Formatter
import com.dot.gallery.BuildConfig
import fr.tyrix.pellicule.changelog.ChangeLog
import fr.tyrix.pellicule.leger.ModeLeger
import fr.tyrix.pellicule.perf.StatsEcran
import fr.tyrix.pellicule.perf.SurveillanceFluidite

/** Une permission demandée par l'appli et son état. */
data class EtatPermission(val nom: String, val accordee: Boolean)

/** Instantané complet affiché dans l'écran Diagnostic. */
data class DonneesDiagnostic(
    val versionName: String,
    val versionCode: Int,
    val dateBuild: String,
    val applicationId: String,
    val typeBuild: String,
    val nbMedias: Int?,
    val nbAlbums: Int?,
    val permissions: List<EtatPermission>,
    val dernierCrashNom: String?,
    val dernierCrashExtrait: String?,
    val tailleLogs: String,
    val nbFichiersPellicule: Int,
    val modeDebogage: Boolean,
    val traceActive: Boolean,
    val revisionPellicule: String,
    val modeLeger: Boolean,
    val fluidite: List<StatsEcran>,
)

/**
 * Collecte des données de diagnostic. Toutes les fonctions font des accès disque ou
 * MediaStore : à appeler sur un thread d'arrière-plan (Dispatchers.IO).
 */
object InfosDiagnostic {

    const val TAG = "DIAGNOSTIC"
    const val NB_LIGNES_EXTRAIT_CRASH = 14
    const val PERMISSION_TOUS_FICHIERS = "android.permission.MANAGE_EXTERNAL_STORAGE"

    fun collecter(context: Context): DonneesDiagnostic {
        val (nbMedias, nbAlbums) = Trace.chrono(TAG, "comptage MediaStore") { compterMediasEtAlbums(context) }
        val dernierCrash = JournalPersistant.dernierCrash()
        return DonneesDiagnostic(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            dateBuild = BuildConfig.PELLICULE_DATE_BUILD,
            applicationId = BuildConfig.APPLICATION_ID,
            typeBuild = listOf(BuildConfig.BUILD_TYPE, BuildConfig.FLAVOR)
                .filter { morceau -> morceau.isNotBlank() }
                .joinToString(" / "),
            nbMedias = nbMedias,
            nbAlbums = nbAlbums,
            permissions = etatsPermissions(context),
            dernierCrashNom = dernierCrash?.name,
            dernierCrashExtrait = dernierCrash?.let { fichier ->
                runCatching { fichier.readLines().take(NB_LIGNES_EXTRAIT_CRASH).joinToString("\n") }.getOrNull()
            },
            tailleLogs = Formatter.formatShortFileSize(context, JournalPersistant.tailleDossier()),
            nbFichiersPellicule = JournalPersistant.fichiersPellicule().size,
            modeDebogage = Trace.estModeDebogage,
            traceActive = Trace.estActif,
            revisionPellicule = ChangeLog.REVISION_COURANTE,
            modeLeger = ModeLeger.actif,
            fluidite = SurveillanceFluidite.statistiques(),
        )
    }

    /** Version texte, jointe au zip exporté. */
    fun resumeTexte(context: Context): String {
        val donnees = collecter(context)
        return buildString {
            appendLine("Pellicule - informations de diagnostic")
            appendLine("Révision         : Pellicule ${donnees.revisionPellicule}")
            appendLine("Mode léger       : ${donnees.modeLeger}")
            appendLine("Version          : ${donnees.versionName} (versionCode ${donnees.versionCode})")
            appendLine("Date de build    : ${donnees.dateBuild}")
            appendLine("applicationId    : ${donnees.applicationId}")
            appendLine("Type de build    : ${donnees.typeBuild}")
            appendLine("Appareil         : ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android          : ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Médias indexés   : ${donnees.nbMedias ?: "inconnu (permission absente)"}")
            appendLine("Albums           : ${donnees.nbAlbums ?: "inconnu (permission absente)"}")
            appendLine("Mode débogage    : ${donnees.modeDebogage}")
            appendLine("Dernier crash    : ${donnees.dernierCrashNom ?: "aucun"}")
            appendLine("Taille logs      : ${donnees.tailleLogs}")
            appendLine("Permissions :")
            donnees.permissions.forEach { permission ->
                appendLine("  ${if (permission.accordee) "[OK]   " else "[REFUS]"} ${permission.nom}")
            }
            append(SurveillanceFluidite.resumeTexte())
        }
    }

    /**
     * Compte les images et vidéos visibles dans MediaStore, et les albums (dossiers distincts).
     * Renvoie (null, null) si la lecture est refusée.
     */
    private fun compterMediasEtAlbums(context: Context): Pair<Int?, Int?> = runCatching {
        val projection = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.BUCKET_ID)
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (" +
            "${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE}, ${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO})"
        context.contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            projection,
            selection,
            null,
            null
        )?.use { curseur ->
            val indexAlbum = curseur.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_ID)
            val albums = HashSet<Long>()
            while (curseur.moveToNext()) {
                albums.add(curseur.getLong(indexAlbum))
            }
            Pair<Int?, Int?>(curseur.count, albums.size)
        } ?: Pair<Int?, Int?>(null, null)
    }.getOrElse { exception ->
        Trace.alerte(TAG) { "comptage MediaStore impossible : ${exception.javaClass.simpleName}" }
        Pair(null, null)
    }

    /** Permissions « dangereuses » demandées par l'appli (celles que l'utilisateur accorde). */
    private fun etatsPermissions(context: Context): List<EtatPermission> {
        val gestionnaire = context.packageManager
        val infosPaquet: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gestionnaire.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            gestionnaire.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }
        val noms = infosPaquet.requestedPermissions.orEmpty()
        val indicateurs = infosPaquet.requestedPermissionsFlags ?: IntArray(noms.size)
        return noms.indices.mapNotNull { index ->
            val nom = noms[index]
            when {
                nom == PERMISSION_TOUS_FICHIERS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    EtatPermission(nom.substringAfterLast('.'), Environment.isExternalStorageManager())
                estDangereuse(gestionnaire, nom) ->
                    EtatPermission(
                        nom.substringAfterLast('.'),
                        indicateurs[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
                    )
                else -> null
            }
        }.sortedBy { permission -> permission.nom }
    }

    private fun estDangereuse(gestionnaire: PackageManager, nom: String): Boolean = runCatching {
        gestionnaire.getPermissionInfo(nom, 0).protection == PermissionInfo.PROTECTION_DANGEROUS
    }.getOrDefault(nom == Manifest.permission.ACCESS_MEDIA_LOCATION)
}

/* §==========§ FIN InfosDiagnostic.kt §==========§ */
