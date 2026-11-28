/*
 * ============================================================
 * Fichier   : NouveautesCoherenceTest.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Test unitaire (sans appareil) : version, changelog « What's new » et ChangeLog.kt concordent
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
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
