/*
 * ============================================================
 * Fichier   : TRACE.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Traçage numéroté façon RAISERROR ... WITH NOWAIT (Logcat + journal persistant)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-28 v002 : actif par défaut aussi dans le build staging
 * ============================================================
 */

package fr.tyrix.pellicule.debug

import android.os.SystemClock
import android.util.Log
import com.dot.gallery.BuildConfig
import com.dot.gallery.core.logging.AppLog
import com.dot.gallery.core.logging.LogLevel
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Point d'entrée unique du traçage Pellicule.
 *
 * Format Logcat : `[PELLICULE][TAG][N°étape] message`, avec le tag Logcat `PELLICULE`
 * (filtre Android Studio : `tag:PELLICULE`). Le numéro d'étape s'incrémente par TAG,
 * comme des RAISERROR numérotés dans une procédure stockée.
 *
 * Actif seulement en build debug ou si le « Mode débogage » est allumé (écran Diagnostic).
 * Les fonctions sont `inline` : quand Trace est inactif, l'appel se réduit à un test de
 * booléen et le lambda du message n'est jamais exécuté (pas d'allocation, pas de formatage).
 *
 * Niveaux :
 * - [etape]  : Logcat seulement (déroulé normal) ;
 * - [alerte] : Logcat + fichier PELLICULE_LOG_YYYY_MM_DD.txt + relais vers AppLog amont ;
 * - [erreur] : idem avec la pile d'appels de l'exception.
 */
object Trace {

    const val TAG_LOGCAT = "PELLICULE"
    const val PREFIXE = "[PELLICULE]"
    const val NIVEAU_ETAPE = "ETAPE"
    const val NIVEAU_ALERTE = "ALERTE"
    const val NIVEAU_ERREUR = "ERREUR"
    const val PREFIXE_TAG_APPLOG = "pellicule."

    /**
     * Actif sans réglage dans les builds debug ET staging (build de mesure proche de la release) ;
     * ailleurs (release), seulement si le mode débogage est allumé.
     */
    val ACTIF_PAR_DEFAUT: Boolean = BuildConfig.DEBUG || BuildConfig.BUILD_TYPE == "staging"

    /** Lu par les fonctions inline : doit être visible hors de l'objet (@PublishedApi). */
    @PublishedApi
    @Volatile
    internal var actif: Boolean = ACTIF_PAR_DEFAUT

    @Volatile
    private var modeDebogage: Boolean = false

    private val compteursParTag = ConcurrentHashMap<String, AtomicInteger>()

    /** Vrai si les traces sont émises (build debug ou mode débogage). */
    val estActif: Boolean
        get() = actif

    val estModeDebogage: Boolean
        get() = modeDebogage

    /** Appelé au démarrage puis par l'interrupteur de l'écran Diagnostic. */
    fun definirModeDebogage(valeur: Boolean) {
        modeDebogage = valeur
        actif = ACTIF_PAR_DEFAUT || valeur
    }

    /* ---------------------------------------------------------- étape */

    fun etape(tag: String, message: String) {
        if (actif) ecrire(NIVEAU_ETAPE, tag, message, null)
    }

    /** Variante paresseuse : le message n'est construit que si Trace est actif. */
    inline fun etape(tag: String, message: () -> String) {
        if (actif) ecrire(NIVEAU_ETAPE, tag, message(), null)
    }

    /* ---------------------------------------------------------- alerte */

    fun alerte(tag: String, message: String) {
        if (actif) ecrire(NIVEAU_ALERTE, tag, message, null)
    }

    inline fun alerte(tag: String, message: () -> String) {
        if (actif) ecrire(NIVEAU_ALERTE, tag, message(), null)
    }

    /* ---------------------------------------------------------- erreur */

    fun erreur(tag: String, message: String, throwable: Throwable? = null) {
        if (actif) ecrire(NIVEAU_ERREUR, tag, message, throwable)
    }

    inline fun erreur(tag: String, throwable: Throwable?, message: () -> String) {
        if (actif) ecrire(NIVEAU_ERREUR, tag, message(), throwable)
    }

    /* ---------------------------------------------------------- chrono */

    /**
     * Exécute [bloc], mesure sa durée et la trace en ms (même si le bloc lève une exception).
     * Utilisable dans du code suspend : le lambda inline peut appeler des fonctions suspend.
     */
    inline fun <RESULTAT> chrono(tag: String, libelle: String, bloc: () -> RESULTAT): RESULTAT {
        if (!actif) return bloc()
        val debutNanos = SystemClock.elapsedRealtimeNanos()
        try {
            return bloc()
        } finally {
            val dureeMs = (SystemClock.elapsedRealtimeNanos() - debutNanos) / 1_000_000.0
            ecrire(NIVEAU_ETAPE, tag, "$libelle : ${formaterDuree(dureeMs)} ms", null)
        }
    }

    /* ---------------------------------------------------------- interne */

    @PublishedApi
    internal fun formaterDuree(dureeMs: Double): String =
        String.format(Locale.ROOT, "%.1f", dureeMs)

    @PublishedApi
    internal fun ecrire(niveau: String, tag: String, message: String, throwable: Throwable?) {
        val numero = compteursParTag
            .getOrPut(tag) { AtomicInteger(0) }
            .incrementAndGet()
        val ligne = "$PREFIXE[$tag][${String.format(Locale.ROOT, "%03d", numero)}] $message"
        when (niveau) {
            NIVEAU_ALERTE -> Log.w(TAG_LOGCAT, ligne, throwable)
            NIVEAU_ERREUR -> Log.e(TAG_LOGCAT, ligne, throwable)
            else -> Log.d(TAG_LOGCAT, ligne)
        }
        if (niveau == NIVEAU_ALERTE || niveau == NIVEAU_ERREUR) {
            JournalPersistant.ecrire(niveau, ligne, throwable)
            relayerVersAppLog(niveau, tag, message, throwable)
        }
    }

    /** Relais vers le journal de l'amont (visible dans son écran Développeur s'il est actif). */
    private fun relayerVersAppLog(niveau: String, tag: String, message: String, throwable: Throwable?) {
        runCatching {
            val niveauAppLog = if (niveau == NIVEAU_ERREUR) LogLevel.ERROR else LogLevel.WARN
            AppLog.log(niveauAppLog, PREFIXE_TAG_APPLOG + tag, message, throwable)
        }
    }
}

/* §==========§ FIN TRACE.kt §==========§ */
