/*
 * ============================================================
 * Fichier   : JournalPersistant.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Fichiers journaux tournants files/logs/PELLICULE_LOG_YYYY_MM_DD.txt (7 jours)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-28 v002 : ligne d'en-tête avec la version à chaque lancement
 *   - 2026-11-28 v003 : copie lisible par adb (stockage externe de l'appli)
 * ============================================================
 */

package fr.tyrix.pellicule.debug

import android.content.Context
import android.util.Log
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Écriture des alertes/erreurs dans un fichier texte par jour, dans `files/logs/`
 * (même dossier que le journal de l'amont, mais préfixe PELLICULE_ pour s'en distinguer).
 *
 * Les écritures passent par un unique thread dédié (Executor mono-thread, l'équivalent
 * d'une file de messages traitée en série) : jamais d'accès disque sur le thread UI,
 * donc pas d'alerte StrictMode, et pas de lignes entremêlées.
 */
object JournalPersistant {

    const val NOM_DOSSIER_LOGS = "logs"
    const val PREFIXE_FICHIERS = "PELLICULE_"
    const val PREFIXE_LOG = "PELLICULE_LOG_"
    const val PREFIXE_CRASH = "PELLICULE_CRASH_"
    const val EXTENSION_TXT = ".txt"
    const val NB_JOURS_CONSERVES = 7L
    const val DELAI_ATTENTE_SECONDES = 5L

    private val FORMAT_DATE_FICHIER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy_MM_dd")
    private val FORMAT_HORODATAGE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

    @Volatile
    private var dossierLogs: File? = null

    private val fileEcriture: ExecutorService = Executors.newSingleThreadExecutor { tache ->
        Thread(tache, "pellicule-journal").apply { isDaemon = true }
    }

    /** À appeler une fois au démarrage (Application.onCreate). */
    fun initialiser(context: Context) {
        val dossier = File(context.applicationContext.filesDir, NOM_DOSSIER_LOGS)
        dossierLogs = dossier
        fileEcriture.execute {
            dossier.mkdirs()
            purgerAnciensJournaux(dossier)
            /* Copie lisible par adb sur un build non debug (Android/data/<appli>/files/logs) */
            dossierExterne = runCatching { context.applicationContext.getExternalFilesDir(NOM_DOSSIER_LOGS) }.getOrNull()
            dossierExterne?.let { externe -> purgerAnciensJournaux(externe) }
        }
        /* Ligne d'en-tête à chaque lancement : on sait quelle version a produit les lignes qui suivent */
        ecrire(NIVEAU_SESSION, "=== lancement Pellicule ${fr.tyrix.pellicule.changelog.ChangeLog.VERSION_COMPLETE} ===", null)
    }

    const val NIVEAU_SESSION = "SESSION"

    /** Dossier des journaux (null avant initialisation). */
    fun dossier(): File? = dossierLogs

    /** Ajoute une ligne horodatée (et la pile d'appels éventuelle) au fichier du jour. */
    fun ecrire(niveau: String, ligne: String, throwable: Throwable?) {
        val dossier = dossierLogs ?: return
        val horodatage = LocalDateTime.now().format(FORMAT_HORODATAGE)
        val texte = buildString {
            append(horodatage).append(" [").append(niveau).append("] ").append(ligne).append('\n')
            if (throwable != null) append(Log.getStackTraceString(throwable)).append('\n')
        }
        fileEcriture.execute {
            runCatching {
                dossier.mkdirs()
                fichierDuJour(dossier).appendText(texte)
            }
            runCatching { dossierExterne?.let { externe -> fichierDuJour(externe).appendText(texte) } }
        }
    }

    @Volatile
    private var dossierExterne: File? = null

    /** Bloque (au plus quelques secondes) jusqu'à ce que les écritures en attente soient faites. */
    fun attendreEcritures() {
        runCatching { fileEcriture.submit {}.get(DELAI_ATTENTE_SECONDES, TimeUnit.SECONDS) }
    }

    /** Tous les fichiers Pellicule (journaux + crashs), du plus récent au plus ancien. */
    fun fichiersPellicule(): List<File> =
        dossierLogs?.listFiles()
            ?.filter { fichier -> fichier.isFile && fichier.name.startsWith(PREFIXE_FICHIERS) }
            ?.sortedByDescending { fichier -> fichier.name }
            .orEmpty()

    /** Fichier de crash le plus récent, ou null. */
    fun dernierCrash(): File? =
        fichiersPellicule()
            .filter { fichier -> fichier.name.startsWith(PREFIXE_CRASH) }
            .maxByOrNull { fichier -> fichier.name }

    /** Taille totale du dossier logs (fichiers Pellicule ET fichiers de l'amont), en octets. */
    fun tailleDossier(): Long =
        dossierLogs?.listFiles()?.filter { fichier -> fichier.isFile }?.sumOf { fichier -> fichier.length() } ?: 0L

    /** Supprime uniquement les fichiers PELLICULE_* (les journaux de l'amont ne sont pas touchés). */
    fun vider(): Int {
        attendreEcritures()
        return fichiersPellicule().count { fichier -> fichier.delete() }
    }

    private fun fichierDuJour(dossier: File): File =
        File(dossier, PREFIXE_LOG + LocalDate.now().format(FORMAT_DATE_FICHIER) + EXTENSION_TXT)

    /** Garde les journaux des 7 derniers jours (date lue dans le nom du fichier). */
    private fun purgerAnciensJournaux(dossier: File) {
        val dateLimite = LocalDate.now().minusDays(NB_JOURS_CONSERVES - 1)
        dossier.listFiles()
            ?.filter { fichier -> fichier.name.startsWith(PREFIXE_LOG) }
            ?.forEach { fichier ->
                val partieDate = fichier.name.removePrefix(PREFIXE_LOG).removeSuffix(EXTENSION_TXT)
                val dateFichier = runCatching { LocalDate.parse(partieDate, FORMAT_DATE_FICHIER) }.getOrNull()
                if (dateFichier != null && dateFichier.isBefore(dateLimite)) {
                    fichier.delete()
                }
            }
    }
}

/* §==========§ FIN JournalPersistant.kt §==========§ */
