/*
 * ============================================================
 * Fichier   : PelliculeBenchmarks.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Tests de performance automatisés (Macrobenchmark) : démarrage, défilement, ouverture photo
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-28 v002 : grille recherchée avant chaque geste (StaleObjectException)
 *   - 2026-11-28 v003 : défilement des onglets 2 (Albums) et 3 (Bibliothèque)
 *   - 2026-11-28 v004 : plus grande zone défilable, vignette réelle pour l'ouverture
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
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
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
        /* La grille est recomposée pendant le défilement : on la recherche avant chaque geste
           (une référence UiObject2 ancienne devient « périmée », StaleObjectException). */
        repeat(NB_LANCERS) { lancer(Direction.DOWN) }
        repeat(NB_LANCERS) { lancer(Direction.UP) }
    }

    /** Onglet 2 : défilement de la grille des albums. */
    @Test
    fun defilementAlbums() = defilementOnglet(RESSOURCE_ONGLET_ALBUMS)

    /** Onglet 3 : défilement de la bibliothèque. */
    @Test
    fun defilementBibliotheque() = defilementOnglet(RESSOURCE_ONGLET_BIBLIOTHEQUE)

    private fun defilementOnglet(nomRessourceOnglet: String) = regle.measureRepeated(
        packageName = paquetCible,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.WARM,
        iterations = NB_ITERATIONS_INTERACTION,
        setupBlock = {
            preparerAppareil()
            lancerPellicule()
            ouvrirOnglet(nomRessourceOnglet)
        }
    ) {
        repeat(NB_LANCERS) { lancer(Direction.DOWN) }
        repeat(NB_LANCERS) { lancer(Direction.UP) }
    }

    /**
     * Appuie sur un onglet de la barre de navigation. Le libellé est lu dans les ressources de
     * l'appli installée (donc dans la langue du téléphone), à partir de son nom de ressource.
     */
    private fun MacrobenchmarkScope.ouvrirOnglet(nomRessource: String) {
        val contexteTests = InstrumentationRegistry.getInstrumentation().context
        val ressourcesAppli = contexteTests.packageManager.getResourcesForApplication(packageName)
        val identifiant = ressourcesAppli.getIdentifier(nomRessource, "string", packageName)
        check(identifiant != 0) { "Ressource $nomRessource introuvable dans $packageName" }
        val libelle = ressourcesAppli.getString(identifiant)
        val onglet = device.wait(Until.findObject(By.text(libelle)), DELAI_ATTENTE_MS)
            ?: error("Onglet « $libelle » introuvable dans la barre de navigation")
        onglet.click()
        device.waitForIdle()
        device.wait(Until.findObject(By.scrollable(true)), DELAI_ATTENTE_MS)
    }

    private fun MacrobenchmarkScope.lancer(direction: Direction) {
        val grille = plusGrandeZoneDefilable()
        grille.setGestureMargin(device.displayWidth / MARGE_GESTE_DIVISEUR)
        try {
            grille.fling(direction)
        } catch (exception: StaleObjectException) {
            plusGrandeZoneDefilable().fling(direction)
        }
        device.waitForIdle()
    }

    /**
     * Plusieurs éléments peuvent être « défilables » (bandeaux horizontaux, pager…) : la grille
     * de photos est la plus grande zone. Prendre le premier trouvé faisait glisser dans le vide.
     */
    private fun MacrobenchmarkScope.plusGrandeZoneDefilable(): UiObject2 {
        device.wait(Until.hasObject(By.scrollable(true)), DELAI_ATTENTE_MS)
        return device.findObjects(By.scrollable(true))
            .maxByOrNull { zone -> zone.visibleBounds.width() * zone.visibleBounds.height() }
            ?: error("Aucune grille défilable : photos présentes ? (BAT\\10_AJOUTER_PHOTOS_TEST.bat)")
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
        }
    ) {
        /* Appui sur une vignette de la grille (quelques éléments après le début : on évite les
           en-têtes de date), puis retour. */
        val vignettes = plusGrandeZoneDefilable().children
        val vignette = vignettes.getOrNull(INDEX_VIGNETTE.coerceAtMost(vignettes.size - 1))
            ?: error("Aucune vignette dans la grille")
        vignette.click()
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
        const val INDEX_VIGNETTE = 4
        const val RESSOURCE_ONGLET_ALBUMS = "nav_albums"
        const val RESSOURCE_ONGLET_BIBLIOTHEQUE = "library"
        const val MARGE_GESTE_DIVISEUR = 5
        val PERMISSIONS_A_ACCORDER = listOf(
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.ACCESS_MEDIA_LOCATION",
            "android.permission.POST_NOTIFICATIONS",
        )
    }
}

/* §==========§ FIN PelliculeBenchmarks.kt §==========§ */
