<#
 * ============================================================
 * Fichier   : 13_FLUIDITE_ADB.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Mesure la fluidite du defilement de chaque onglet par adb (sans Perfetto)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

<# Alternative a 11_TESTS_PERF pour les telephones ou Macrobenchmark ne peut pas tracer
   (ex. GrapheneOS, qui ne monte pas l'interface de trace du noyau) : on fait defiler chaque
   onglet par de vrais gestes (input swipe) et on lit les statistiques d'images d'Android
   (dumpsys gfxinfo), remises a zero avant chaque onglet. #>
$PAQUET            = 'fr.tyrix.pellicule.staging'
$ACTIVITE          = 'com.dot.gallery.Launcher_ReFra'
$EXTRA_ASSISTANT   = 'pellicule_benchmark_sauter_assistant'
$NB_ALLERS_RETOURS = 5
$DOSSIER_RAPPORTS  = Join-Path $PSScriptRoot 'RAPPORTS_PERF'
$FICHIER_UI_APPAREIL = '/sdcard/pellicule_ui.xml'
$ONGLETS = @(
    @{ Nom = '1 Chronologie';  Libelles = @('Chronologie', 'Timeline', 'Cronología') },
    @{ Nom = '2 Albums';       Libelles = @('Albums', 'Alben', 'Álbumes') },
    @{ Nom = '3 Bibliotheque'; Libelles = @('Bibliothèque', 'Library', 'Bibliothek', 'Biblioteca') }
)
$PERMISSIONS = @('android.permission.READ_EXTERNAL_STORAGE', 'android.permission.READ_MEDIA_IMAGES',
    'android.permission.READ_MEDIA_VIDEO', 'android.permission.ACCESS_MEDIA_LOCATION', 'android.permission.POST_NOTIFICATIONS')
$INDICATEURS = @('Total frames rendered', 'Janky frames:', '50th percentile', '90th percentile', '95th percentile',
    '99th percentile', 'Number Missed Vsync', 'Number High input latency', 'Number Slow UI thread',
    'Number Slow bitmap uploads', 'Number Slow issue draw commands', 'Number Frame deadline missed:')

Select-Appareil
$ErrorActionPreference = 'Continue'
if ([string]::IsNullOrWhiteSpace($env:ANDROID_SERIAL)) { Write-Host "[PELLICULE] Aucun appareil detecte" -ForegroundColor Red; exit 1 }
$abi    = "$(& $ADB_EXE shell getprop ro.product.cpu.abi)".Trim()
$modele = "$(& $ADB_EXE shell getprop ro.product.model)".Trim()
$taille = "$(& $ADB_EXE shell wm size)" -replace '.*?(\d+)x(\d+).*', '$1 $2'
$largeur, $hauteur = $taille -split ' ' | ForEach-Object { [int]$_ }

<# ---------- Installation du build de mesure (proche release) ---------- #>
$abiApk = if ($abi -eq 'x86_64') { 'x86_64' } else { 'arm64-v8a' }
$apk = Get-ChildItem (Join-Path $PROJET_DIR "app\build\outputs\apk\$($abiApk)NoML\benchmarkStaging") -Filter '*.apk' -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($null -eq $apk) {
    Write-Etape "APK benchmarkStaging absent : construction"
    $variante = if ($abi -eq 'x86_64') { 'X86_64NoMLBenchmarkStaging' } else { 'Arm64-v8aNoMLBenchmarkStaging' }
    if ((Invoke-Gradle 'BUILD_BENCHMARK' @(":app:assemble$variante")) -ne 0) { exit 1 }
    $apk = Get-ChildItem (Join-Path $PROJET_DIR "app\build\outputs\apk\$($abiApk)NoML\benchmarkStaging") -Filter '*.apk' | Select-Object -First 1
}
Write-Etape "Appareil : $modele ($env:ANDROID_SERIAL, $abi, ${largeur}x$hauteur) - APK $($apk.Name)"
& $ADB_EXE install -r -d $apk.FullName | Out-Null
foreach ($permission in $PERMISSIONS) { & $ADB_EXE shell pm grant $PAQUET $permission 2>$null | Out-Null }
<# Ecran allume et deverrouille obligatoires : les gestes et l'arbre d'interface viseraient sinon
   l'ecran de verrouillage. Le script ne deverrouille jamais (code PIN = action de l'utilisateur). #>
& $ADB_EXE shell input keyevent KEYCODE_WAKEUP | Out-Null
Start-Sleep -Seconds 1
if ("$(& $ADB_EXE shell dumpsys window)" -match 'isKeyguardShowing=true') {
    Write-Host "[PELLICULE] Telephone verrouille : deverrouille-le (et garde l'ecran allume), puis relance." -ForegroundColor Yellow
    & $ADB_EXE uninstall $PAQUET | Out-Null
    exit 3
}
& $ADB_EXE shell am force-stop $PAQUET | Out-Null
& $ADB_EXE shell am start -W -n "$PAQUET/$ACTIVITE" --ez $EXTRA_ASSISTANT true | Select-String 'TotalTime' | ForEach-Object { Write-Etape "Demarrage (am start, a froid) : $($_.Line.Trim())" }
Start-Sleep -Seconds 6

