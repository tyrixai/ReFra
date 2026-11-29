/*
 * ============================================================
 * Fichier   : SeptAppuis.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Ouvre l'écran Diagnostic après 7 appuis rapides (comme les options développeur Android)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-28 v002 : appuis consommés (n'ouvrent plus « Déplacer la bannière ? »)
 * ============================================================
 */

package fr.tyrix.pellicule.diagnostic

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.dot.gallery.R
import fr.tyrix.pellicule.debug.Trace
import java.util.Locale

const val NB_APPUIS_DIAGNOSTIC = 7
const val SEUIL_MESSAGE_APPUIS = 3
const val DUREE_MAX_APPUI_MS = 400L
const val DELAI_MAX_ENTRE_APPUIS_MS = 700L
const val TAG_APPUIS = "DIAGNOSTIC"

/**
 * Modifier à poser sur le numéro de version (écran À propos).
 *
 * Les appuis brefs sont consommés (le bandeau parent ne les reçoit pas) ; les appuis longs ne le
 * sont pas : le geste de l'amont (appui long 5 s pour le mode développeur) continue de fonctionner.
 * Les compteurs sont des variables locales du bloc pointerInput : ce bloc tourne
 * dans une coroutine unique tant que le composant est affiché, elles persistent donc
 * d'un appui à l'autre.
 */
@Composable
fun rememberSeptAppuisDiagnostic(): Modifier {
    val context = LocalContext.current
    /* Texte lu via stringResource (suit les changements de configuration), formaté à l'appui. */
    val formatEncoreAppuis = stringResource(R.string.pellicule_diag_encore_appuis)
    return remember(context, formatEncoreAppuis) {
        Modifier.pointerInput(Unit) {
            var nbAppuis = 0
            var instantDernierAppui = 0L
            var messageCourant: Toast? = null
            awaitEachGesture {
                val appui = awaitFirstDown(requireUnconsumed = false)
                val relache = waitForUpOrCancellation() ?: return@awaitEachGesture
                if (relache.uptimeMillis - appui.uptimeMillis > DUREE_MAX_APPUI_MS) return@awaitEachGesture
                /* Appui bref sur la version : on le « consomme » pour qu'il n'atteigne pas le bandeau
                   parent, lui-même cliquable (il ouvrirait « Déplacer la bannière ? » au 1er appui).
                   L'appui long de l'amont (mode développeur, 5 s) n'est pas concerné : il dépasse
                   DUREE_MAX_APPUI_MS et sort avant cette ligne. */
                relache.consume()

                nbAppuis = if (relache.uptimeMillis - instantDernierAppui > DELAI_MAX_ENTRE_APPUIS_MS) 1 else nbAppuis + 1
                instantDernierAppui = relache.uptimeMillis
                messageCourant?.cancel()
                messageCourant = null

                val restants = NB_APPUIS_DIAGNOSTIC - nbAppuis
                if (restants <= 0) {
                    nbAppuis = 0
                    Trace.etape(TAG_APPUIS, "ouverture de l'écran Diagnostic")
                    context.startActivity(Intent(context, DiagnosticActivity::class.java))
                } else if (nbAppuis >= SEUIL_MESSAGE_APPUIS) {
                    messageCourant = Toast.makeText(
                        context,
                        String.format(Locale.FRANCE, formatEncoreAppuis, restants),
                        Toast.LENGTH_SHORT
                    ).also { message -> message.show() }
                }
            }
        }
    }
}

/* §==========§ FIN SeptAppuis.kt §==========§ */
