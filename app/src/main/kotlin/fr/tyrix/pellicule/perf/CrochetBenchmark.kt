/*
 * ============================================================
 * Fichier   : CrochetBenchmark.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Prépare l'appli pour les tests de performance automatisés (builds de benchmark seulement)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.dot.gallery.BuildConfig
import com.dot.gallery.core.Settings
import fr.tyrix.pellicule.debug.Trace

/**
 * Les tests Macrobenchmark doivent arriver directement sur la chronologie, sans l'assistant
 * de premier lancement (les préférences sont chiffrées : impossible de les pré-remplir par adb).
 *
 * Quand l'Intent de lancement porte [EXTRA_SAUTER_ASSISTANT], on marque l'assistant comme terminé.
 * GARDE-FOU : sans effet hors des builds générés pour les benchmarks
 * (types « benchmark… » et « nonMinified… » créés par le plugin baselineprofile) ;
 * dans un build debug ou release normal, cet extra est ignoré.
 */
object CrochetBenchmark {

    const val EXTRA_SAUTER_ASSISTANT = "pellicule_benchmark_sauter_assistant"
    const val TAG = "BENCHMARK"
    const val NOM_CLE_ASSISTANT = "setup_completed_version"

    private val TYPES_AUTORISES = listOf("benchmark", "nonminified")

    val estBuildDeBenchmark: Boolean
        get() = TYPES_AUTORISES.any { prefixe -> BuildConfig.BUILD_TYPE.lowercase().startsWith(prefixe) }

    /** À appeler avant la lecture des préférences initiales de MainActivity. */
    suspend fun preparer(intent: Intent?, magasin: DataStore<Preferences>) {
        if (!estBuildDeBenchmark) return
        if (intent?.getBooleanExtra(EXTRA_SAUTER_ASSISTANT, false) != true) return
        magasin.edit { preferences ->
            preferences[intPreferencesKey(NOM_CLE_ASSISTANT)] = Settings.Misc.CURRENT_SETUP_VERSION
        }
        Trace.etape(TAG, "assistant de premier lancement marqué comme terminé (build ${BuildConfig.BUILD_TYPE})")
    }
}

/* §==========§ FIN CrochetBenchmark.kt §==========§ */
