# Pellicule

> Fork personnel de **Gallery / ReFra** par IacobIonut01 — <https://github.com/IacobIonut01/Gallery>
> Base : tag amont `5.2.2` (2026-10-04) · Branche : `pellicule/rebrand` · Licence : Apache-2.0 (voir `LICENSE` et `NOTICE`)
> Auteur du fork : Tyrix · Document créé le 2026-11-25

---

## 1. Différences avec l'amont

### 1.1 Identité (étape A)

| Élément | Amont | Pellicule |
|---|---|---|
| `applicationId` release | `com.dot.gallery` | `fr.tyrix.pellicule` |
| `applicationId` debug | `com.dot.gallery.debug` | `fr.tyrix.pellicule.debug` |
| Autorités ContentProvider | `com.dot.gallery.*` | `fr.tyrix.pellicule.*` |
| Nom affiché | ReFra | Pellicule (non traduit) · **Pellicule DEBUG** en debug |
| Icône | logo amont | bande de pellicule ambre sur fond anthracite (fond rouge en debug) |
| Auteur dans « À propos » | IacobIonut01 | Tyrix + « Basé sur Gallery par IacobIonut01 » |

Le `namespace` Kotlin reste `com.dot.gallery` (classes, `R`, `BuildConfig`) : le renommer toucherait des milliers
de fichiers et rendrait chaque fusion avec l'amont pénible. C'est l'`applicationId` seul qui permet à Pellicule
de s'installer **à côté** de Gallery/ReFra.

**Retiré** : bouton Don et sa fenêtre, `.github/FUNDING.yml`, `crowdin.yml`, workflows CI `nightly`/`stable`
(publication Play/GitHub), action CI native, notes de release, `fastlane/` (fiche store amont).
**Conservé volontairement** : le bouton GitHub d'« À propos » (lien d'attribution vers le dépôt d'origine) et le
téléchargement des modèles IA depuis le dépôt amont (fonctionnalité ; aucune donnée personnelle envoyée).

### 1.2 Outillage Pellicule (étape B)

Tout le code ajouté est dans `app/src/main/kotlin/fr/tyrix/pellicule/` :

| Fichier | Rôle |
|---|---|
| `debug/TRACE.kt` | `Trace.etape / alerte / erreur / chrono` — préfixe `[PELLICULE][TAG][N°]`, compteur par TAG |
| `debug/JournalPersistant.kt` | `files/logs/PELLICULE_LOG_YYYY_MM_DD.txt` (alertes + erreurs, 7 jours conservés) |
| `debug/GestionnaireCrash.kt` | `files/logs/PELLICULE_CRASH_YYYY_MM_DD_NNN.txt` à chaque plantage (toujours actif) |
| `debug/ExportJournaux.kt` | Zip `PELLICULE_JOURNAUX_YYYY_MM_DD.zip` + partage (`ACTION_SEND`, FileProvider) |
| `debug/InfosDiagnostic.kt` | Collecte des informations de l'écran Diagnostic |
| `debug/ReglagesDebogage.kt` | Interrupteur « Mode débogage » (SharedPreferences) |
| `debug/PelliculeDemarrage.kt` | Branchement au démarrage (journal, crash, Trace, StrictMode en debug) |
| `diagnostic/DiagnosticActivity.kt` | Écran Diagnostic caché |
| `diagnostic/SeptAppuis.kt` | Geste « 7 appuis » sur le numéro de version |

Autres changements :

- **Télémétrie ONNX Runtime retirée** (`ai.onnxruntime.TelemetryInitializer` supprimé du manifeste) : cette
  bibliothèque créait au démarrage un client HTTP d'envoi de données d'usage.
- Les boutons « Signaler » de l'amont (crash, écran Développeur, journaux de session) **partagent les journaux
  Pellicule** au lieu d'ouvrir un ticket sur le GitHub de l'auteur d'origine.
- `AppLog` (journal amont) n'efface plus les fichiers `PELLICULE_*` quand on vide ses journaux ou désactive son mode développeur.
- `BuildConfig.PELLICULE_DATE_BUILD` : date du build (YYYY-MM-DD).
- Build natif compatible **Windows** (voir § 5).

Chaque modification d'un fichier amont est précédée d'un commentaire `PELLICULE YYYY-MM-DD : …` :

```powershell
git grep -n "PELLICULE 20"
```

---

## 2. Écran Diagnostic et mode débogage

