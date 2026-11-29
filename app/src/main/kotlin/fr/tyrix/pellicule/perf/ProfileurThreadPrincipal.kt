/*
 * ============================================================
 * Fichier   : ProfileurThreadPrincipal.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Profileur par échantillonnage du thread principal, sans trace système (GrapheneOS)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : création
 * ============================================================
 */

package fr.tyrix.pellicule.perf

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import fr.tyrix.pellicule.changelog.ChangeLog
import fr.tyrix.pellicule.debug.Trace
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Relève la pile d'appels du thread principal toutes les [PERIODE_ECHANTILLON_MS] ms pendant
 * N secondes, puis écrit un classement des fonctions qui occupent ce thread
 * (files/logs/PELLICULE_PROFIL_YYYY_MM_DD_HHmmss.txt + copie lisible par adb).
 *
 * Pourquoi : « am profile » (profileur d'Android) laisse un fichier vide sur GrapheneOS, et
 * Perfetto n'y est pas disponible. Comme un profileur .NET par échantillonnage (dotTrace en mode
 * « sampling ») : la fonction qui apparaît dans 30 % des relevés consomme ~30 % du temps.
 *
 * Déclenchement par adb (BAT\17_PROFILER_DEFILEMENT) : extra [EXTRA_SECONDES] sur l'Intent de
 * lancement. GARDE-FOU : ignoré si Trace est inactif (release sans mode débogage).
 */
object ProfileurThreadPrincipal {

    const val TAG = "PROFIL"
    const val EXTRA_SECONDES = "pellicule_profiler_secondes"
    const val EXTRA_DELAI_SECONDES = "pellicule_profiler_delai_secondes"
    const val PREFIXE_FICHIER = "PELLICULE_PROFIL_"
    const val PERIODE_ECHANTILLON_MS = 5L
    const val DUREE_MAX_SECONDES = 120
    const val NB_LIGNES_CLASSEMENT = 45
    const val NB_PILES_TYPES = 12
    const val PROFONDEUR_PILE_TYPE = 30
    const val CADRE_REPOS = "android.os.MessageQueue.nativePollOnce"

    @Volatile
    private var enCours = false

    /** Appelé par MainActivity.onCreate : démarre une capture si l'Intent le demande. */
    fun depuisIntent(context: Context, intent: Intent?) {
        val secondes = intent?.getIntExtra(EXTRA_SECONDES, 0) ?: 0
        if (secondes <= 0 || !Trace.estActif || enCours) return
        val delaiSecondes = intent?.getIntExtra(EXTRA_DELAI_SECONDES, 0) ?: 0
        val dossiers = listOfNotNull(
            File(context.applicationContext.filesDir, "logs"),
            runCatching { context.applicationContext.getExternalFilesDir("logs") }.getOrNull()
        )
        enCours = true
        Thread({
            runCatching {
                Thread.sleep(delaiSecondes * 1000L)
                capturer(secondes.coerceAtMost(DUREE_MAX_SECONDES), dossiers)
            }.onFailure { erreur -> Trace.erreur(TAG, "capture échouée", erreur) }
            enCours = false
        }, "pellicule-profileur").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    private fun capturer(secondes: Int, dossiers: List<File>) {
        val threadPrincipal = Looper.getMainLooper().thread
        val finMs = SystemClock.uptimeMillis() + secondes * 1000L
        val inclusif = HashMap<String, Int>()
        val exclusifAppli = HashMap<String, Int>()
        val sommets = HashMap<String, Int>()
        val pilesTypes = HashMap<String, Int>()
        var total = 0
        var repos = 0
        Trace.etape(TAG) { "capture de $secondes s démarrée" }
        while (SystemClock.uptimeMillis() < finMs) {
            val pile = threadPrincipal.stackTrace
            total++
            val sommet = pile.firstOrNull()
            if (sommet == null || "${sommet.className}.${sommet.methodName}" == CADRE_REPOS) {
                repos++
            } else {
                ajouter(sommets, formaterCadre(sommet))
                /* Inclusif : chaque fonction comptée une fois par relevé (même si récursive) */
                pile.map(::formaterCadre).toHashSet().forEach { cadre -> ajouter(inclusif, cadre) }
                pile.firstOrNull(::estCadreAppli)?.let { cadre -> ajouter(exclusifAppli, formaterCadre(cadre)) }
                val cle = pile.take(PROFONDEUR_PILE_TYPE).joinToString("\n") { cadre -> "    at " + formaterCadre(cadre) }
                ajouter(pilesTypes, cle)
            }
            Thread.sleep(PERIODE_ECHANTILLON_MS)
        }
        val occupe = total - repos
        val rapport = buildString {
            append("Pellicule - profil du thread principal - ").append(ChangeLog.VERSION_COMPLETE).append('\n')
            append("Date : ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append('\n')
            append("Ecran : ").append(SurveillanceFluidite.ecranAffiche).append('\n')
            append("Releves : $total (toutes les $PERIODE_ECHANTILLON_MS ms) ; thread occupe : $occupe ; au repos : $repos\n")
            append("Pourcentages calcules sur les releves OCCUPES.\n\n")
            section(this, "FONCTION DE L'APPLI LA PLUS HAUTE DANS LA PILE (ce que fait le code Pellicule/amont)", exclusifAppli, occupe)
            section(this, "INCLUSIF (fonction presente n'importe ou dans la pile)", inclusif, occupe)
            section(this, "SOMMET DE PILE (code systeme ou bibliotheque reellement en cours)", sommets, occupe)
            append("== PILES LES PLUS FREQUENTES ==\n")
            pilesTypes.entries.sortedByDescending { entree -> entree.value }.take(NB_PILES_TYPES).forEach { entree ->
                append(pourcentage(entree.value, occupe)).append(" (").append(entree.value).append(")\n").append(entree.key).append("\n\n")
            }
        }
        val nom = PREFIXE_FICHIER + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy_MM_dd_HHmmss")) + ".txt"
        dossiers.forEach { dossier -> runCatching { dossier.mkdirs(); File(dossier, nom).writeText(rapport) } }
        Trace.alerte(TAG) { "capture terminée : $nom ($occupe relevés occupés sur $total)" }
    }

    private fun section(texte: StringBuilder, titre: String, compteurs: Map<String, Int>, occupe: Int) {
        texte.append("== ").append(titre).append(" ==\n")
        compteurs.entries.sortedByDescending { entree -> entree.value }.take(NB_LIGNES_CLASSEMENT).forEach { entree ->
            texte.append(pourcentage(entree.value, occupe).padStart(7)).append("  ").append(entree.key).append('\n')
        }
        texte.append('\n')
    }

    private fun ajouter(compteurs: HashMap<String, Int>, cle: String) {
        compteurs[cle] = (compteurs[cle] ?: 0) + 1
    }

    private fun pourcentage(valeur: Int, total: Int): String =
        String.format(Locale.ROOT, "%.1f %%", if (total == 0) 0.0 else valeur * 100.0 / total)

    private fun estCadreAppli(cadre: StackTraceElement): Boolean =
        DetecteurGel.PREFIXES_APPLI.any { prefixe -> cadre.className.startsWith(prefixe) } &&
            !cadre.className.startsWith(DetecteurGel.PREFIXE_EXCLU)

    /** « paquet.Classe.methode:ligne » : le paquet est gardé (Compose a beaucoup de classes homonymes). */
    private fun formaterCadre(cadre: StackTraceElement): String =
        "${cadre.className}.${cadre.methodName}:${cadre.lineNumber}"
}

/* §==========§ FIN ProfileurThreadPrincipal.kt §==========§ */
