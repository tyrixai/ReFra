/*
 * ============================================================
 * Fichier   : JournalFluidite.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Enregistre hors ligne les mesures de fluidité dans files/logs/PELLICULE_FLUIDITE_YYYY_MM_DD.csv
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 *   - 2026-11-28 v002 : colonne vignettes_seules
 *   - 2026-11-28 v003 : type BLOCAGE et colonne detail (détecteur de gel)
 *   - 2026-11-28 v004 : copie lisible par adb (stockage externe de l'appli)
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.content.Context
import android.os.Build
import android.os.PowerManager
import fr.tyrix.pellicule.changelog.ChangeLog
import fr.tyrix.pellicule.leger.ModeLeger
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Journal CSV de fluidité, rempli pendant l'utilisation normale de l'appli (téléphone débranché) :
 * une ligne par écran et par fenêtre de 5 s, plus une ligne par chrono (démarrage, ouverture d'écran).
 * Récupéré et analysé ensuite par BAT\14_ANALYSER_FLUIDITE.bat.
 *
 * Séparateur « ; » (Excel français), décimales avec un point. 7 jours conservés.
 * Préfixe PELLICULE_ : inclus dans l'export des journaux et dans « Vider les journaux ».
 */
object JournalFluidite {

    const val PREFIXE = "PELLICULE_FLUIDITE_"
    const val EXTENSION = ".csv"
    const val SEPARATEUR = ";"
    const val NB_JOURS_CONSERVES = 7L
    const val LONGUEUR_DATE = 10
    const val TYPE_FENETRE = "FENETRE"
    const val TYPE_DEMARRAGE = "DEMARRAGE"
    const val TYPE_OUVERTURE = "OUVERTURE"
    const val TYPE_GEL = "GEL"
    const val TYPE_BLOCAGE = "BLOCAGE"
    const val ENTETE = "horodatage;version;type;ecran;images;saccadees;pct_saccades;gelees;p50_ms;p90_ms;p99_ms;pire_ms;" +
        "ui_moy_saccades_ms;sync_moy_saccades_ms;gpu_moy_saccades_ms;cause;mode_leger;thermique;duree_ms;vignettes_seules;detail"

    private val FORMAT_DATE_FICHIER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy_MM_dd")
    private val FORMAT_HORODATAGE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    /** Version sur chaque ligne (comparaisons entre versions) : voir ChangeLog.VERSION_COMPLETE. */
    val VERSION: String get() = ChangeLog.VERSION_COMPLETE

    @Volatile
    private var dossier: File? = null

    @Volatile
    private var gestionnaireEnergie: PowerManager? = null

    private val fileEcriture: ExecutorService = Executors.newSingleThreadExecutor { tache ->
        Thread(tache, "pellicule-journal-fluidite").apply { isDaemon = true }
    }

    /**
     * Copie dans le dossier de l'appli sur le stockage externe (Android/data/<appli>/files/logs) :
     * toujours privé pour les autres applis, mais lisible par adb même sur un build non debug
     * (staging, release), où « run-as » est refusé. Récupérée par BAT\14_ANALYSER_FLUIDITE.
     */
    @Volatile
    private var dossierExterne: File? = null

    fun initialiser(context: Context) {
        val dossierLogs = File(context.applicationContext.filesDir, "logs")
        dossier = dossierLogs
        gestionnaireEnergie = context.applicationContext.getSystemService(PowerManager::class.java)
        fileEcriture.execute {
            dossierLogs.mkdirs()
            purger(dossierLogs)
            dossierExterne = runCatching { context.applicationContext.getExternalFilesDir(NOM_DOSSIER_EXTERNE) }.getOrNull()
            dossierExterne?.let { externe -> purger(externe) }
        }
    }

    const val NOM_DOSSIER_EXTERNE = "logs"

    /** Résumé d'une fenêtre de 5 s pour un écran. */
    fun ecrireFenetre(
        ecran: String,
        images: Int,
        saccadees: Int,
        gelees: Int,
        p50Ms: Double,
        p90Ms: Double,
        p99Ms: Double,
        pireMs: Double,
        uiMoyenSaccadesMs: Double,
        syncMoyenSaccadesMs: Double,
        gpuMoyenSaccadesMs: Double,
        cause: String,
        modeLeger: Boolean,
    ) {
        val pourcentage = if (images == 0) 0.0 else saccadees * 100.0 / images
        ecrire(
            listOf(
                TYPE_FENETRE, ecran, images.toString(), saccadees.toString(), formater(pourcentage),
                gelees.toString(), formater(p50Ms), formater(p90Ms), formater(p99Ms), formater(pireMs),
                formater(uiMoyenSaccadesMs), formater(syncMoyenSaccadesMs), formater(gpuMoyenSaccadesMs),
                cause, modeLeger.toString(), etatThermique(), "", ModeVignettesSeules.actif.toString(), ""
            )
        )
    }

