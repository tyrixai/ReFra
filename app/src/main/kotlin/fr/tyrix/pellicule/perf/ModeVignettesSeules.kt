/*
 * ============================================================
 * Fichier   : ModeVignettesSeules.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Option d'expérience : la grille n'affiche que les vignettes déjà en cache (aucune lecture des photos)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.content.Context
import androidx.core.content.edit
import fr.tyrix.pellicule.debug.ReglagesDebogage
import fr.tyrix.pellicule.debug.Trace

/**
 * Expérience de diagnostic (écran Diagnostic) : quand l'option est active, les vignettes des grilles
 * sont lues UNIQUEMENT dans le cache de Glide (mémoire + fichiers de vignettes sur le disque).
 * Les photos originales ne sont plus ouvertes ni décodées ; une vignette absente du cache reste grise.
 *
 * But : comparer la fluidité avec / sans lecture des originaux (journal de fluidité, colonne
 * vignettes_seules). Pour un test significatif, faire défiler la bibliothèque une fois option
 * désactivée (le cache se remplit), puis activer l'option et refaire le même parcours.
 *
 * N'affecte pas la visionneuse : ouvrir une photo lit toujours l'original.
 */
object ModeVignettesSeules {

    const val TAG = "VIGNETTES_SEULES"
    const val PREF_VIGNETTES_SEULES = "PELLICULE_VIGNETTES_SEULES"

    /** Lu par le rendu Glide de chaque cellule : simple champ volatile. */
    @Volatile
    var actif: Boolean = false
        private set

    fun initialiser(context: Context) {
        actif = lire(context)
        if (actif) Trace.alerte(TAG, "option active : la grille n'affiche que les vignettes en cache")
    }

    fun lire(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(ReglagesDebogage.FICHIER_PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(PREF_VIGNETTES_SEULES, false)

    /** Effet immédiat pour les vignettes chargées ensuite ; relancer l'appli pour un état net. */
    fun ecrire(context: Context, valeur: Boolean) {
        context.applicationContext
            .getSharedPreferences(ReglagesDebogage.FICHIER_PREFERENCES, Context.MODE_PRIVATE)
            .edit { putBoolean(PREF_VIGNETTES_SEULES, valeur) }
        actif = valeur
        Trace.etape(TAG) { "vignettes seules : $valeur" }
    }
}

/* §==========§ FIN ModeVignettesSeules.kt §==========§ */
