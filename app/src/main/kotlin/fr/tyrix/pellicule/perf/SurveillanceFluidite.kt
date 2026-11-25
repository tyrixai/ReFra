/*
 * ============================================================
 * Fichier   : SurveillanceFluidite.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Mesure la fluidité (FrameMetrics) et les chronos (démarrage, ouverture d'écran)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import fr.tyrix.pellicule.debug.Trace
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Cumul des mesures d'un écran depuis le lancement (affiché dans Diagnostic). */
data class StatsEcran(
    val ecran: String,
    val nbFrames: Long,
    val nbSaccadees: Long,
    val nbGelees: Long,
    val pireMs: Double,
    val premiereImageMs: Double?,
) {
    val pourcentageSaccades: Double
        get() = if (nbFrames == 0L) 0.0 else nbSaccadees * 100.0 / nbFrames
}

/**
 * Surveillance de fluidité sans dépendance : Android fournit, pour chaque image dessinée,
 * sa durée détaillée (FrameMetrics). Une image est « saccadée » si elle dépasse le délai
 * de l'écran (16,7 ms à 60 Hz), « gelée » au-delà de 700 ms.
 *
 * Toutes les [DUREE_FENETRE_MS] ms, un résumé par écran part dans Logcat :
 * `[PELLICULE][FLUIDITE][N] écran=… : 312 images, 18 saccadées (5.8 %), p50 … p90 … p99 … pire …`
 * et passe en alerte (donc dans le fichier journal) au-delà de [SEUIL_ALERTE_POURCENT] %.
 *
 * Chronos :
 * - démarrage à froid : lancement du processus → première image ([TAG_CHRONO]) ;
 * - ouverture d'écran : changement de route de navigation → première image du nouvel écran.
 *
 * Actif seulement si Trace est actif (build debug ou mode débogage) : coût nul sinon.
 * Les calculs tournent sur un thread dédié, jamais sur le thread UI.
 */
object SurveillanceFluidite {

    const val TAG_FLUIDITE = "FLUIDITE"
    const val TAG_CHRONO = "CHRONO"
    const val DUREE_FENETRE_MS = 5_000L
    const val SEUIL_GEL_MS = 700.0
    const val SEUIL_ALERTE_POURCENT = 10.0
    const val NB_MIN_FRAMES_RESUME = 30
    const val DELAI_IMAGE_60HZ_NS = 16_666_667L
    const val NANOS_PAR_MS = 1_000_000.0
    const val ECRAN_INCONNU = "inconnu"

    private val threadMesures = HandlerThread("pellicule-fluidite").apply { start() }
    private val gestionnaireMesures = Handler(threadMesures.looper)

    /** Fenêtre courante (5 s) : durées des images en ms, par écran. Accédée uniquement par threadMesures. */
    private val dureesFenetre = HashMap<String, MutableList<Double>>()
    private var debutFenetreMs = SystemClock.uptimeMillis()

    private val cumuls = ConcurrentHashMap<String, StatsEcran>()

    @Volatile
    private var ecranCourant: String = ECRAN_INCONNU

    @Volatile
    private var instantChangementEcranNs: Long = 0L

    @Volatile
    private var demarrageMesure = false

    private val ecouteurs = HashMap<Activity, Window.OnFrameMetricsAvailableListener>()

