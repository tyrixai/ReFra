/*
 * ============================================================
 * Fichier   : NouveautesCoherenceTest.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Test unitaire (sans appareil) : version, changelog « What's new » et ChangeLog.kt concordent
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 *   - 2026-11-29 v002 : traductions fr/es des fichiers What's new et des Nouveautés Pellicule
 * ============================================================
 */

package fr.tyrix.pellicule.nouveautes

import com.dot.gallery.BuildConfig
import fr.tyrix.pellicule.changelog.ChangeLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Garde-fou lancé à chaque build de test : une nouvelle version doit être déclarée partout.
 * Comme un test NUnit qui vérifie qu'une migration SQL a bien son script associé.
 *
 * Les tests unitaires tournent avec le dossier du module « app » comme répertoire courant,
 * d'où le chemin relatif vers les assets.
 */
class NouveautesCoherenceTest {

    private val dossierChangelog = File("src/main/assets/changelog")

    /** versionName sans le suffixe du type de build (-debug, -staging). */
    private val versionDeBase: String =
        BuildConfig.VERSION_NAME.removeSuffix("-debug").removeSuffix("-staging")

    @Test
    fun `la revision courante est la premiere entree de ChangeLog`() {
        assertEquals(ChangeLog.REVISION_COURANTE, ChangeLog.VERSIONS.first().revision)
    }

    @Test
    fun `le numero de version porte la revision Pellicule`() {
        val numeroRevision = ChangeLog.REVISION_COURANTE.removePrefix("r")
        assertTrue(
            "versionName $versionDeBase devrait finir par -p$numeroRevision (révision ${ChangeLog.REVISION_COURANTE})",
            versionDeBase.endsWith("-p$numeroRevision")
        )
    }

    @Test
    fun `un fichier What's new existe pour la version courante et annonce cette version`() {
        val fichier = fichierChangelogCourant()
        assertNotNull("Aucun fichier assets/changelog/<versionCode>.md pour ${BuildConfig.VERSION_CODE}", fichier)
        val contenu = fichier!!.readText()
        assertTrue("Front matter « version: $versionDeBase » absent de ${fichier.name}", contenu.contains("version: $versionDeBase"))
        assertTrue("Le titre du fichier ${fichier.name} ne cite pas $versionDeBase", contenu.contains("## ") && contenu.contains(versionDeBase))
    }

    @Test
    fun `le fichier What's new courant est le plus recent`() {
        val plusRecent = dossierChangelog.listFiles()
            ?.mapNotNull { fichier -> fichier.name.removeSuffix(".md").toIntOrNull() }
            ?.maxOrNull()
        assertEquals(fichierChangelogCourant()?.name?.removeSuffix(".md")?.toIntOrNull(), plusRecent)
    }

    @Test
    fun `la version complete affichee contient la revision et le commit`() {
        assertTrue(ChangeLog.VERSION_COMPLETE.contains(ChangeLog.REVISION_COURANTE))
        assertTrue(ChangeLog.VERSION_COMPLETE.contains("commit ${ChangeLog.COMMIT}"))
        assertTrue("Commit vide", ChangeLog.COMMIT.isNotBlank())
    }

    @Test
    fun `chaque fichier What's new Pellicule a sa traduction francaise et espagnole`() {
        // Les fichiers Pellicule commencent à 5.2.2-p7 (52207) ; ceux de l'amont restent en anglais.
        val fichiersPellicule = dossierChangelog.listFiles().orEmpty()
            .filter { fichier -> (fichier.name.removeSuffix(".md").toIntOrNull() ?: 0) >= 52207 }
        assertTrue("Aucun fichier What's new Pellicule trouvé", fichiersPellicule.isNotEmpty())
        for (fichier in fichiersPellicule) {
            val anglais = fichier.readText()
            for (langue in listOf("fr", "es")) {
                val traduction = File(dossierChangelog, "$langue/${fichier.name}")
                assertTrue("Traduction $langue/${fichier.name} absente", traduction.isFile)
                val enTete = anglais.substringBefore("\n## ")
                assertEquals("En-tête différent dans $langue/${fichier.name}", enTete, traduction.readText().substringBefore("\n## "))
            }
        }
    }

    @Test
    fun `chaque texte des Nouveautes Pellicule existe dans les trois langues`() {
        val textes = ChangeLog.VERSIONS.flatMap { version -> listOf(version.titre) + version.changements }
        for (texte in textes) {
            assertTrue("Texte incomplet : $texte", texte.fr.isNotBlank() && texte.en.isNotBlank() && texte.es.isNotBlank())
        }
    }

    /**
     * Le plugin de l'amont multiplie le versionCode par 10 et ajoute un chiffre d'ABI : on accepte
     * le code brut ou le code divisé par 10.
     */
    private fun fichierChangelogCourant(): File? =
        listOf(BuildConfig.VERSION_CODE, BuildConfig.VERSION_CODE / 10)
            .map { code -> File(dossierChangelog, "$code.md") }
            .firstOrNull { fichier -> fichier.isFile }
}

/* §==========§ FIN NouveautesCoherenceTest.kt §==========§ */
