/*
 * ============================================================
 * Fichier   : PelliculeBenchmarks.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Tests de performance automatisés (Macrobenchmark) : démarrage, défilement, ouverture photo
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.benchmark

import android.content.Intent
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests de performance de Pellicule, mesurés sur un build « benchmark » (proche du release,
 * mais installable et mesurable). Chaque test répète un scénario et Macrobenchmark produit
 * médiane, min, max par métrique dans un fichier JSON (récupéré par BAT\11_TESTS_PERF.bat).
 *
 * Métriques :
 * - StartupTimingMetric : temps jusqu'à la première image (timeToInitialDisplayMs) ;
 * - FrameTimingMetric   : durée des images (frameDurationCpuMs, frameOverrunMs = dépassement du délai).
 *
 * Prérequis : photos présentes sur l'appareil (BAT\10_AJOUTER_PHOTOS_TEST.bat).
 * Le paquet ciblé est passé par l'argument d'instrumentation « pelliculePaquet ».
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class PelliculeBenchmarks {

    @get:Rule
    val regle = MacrobenchmarkRule()

    private val paquetCible: String =
        InstrumentationRegistry.getArguments().getString(ARGUMENT_PAQUET) ?: PAQUET_PAR_DEFAUT

    @Test
    fun demarrageFroid() = regle.measureRepeated(
        packageName = paquetCible,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.COLD,
        iterations = NB_ITERATIONS_DEMARRAGE,
        setupBlock = {
            preparerAppareil()
            pressHome()
        }
    ) {
        lancerPellicule()
    }

    @Test
    fun defilementChronologie() = regle.measureRepeated(
        packageName = paquetCible,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.WARM,
        iterations = NB_ITERATIONS_INTERACTION,
        setupBlock = {
            preparerAppareil()
            lancerPellicule()
        }
    ) {
        val grille = device.wait(Until.findObject(By.scrollable(true)), DELAI_ATTENTE_MS)
            ?: error("Chronologie introuvable : photos présentes ? (BAT\\10_AJOUTER_PHOTOS_TEST.bat)")
        grille.setGestureMargin(device.displayWidth / MARGE_GESTE_DIVISEUR)
        repeat(NB_LANCERS) {
            grille.fling(Direction.DOWN)
            device.waitForIdle()
        }
        repeat(NB_LANCERS) {
            grille.fling(Direction.UP)
            device.waitForIdle()
        }
    }

    @Test
    fun ouverturePhoto() = regle.measureRepeated(
        packageName = paquetCible,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.WARM,
        iterations = NB_ITERATIONS_INTERACTION,
        setupBlock = {
            preparerAppareil()
            lancerPellicule()
            device.wait(Until.findObject(By.scrollable(true)), DELAI_ATTENTE_MS)
        }
    ) {
        /* Appui sur une vignette de la grille (2e rangée, 1re colonne), puis retour. */
        device.click(device.displayWidth / 6, device.displayHeight * 2 / 5)
        device.waitForIdle()
        Thread.sleep(PAUSE_VISIONNEUSE_MS)
        device.pressBack()
        device.waitForIdle()
    }

    /* ---------------------------------------------------------- outils */

    /** Accorde les permissions médias (évite l'écran de permission) et réveille l'écran. */
    private fun MacrobenchmarkScope.preparerAppareil() {
        PERMISSIONS_A_ACCORDER.forEach { permission ->
            device.executeShellCommand("pm grant $packageName $permission")
        }
        device.wakeUp()
    }

    /** Lance l'appli en demandant de sauter l'assistant de premier lancement (build de benchmark). */
    private fun MacrobenchmarkScope.lancerPellicule() {
        startActivityAndWait { intention: Intent ->
            intention.putExtra(EXTRA_SAUTER_ASSISTANT, true)
        }
    }

    companion object {
        const val ARGUMENT_PAQUET = "pelliculePaquet"
        const val PAQUET_PAR_DEFAUT = "fr.tyrix.pellicule.staging"
        const val EXTRA_SAUTER_ASSISTANT = "pellicule_benchmark_sauter_assistant"
        const val NB_ITERATIONS_DEMARRAGE = 5
        const val NB_ITERATIONS_INTERACTION = 3
        const val NB_LANCERS = 3
        const val DELAI_ATTENTE_MS = 10_000L
        const val PAUSE_VISIONNEUSE_MS = 800L
        const val MARGE_GESTE_DIVISEUR = 5
        val PERMISSIONS_A_ACCORDER = listOf(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.ACCESS_MEDIA_LOCATION",
            "android.permission.POST_NOTIFICATIONS",
        )
    }
}

/* §==========§ FIN PelliculeBenchmarks.kt §==========§ */