function Invoke-AppuiOnglet($onglet) {
    <# Localise le libelle de l'onglet dans l'arbre d'interface (uiautomator) et appuie au centre #>
    & $ADB_EXE shell uiautomator dump $FICHIER_UI_APPAREIL | Out-Null
    $fichierLocal = Join-Path $JTMP_DIR 'pellicule_ui.xml'
    & $ADB_EXE pull $FICHIER_UI_APPAREIL $fichierLocal | Out-Null
    $arbre = Get-Content $fichierLocal -Raw -Encoding UTF8
    foreach ($libelle in $onglet.Libelles) {
        <# Compose expose le libelle en texte OU en description d'accessibilite (content-desc) #>
        $motif = '(?:text|content-desc)="' + [regex]::Escape($libelle) + '"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'
        $trouve = [regex]::Matches($arbre, $motif) | Sort-Object { [int]$_.Groups[2].Value } -Descending | Select-Object -First 1
        if ($trouve) {
            $centreX = ([int]$trouve.Groups[1].Value + [int]$trouve.Groups[3].Value) / 2
            $centreY = ([int]$trouve.Groups[2].Value + [int]$trouve.Groups[4].Value) / 2
            & $ADB_EXE shell input tap $centreX $centreY | Out-Null
            return $true
        }
    }
    return $false
}

<# ---------- Mesure de chaque onglet ---------- #>
$lignes = New-Object System.Collections.Generic.List[string]
$lignes.Add("Pellicule - fluidite par onglet (adb + gfxinfo) du $(Get-Date -Format 'yyyy-MM-dd HH:mm')")
$lignes.Add("Appareil : $modele ($env:ANDROID_SERIAL, $abi) - build benchmarkStaging - $NB_ALLERS_RETOURS allers-retours rapides par onglet")
$lignes.Add('')
$xGeste = [int]($largeur / 2); $yHaut = [int]($hauteur * 0.30); $yBas = [int]($hauteur * 0.75)
foreach ($onglet in $ONGLETS) {
    <# Ramene Pellicule au premier plan (si l'utilisateur ou une notification a change d'ecran) #>
    & $ADB_EXE shell am start -n "$PAQUET/$ACTIVITE" | Out-Null
    Start-Sleep -Seconds 1
    if (-not (Invoke-AppuiOnglet $onglet)) {
        $lignes.Add("== $($onglet.Nom) : onglet introuvable a l'ecran"); continue
    }
    Start-Sleep -Seconds 3
    & $ADB_EXE shell dumpsys gfxinfo $PAQUET reset | Out-Null
    for ($passe = 0; $passe -lt $NB_ALLERS_RETOURS; $passe++) {
        & $ADB_EXE shell input swipe $xGeste $yBas $xGeste $yHaut 120 | Out-Null
        Start-Sleep -Milliseconds 700
    }
    for ($passe = 0; $passe -lt $NB_ALLERS_RETOURS; $passe++) {
        & $ADB_EXE shell input swipe $xGeste $yHaut $xGeste $yBas 120 | Out-Null
        Start-Sleep -Milliseconds 700
    }
    Start-Sleep -Seconds 1
    $statistiques = & $ADB_EXE shell dumpsys gfxinfo $PAQUET
    $lignes.Add("== $($onglet.Nom)")
    foreach ($indicateur in $INDICATEURS) {
        $ligne = $statistiques | Where-Object { $_ -like "*$indicateur*" } | Select-Object -First 1
        if ($ligne) { $lignes.Add("   $($ligne.Trim())") }
    }
    $lignes.Add('')
}
$lignes.Add('Lecture : Janky = image hors delai (Android). Percentiles = duree des images. Slow UI thread = calcul')
$lignes.Add('Compose/Kotlin trop long ; Slow bitmap uploads = envoi des vignettes au GPU trop long.')

<# ---------- Rapport + nettoyage ---------- #>
New-Item -ItemType Directory -Force $DOSSIER_RAPPORTS | Out-Null
$rapport = Join-Path $DOSSIER_RAPPORTS ("PELLICULE_FLUIDITE_ADB_{0}_{1}.txt" -f (Get-Date -Format 'yyyy_MM_dd_HHmmss'), ($modele -replace '[^A-Za-z0-9]', '_'))
$lignes | Set-Content -Encoding UTF8 $rapport
$lignes | Out-Host
& $ADB_EXE shell rm -f $FICHIER_UI_APPAREIL | Out-Null
& $ADB_EXE uninstall $PAQUET | Out-Null
Write-Etape "Rapport : $rapport (appli de mesure desinstallee)"
exit 0

<# §==========§ FIN 13_FLUIDITE_ADB.ps1 §==========§ #>
