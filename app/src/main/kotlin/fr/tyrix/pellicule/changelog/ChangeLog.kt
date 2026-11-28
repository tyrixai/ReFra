/*
 * ============================================================
 * Fichier   : ChangeLog.kt
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Rôle      : Journal des modifications Pellicule (données affichées par l'écran Nouveautés)
 * Auteur    : Tyrix
 * Créé le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : création
 *   - 2026-11-28 v002 : révision r5
 *   - 2026-11-28 v003 : révision r6, VERSION_COMPLETE
 *   - 2026-11-28 v004 : révision r7 (5.2.2-p7), commit git
 *   - 2026-11-28 v005 : révision r8 (5.2.2-p8)
 *   - 2026-11-28 v006 : révision r9 (5.2.2-p9)
 *   - 2026-11-28 v007 : révision r10 (5.2.2-p10)
 * ============================================================
 */

package fr.tyrix.pellicule.changelog

/** Une version de Pellicule et la liste de ses changements. */
data class VersionPellicule(
    val revision: String,
    val date: String,
    val titre: String,
    val changements: List<String>,
)

/**
 * Journal des modifications, du plus récent au plus ancien.
 *
 * Pour une nouvelle version : ajouter une entrée EN TÊTE de [VERSIONS] (date au format
 * YYYY-MM-DD) et mettre à jour [REVISION_COURANTE]. C'est du code plutôt qu'un fichier texte :
 * le compilateur vérifie la structure, et le contenu voyage avec l'APK.
 */
object ChangeLog {

    const val REVISION_COURANTE = "r10"

    /** Commit git du code compilé (« -modifie » si des changements n'étaient pas commités). */
    val COMMIT: String = com.dot.gallery.BuildConfig.PELLICULE_COMMIT
    const val BASE_AMONT = "Gallery / ReFra 5.2.2"

    /**
     * Version complète de l'APK installé, écrite dans les journaux et affichée par l'écran
     * Nouveautés : versionName (versionCode) · révision Pellicule · date de build.
     */
    val VERSION_COMPLETE: String =
        "${com.dot.gallery.BuildConfig.VERSION_NAME} (${com.dot.gallery.BuildConfig.VERSION_CODE})" +
            " · Pellicule $REVISION_COURANTE · build ${com.dot.gallery.BuildConfig.PELLICULE_DATE_BUILD}" +
            " · commit $COMMIT"

