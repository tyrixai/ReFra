/*
 * ============================================================
 * Fichier   : GestionnaireCrash.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Handler global d'exception non capturée → PELLICULE_CRASH_YYYY_MM_DD_NNN.txt
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.debug

import android.content.Context
import android.os.Build
import android.util.Log
import com.dot.gallery.BuildConfig
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Équivalent d'un Application_Error global en ASP.NET : intercepte toute exception
 * non capturée, écrit un rapport, puis laisse le plantage suivre son cours normal
 * (handler précédent = CrashCapture de l'amont, puis le système Android).
 *
 * Toujours actif, même si le mode débogage est éteint. Écriture synchrone : le processus
 * va mourir, on ne peut pas différer sur un autre thread.
 */
object GestionnaireCrash {

    const val TAG = "CRASH"
    const val NB_MAX_CRASH_PAR_JOUR = 999

    private val FORMAT_DATE_FICHIER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy_MM_dd")
    private val FORMAT_HORODATAGE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

    /** À appeler APRÈS l'installation du handler de l'amont, pour passer en premier. */
    fun installer(context: Context) {
        val contexteApplication = context.applicationContext
        val handlerPrecedent = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { ecrireRapport(contexteApplication, thread, throwable) }
            if (handlerPrecedent != null) {
                handlerPrecedent.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    private fun ecrireRapport(context: Context, thread: Thread, throwable: Throwable) {
        val dossier = JournalPersistant.dossier() ?: File(context.filesDir, JournalPersistant.NOM_DOSSIER_LOGS)
        dossier.mkdirs()
        val fichier = prochainFichierCrash(dossier)
        val rapport = buildString {
            appendLine("==================== PELLICULE - RAPPORT DE CRASH ====================")
            appendLine("Horodatage      : ${LocalDateTime.now().format(FORMAT_HORODATAGE)}")
            appendLine("Application     : ${BuildConfig.APPLICATION_ID}")
            appendLine("Version         : ${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE})")
            appendLine("Type de build   : ${BuildConfig.BUILD_TYPE} ${BuildConfig.FLAVOR}")
            appendLine("Appareil        : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android         : ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("ABI             : ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Thread          : ${thread.name}")
            appendLine("Mode débogage   : ${Trace.estModeDebogage}")
            appendLine("=======================================================================")
            appendLine(Log.getStackTraceString(throwable))
        }
        fichier.writeText(rapport)
        Log.e(Trace.TAG_LOGCAT, "${Trace.PREFIXE}[$TAG] rapport écrit : ${fichier.absolutePath}")
    }

    /** PELLICULE_CRASH_YYYY_MM_DD_NNN.txt avec NNN = premier numéro libre du jour. */
    private fun prochainFichierCrash(dossier: File): File {
        val prefixeDuJour = JournalPersistant.PREFIXE_CRASH + LocalDate.now().format(FORMAT_DATE_FICHIER) + "_"
        for (numero in 1..NB_MAX_CRASH_PAR_JOUR) {
            val candidat = File(
                dossier,
                prefixeDuJour + String.format(Locale.ROOT, "%03d", numero) + JournalPersistant.EXTENSION_TXT
            )
            if (!candidat.exists()) return candidat
        }
        return File(dossier, prefixeDuJour + NB_MAX_CRASH_PAR_JOUR + JournalPersistant.EXTENSION_TXT)
    }
}

/* §==========§ FIN GestionnaireCrash.kt §==========§ */
