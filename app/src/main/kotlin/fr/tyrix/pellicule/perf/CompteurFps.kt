/*
 * ============================================================
 * Fichier   : CompteurFps.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Bandeau superposé « images par seconde + saccades » sur tous les écrans
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 *   - 2026-11-28 v002 : taille fixe (ne provoque plus de mise en page de la fenêtre chaque seconde)
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.edit
import fr.tyrix.pellicule.debug.ReglagesDebogage
import java.util.Locale
import java.util.WeakHashMap

/**
 * Compteur FPS : un simple TextView (vue Android classique, pas Compose) ajouté au-dessus de
 * la fenêtre de chaque activité, mis à jour une fois par seconde avec les mesures de
 * [SurveillanceFluidite]. Coût : une mise à jour de texte par seconde.
 *
 * Lecture : Android ne redessine que ce qui change ; à l'arrêt, le compteur tombe donc
 * naturellement vers 0 à 1 image/s. Les chiffres ont du sens pendant un défilement
 * ou une animation (cible : ≈ 60 images/s sur un écran 60 Hz).
 */
object CompteurFps {

    const val PREF_COMPTEUR_FPS = "PELLICULE_COMPTEUR_FPS"
    const val MARGE_HAUT_DP = 36f
    const val MARGE_COTE_DP = 8f
    const val TAILLE_TEXTE_SP = 11f
    const val REMPLISSAGE_DP = 4f
    const val FOND_SEMI_TRANSPARENT = 0xB0000000.toInt()
    const val SEUIL_ORANGE_POURCENT = 5.0
    const val SEUIL_ROUGE_POURCENT = 15.0
    const val COULEUR_ORANGE = 0xFFFFB300.toInt()
    const val COULEUR_ROUGE = 0xFFFF5252.toInt()
    const val COULEUR_VERTE = 0xFF69F0AE.toInt()

    @Volatile
    var actif: Boolean = false
        private set

    private val gestionnaireUi = Handler(Looper.getMainLooper())
    private val bandeaux = WeakHashMap<Activity, TextView>()

    fun lire(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(ReglagesDebogage.FICHIER_PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(PREF_COMPTEUR_FPS, false)

    fun initialiser(context: Context) {
        actif = lire(context)
    }

    /** Interrupteur de l'écran Diagnostic : effet au retour sur une activité. */
    fun ecrire(context: Context, valeur: Boolean) {
        context.applicationContext
            .getSharedPreferences(ReglagesDebogage.FICHIER_PREFERENCES, Context.MODE_PRIVATE)
            .edit { putBoolean(PREF_COMPTEUR_FPS, valeur) }
        actif = valeur
    }

    /** Thread UI : ajoute le bandeau à l'activité qui passe au premier plan. */
    fun afficher(activity: Activity) {
        if (!actif || bandeaux.containsKey(activity)) return
        val racine = activity.window?.decorView as? ViewGroup ?: return
        val densite = activity.resources.displayMetrics.density
        val bandeau = TextView(activity).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, TAILLE_TEXTE_SP)
            typeface = Typeface.MONOSPACE
            setTextColor(Color.WHITE)
            setBackgroundColor(FOND_SEMI_TRANSPARENT)
            val remplissage = (REMPLISSAGE_DP * densite).toInt()
            setPadding(remplissage * 2, remplissage, remplissage * 2, remplissage)
            text = "FPS --"
            isSingleLine = true
            isClickable = false
            isFocusable = false
            importantForAccessibility = TextView.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        /* Taille FIXE, calculée pour le texte le plus long : avec une taille « wrap_content »,
           chaque changement de texte (1 fois/s) demanderait une nouvelle mise en page de toute la
           fenêtre (y compris la grille Compose) et fausserait la mesure. Avec une taille fixe,
           TextView se contente de redessiner sa petite zone. */
        val largeurTexte = bandeau.paint.measureText(texteLePlusLong()).toInt()
        val hauteurTexte = bandeau.paint.fontMetricsInt.let { metriques -> metriques.bottom - metriques.top }
        val disposition = FrameLayout.LayoutParams(
            largeurTexte + bandeau.paddingLeft + bandeau.paddingRight,
            hauteurTexte + bandeau.paddingTop + bandeau.paddingBottom,
            Gravity.TOP or Gravity.END
        ).apply {
            topMargin = (MARGE_HAUT_DP * densite).toInt()
            marginEnd = (MARGE_COTE_DP * densite).toInt()
        }
        racine.addView(bandeau, disposition)
        bandeaux[activity] = bandeau
    }

    /** Thread UI : retire le bandeau quand l'activité passe en arrière-plan. */
    fun masquer(activity: Activity) {
        val bandeau = bandeaux.remove(activity) ?: return
        (bandeau.parent as? ViewGroup)?.removeView(bandeau)
    }

    /** Appelé chaque seconde depuis le thread de mesure. */
    fun publier(imagesParSeconde: Double, pourcentageSaccades: Double, ecran: String) {
        if (!actif) return
        val texte = formater(imagesParSeconde, pourcentageSaccades, ecran)
        val couleur = when {
            pourcentageSaccades >= SEUIL_ROUGE_POURCENT -> COULEUR_ROUGE
            pourcentageSaccades >= SEUIL_ORANGE_POURCENT -> COULEUR_ORANGE
            else -> COULEUR_VERTE
        }
        gestionnaireUi.post {
            bandeaux.values.forEach { bandeau ->
                bandeau.text = texte
                bandeau.setTextColor(couleur)
            }
        }
    }

    /** Largeurs fixes (police à chasse fixe) : le texte garde toujours la même longueur. */
    private fun formater(imagesParSeconde: Double, pourcentageSaccades: Double, ecran: String): String =
        String.format(
            Locale.ROOT,
            "FPS %5.1f · sacc. %5.1f %% · %-${LONGUEUR_NOM_ECRAN}s",
            imagesParSeconde.coerceAtMost(999.9),
            pourcentageSaccades.coerceAtMost(100.0),
            ecran.take(LONGUEUR_NOM_ECRAN)
        )

    private fun texteLePlusLong(): String = formater(999.9, 100.0, "W".repeat(LONGUEUR_NOM_ECRAN))

    const val LONGUEUR_NOM_ECRAN = 16
}

/* §==========§ FIN CompteurFps.kt §==========§ */