    val VERSIONS: List<VersionPellicule> = listOf(
        VersionPellicule(
            revision = "r10",
            date = "2026-11-28",
            titre = "Grosses bibliothèques plus fluides",
            changements = listOf(
                "Cartes souvenirs (souvenirs, albums, lieux) calculées hors du thread principal",
                "Recherche : listes de suggestions comparées hors du thread principal",
                "Métadonnées des photos converties une seule fois, en arrière-plan, et partagées",
                "Profileur intégré du thread principal (BAT\\17_PROFILER_DEFILEMENT), sans trace système",
                "Version 5.2.2-p10",
            ),
        ),
        VersionPellicule(
            revision = "r9",
            date = "2026-11-28",
            titre = "Défilement allégé",
            changements = listOf(
                "Chaque vignette lit ses métadonnées sans comparer toute la table de la bibliothèque",
                "Transitions partagées coupées : les vignettes ne recalculent plus leur position à chaque image",
                "Barre de défilement : au plus un saut de la grille toutes les 48 ms pendant le glissement",
                "Sélection et corbeille : liste des médias reçue sans comparaison sur le thread de l'écran",
                "Recherche visuelle : liste des applis préparée en arrière-plan",
                "Version 5.2.2-p9",
            ),
        ),
        VersionPellicule(
            revision = "r8",
            date = "2026-11-28",
            titre = "Moins de gels au défilement",
            changements = listOf(
                "Comparaison des listes de médias, d'albums et de métadonnées sortie du thread principal",
                "Type des photos (GIF, animée, format lourd) calculé une fois en arrière-plan, plus par chaque vignette",
                "Version 5.2.2-p8",
            ),
        ),
        VersionPellicule(
            revision = "r7",
            date = "2026-11-28",
            titre = "Version 5.2.2-p7 et traçabilité du code",
            changements = listOf(
                "Pellicule a son propre numéro de version : 5.2.2-p7 (base Gallery 5.2.2 + révision Pellicule)",
                "Commit git du code compilé affiché ici, dans Diagnostic, et écrit dans les journaux",
                "Carte « What's new » de la chronologie : entrée Pellicule 5.2.2-p7",
                "Fichier LOG_COMMIT.md : historique des commits Pellicule (script 15_GENERER_LOG_COMMIT)",
                "Tests automatiques de l'affichage des nouveautés (script 16_TESTS_NOUVEAUTES)",
                "Expérience « vignettes seules » (Diagnostic) : la grille n'utilise que le cache de vignettes, sans lire les photos",
                "Détecteur de gel : chaque blocage du thread principal de plus de 200 ms est noté avec la fonction en cause",
                "Compteur FPS à taille fixe : il ne provoque plus de remise en page de l'écran chaque seconde",
            ),
        ),
        VersionPellicule(
            revision = "r6",
            date = "2026-11-28",
            titre = "Mesures hors ligne",
            changements = listOf(
                "Journal de fluidité hors ligne (PELLICULE_FLUIDITE_YYYY_MM_DD.csv) : enregistré pendant l'utilisation, téléphone débranché",
                "Cause dominante des saccades (calcul de l'interface, envoi des images au GPU, GPU) et état thermique notés",
                "Version complète (version, révision, date de build) dans les journaux et l'écran Nouveautés",
                "Scripts : 13_FLUIDITE_ADB (mesure par onglet sans Perfetto) et 14_ANALYSER_FLUIDITE (rapport du journal hors ligne)",
            ),
        ),
        VersionPellicule(
            revision = "r5",
            date = "2026-11-28",
            titre = "Mesures de fluidité fiables",
            changements = listOf(
                "Compteur FPS superposé (images/s et saccades en couleur), interrupteur dans Diagnostic",
                "Saccades comptées comme Android (image plus longue que 2 fois le délai de l'écran)",
                "StrictMode désactivable en debug pour mesurer sans biais",
                "Tests de performance automatisés : démarrage, défilement, ouverture de photo, rapport comparé au précédent",
                "Baseline profile régénéré sur le trajet complet (démarrage, chronologie, visionneuse)",
                "Scripts : choix de l'appareil quand un téléphone et un émulateur sont branchés",
            ),
        ),
        VersionPellicule(
            revision = "r4",
            date = "2026-11-25",
            titre = "Fluidité et performances",
            changements = listOf(
                "Mode léger actif par défaut : flou, effet verre et transitions partagées coupés, animations instantanées",
                "Interrupteur Mode léger dans Réglages → Apparence et dans l'assistant de premier lancement",
                "Mesure de fluidité (images saccadées, gelées, centiles) par écran dans Logcat et Diagnostic",
                "Chronos : démarrage à froid et ouverture de chaque écran",
                "Écran Nouveautés Pellicule (ce journal), accessible depuis À propos et Diagnostic",
                "Scripts : build et installation pour émulateur x86_64, 50 photos de test, tests de performance automatisés",
            ),
        ),
        VersionPellicule(
            revision = "r3",
            date = "2026-11-25",
            titre = "Livrable final",
            changements = listOf(
                "PELLICULE_README.md : différences avec l'amont, journaux, build, re-synchronisation",
                "Signature release avec un keystore hors du dépôt, mots de passe jamais écrits",
                "Script d'ouverture du projet dans Android Studio",
            ),
        ),
        VersionPellicule(
            revision = "r2",
            date = "2026-11-25",
            titre = "Traçage et diagnostic",
            changements = listOf(
                "Traçage numéroté [PELLICULE][TAG][N°] avec chronos",
                "Journal persistant 7 jours et rapport de crash systématique",
                "Écran Diagnostic caché (7 appuis sur la version) avec export des journaux",
                "StrictMode, libellé « Pellicule DEBUG » et icône rouge en debug",
                "Télémétrie ONNX Runtime retirée",
            ),
        ),
        VersionPellicule(
            revision = "r1",
            date = "2026-11-25",
            titre = "Naissance de Pellicule",
            changements = listOf(
                "Fork de $BASE_AMONT sous l'identifiant fr.tyrix.pellicule (coexiste avec l'original)",
                "Nouveau nom et nouvelle icône (bande de pellicule ambre)",
                "Liens de don, Crowdin et publication de l'auteur d'origine retirés",
                "Build natif compatible Windows",
            ),
        ),
    )
}

/* §==========§ FIN ChangeLog.kt §==========§ */
