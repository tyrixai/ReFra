/*
 * ============================================================
 * Fichier   : ExportJournaux.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Zippe les fichiers PELLICULE_* et les partage (Intent.ACTION_SEND + FileProvider)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-29 v002 : titre du sélecteur de partage traduit (ressource)
 * ============================================================
 */

package fr.tyrix.pellicule.debug

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.dot.gallery.BuildConfig
import com.dot.gallery.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Export manuel des journaux : rien ne quitte l'appareil sans que l'utilisateur choisisse
 * lui-même l'application de destination dans le sélecteur de partage.
 *
 * Le zip est créé dans le cache (déjà exposé par le FileProvider de l'amont, chemin
 * « shared_files »). Le FileProvider transforme un chemin privé en URI content://
 * temporairement lisible par l'appli choisie.
 */
object ExportJournaux {

    const val TAG = "EXPORT"
    const val NOM_DOSSIER_EXPORT = "pellicule_export"
    const val PREFIXE_ZIP = "PELLICULE_JOURNAUX_"
    const val EXTENSION_ZIP = ".zip"
    const val TYPE_MIME_ZIP = "application/zip"
    const val NOM_FICHIER_INFOS = "PELLICULE_INFOS.txt"

    private val FORMAT_DATE_FICHIER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy_MM_dd")

    /**
     * Crée le zip (à appeler hors du thread UI) et renvoie l'Intent de partage prêt à lancer,
     * ou null s'il n'y a aucun journal.
     */
    fun preparerPartage(context: Context): Intent? {
        JournalPersistant.attendreEcritures()
        val fichiers = JournalPersistant.fichiersPellicule()
        Trace.etape(TAG) { "${fichiers.size} fichier(s) à exporter" }
        if (fichiers.isEmpty()) return null

        val dossierExport = File(context.cacheDir, NOM_DOSSIER_EXPORT).apply {
            deleteRecursively()
            mkdirs()
        }
        val fichierZip = File(
            dossierExport,
            PREFIXE_ZIP + LocalDate.now().format(FORMAT_DATE_FICHIER) + EXTENSION_ZIP
        )
        Trace.chrono(TAG, "création du zip") {
            ZipOutputStream(fichierZip.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(NOM_FICHIER_INFOS))
                zip.write(InfosDiagnostic.resumeTexte(context).toByteArray())
                zip.closeEntry()
                for (fichier in fichiers) {
                    zip.putNextEntry(ZipEntry(fichier.name))
                    fichier.inputStream().use { flux -> flux.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }

        val uri = FileProvider.getUriForFile(context, BuildConfig.CONTENT_AUTHORITY, fichierZip)
        val envoi = Intent(Intent.ACTION_SEND).apply {
            type = TYPE_MIME_ZIP
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Pellicule - journaux ${LocalDate.now()}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(envoi, context.getString(R.string.pellicule_diag_exporter))
    }

    /**
     * Prépare le zip en arrière-plan puis ouvre le sélecteur de partage (ou un message s'il
     * n'y a rien). Remplace les boutons « signaler sur GitHub » de l'amont.
     */
    suspend fun partager(context: Context) {
        val partage = withContext(Dispatchers.IO) {
            runCatching { preparerPartage(context) }
                .onFailure { exception -> Trace.erreur(TAG, "export impossible", exception) }
                .getOrNull()
        }
        if (partage != null) {
            if (context !is Activity) partage.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(partage)
        } else {
            Toast.makeText(context, R.string.pellicule_diag_aucun_journal, Toast.LENGTH_SHORT).show()
        }
    }
}

/* §==========§ FIN ExportJournaux.kt §==========§ */
