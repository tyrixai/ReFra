/*
 * ============================================================
 * Fichier   : PelliculeDemarrage.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Point d'entrée unique de Pellicule au démarrage (journal, crash, Trace, StrictMode)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-25 v002 : surveillance de fluidité (FrameMetrics)
 *   - 2026-11-28 v003 : StrictMode désactivable (écran Diagnostic)
 *   - 2026-11-28 v004 : détecteur de gel du thread principal
 * ============================================================
 */

package fr.tyrix.pellicule.debug

import android.app.Application
import android.os.Build
import android.os.StrictMode
import com.dot.gallery.BuildConfig
import fr.tyrix.pellicule.perf.SurveillanceFluidite

/**
 * Appelé une seule fois depuis GalleryApp.onCreate (une ligne ajoutée dans le code amont),
 * pour que tout l'ajout Pellicule soit branché à un seul endroit.
 */
object PelliculeDemarrage {

    const val TAG = "DEMARRAGE"

    fun initialiser(application: Application) {
        JournalPersistant.initialiser(application)
        Trace.definirModeDebogage(ReglagesDebogage.lireModeDebogage(application))
        GestionnaireCrash.installer(application)
        SurveillanceFluidite.installer(application)
        fr.tyrix.pellicule.perf.ModeVignettesSeules.initialiser(application)
        fr.tyrix.pellicule.perf.DetecteurGel.demarrer()
        fr.tyrix.pellicule.perf.CiblesRechercheVisuelle.prechauffer(application)
        if (BuildConfig.DEBUG && ReglagesDebogage.lireStrictMode(application)) {
            activerStrictMode()
        }
        Trace.etape(TAG) {
            "Pellicule ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) build ${BuildConfig.PELLICULE_DATE_BUILD}" +
                " - ${Build.MANUFACTURER} ${Build.MODEL} SDK ${Build.VERSION.SDK_INT}" +
                " - mode débogage ${Trace.estModeDebogage}"
        }
    }

    /**
     * B7 : StrictMode (debug uniquement) signale dans Logcat les accès disque/réseau sur le
     * thread UI et les fuites (Closeable non fermés, etc.). penaltyLog = on journalise sans planter.
     * Filtre Logcat : `tag:StrictMode`.
     */
    private fun activerStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build()
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build()
        )
    }
}

/* §==========§ FIN PelliculeDemarrage.kt §==========§ */