    /** Branché une fois au démarrage de l'application. */
    fun installer(application: Application) {
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) = brancher(activity)
            override fun onActivityPaused(activity: Activity) = debrancher(activity)
            override fun onActivityCreated(activity: Activity, etatSauve: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, etatSauve: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** Appelé par la navigation (AppLog.setScreen) à chaque changement de route. */
    fun changementEcran(route: String?) {
        val nouvelEcran = route?.substringBefore('?')?.substringBefore('/')?.ifBlank { null } ?: ECRAN_INCONNU
        if (nouvelEcran == ecranCourant) return
        ecranCourant = nouvelEcran
        instantChangementEcranNs = SystemClock.elapsedRealtimeNanos()
    }

    /** Copie des cumuls par écran, triée par nombre d'images (pour l'écran Diagnostic). */
    fun statistiques(): List<StatsEcran> = cumuls.values.sortedByDescending { stats -> stats.nbFrames }

    /** Résumé texte (export des journaux). */
    fun resumeTexte(): String = buildString {
        val toutes = statistiques()
        if (toutes.isEmpty()) {
            appendLine("Fluidité : aucune mesure (Trace inactif ou appli pas encore affichée)")
            return@buildString
        }
        appendLine("Fluidité par écran (depuis le lancement) :")
        toutes.forEach { stats ->
            appendLine(
                "  ${stats.ecran} : ${stats.nbFrames} images, ${stats.nbSaccadees} saccadées " +
                    "(${formater(stats.pourcentageSaccades)} %), ${stats.nbGelees} gelées, " +
                    "pire ${formater(stats.pireMs)} ms" +
                    (stats.premiereImageMs?.let { duree -> ", 1re image ${formater(duree)} ms" } ?: "")
            )
        }
    }

    /* ---------------------------------------------------------- interne */

    private fun brancher(activity: Activity) {
        if (!Trace.estActif || ecouteurs.containsKey(activity)) return
        val ecouteur = Window.OnFrameMetricsAvailableListener { _, mesures, _ ->
            traiterImage(activity, FrameMetrics(mesures))
        }
        runCatching {
            activity.window.addOnFrameMetricsAvailableListener(ecouteur, gestionnaireMesures)
            ecouteurs[activity] = ecouteur
        }
    }

    private fun debrancher(activity: Activity) {
        val ecouteur = ecouteurs.remove(activity) ?: return
        runCatching { activity.window.removeOnFrameMetricsAvailableListener(ecouteur) }
        gestionnaireMesures.post { publierFenetre(forcer = true) }
    }

    /** Exécuté sur threadMesures pour chaque image dessinée. */
    private fun traiterImage(activity: Activity, mesures: FrameMetrics) {
        val dureeNs = mesures.getMetric(FrameMetrics.TOTAL_DURATION)
        val dureeMs = dureeNs / NANOS_PAR_MS
        val ecran = if (ecranCourant == ECRAN_INCONNU) activity.javaClass.simpleName else ecranCourant

        if (!demarrageMesure && mesures.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) {
            demarrageMesure = true
            val demarrageMs = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
            Trace.etape(TAG_CHRONO) { "démarrage à froid : $demarrageMs ms (processus → première image ${activity.javaClass.simpleName})" }
        }

        var premiereImageMs: Double? = null
        val changementNs = instantChangementEcranNs
        if (changementNs != 0L) {
            instantChangementEcranNs = 0L
            premiereImageMs = (SystemClock.elapsedRealtimeNanos() - changementNs) / NANOS_PAR_MS
            Trace.etape(TAG_CHRONO) { "ouverture écran $ecran : ${formater(premiereImageMs)} ms (navigation → première image)" }
        }

        val delaiNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mesures.getMetric(FrameMetrics.DEADLINE).takeIf { delai -> delai > 0 } ?: DELAI_IMAGE_60HZ_NS
        } else {
            DELAI_IMAGE_60HZ_NS
        }
        val saccadee = dureeNs > delaiNs
        val gelee = dureeMs > SEUIL_GEL_MS

        cumuls.compute(ecran) { _, precedent ->
            StatsEcran(
                ecran = ecran,
                nbFrames = (precedent?.nbFrames ?: 0L) + 1,
                nbSaccadees = (precedent?.nbSaccadees ?: 0L) + if (saccadee) 1 else 0,
                nbGelees = (precedent?.nbGelees ?: 0L) + if (gelee) 1 else 0,
                pireMs = maxOf(precedent?.pireMs ?: 0.0, dureeMs),
                premiereImageMs = premiereImageMs ?: precedent?.premiereImageMs,
            )
        }
        if (gelee) {
            Trace.alerte(TAG_FLUIDITE) { "image gelée sur $ecran : ${formater(dureeMs)} ms" }
        }
        dureesFenetre.getOrPut(ecran) { ArrayList() }.add(dureeMs)
        publierFenetre(forcer = false)
    }

    /** Publie le résumé de la fenêtre de 5 s (ou immédiatement si [forcer]). */
    private fun publierFenetre(forcer: Boolean) {
        val maintenantMs = SystemClock.uptimeMillis()
        if (!forcer && maintenantMs - debutFenetreMs < DUREE_FENETRE_MS) return
        debutFenetreMs = maintenantMs
        dureesFenetre.forEach { (ecran, durees) ->
            if (durees.size < NB_MIN_FRAMES_RESUME && !forcer) return@forEach
            if (durees.isEmpty()) return@forEach
            val triees = durees.sorted()
            val nbSaccadees = durees.count { duree -> duree > DELAI_IMAGE_60HZ_NS / NANOS_PAR_MS }
            val pourcentage = nbSaccadees * 100.0 / durees.size
            val resume = "écran=$ecran : ${durees.size} images, $nbSaccadees saccadées (${formater(pourcentage)} %)" +
                ", p50 ${formater(centile(triees, 50))} ms, p90 ${formater(centile(triees, 90))} ms" +
                ", p99 ${formater(centile(triees, 99))} ms, pire ${formater(triees.last())} ms"
            if (pourcentage > SEUIL_ALERTE_POURCENT) Trace.alerte(TAG_FLUIDITE, resume) else Trace.etape(TAG_FLUIDITE, resume)
        }
        dureesFenetre.clear()
    }

    private fun centile(triees: List<Double>, rang: Int): Double =
        triees[((triees.size - 1) * rang / 100.0).toInt().coerceIn(0, triees.size - 1)]

    private fun formater(valeur: Double): String = String.format(Locale.ROOT, "%.1f", valeur)
}

/* §==========§ FIN SurveillanceFluidite.kt §==========§ */
