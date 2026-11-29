/*
 * ============================================================
 * Fichier   : CiblesRechercheVisuelle.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Liste des applis de recherche visuelle calculée hors du thread principal (cache préchauffé)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.dot.gallery.feature_node.presentation.mediaview.VisualSearchTarget
import com.dot.gallery.feature_node.presentation.mediaview.discoverVisualSearchTargets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * discoverVisualSearchTargets() interroge le PackageManager (toutes les applis acceptant une image)
 * et charge leurs libellés : jusqu'à 1 s sur le thread principal à l'ouverture de la visionneuse
 * (DetecteurGel). Ici : calcul sur Dispatchers.IO, résultat gardé en mémoire, préchauffé au démarrage.
 */
object CiblesRechercheVisuelle {

    const val TAG = "RECHERCHE_VISUELLE"

    @Volatile
    private var cache: List<VisualSearchTarget>? = null

    /** Appelé au démarrage de l'appli, sur un thread d'arrière-plan. */
    fun prechauffer(context: Context) {
        Thread({
            runCatching { cache = context.applicationContext.discoverVisualSearchTargets() }
        }, "pellicule-recherche-visuelle").apply {
            isDaemon = true
            start()
        }
    }

    /**
     * État Compose : la valeur en cache (ou une liste vide) tout de suite, puis la liste à jour
     * calculée en arrière-plan (une appli a pu être installée entre-temps).
     */
    @Composable
    fun rememberCibles(context: Context): State<List<VisualSearchTarget>> =
        produceState(initialValue = cache.orEmpty(), context) {
            val aJour = withContext(Dispatchers.IO) {
                runCatching { context.applicationContext.discoverVisualSearchTargets() }.getOrNull()
            }
            if (aJour != null) {
                cache = aJour
                value = aJour
            }
        }
}

/* §==========§ FIN CiblesRechercheVisuelle.kt §==========§ */
