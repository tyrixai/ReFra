/*
 * ============================================================
 * Fichier   : SurveillanceFluidite.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Mesure la fluidité (FrameMetrics) et les chronos (démarrage, ouverture d'écran)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-28 v002 : critère de saccade aligné sur JankStats (durée > 2 × délai)
 *   - 2026-11-28 v003 : alimentation du compteur FPS superposé
 *   - 2026-11-28 v005 : alimente le détecteur de gel (écran affiché, premier plan)
 *   - 2026-11-28 v004 : journal hors ligne (JournalFluidite) et décomposition interface / envoi GPU / GPU
 *   - 2026-11-29 v006 : initialisation sans appel Android (testable en JVM : AppLogTest passe par
 *                       changementEcran) ; thread de mesure créé au premier branchement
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
import fr.tyrix.pellicule.leger.ModeLeger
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
 * sa durée détaillée (FrameMetrics). Une image est « saccadée » si elle dépasse deux fois
 * le délai de l'écran (33 ms à 60 Hz, critère de JankStats), « gelée » au-delà de 700 ms.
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
    const val NB_MIN_FRAMES_RESUME = 10
    const val DELAI_IMAGE_60HZ_NS = 16_666_667L
    /** Multiplicateur de JankStats (androidx) : saccade si l'image dure plus de 2 fois le délai. */
    const val MULTIPLICATEUR_SACCADE = 2.0
    const val NANOS_PAR_MS = 1_000_000.0
    const val ECRAN_INCONNU = "inconnu"
    const val PERIODE_FPS_MS = 1_000L

    /* PELLICULE 2026-11-29 : créés au premier usage (brancher), pas à l'initialisation de l'objet :
       AppLog.setScreen → changementEcran ne doit toucher aucune API Android (tests unitaires JVM). */
    private val threadMesures by lazy { HandlerThread("pellicule-fluidite").apply { start() } }
    private val gestionnaireMesures by lazy { Handler(threadMesures.looper) }

    /** Mesure d'une image de la fenêtre courante. */
    private class Image(
        val dureeMs: Double,
        val saccadee: Boolean,
        val uiMs: Double,
        val syncMs: Double,
        val gpuMs: Double,
    )

    /** Fenêtre courante (5 s) : images par écran. Accédée uniquement par threadMesures. */
    private val imagesFenetre = HashMap<String, MutableList<Image>>()
    private var debutFenetreMs = 0L

    private val cumuls = ConcurrentHashMap<String, StatsEcran>()

    @Volatile
    private var ecranCourant: String = ECRAN_INCONNU

    @Volatile
    private var instantChangementEcranNs: Long = 0L

    @Volatile
    private var demarrageMesure = false

    private val ecouteurs = HashMap<Activity, Window.OnFrameMetricsAvailableListener>()

    /** Compteurs de la seconde en cours pour le compteur FPS (thread de mesure uniquement). */
    private var imagesSeconde = 0
    private var saccadesSeconde = 0
    private var debutSecondeMs = 0L

    /** Bat chaque seconde : publie FPS et saccades au bandeau, même sans nouvelle image. */
    private val battementFps = object : Runnable {
        override fun run() {
            val maintenantMs = SystemClock.uptimeMillis()
            val dureeMs = (maintenantMs - debutSecondeMs).coerceAtLeast(1L)
            val imagesParSeconde = imagesSeconde * 1000.0 / dureeMs
            val pourcentage = if (imagesSeconde == 0) 0.0 else saccadesSeconde * 100.0 / imagesSeconde
            CompteurFps.publier(imagesParSeconde, pourcentage, ecranCourant)
            imagesSeconde = 0
            saccadesSeconde = 0
            debutSecondeMs = maintenantMs
            if (CompteurFps.actif) gestionnaireMesures.postDelayed(this, PERIODE_FPS_MS)
        }
    }

    /** Branché une fois au démarrage de l'application. */
    fun installer(application: Application) {
        CompteurFps.initialiser(application)
        JournalFluidite.initialiser(application)
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                DetecteurGel.premierPlan = true
                CompteurFps.afficher(activity)
                brancher(activity)
            }
            override fun onActivityPaused(activity: Activity) {
                DetecteurGel.premierPlan = false
                CompteurFps.masquer(activity)
                debrancher(activity)
            }
            override fun onActivityCreated(activity: Activity, etatSauve: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, etatSauve: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** Écran affiché (route de navigation), lu par le détecteur de gel. */
    val ecranAffiche: String
        get() = ecranCourant

    /** Appelé par la navigation (AppLog.setScreen) à chaque changement de route. */
    fun changementEcran(route: String?) {
        val nouvelEcran = route?.substringBefore('?')?.substringBefore('/')?.ifBlank { null } ?: ECRAN_INCONNU
        if (nouvelEcran == ecranCourant) return
        ecranCourant = nouvelEcran
        /* PELLICULE 2026-11-29 : horloge monotone JVM (SystemClock n'existe pas en test unitaire) */
        instantChangementEcranNs = System.nanoTime()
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
        if (!(Trace.estActif || CompteurFps.actif) || ecouteurs.containsKey(activity)) return
        /* PELLICULE 2026-11-29 : horloges des fenêtres posées sur le thread de mesure (FIFO : avant
           la première image), au lieu de l'initialisation de l'objet. */
        gestionnaireMesures.post {
            val maintenantMs = SystemClock.uptimeMillis()
            if (debutFenetreMs == 0L) debutFenetreMs = maintenantMs
            if (debutSecondeMs == 0L) debutSecondeMs = maintenantMs
        }
        if (CompteurFps.actif) {
            gestionnaireMesures.removeCallbacks(battementFps)
            gestionnaireMesures.postDelayed(battementFps, PERIODE_FPS_MS)
        }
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
            JournalFluidite.ecrireEvenement(JournalFluidite.TYPE_DEMARRAGE, activity.javaClass.simpleName, demarrageMs.toDouble(), ModeLeger.actif)
        }

        var premiereImageMs: Double? = null
        val changementNs = instantChangementEcranNs
        if (changementNs != 0L) {
            instantChangementEcranNs = 0L
            premiereImageMs = (System.nanoTime() - changementNs) / NANOS_PAR_MS
            Trace.etape(TAG_CHRONO) { "ouverture écran $ecran : ${formater(premiereImageMs)} ms (navigation → première image)" }
            JournalFluidite.ecrireEvenement(JournalFluidite.TYPE_OUVERTURE, ecran, premiereImageMs, ModeLeger.actif)
        }

        val delaiNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mesures.getMetric(FrameMetrics.DEADLINE).takeIf { delai -> delai > 0 } ?: DELAI_IMAGE_60HZ_NS
        } else {
            DELAI_IMAGE_60HZ_NS
        }
        val saccadee = dureeNs > delaiNs * MULTIPLICATEUR_SACCADE
        imagesSeconde++
        if (saccadee) saccadesSeconde++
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
            JournalFluidite.ecrireEvenement(JournalFluidite.TYPE_GEL, ecran, dureeMs, ModeLeger.actif)
        }
        /* Décomposition : interface (entrées + animations + mesure/placement + dessin), envoi au GPU
           (synchronisation, dont les vignettes), GPU (Android 12+ ; sinon émission des commandes) */
        val uiNs = mesures.getMetric(FrameMetrics.INPUT_HANDLING_DURATION) +
            mesures.getMetric(FrameMetrics.ANIMATION_DURATION) +
            mesures.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION) +
            mesures.getMetric(FrameMetrics.DRAW_DURATION)
        val syncNs = mesures.getMetric(FrameMetrics.SYNC_DURATION)
        val gpuNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mesures.getMetric(FrameMetrics.GPU_DURATION)
        } else {
            mesures.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION)
        }
        imagesFenetre.getOrPut(ecran) { ArrayList() }.add(
            Image(dureeMs, saccadee, uiNs / NANOS_PAR_MS, syncNs / NANOS_PAR_MS, gpuNs / NANOS_PAR_MS)
        )
        publierFenetre(forcer = false)
    }

    /** Publie le résumé de la fenêtre de 5 s (ou immédiatement si [forcer]). */
    private fun publierFenetre(forcer: Boolean) {
        val maintenantMs = SystemClock.uptimeMillis()
        if (!forcer && maintenantMs - debutFenetreMs < DUREE_FENETRE_MS) return
        debutFenetreMs = maintenantMs
        imagesFenetre.forEach { (ecran, images) ->
            if (images.size < NB_MIN_FRAMES_RESUME && !forcer) return@forEach
            if (images.isEmpty()) return@forEach
            val triees = images.map { image -> image.dureeMs }.sorted()
            val nbSaccadees = images.count { image -> image.saccadee }
            val pourcentage = nbSaccadees * 100.0 / images.size
            val resume = "écran=$ecran : ${images.size} images, $nbSaccadees saccadées (${formater(pourcentage)} %)" +
                ", p50 ${formater(centile(triees, 50))} ms, p90 ${formater(centile(triees, 90))} ms" +
                ", p99 ${formater(centile(triees, 99))} ms, pire ${formater(triees.last())} ms"
            if (pourcentage > SEUIL_ALERTE_POURCENT) Trace.alerte(TAG_FLUIDITE, resume) else Trace.etape(TAG_FLUIDITE, resume)
            enregistrerFenetre(ecran, images, triees, nbSaccadees)
        }
        imagesFenetre.clear()
    }

    /** Ligne du journal hors ligne : moyennes des composantes SUR LES IMAGES SACCADÉES (ce qui coince). */
    private fun enregistrerFenetre(ecran: String, images: List<Image>, triees: List<Double>, nbSaccadees: Int) {
        val saccadees = images.filter { image -> image.saccadee }
        val uiMoyen = saccadees.map { image -> image.uiMs }.average().takeUnless { moyenne -> moyenne.isNaN() } ?: 0.0
        val syncMoyen = saccadees.map { image -> image.syncMs }.average().takeUnless { moyenne -> moyenne.isNaN() } ?: 0.0
        val gpuMoyen = saccadees.map { image -> image.gpuMs }.average().takeUnless { moyenne -> moyenne.isNaN() } ?: 0.0
        val cause = when {
            saccadees.isEmpty() -> "aucune"
            uiMoyen >= syncMoyen && uiMoyen >= gpuMoyen -> "interface"
            syncMoyen >= gpuMoyen -> "envoi_gpu"
            else -> "gpu"
        }
        JournalFluidite.ecrireFenetre(
            ecran = ecran,
            images = images.size,
            saccadees = nbSaccadees,
            gelees = images.count { image -> image.dureeMs > SEUIL_GEL_MS },
            p50Ms = centile(triees, 50),
            p90Ms = centile(triees, 90),
            p99Ms = centile(triees, 99),
            pireMs = triees.last(),
            uiMoyenSaccadesMs = uiMoyen,
            syncMoyenSaccadesMs = syncMoyen,
            gpuMoyenSaccadesMs = gpuMoyen,
            cause = cause,
            modeLeger = ModeLeger.actif,
        )
    }

    private fun centile(triees: List<Double>, rang: Int): Double =
        triees[((triees.size - 1) * rang / 100.0).toInt().coerceIn(0, triees.size - 1)]

    private fun formater(valeur: Double): String = String.format(Locale.ROOT, "%.1f", valeur)
}

/* §==========§ FIN SurveillanceFluidite.kt §==========§ */
