/*
 * ============================================================
 * Fichier   : DetecteurGel.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Détecte les blocages du thread principal et note la fonction qui bloque (hors ligne)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import fr.tyrix.pellicule.debug.Trace

/** Une fonction vue dans les échantillons d'un blocage, et combien de fois. */
private data class FrequenceCadre(val cadre: String, val occurrences: Int)

/**
 * « Chien de garde » du thread principal (le thread UI, celui qui dessine l'écran).
 *
 * Principe (comme un ping vers un serveur) : un thread de surveillance envoie toutes les 50 ms un
 * battement au thread principal. Si le battement n'est pas traité au bout de [SEUIL_BLOCAGE_MS],
 * le thread principal est bloqué : on relève alors sa pile d'appels toutes les 50 ms jusqu'à ce
 * qu'il se libère. La fonction de l'appli la plus souvent présente dans ces relevés est celle qui
 * bloque ; elle est écrite dans le journal hors ligne (type BLOCAGE) et dans PELLICULE_LOG.
 *
 * Ne dépend d'aucune trace système (fonctionne sur GrapheneOS). Actif seulement si Trace est actif
 * (build debug ou mode débogage) et seulement quand une activité est au premier plan.
 */
object DetecteurGel {

    const val TAG = "GEL"
    const val SEUIL_BLOCAGE_MS = 200L
    const val PERIODE_SONDE_MS = 50L
    const val PERIODE_REPOS_MS = 500L
    const val NB_LIGNES_PILE_JOURNAL = 25
    val PREFIXES_APPLI = listOf("com.dot.gallery.", "fr.tyrix.pellicule.")
    const val PREFIXE_EXCLU = "fr.tyrix.pellicule.perf."

    private val gestionnairePrincipal = Handler(Looper.getMainLooper())

    @Volatile
    private var battementAttendu = false

    @Volatile
    private var instantBattementTraiteMs = 0L

    /** Mis à jour par SurveillanceFluidite (activité au premier plan ou non). */
    @Volatile
    var premierPlan: Boolean = false

    @Volatile
    private var demarre = false

    private val battement = Runnable {
        instantBattementTraiteMs = SystemClock.uptimeMillis()
        battementAttendu = false
    }

    fun demarrer() {
        if (demarre) return
        demarre = true
        Thread({ boucleSurveillance() }, "pellicule-detecteur-gel").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY
            start()
        }
    }

    private fun boucleSurveillance() {
        val threadPrincipal = Looper.getMainLooper().thread
        var instantEnvoiMs = 0L
        var echantillons = ArrayList<Array<StackTraceElement>>()
        var enBlocage = false
        while (true) {
            if (!Trace.estActif || !premierPlan) {
                if (enBlocage) {
                    enBlocage = false
                    echantillons = ArrayList()
                }
                Thread.sleep(PERIODE_REPOS_MS)
                continue
            }
            if (!battementAttendu) {
                if (enBlocage) {
                    terminerBlocage(instantBattementTraiteMs - instantEnvoiMs, echantillons)
                    enBlocage = false
                    echantillons = ArrayList()
                }
                battementAttendu = true
                instantEnvoiMs = SystemClock.uptimeMillis()
                gestionnairePrincipal.post(battement)
            }
            Thread.sleep(PERIODE_SONDE_MS)
            if (battementAttendu && SystemClock.uptimeMillis() - instantEnvoiMs >= SEUIL_BLOCAGE_MS) {
                enBlocage = true
                echantillons.add(threadPrincipal.stackTrace)
            }
        }
    }

    /** Fin d'un blocage : fonction de l'appli la plus fréquente, sommet de pile le plus fréquent. */
    private fun terminerBlocage(dureeMs: Long, echantillons: List<Array<StackTraceElement>>) {
        if (echantillons.isEmpty()) return
        val cadresAppli = echantillons.mapNotNull { pile -> premierCadreAppli(pile) }
        val appliFrequente = plusFrequent(cadresAppli)
        val sommetFrequent = plusFrequent(echantillons.mapNotNull { pile -> pile.firstOrNull()?.let(::formaterCadre) })
        val ecran = SurveillanceFluidite.ecranAffiche
        val detail = "appli=${appliFrequente?.cadre ?: "aucune (code systeme)"} (${appliFrequente?.occurrences ?: 0}/${echantillons.size})" +
            " | sommet=${sommetFrequent?.cadre ?: "?"} | echantillons=${echantillons.size}"
        JournalFluidite.ecrireBlocage(ecran, dureeMs.toDouble(), detail)

        /* Pile complète de l'échantillon le plus représentatif, dans le journal texte */
        val pileRepresentative = echantillons.firstOrNull { pile -> premierCadreAppli(pile) == appliFrequente?.cadre }
            ?: echantillons.first()
        Trace.alerte(TAG) {
            buildString {
                append("thread principal bloqué $dureeMs ms sur $ecran : $detail")
                pileRepresentative.take(NB_LIGNES_PILE_JOURNAL).forEach { cadre -> append("\n    at ").append(cadre) }
            }
        }
    }

    private fun premierCadreAppli(pile: Array<StackTraceElement>): String? =
        pile.firstOrNull { cadre ->
            PREFIXES_APPLI.any { prefixe -> cadre.className.startsWith(prefixe) } &&
                !cadre.className.startsWith(PREFIXE_EXCLU)
        }?.let(::formaterCadre)

    private fun plusFrequent(cadres: List<String>): FrequenceCadre? =
        cadres.groupingBy { cadre -> cadre }.eachCount()
            .maxByOrNull { entree -> entree.value }
            ?.let { entree -> FrequenceCadre(entree.key, entree.value) }

    /** « Classe.methode:ligne » sans le nom de paquet (plus lisible). */
    private fun formaterCadre(cadre: StackTraceElement): String =
        "${cadre.className.substringAfterLast('.')}.${cadre.methodName}:${cadre.lineNumber}"
}

/* §==========§ FIN DetecteurGel.kt §==========§ */
