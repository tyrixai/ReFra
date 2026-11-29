/*
 * ============================================================
 * Fichier   : ModeLeger.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : « Mode léger » : coupe flou, verre, transitions partagées et rend les animations instantanées
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.leger

import android.provider.Settings as ReglagesSysteme
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.dot.gallery.core.util.rememberPreference
import fr.tyrix.pellicule.debug.Trace
import kotlinx.coroutines.launch

/**
 * Mode léger, ACTIF PAR DÉFAUT tant que l'utilisateur ne l'a pas désactivé
 * (Réglages → Apparence, ou page « apparence » de l'assistant de premier lancement).
 *
 * Quand il est actif :
 * - flou (blur), verre (glass) et transitions d'éléments partagés sont coupés : les fonctions
 *   amont `Settings.Misc.rememberAllowBlur/Glass/SharedElements` passent par [filtrer] ;
 * - toutes les animations Compose deviennent instantanées : l'interface de MainActivity est
 *   composée par un Recomposer Pellicule ([creerRecomposer]) dont le contexte contient
 *   [ECHELLE_ANIMATIONS] (équivalent d'un « ralenti × 0 » global).
 *
 * Quand il est inactif, les réglages individuels de l'amont et l'échelle d'animation système
 * (Options développeur Android) s'appliquent normalement.
 */
object ModeLeger {

    const val TAG = "MODE_LEGER"
    const val NOM_CLE_PREFERENCE = "pellicule_mode_leger"
    const val VALEUR_PAR_DEFAUT = true

    /** Clé dans le DataStore de l'amont (même fichier de préférences que le reste de l'appli). */
    val CLE_MODE_LEGER: Preferences.Key<Boolean> = booleanPreferencesKey(NOM_CLE_PREFERENCE)

    /** Copie en mémoire, lue à chaque frame d'animation : doit être un simple champ volatile. */
    @Volatile
    var actif: Boolean = VALEUR_PAR_DEFAUT
        private set

    @Volatile
    private var echelleSysteme: Float = 1f

    /** Échelle d'animation lue par Compose à chaque animation : 0 = instantané. */
    val ECHELLE_ANIMATIONS: MotionDurationScale = object : MotionDurationScale {
        override val scaleFactor: Float
            get() = if (actif) 0f else echelleSysteme
    }

    /** Lit l'état initial dans les préférences déjà chargées par MainActivity. */
    fun initialiser(preferences: Preferences) {
        definir(preferences[CLE_MODE_LEGER] ?: VALEUR_PAR_DEFAUT)
    }

    fun definir(valeur: Boolean) {
        if (valeur != actif) Trace.etape(TAG) { "mode léger : $valeur" }
        actif = valeur
    }

    /**
     * Crée le Recomposer qui portera [ECHELLE_ANIMATIONS] pour toute l'interface de l'activité,
     * à passer à `setContent(parent = ...)`. Il vit et meurt avec l'activité.
     * (En .NET, ce serait fournir son propre Dispatcher WPF avec un réglage global.)
     */
    fun creerRecomposer(activite: ComponentActivity): Recomposer {
        echelleSysteme = runCatching {
            ReglagesSysteme.Global.getFloat(
                activite.contentResolver,
                ReglagesSysteme.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        val contexte = AndroidUiDispatcher.CurrentThread + ECHELLE_ANIMATIONS
        val recomposer = Recomposer(contexte)
        activite.lifecycleScope.launch(contexte) {
            recomposer.runRecomposeAndApplyChanges()
        }
        activite.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                recomposer.cancel()
            }
        })
        Trace.etape(TAG) { "Recomposer Pellicule installé (mode léger $actif, échelle système $echelleSysteme)" }
        return recomposer
    }

    /** Préférence « Mode léger » éditable (écran Apparence, assistant de premier lancement). */
    @Composable
    fun rememberPreferenceModeLeger(): MutableState<Boolean> =
        rememberPreference(key = CLE_MODE_LEGER, defaultValue = VALEUR_PAR_DEFAUT)

    /**
     * Enveloppe une préférence d'effet visuel : lue comme « false » tant que le mode léger est
     * actif ; l'écriture modifie toujours la préférence réelle (conservée pour plus tard).
     */
    @Composable
    fun filtrer(preferenceEffet: MutableState<Boolean>): MutableState<Boolean> {
        val modeLeger by rememberPreferenceModeLeger()
        return remember(preferenceEffet, modeLeger) {
            object : MutableState<Boolean> {
                override var value: Boolean
                    get() = !modeLeger && preferenceEffet.value
                    set(nouvelleValeur) {
                        preferenceEffet.value = nouvelleValeur
                    }

                override fun component1(): Boolean = value
                override fun component2(): (Boolean) -> Unit = { nouvelleValeur -> value = nouvelleValeur }
            }
        }
    }
}

/* §==========§ FIN ModeLeger.kt §==========§ */
