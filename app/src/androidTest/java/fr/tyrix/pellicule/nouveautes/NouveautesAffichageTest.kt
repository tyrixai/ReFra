/*
 * ============================================================
 * Fichier   : NouveautesAffichageTest.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Test d'interface (sur appareil) : le texte de la nouvelle version s'affiche dans l'appli
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 *   - 2026-11-29 v002 : textes attendus dans la langue de l'appareil (fr, en, es)
 * ============================================================
 */

package fr.tyrix.pellicule.nouveautes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dot.gallery.BuildConfig
import com.dot.gallery.R
import com.dot.gallery.feature_node.presentation.help.WhatsNewScreen
import com.dot.gallery.feature_node.presentation.help.components.WhatsNewHeroCard
import com.dot.gallery.feature_node.presentation.help.data.ChangelogRepository
import com.dot.gallery.feature_node.presentation.util.PreviewHost
import fr.tyrix.pellicule.changelog.ChangeLog
import fr.tyrix.pellicule.changelog.ChangeLogActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Vérifie, dans l'appli réellement installée, que la nouvelle version est visible :
 * 1. le fichier « What's new » de la version courante est chargé par l'appli ;
 * 2. la carte « What's new » de la chronologie affiche son titre et son sous-titre Pellicule ;
 * 3. l'écran « What's new » affiche le titre de la nouvelle version ;
 * 4. l'écran « Nouveautés Pellicule » affiche la nouvelle entrée et la version installée.
 *
 * Lancement : BAT\16_TESTS_NOUVEAUTES.bat (émulateur ou téléphone branché).
 */
@RunWith(AndroidJUnit4::class)
class NouveautesAffichageTest {

    @get:Rule
    val regleCompose = createComposeRule()

    private val contexte = InstrumentationRegistry.getInstrumentation().targetContext
    private val versionDeBase = BuildConfig.VERSION_NAME.removeSuffix("-debug").removeSuffix("-staging")
    private val langue = contexte.resources.configuration.locales[0].language
    private val titreAttendu = when (langue) {
        "fr" -> "Nouveautés de Pellicule $versionDeBase"
        "es" -> "Novedades de Pellicule $versionDeBase"
        else -> "What's new in Pellicule $versionDeBase"
    }

    @Test
    fun le_fichier_whats_new_courant_est_charge() {
        val courante = ChangelogRepository.getCurrent(contexte)
        assertEquals(versionDeBase, courante?.versionName)
        assertTrue("Titre « $titreAttendu » absent du fichier chargé", courante?.markdown.orEmpty().contains(titreAttendu))
    }

    @Test
    fun la_carte_whats_new_affiche_le_sous_titre_pellicule() {
        regleCompose.setContent {
            PreviewHost {
                WhatsNewHeroCard(versionName = BuildConfig.VERSION_NAME, onClick = {})
            }
        }
        regleCompose.onNodeWithText(contexte.getString(R.string.help_whats_new)).assertIsDisplayed()
        val sousTitre = contexte.getString(R.string.help_whats_new_subtitle)
        assertTrue("Le sous-titre « $sousTitre » ne cite pas Pellicule", sousTitre.contains("Pellicule"))
        regleCompose.onNodeWithText(sousTitre).assertIsDisplayed()
    }

    @Test
    fun l_ecran_whats_new_affiche_la_nouvelle_version() {
        regleCompose.setContent {
            PreviewHost { WhatsNewScreen() }
        }
        regleCompose.waitUntil(DELAI_AFFICHAGE_MS) {
            regleCompose.onAllNodes(hasText(titreAttendu, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        regleCompose.onNodeWithText(titreAttendu, substring = true).assertIsDisplayed()
    }

    @Test
    fun l_ecran_nouveautes_pellicule_affiche_la_nouvelle_entree() {
        ActivityScenario.launch(ChangeLogActivity::class.java).use {
            val entree = ChangeLog.VERSIONS.first()
            val titre = entree.titre.dans(langue)
            regleCompose.waitUntil(DELAI_AFFICHAGE_MS) {
                regleCompose.onAllNodes(hasText(titre, substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
            regleCompose.onNodeWithText("${entree.revision} · $titre").assertIsDisplayed()
            regleCompose.onNodeWithText(ChangeLog.COMMIT, substring = true).assertIsDisplayed()
        }
    }

    companion object {
        const val DELAI_AFFICHAGE_MS = 10_000L
    }
}

/* §==========§ FIN NouveautesAffichageTest.kt §==========§ */
