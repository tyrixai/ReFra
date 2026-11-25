/*
 * ============================================================
 * Fichier   : ReglagesDebogage.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Lit et écrit l'interrupteur « Mode débogage » (préférence locale synchrone)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.debug

import android.content.Context
import androidx.core.content.edit

/**
 * Préférences propres à Pellicule.
 *
 * On utilise des SharedPreferences (lecture synchrone) plutôt que le DataStore de l'amont,
 * car la valeur doit être connue dès Application.onCreate, avant toute coroutine
 * (équivalent d'un appSettings lu au démarrage en .NET).
 */
object ReglagesDebogage {

    const val FICHIER_PREFERENCES = "pellicule_preferences"
    const val PREF_MODE_DEBOGAGE = "PELLICULE_MODE_DEBOGAGE"

    fun lireModeDebogage(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(FICHIER_PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(PREF_MODE_DEBOGAGE, false)

    /** Enregistre l'interrupteur et met à jour Trace immédiatement. */
    fun ecrireModeDebogage(context: Context, actif: Boolean) {
        context.applicationContext
            .getSharedPreferences(FICHIER_PREFERENCES, Context.MODE_PRIVATE)
            .edit { putBoolean(PREF_MODE_DEBOGAGE, actif) }
        Trace.definirModeDebogage(actif)
    }
}

/* §==========§ FIN ReglagesDebogage.kt §==========§ */