    /** Chrono ponctuel (démarrage à froid, ouverture d'écran, image gelée). */
    fun ecrireEvenement(type: String, ecran: String, dureeMs: Double, modeLeger: Boolean) {
        ecrire(
            listOf(
                type, ecran, "", "", "", "", "", "", "", "", "", "", "", "",
                modeLeger.toString(), etatThermique(), formater(dureeMs), ModeVignettesSeules.actif.toString(), ""
            )
        )
    }

    /** Blocage du thread principal relevé par DetecteurGel : durée + fonction en cause (colonne detail). */
    fun ecrireBlocage(ecran: String, dureeMs: Double, detail: String) {
        ecrire(
            listOf(
                TYPE_BLOCAGE, ecran, "", "", "", "", "", "", "", "", "", "", "", "",
                ModeLeger.actif.toString(), etatThermique(), formater(dureeMs),
                ModeVignettesSeules.actif.toString(), detail
            )
        )
    }

    private fun ecrire(colonnes: List<String>) {
        val dossierLogs = dossier ?: return
        val ligne = LocalDateTime.now().format(FORMAT_HORODATAGE) + SEPARATEUR + VERSION + SEPARATEUR +
            colonnes.joinToString(SEPARATEUR) { valeur -> valeur.replace(SEPARATEUR, ",") }
        fileEcriture.execute {
            runCatching {
                dossierLogs.mkdirs()
                val fichier = File(dossierLogs, PREFIXE + LocalDate.now().format(FORMAT_DATE_FICHIER) + EXTENSION)
                archiverSiEnteteAncien(fichier)
                if (!fichier.exists()) fichier.writeText(ENTETE + "\n")
                fichier.appendText(ligne + "\n")
            }
            /* Copie lisible par adb (voir dossierExterne) ; une copie à l'ancien en-tête est recréée */
            runCatching {
                val externe = dossierExterne ?: return@runCatching
                val copie = File(externe, PREFIXE + LocalDate.now().format(FORMAT_DATE_FICHIER) + EXTENSION)
                if (copie.exists() && copie.bufferedReader().use { lecteur -> lecteur.readLine() } != ENTETE) copie.delete()
                if (!copie.exists()) copie.writeText(ENTETE + "\n")
                copie.appendText(ligne + "\n")
            }
        }
    }

    /** Vrai une fois l'en-tête du fichier du jour vérifié (une seule lecture par lancement). */
    @Volatile
    private var enteteVerifie = false

    /**
     * Une nouvelle version de l'appli peut ajouter des colonnes : si le fichier du jour a un ancien
     * en-tête, il est renommé (…_avant_HHmmss.csv) pour que chaque fichier reste lisible tel quel.
     */
    private fun archiverSiEnteteAncien(fichier: File) {
        if (enteteVerifie) return
        enteteVerifie = true
        if (!fichier.exists()) return
        val entete = fichier.bufferedReader().use { lecteur -> lecteur.readLine() }
        if (entete != ENTETE) {
            val suffixe = "_avant_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HHmmss"))
            fichier.renameTo(File(fichier.parentFile, fichier.name.removeSuffix(EXTENSION) + suffixe + EXTENSION))
        }
    }

    /**
     * État thermique Android : un téléphone qui chauffe réduit sa fréquence (throttling) et saccade
     * davantage ; utile pour interpréter une fenêtre lente.
     */
    private fun etatThermique(): String {
        val statut = gestionnaireEnergie?.currentThermalStatus ?: return "inconnu"
        return when (statut) {
            PowerManager.THERMAL_STATUS_NONE -> "normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "leger"
            PowerManager.THERMAL_STATUS_MODERATE -> "modere"
            PowerManager.THERMAL_STATUS_SEVERE -> "severe"
            PowerManager.THERMAL_STATUS_CRITICAL -> "critique"
            else -> "urgence"
        }
    }

    private fun purger(dossierLogs: File) {
        val dateLimite = LocalDate.now().minusDays(NB_JOURS_CONSERVES - 1)
        dossierLogs.listFiles()
            ?.filter { fichier -> fichier.name.startsWith(PREFIXE) }
            ?.forEach { fichier ->
                val partieDate = fichier.name.removePrefix(PREFIXE).take(LONGUEUR_DATE)  /* aussi les fichiers « _avant_ » */
                val dateFichier = runCatching { LocalDate.parse(partieDate, FORMAT_DATE_FICHIER) }.getOrNull()
                if (dateFichier != null && dateFichier.isBefore(dateLimite)) fichier.delete()
            }
    }

    private fun formater(valeur: Double): String = String.format(Locale.ROOT, "%.1f", valeur)

    /** Vrai si l'appareil peut fournir le temps GPU par image (Android 12+). */
    val gpuDisponible: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

/* §==========§ FIN JournalFluidite.kt §==========§ */