1. **Réglages → À propos** (grand en-tête avec le nom de l'appli).
2. **Taper 7 fois rapidement sur le numéro de version.** À partir du 3ᵉ appui, un message indique combien il en reste.
   *(L'appui long de 5 s sur ce même numéro reste le geste amont qui active son « mode développeur ».)*
3. L'écran affiche : version, versionCode, date de build, applicationId, nombre de médias et d'albums (MediaStore),
   permissions accordées/refusées, dernier crash (extrait), taille du dossier logs.
4. Actions :
   - **Mode débogage** : active `Trace` dans un build **release** (en debug, Trace est toujours actif) ;
   - **Exporter les journaux** : zip + choix de l'appli de destination (rien ne part sans ce choix) ;
   - **Vider les journaux** : supprime uniquement les fichiers `PELLICULE_*`.

> Si l'en-tête « À propos » est en version réduite (bandeau masqué), un appui sur la version propose de le
> restaurer : restaurez-le pour accéder au geste des 7 appuis.

---

## 3. Où trouver les journaux

### 3.1 Logcat (temps réel)

Android Studio → **Logcat** → filtre :

```
tag:PELLICULE
```

Exemple de sortie :

```
[PELLICULE][MEDIASTORE][001] chargement initial borné : 182.4 ms
[PELLICULE][MEDIASTORE][002] flux live : 12873 médias chargés
[PELLICULE][VISIONNEUSE][001] média affiché id=1000123 type=image/jpeg
[PELLICULE][CORBEILLE][001] mise à la corbeille de 3 média(s)
```

Avertissements StrictMode (debug uniquement) : filtre `tag:StrictMode`.

### 3.2 Fichiers sur l'appareil

Dossier privé de l'appli : `files/logs/` (inaccessible sans root, sauf en debug) :

| Fichier | Contenu |
|---|---|
| `PELLICULE_LOG_YYYY_MM_DD.txt` | alertes et erreurs `Trace` du jour (7 jours conservés) |
| `PELLICULE_CRASH_YYYY_MM_DD_NNN.txt` | rapport de plantage (version, appareil, SDK, pile d'appels) |
| `session-*.jsonl`, `crash-*.log` | journaux de l'amont (seulement si son mode développeur est actif) |

- **Release** : passer par **Diagnostic → Exporter les journaux**.
- **Debug** : lecture directe par adb (`run-as` ne fonctionne que sur un build debuggable) :

```powershell
adb shell run-as fr.tyrix.pellicule.debug ls -l files/logs
```

```powershell
adb shell run-as fr.tyrix.pellicule.debug cat files/logs/PELLICULE_LOG_2026_11_25.txt
```

### 3.3 Fluidité et performances

| Outil | Où | Ce qu'il montre |
|---|---|---|
| **Mode léger** (actif par défaut) | Réglages → Apparence, assistant de premier lancement | coupe flou, verre, transitions partagées ; animations instantanées |
| **Compteur FPS** | Diagnostic → Fluidité | bandeau en haut à droite : images/s, % de saccades (vert < 5 %, orange < 15 %, rouge au-delà) |
| **Logs `[FLUIDITE]`** | Logcat `tag:PELLICULE` | toutes les 5 s par écran : images, saccades, p50/p90/p99, pire image |
| **Logs `[CHRONO]`** | Logcat | démarrage à froid (processus → 1re image), ouverture de chaque écran |
| **Carte Fluidité** | Diagnostic | cumul par écran depuis le lancement |
| **Tests automatisés** | `BAT\11_TESTS_PERF.bat` | démarrage à froid, défilement de la chronologie, ouverture d'une photo (Macrobenchmark) |

Une image est comptée « saccadée » si elle dure plus de **2 fois** le délai de l'écran (33 ms à 60 Hz),
comme JankStats et `dumpsys gfxinfo`. À l'arrêt, Android ne redessine rien : le compteur FPS tombe vers 0, c'est normal.

**Pour mesurer sans biais** : couper StrictMode (Diagnostic, build debug), et surtout mesurer sur un build
« benchmark » (c'est ce que fait `11_TESTS_PERF`) — un build debug est plusieurs fois plus lent qu'une release.

---

## 4. Construire

### 4.1 Prérequis

Android Studio (JDK intégré), SDK Platform 37, **NDK 29.0.14206865**, **CMake 3.31.6**, Git for Windows.
Vérification automatique : `BAT\00_VERIFIER_PREREQUIS.bat`.

### 4.2 Scripts `BAT\` (double-clic)

| Script | Action |
|---|---|
| `00_VERIFIER_PREREQUIS.bat` | contrôle JDK, SDK, NDK, CMake, bash, adb |
| `01_COMPILER_KOTLIN.bat` | compilation Kotlin seule (rapide) |
| `02_BUILD_DEBUG.bat` | APK debug arm64 sans ML |
| `03_LINT.bat` | lint + chemin du rapport HTML |
| `04_INSTALLER_DEBUG.bat` | installation du dernier APK debug par adb |
| `05_MAJ_BASELINE_LINT.bat` | régénère `app/lint-baseline.xml` (après une fusion amont) |
| `06_CREER_KEYSTORE.bat` | crée **une fois** le keystore de signature release |
| `07_BUILD_RELEASE.bat` | APK release signé + vérification de la signature |
| `08_OUVRIR_ANDROID_STUDIO.bat` | ouvre le projet dans Android Studio avec l'environnement Pellicule (Git Bash, `ANDROID_HOME`) — fermer Android Studio avant, sinon l'instance ouverte garde son ancien environnement |
| `09_ARRETER_GRADLE.bat` | arrête les daemons Gradle |
| `10_AJOUTER_PHOTOS_TEST.bat` | génère 50 photos JPEG (4 albums, dates EXIF étalées) et les pousse sur l'appareil |
| `11_TESTS_PERF.bat` | tests de performance automatisés + rapport `BAT\RAPPORTS_PERF\PELLICULE_PERF_YYYY_MM_DD_…txt` comparé au précédent (code retour 2 si une mesure se dégrade de plus de 20 %) |
| `12_GENERER_BASELINE_PROFILE.bat` | régénère le baseline profile (`app/src/release/generated/baselineProfiles/`) — à relancer après une fusion amont, de préférence sur un vrai téléphone |

Les builds de mesure (`benchmark…`, `nonMinified…`) sont signés avec la clé **debug** : pas besoin du keystore
release pour `11` et `12`, mais ces APK ne doivent jamais être distribués.

**Cible et appareil** : `02` et `04` déduisent l'ABI de l'appareil branché (émulateur → `x86_64`, téléphone →
`arm64-v8a`). Un APK arm64 sur un émulateur x86_64 tourne en traduction binaire : **très lent**. Si un téléphone
ET un émulateur sont branchés, les scripts demandent lequel utiliser (variable `ANDROID_SERIAL`, comprise par adb
et Gradle). Usage automatisé : variables `PELLICULE_ABI` et `PELLICULE_APPAREIL`.

Journaux des scripts : `BAT\LOGS\` (ignoré par git). Variante par défaut : `arm64-v8a` sans modèles IA embarqués
(`NoML` : les modèles se téléchargent depuis l'appli si besoin).

### 4.3 APK release signé

**Une seule fois — créer le keystore** (hors du dépôt, par défaut `%USERPROFILE%\.pellicule\pellicule-release.jks`) :

```powershell
.\BAT\06_CREER_KEYSTORE.bat
```

`keytool` demande le mot de passe : il n'est écrit nulle part. **Sauvegardez le keystore et son mot de passe hors
du PC** : sans eux, impossible de publier une mise à jour installable par-dessus la version existante.

**À chaque release :**

```powershell
.\BAT\07_BUILD_RELEASE.bat
```

Le script demande le chemin du keystore, l'alias et le mot de passe (saisie masquée), les place dans des variables
d'environnement **du seul processus de build** (`SIGNING_STORE_FILE`, `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`,
`SIGNING_KEY_PASSWORD`, lues par `app/build.gradle.kts`), lance `:app:assembleArm64-v8aNoMLRelease`, efface les
mots de passe puis vérifie la signature avec `apksigner`.

APK produit : `app\build\outputs\apk\arm64-v8aNoML\release\Pellicule-<version>-<versionCode>-arm64-v8a-NoML-release.apk`

Équivalent manuel (PowerShell, sans script) :

```powershell
$env:SIGNING_STORE_FILE = "$env:USERPROFILE\.pellicule\pellicule-release.jks"; $env:SIGNING_KEY_ALIAS = "pellicule"; $env:SIGNING_STORE_PASSWORD = Read-Host "Mot de passe"; $env:SIGNING_KEY_PASSWORD = $env:SIGNING_STORE_PASSWORD; .\gradlew.bat :app:assembleArm64-v8aNoMLRelease; Remove-Item Env:SIGNING_STORE_PASSWORD, Env:SIGNING_KEY_PASSWORD
```

*(Sous Windows, préférez les scripts : ils règlent aussi Git Bash et le dossier temporaire Java, voir § 5.)*

---

## 5. Particularités du build sous Windows

Les scripts natifs de l'amont (libheif, x265, aom, LibRaw, OpenJPEG) sont écrits pour Linux. Corrections Pellicule :

| Problème | Correction |
|---|---|
| Gradle lançait le `bash` de **WSL** (System32 passe avant le PATH) | `app/build.gradle.kts` utilise Git Bash en chemin absolu (`PELLICULE_BASH` ou emplacement standard) |
| `sha256sum` préfixe l'empreinte d'un `\` (chemins Windows) | `native-common.sh` : empreinte calculée sur stdin |
| `tar` lit `C:` comme une machine distante | `native-common.sh` : `tar --force-local` sous Windows |
| Options `-ffile-prefix-map` mutilées par la conversion de chemins MSYS | `native-common.sh` : désactivées sous Windows (reproductibilité bit à bit seulement) |
| CMake refuse `clang` sans `.exe` comme assembleur (aom) | `build-heif-encode.sh` : `clang.exe` |
| Java : « Unable to establish loopback connection » | `BAT\_COMMUN.ps1` : dossier temporaire Java dédié (`build\jtmp`) |

---

## 6. Re-synchroniser avec l'amont

Le dépôt amont est déjà déclaré sous le nom `upstream` (sinon : `git remote add upstream https://github.com/IacobIonut01/Gallery`).
Pour éviter tout envoi accidentel vers le dépôt de l'auteur, désactiver l'envoi une fois pour toutes :

```powershell
git remote set-url --push upstream PAS_DE_PUSH_VERS_AMONT
```

**Procédure :**

1. Récupérer les nouveautés :

```powershell
git fetch upstream --tags
```

2. Voir les releases stables disponibles :

```powershell
gh release list -R IacobIonut01/Gallery --exclude-pre-releases --limit 5
```

3. Créer une branche de fusion puis fusionner le tag choisi (exemple `5.3.0`) :

```powershell
git switch -c pellicule/merge-5.3.0
```

```powershell
git merge 5.3.0
```

4. Conflits probables (fichiers amont modifiés par Pellicule) : `app/build.gradle.kts`, `AndroidManifest.xml`,
   `values*/strings.xml` (`app_name` retiré des traductions), `AppHeader.kt`, `AppLog.kt`,
   `MediaRepositoryImpl.kt`, `scripts/native/*.sh`, `app/lint-baseline.xml`.
   Repère : `git grep -n "PELLICULE 20"` liste chaque modification à préserver.
   Si l'amont rajoute `app_name` dans des `values-xx/strings.xml`, le supprimer à nouveau.
   Si de nouveaux workflows CI / `crowdin.yml` / `fastlane/` réapparaissent, les supprimer.
5. Vérifier :

```powershell
.\BAT\02_BUILD_DEBUG.bat
```

```powershell
.\BAT\05_MAJ_BASELINE_LINT.bat
```

```powershell
.\BAT\03_LINT.bat
```

6. Commit (`[PELLICULE] YYYY-MM-DD - fusion amont 5.3.0`) puis fusion dans `pellicule/rebrand`.

---

## 7. Conventions de code Pellicule

- Commentaires en bloc (`/* */`, KDoc `/** */`) et en français ; pas de `//` dans le code ajouté.
- Constantes (`const val`, clés de préférences, tags de log) en `SCREAMING_SNAKE_CASE`.
- Pas de variables locales de moins de 3 caractères.
- Fichiers créés : en-tête versionné + ligne `/* §==========§ FIN Fichier.kt §==========§ */`.
- Fichiers amont modifiés : une ligne `/* PELLICULE YYYY-MM-DD : … */` au-dessus du bloc modifié.
- Commits : `[PELLICULE] YYYY-MM-DD - description`.
- Toute nouvelle dépendance Gradle doit être justifiée (aucune ajoutée à ce jour).
- Aucune télémétrie ; aucune donnée ne quitte l'appareil sauf export manuel.

---

## 8. Fichiers créés / modifiés par rapport à l'amont 5.2.2

Racine du projet : `C:\Users\tyrix2026001\AndroidStudioProjects\PELLICULE\PELLICULE_2026_11_25_001\`
(liste à jour : `git diff --name-status 5.2.2 HEAD`)

### Créés (35)

- `BAT/00_VERIFIER_PREREQUIS.bat`
- `BAT/00_VERIFIER_PREREQUIS.ps1`
- `BAT/01_COMPILER_KOTLIN.bat`
- `BAT/01_COMPILER_KOTLIN.ps1`
- `BAT/02_BUILD_DEBUG.bat`
- `BAT/02_BUILD_DEBUG.ps1`
- `BAT/03_LINT.bat`
- `BAT/03_LINT.ps1`
- `BAT/04_INSTALLER_DEBUG.bat`
- `BAT/04_INSTALLER_DEBUG.ps1`
- `BAT/05_MAJ_BASELINE_LINT.bat`
- `BAT/05_MAJ_BASELINE_LINT.ps1`
- `BAT/06_CREER_KEYSTORE.bat`
- `BAT/06_CREER_KEYSTORE.ps1`
- `BAT/07_BUILD_RELEASE.bat`
- `BAT/07_BUILD_RELEASE.ps1`
- `BAT/08_OUVRIR_ANDROID_STUDIO.bat`
- `BAT/08_OUVRIR_ANDROID_STUDIO.ps1`
- `BAT/09_ARRETER_GRADLE.bat`
- `BAT/09_ARRETER_GRADLE.ps1`
- `BAT/_COMMUN.ps1`
- `NOTICE`
- `PELLICULE_README.md`
- `app/src/debug/res/values/ic_launcher_background.xml`
- `app/src/debug/res/values/strings_debug.xml`
- `app/src/main/kotlin/fr/tyrix/pellicule/debug/ExportJournaux.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/debug/GestionnaireCrash.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/debug/InfosDiagnostic.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/debug/JournalPersistant.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/debug/PelliculeDemarrage.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/debug/ReglagesDebogage.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/debug/TRACE.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/diagnostic/DiagnosticActivity.kt`
- `app/src/main/kotlin/fr/tyrix/pellicule/diagnostic/SeptAppuis.kt`
- `app/src/main/res/values/strings_pellicule.xml`

### Modifiés (111)

- `.gitignore`
- `app/build.gradle.kts`
- `app/lint-baseline.xml`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/kotlin/com/dot/gallery/GalleryApp.kt`
- `app/src/main/kotlin/com/dot/gallery/core/logging/AppLog.kt`
- `app/src/main/kotlin/com/dot/gallery/feature_node/data/repository/MediaRepositoryImpl.kt`
- `app/src/main/kotlin/com/dot/gallery/feature_node/presentation/main/CrashReportPrompt.kt`
- `app/src/main/kotlin/com/dot/gallery/feature_node/presentation/mediaview/MediaViewScreen.kt`
- `app/src/main/kotlin/com/dot/gallery/feature_node/presentation/settings/components/AppHeader.kt`
- `app/src/main/kotlin/com/dot/gallery/feature_node/presentation/settings/subsettings/DeveloperScreen.kt`
- `app/src/main/kotlin/com/dot/gallery/feature_node/presentation/settings/subsettings/SessionLogsScreen.kt`
- `app/src/main/kotlin/com/dot/gallery/feature_node/presentation/setup/pages/SetupPermissionsPage.kt`
- `app/src/main/res/drawable/ic_launcher_foreground.xml`
- `app/src/main/res/drawable/ic_launcher_foreground_monochrome.xml`
- `app/src/main/res/drawable/ic_launcher_gallery_foreground.xml`
- `app/src/main/res/drawable/ic_launcher_gallery_foreground_monochrome.xml`
- `app/src/main/res/values/help_strings.xml`
- `app/src/main/res/values/ic_launcher_background.xml`
- `app/src/main/res/values/strings.xml`
- `scripts/native/build-heif-encode.sh`
- `scripts/native/native-common.sh`
- `settings.gradle.kts`
- `app/src/main/res/values-*/strings.xml` et `values-*/help_strings.xml` : 88 fichiers de traduction (nom de l'appli, auteur, `app_name` retiré)

### Supprimés (59)

- `.github/FUNDING.yml`
- `.github/RELEASE_BODY.md`
- `.github/VARIANT_INFO.md`
- `.github/actions/build-native-libs/action.yml`
- `.github/workflows/nightly.yml`
- `.github/workflows/stable.yml`
- `app/src/main/res/mipmap-hdpi/ic_launcher.webp`
- `app/src/main/res/mipmap-hdpi/ic_launcher_round.webp`
- `app/src/main/res/mipmap-mdpi/ic_launcher.webp`
- `app/src/main/res/mipmap-mdpi/ic_launcher_round.webp`
- `app/src/main/res/mipmap-xhdpi/ic_launcher.webp`
- `app/src/main/res/mipmap-xhdpi/ic_launcher_round.webp`
- `app/src/main/res/mipmap-xxhdpi/ic_launcher.webp`
- `app/src/main/res/mipmap-xxhdpi/ic_launcher_round.webp`
- `app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp`
- `app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.webp`
- `crowdin.yml`
- `fastlane/` : 42 fichiers (fiche store de l'amont)
