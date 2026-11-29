/*
 * ============================================================
 * Fichier   : HorsThreadPrincipal.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Outils pour sortir du thread principal les comparaisons de listes et le typage des médias
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 *   - 2026-11-28 v002 : variante Flow avec valeur initiale
 *   - 2026-11-29 v003 : dispatcher de calcul remplaçable par les tests unitaires
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.dot.gallery.feature_node.domain.model.Media
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Portée de coroutines liée au ViewModel, mais qui s'exécute sur Dispatchers.Default (pool de
 * threads de calcul) au lieu du thread principal.
 *
 * Utilisée pour `stateIn` : un StateFlow compare chaque nouvelle valeur à l'ancienne (equals) pour
 * ne pas émettre deux fois la même. Sur une data class comme MediaState (7 grandes collections),
 * cette comparaison parcourt des dizaines de milliers d'éléments ; avec viewModelScope elle se
 * faisait sur le thread principal (gels de 300 ms relevés par DetecteurGel).
 */
fun ViewModel.porteeCalcul(): CoroutineScope =
    CoroutineScope(viewModelScope.coroutineContext + dispatcheurCalcul)

/**
 * Dispatcher utilisé par [porteeCalcul]. Dispatchers.Default en production ; les tests unitaires
 * y mettent leur TestDispatcher (sinon le travail part sur un vrai pool de threads que
 * advanceUntilIdle ne contrôle pas), puis le remettent à Dispatchers.Default.
 */
@Volatile
var dispatcheurCalcul: CoroutineDispatcher = Dispatchers.Default

/**
 * Remplace `collectAsStateWithLifecycle()` pour les gros états (listes de médias) : la valeur reçue
 * est stockée avec une égalité PAR RÉFÉRENCE (« est-ce le même objet ? »), sans comparaison profonde
 * sur le thread principal. C'est sûr car un StateFlow n'émet jamais deux valeurs égales de suite :
 * la vraie comparaison a déjà été faite à la production (hors thread principal, voir [porteeCalcul]).
 * Comme collectAsStateWithLifecycle, la collecte s'arrête quand l'écran n'est plus visible.
 */
@Composable
fun <T> StateFlow<T>.collecterParReference(): State<T> {
    val proprietaire = LocalLifecycleOwner.current
    val etat = remember(this) { mutableStateOf(value, referentialEqualityPolicy()) }
    LaunchedEffect(this, proprietaire) {
        proprietaire.repeatOnLifecycle(Lifecycle.State.STARTED) {
            collect { nouvelleValeur -> etat.value = nouvelleValeur }
        }
    }
    return etat
}

/**
 * Variante pour un Flow / SharedFlow (pas de valeur courante) : même réception par référence.
 * Un SharedFlow peut réémettre une valeur égale : cela ne coûte qu'une recomposition, jamais une
 * comparaison profonde sur le thread principal.
 */
@Composable
fun <T> Flow<T>.collecterParReference(valeurInitiale: T): State<T> {
    val proprietaire = LocalLifecycleOwner.current
    val etat = remember(this) { mutableStateOf(valeurInitiale, referentialEqualityPolicy()) }
    LaunchedEffect(this, proprietaire) {
        proprietaire.repeatOnLifecycle(Lifecycle.State.STARTED) {
            collect { nouvelleValeur -> etat.value = nouvelleValeur }
        }
    }
    return etat
}

/** Type d'un média, déduit une seule fois de sa signature (nom, chemin, type MIME). */
data class DrapeauxMedia(val estGif: Boolean, val estAnime: Boolean, val estCodecLourd: Boolean)

/**
 * Cache des types de médias pour le rendu des vignettes.
 *
 * Avant : chaque vignette, à chaque recomposition, cherchait une dizaine d'extensions dans sa
 * signature en ignorant la casse (comparaison caractère par caractère) : 740 ms de blocage relevés.
 * Maintenant : le calcul est fait une fois par média, en arrière-plan quand la liste arrive
 * ([prechauffer], appelé hors thread principal) ; la vignette ne fait qu'une lecture dans une table.
 */
object TypesMedias {

    const val TAILLE_MAX_CACHE = 50_000
    val EXTENSIONS_ANIMEES = listOf(".avif", ".apng")
    const val EXTENSION_GIF = ".gif"

    /** Copie de HEAVY_CODEC_EXTENSIONS de l'amont (privée dans MediaUtilsProvider.kt). */
    val EXTENSIONS_CODECS_LOURDS = listOf(
        ".heic", ".heif", ".avif", ".avis", ".jxl", ".tiff", ".tif", ".psd", ".jp2", ".j2k"
    )

    private val cache = ConcurrentHashMap<String, DrapeauxMedia>()

    /** Signature de vignette, identique à celle de MediaImage (clé du cache Glide). */
    fun signature(media: Media): String =
        "${media.id}:${media.definedTimestamp}:${media.size}:${media.mimeType}:${media.label}:${media.path}"

    /** Lecture O(1) ; calcul immédiat (rare) si le média n'a pas encore été préchauffé. */
    fun drapeaux(signature: String): DrapeauxMedia =
        cache[signature] ?: calculer(signature).also { drapeaux -> memoriser(signature, drapeaux) }

    /** À appeler hors du thread principal quand une liste de médias arrive. */
    fun prechauffer(medias: List<Media>) {
        for (media in medias) {
            val signatureMedia = signature(media)
            if (!cache.containsKey(signatureMedia)) memoriser(signatureMedia, calculer(signatureMedia))
        }
    }

    private fun memoriser(signature: String, drapeaux: DrapeauxMedia) {
        if (cache.size >= TAILLE_MAX_CACHE) cache.clear()
        cache[signature] = drapeaux
    }

    /** Une seule mise en minuscules, puis des recherches simples (sans « ignoreCase »). */
    private fun calculer(signature: String): DrapeauxMedia {
        val minuscules = signature.lowercase()
        return DrapeauxMedia(
            estGif = minuscules.contains(EXTENSION_GIF),
            estAnime = EXTENSIONS_ANIMEES.any { extension -> minuscules.contains(extension) },
            estCodecLourd = EXTENSIONS_CODECS_LOURDS.any { extension -> minuscules.contains(extension) },
        )
    }
}

/* §==========§ FIN HorsThreadPrincipal.kt §==========§ */
