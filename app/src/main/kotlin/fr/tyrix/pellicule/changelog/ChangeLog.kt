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
 *   - 2026-11-29 v008 : textes en français, anglais et espagnol (Texte)
 * ============================================================
 */

package fr.tyrix.pellicule.changelog

/**
 * Un texte dans les trois langues de Pellicule. Les trois sont obligatoires : le compilateur
 * refuse une entrée à laquelle il manque une langue.
 */
data class Texte(val fr: String, val en: String, val es: String) {

    /** Texte dans la langue donnée (code ISO 639 : "fr", "es"…), anglais pour toute autre langue. */
    fun dans(langue: String): String = when (langue) {
        "fr" -> fr
        "es" -> es
        else -> en
    }
}

/** Une version de Pellicule et la liste de ses changements. */
data class VersionPellicule(
    val revision: String,
    val date: String,
    val titre: Texte,
    val changements: List<Texte>,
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
            titre = Texte(
                fr = "Grosses bibliothèques plus fluides",
                en = "Smoother large libraries",
                es = "Bibliotecas grandes más fluidas",
            ),
            changements = listOf(
                Texte(
                    fr = "Cartes souvenirs (souvenirs, albums, lieux) calculées hors du thread principal",
                    en = "Memory cards (memories, albums, places) computed off the main thread",
                    es = "Tarjetas de recuerdos (recuerdos, álbumes, lugares) calculadas fuera del hilo principal",
                ),
                Texte(
                    fr = "Recherche : listes de suggestions comparées hors du thread principal",
                    en = "Search: suggestion lists compared off the main thread",
                    es = "Búsqueda: listas de sugerencias comparadas fuera del hilo principal",
                ),
                Texte(
                    fr = "Métadonnées des photos converties une seule fois, en arrière-plan, et partagées",
                    en = "Photo metadata converted only once, in the background, and shared",
                    es = "Metadatos de las fotos convertidos una sola vez, en segundo plano, y compartidos",
                ),
                Texte(
                    fr = "Profileur intégré du thread principal (BAT\\17_PROFILER_DEFILEMENT), sans trace système",
                    en = "Built-in main thread profiler (BAT\\17_PROFILER_DEFILEMENT), no system trace needed",
                    es = "Perfilador integrado del hilo principal (BAT\\17_PROFILER_DEFILEMENT), sin traza del sistema",
                ),
                Texte(fr = "Version 5.2.2-p10", en = "Version 5.2.2-p10", es = "Versión 5.2.2-p10"),
            ),
        ),
        VersionPellicule(
            revision = "r9",
            date = "2026-11-28",
            titre = Texte(
                fr = "Défilement allégé",
                en = "Lighter scrolling",
                es = "Desplazamiento más ligero",
            ),
            changements = listOf(
                Texte(
                    fr = "Chaque vignette lit ses métadonnées sans comparer toute la table de la bibliothèque",
                    en = "Each thumbnail reads its metadata without comparing the whole library table",
                    es = "Cada miniatura lee sus metadatos sin comparar toda la tabla de la biblioteca",
                ),
                Texte(
                    fr = "Transitions partagées coupées : les vignettes ne recalculent plus leur position à chaque image",
                    en = "Shared transitions off: thumbnails no longer recompute their position on every frame",
                    es = "Transiciones compartidas desactivadas: las miniaturas ya no recalculan su posición en cada fotograma",
                ),
                Texte(
                    fr = "Barre de défilement : au plus un saut de la grille toutes les 48 ms pendant le glissement",
                    en = "Scrollbar: at most one grid jump every 48 ms while dragging",
                    es = "Barra de desplazamiento: como máximo un salto de la cuadrícula cada 48 ms al arrastrar",
                ),
                Texte(
                    fr = "Sélection et corbeille : liste des médias reçue sans comparaison sur le thread de l'écran",
                    en = "Selection and trash: media list received without comparing on the UI thread",
                    es = "Selección y papelera: lista de archivos recibida sin comparar en el hilo de la pantalla",
                ),
                Texte(
                    fr = "Recherche visuelle : liste des applis préparée en arrière-plan",
                    en = "Visual search: app list prepared in the background",
                    es = "Búsqueda visual: lista de aplicaciones preparada en segundo plano",
                ),
                Texte(fr = "Version 5.2.2-p9", en = "Version 5.2.2-p9", es = "Versión 5.2.2-p9"),
            ),
        ),
        VersionPellicule(
            revision = "r8",
            date = "2026-11-28",
            titre = Texte(
                fr = "Moins de gels au défilement",
                en = "Fewer freezes while scrolling",
                es = "Menos bloqueos al desplazarse",
            ),
            changements = listOf(
                Texte(
                    fr = "Comparaison des listes de médias, d'albums et de métadonnées sortie du thread principal",
                    en = "Comparison of media, album and metadata lists moved off the main thread",
                    es = "Comparación de las listas de archivos, álbumes y metadatos sacada del hilo principal",
                ),
                Texte(
                    fr = "Type des photos (GIF, animée, format lourd) calculé une fois en arrière-plan, plus par chaque vignette",
                    en = "Photo type (GIF, motion, heavy format) computed once in the background, no longer by each thumbnail",
                    es = "Tipo de foto (GIF, animada, formato pesado) calculado una vez en segundo plano, ya no por cada miniatura",
                ),
                Texte(fr = "Version 5.2.2-p8", en = "Version 5.2.2-p8", es = "Versión 5.2.2-p8"),
            ),
        ),
        VersionPellicule(
            revision = "r7",
            date = "2026-11-28",
            titre = Texte(
                fr = "Version 5.2.2-p7 et traçabilité du code",
                en = "Version 5.2.2-p7 and code traceability",
                es = "Versión 5.2.2-p7 y trazabilidad del código",
            ),
            changements = listOf(
                Texte(
                    fr = "Pellicule a son propre numéro de version : 5.2.2-p7 (base Gallery 5.2.2 + révision Pellicule)",
                    en = "Pellicule has its own version number: 5.2.2-p7 (Gallery 5.2.2 base + Pellicule revision)",
                    es = "Pellicule tiene su propio número de versión: 5.2.2-p7 (base Gallery 5.2.2 + revisión Pellicule)",
                ),
                Texte(
                    fr = "Commit git du code compilé affiché ici, dans Diagnostic, et écrit dans les journaux",
                    en = "Git commit of the compiled code shown here, in Diagnostics, and written to the logs",
                    es = "Commit de git del código compilado mostrado aquí, en Diagnóstico, y escrito en los registros",
                ),
                Texte(
                    fr = "Carte « What's new » de la chronologie : entrée Pellicule 5.2.2-p7",
                    en = "Timeline \"What's new\" card: Pellicule 5.2.2-p7 entry",
                    es = "Tarjeta «Novedades» de la cronología: entrada Pellicule 5.2.2-p7",
                ),
                Texte(
                    fr = "Fichier LOG_COMMIT.md : historique des commits Pellicule (script 15_GENERER_LOG_COMMIT)",
                    en = "LOG_COMMIT.md file: Pellicule commit history (script 15_GENERER_LOG_COMMIT)",
                    es = "Archivo LOG_COMMIT.md: historial de commits de Pellicule (script 15_GENERER_LOG_COMMIT)",
                ),
                Texte(
                    fr = "Tests automatiques de l'affichage des nouveautés (script 16_TESTS_NOUVEAUTES)",
                    en = "Automated tests of the what's new display (script 16_TESTS_NOUVEAUTES)",
                    es = "Pruebas automáticas de la visualización de novedades (script 16_TESTS_NOUVEAUTES)",
                ),
                Texte(
                    fr = "Expérience « vignettes seules » (Diagnostic) : la grille n'utilise que le cache de vignettes, sans lire les photos",
                    en = "\"Thumbnails only\" experiment (Diagnostics): the grid uses only the thumbnail cache, without reading the photos",
                    es = "Experimento «solo miniaturas» (Diagnóstico): la cuadrícula solo usa la caché de miniaturas, sin leer las fotos",
                ),
                Texte(
                    fr = "Détecteur de gel : chaque blocage du thread principal de plus de 200 ms est noté avec la fonction en cause",
                    en = "Freeze detector: every main thread block longer than 200 ms is logged with the function responsible",
                    es = "Detector de bloqueos: cada bloqueo del hilo principal de más de 200 ms se anota con la función responsable",
                ),
                Texte(
                    fr = "Compteur FPS à taille fixe : il ne provoque plus de remise en page de l'écran chaque seconde",
                    en = "Fixed-size FPS counter: it no longer triggers a screen relayout every second",
                    es = "Contador de FPS de tamaño fijo: ya no provoca una nueva maquetación de la pantalla cada segundo",
                ),
            ),
        ),
        VersionPellicule(
            revision = "r6",
            date = "2026-11-28",
            titre = Texte(
                fr = "Mesures hors ligne",
                en = "Offline measurements",
                es = "Mediciones sin conexión",
            ),
            changements = listOf(
                Texte(
                    fr = "Journal de fluidité hors ligne (PELLICULE_FLUIDITE_YYYY_MM_DD.csv) : enregistré pendant l'utilisation, téléphone débranché",
                    en = "Offline smoothness log (PELLICULE_FLUIDITE_YYYY_MM_DD.csv): recorded during use, with the phone unplugged",
                    es = "Registro de fluidez sin conexión (PELLICULE_FLUIDITE_YYYY_MM_DD.csv): grabado durante el uso, con el teléfono desconectado",
                ),
                Texte(
                    fr = "Cause dominante des saccades (calcul de l'interface, envoi des images au GPU, GPU) et état thermique notés",
                    en = "Main cause of jank (UI computation, frame upload to the GPU, GPU) and thermal state logged",
                    es = "Causa principal de los tirones (cálculo de la interfaz, envío de fotogramas a la GPU, GPU) y estado térmico anotados",
                ),
                Texte(
                    fr = "Version complète (version, révision, date de build) dans les journaux et l'écran Nouveautés",
                    en = "Full version (version, revision, build date) in the logs and on the What's new screen",
                    es = "Versión completa (versión, revisión, fecha de compilación) en los registros y en la pantalla Novedades",
                ),
                Texte(
                    fr = "Scripts : 13_FLUIDITE_ADB (mesure par onglet sans Perfetto) et 14_ANALYSER_FLUIDITE (rapport du journal hors ligne)",
                    en = "Scripts: 13_FLUIDITE_ADB (per-tab measurement without Perfetto) and 14_ANALYSER_FLUIDITE (offline log report)",
                    es = "Scripts: 13_FLUIDITE_ADB (medición por pestaña sin Perfetto) y 14_ANALYSER_FLUIDITE (informe del registro sin conexión)",
                ),
            ),
        ),
        VersionPellicule(
            revision = "r5",
            date = "2026-11-28",
            titre = Texte(
                fr = "Mesures de fluidité fiables",
                en = "Reliable smoothness measurements",
                es = "Mediciones de fluidez fiables",
            ),
            changements = listOf(
                Texte(
                    fr = "Compteur FPS superposé (images/s et saccades en couleur), interrupteur dans Diagnostic",
                    en = "FPS counter overlay (frames/s and jank in color), switch in Diagnostics",
                    es = "Contador de FPS superpuesto (fotogramas/s y tirones en color), interruptor en Diagnóstico",
                ),
                Texte(
                    fr = "Saccades comptées comme Android (image plus longue que 2 fois le délai de l'écran)",
                    en = "Jank counted the way Android does (frame longer than twice the display interval)",
                    es = "Tirones contados como en Android (fotograma más largo que el doble del intervalo de la pantalla)",
                ),
                Texte(
                    fr = "StrictMode désactivable en debug pour mesurer sans biais",
                    en = "StrictMode can be turned off in debug to measure without bias",
                    es = "StrictMode desactivable en debug para medir sin sesgos",
                ),
                Texte(
                    fr = "Tests de performance automatisés : démarrage, défilement, ouverture de photo, rapport comparé au précédent",
                    en = "Automated performance tests: startup, scrolling, photo opening, report compared with the previous one",
                    es = "Pruebas de rendimiento automatizadas: inicio, desplazamiento, apertura de foto, informe comparado con el anterior",
                ),
                Texte(
                    fr = "Baseline profile régénéré sur le trajet complet (démarrage, chronologie, visionneuse)",
                    en = "Baseline profile regenerated over the full journey (startup, timeline, viewer)",
                    es = "Baseline profile regenerado en el recorrido completo (inicio, cronología, visor)",
                ),
                Texte(
                    fr = "Scripts : choix de l'appareil quand un téléphone et un émulateur sont branchés",
                    en = "Scripts: device choice when both a phone and an emulator are connected",
                    es = "Scripts: elección del dispositivo cuando hay un teléfono y un emulador conectados",
                ),
            ),
        ),
        VersionPellicule(
            revision = "r4",
            date = "2026-11-25",
            titre = Texte(
                fr = "Fluidité et performances",
                en = "Smoothness and performance",
                es = "Fluidez y rendimiento",
            ),
            changements = listOf(
                Texte(
                    fr = "Mode léger actif par défaut : flou, effet verre et transitions partagées coupés, animations instantanées",
                    en = "Light mode on by default: blur, glass effect and shared transitions off, instant animations",
                    es = "Modo ligero activo por defecto: desenfoque, efecto cristal y transiciones compartidas desactivados, animaciones instantáneas",
                ),
                Texte(
                    fr = "Interrupteur Mode léger dans Réglages → Apparence et dans l'assistant de premier lancement",
                    en = "Light mode switch in Settings → Appearance and in the first-launch setup",
                    es = "Interruptor de Modo ligero en Ajustes → Apariencia y en el asistente del primer inicio",
                ),
                Texte(
                    fr = "Mesure de fluidité (images saccadées, gelées, centiles) par écran dans Logcat et Diagnostic",
                    en = "Smoothness measurement (janky and frozen frames, percentiles) per screen in Logcat and Diagnostics",
                    es = "Medición de fluidez (fotogramas con tirones, congelados, percentiles) por pantalla en Logcat y Diagnóstico",
                ),
                Texte(
                    fr = "Chronos : démarrage à froid et ouverture de chaque écran",
                    en = "Timers: cold start and opening of each screen",
                    es = "Cronómetros: arranque en frío y apertura de cada pantalla",
                ),
                Texte(
                    fr = "Écran Nouveautés Pellicule (ce journal), accessible depuis À propos et Diagnostic",
                    en = "Pellicule What's new screen (this log), available from About and Diagnostics",
                    es = "Pantalla Novedades de Pellicule (este registro), accesible desde Acerca de y Diagnóstico",
                ),
                Texte(
                    fr = "Scripts : build et installation pour émulateur x86_64, 50 photos de test, tests de performance automatisés",
                    en = "Scripts: build and install for the x86_64 emulator, 50 test photos, automated performance tests",
                    es = "Scripts: compilación e instalación para el emulador x86_64, 50 fotos de prueba, pruebas de rendimiento automatizadas",
                ),
            ),
        ),
        VersionPellicule(
            revision = "r3",
            date = "2026-11-25",
            titre = Texte(
                fr = "Livrable final",
                en = "Final deliverable",
                es = "Entrega final",
            ),
            changements = listOf(
                Texte(
                    fr = "PELLICULE_README.md : différences avec l'amont, journaux, build, re-synchronisation",
                    en = "PELLICULE_README.md: differences from upstream, logs, build, re-synchronization",
                    es = "PELLICULE_README.md: diferencias con el proyecto original, registros, compilación, resincronización",
                ),
                Texte(
                    fr = "Signature release avec un keystore hors du dépôt, mots de passe jamais écrits",
                    en = "Release signing with a keystore outside the repository, passwords never written down",
                    es = "Firma de release con un keystore fuera del repositorio, contraseñas nunca escritas",
                ),
                Texte(
                    fr = "Script d'ouverture du projet dans Android Studio",
                    en = "Script to open the project in Android Studio",
                    es = "Script para abrir el proyecto en Android Studio",
                ),
            ),
        ),
        VersionPellicule(
            revision = "r2",
            date = "2026-11-25",
            titre = Texte(
                fr = "Traçage et diagnostic",
                en = "Tracing and diagnostics",
                es = "Trazas y diagnóstico",
            ),
            changements = listOf(
                Texte(
                    fr = "Traçage numéroté [PELLICULE][TAG][N°] avec chronos",
                    en = "Numbered tracing [PELLICULE][TAG][N°] with timers",
                    es = "Trazas numeradas [PELLICULE][TAG][N°] con cronómetros",
                ),
                Texte(
                    fr = "Journal persistant 7 jours et rapport de crash systématique",
                    en = "7-day persistent log and systematic crash report",
                    es = "Registro persistente de 7 días e informe de fallos sistemático",
                ),
                Texte(
                    fr = "Écran Diagnostic caché (7 appuis sur la version) avec export des journaux",
                    en = "Hidden Diagnostics screen (tap the version 7 times) with log export",
                    es = "Pantalla Diagnóstico oculta (7 toques en la versión) con exportación de registros",
                ),
                Texte(
                    fr = "StrictMode, libellé « Pellicule DEBUG » et icône rouge en debug",
                    en = "StrictMode, \"Pellicule DEBUG\" label and red icon in debug",
                    es = "StrictMode, etiqueta «Pellicule DEBUG» e icono rojo en debug",
                ),
                Texte(
                    fr = "Télémétrie ONNX Runtime retirée",
                    en = "ONNX Runtime telemetry removed",
                    es = "Telemetría de ONNX Runtime eliminada",
                ),
            ),
        ),
        VersionPellicule(
            revision = "r1",
            date = "2026-11-25",
            titre = Texte(
                fr = "Naissance de Pellicule",
                en = "Pellicule is born",
                es = "Nace Pellicule",
            ),
            changements = listOf(
                Texte(
                    fr = "Fork de $BASE_AMONT sous l'identifiant fr.tyrix.pellicule (coexiste avec l'original)",
                    en = "Fork of $BASE_AMONT under the fr.tyrix.pellicule identifier (coexists with the original)",
                    es = "Fork de $BASE_AMONT con el identificador fr.tyrix.pellicule (convive con el original)",
                ),
                Texte(
                    fr = "Nouveau nom et nouvelle icône (bande de pellicule ambre)",
                    en = "New name and new icon (amber film strip)",
                    es = "Nuevo nombre y nuevo icono (tira de película ámbar)",
                ),
                Texte(
                    fr = "Liens de don, Crowdin et publication de l'auteur d'origine retirés",
                    en = "Original author's donation, Crowdin and publishing links removed",
                    es = "Enlaces de donación, Crowdin y publicación del autor original eliminados",
                ),
                Texte(
                    fr = "Build natif compatible Windows",
                    en = "Native build compatible with Windows",
                    es = "Compilación nativa compatible con Windows",
                ),
            ),
        ),
    )
}

/* §==========§ FIN ChangeLog.kt §==========§ */
