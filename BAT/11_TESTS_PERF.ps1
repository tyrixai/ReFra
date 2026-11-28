<#
 * ============================================================
 * Fichier   : 11_TESTS_PERF.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Lance les tests de performance (Macrobenchmark), ecrit un rapport et le compare au precedent
 * Auteur    : Tyrix
 * Cree le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$PAQUET_BENCHMARK  = 'fr.tyrix.pellicule.staging'
$CLASSE_TESTS      = 'fr.tyrix.pellicule.benchmark.PelliculeBenchmarks'
$DOSSIER_RAPPORTS  = Join-Path $PSScriptRoot 'RAPPORTS_PERF'
$SEUIL_REGRESSION_POURCENT = 20.0
$METRIQUES_SUIVIES = @('timeToInitialDisplayMs', 'frameDurationCpuMs', 'frameOverrunMs')

Select-Appareil
$ErrorActionPreference = 'Continue'
if ([string]::IsNullOrWhiteSpace($env:ANDROID_SERIAL)) {
    Write-Host "[PELLICULE] Aucun appareil detecte" -ForegroundColor Red
    exit 1
}
$abi = "$(& $ADB_EXE shell getprop ro.product.cpu.abi 2>$null)".Trim()
$modele = "$(& $ADB_EXE shell getprop ro.product.model 2>$null)".Trim()
$estEmulateur = $env:ANDROID_SERIAL -like 'emulator-*'
$saveurAbi = if ($abi -eq 'x86_64') { 'X86_64' } else { 'Arm64-v8a' }
$tache = ":baselineprofile:connected$($saveurAbi)BenchmarkStagingAndroidTest"

<# Erreurs de Macrobenchmark a ignorer : sur emulateur, les chiffres sont indicatifs (comparaisons) #>
<# DEVICE-TRACING-MISCONFIGURED : sur certains builds (ex. Pixel 9a Android 17) l'interface de trace
   du noyau n'est pas exposee ; Perfetto fournit quand meme les mesures d'images et de demarrage. #>
$erreursIgnorees = 'LOW-BATTERY,UNLOCKED,DEVICE-TRACING-MISCONFIGURED'
if ($estEmulateur) { $erreursIgnorees = "EMULATOR,$erreursIgnorees" }

Write-Etape "Appareil : $modele ($env:ANDROID_SERIAL, $abi) - tache $tache"
Write-Etape "Duree : plusieurs minutes (build benchmark + 3 scenarios repetes)"
$dossierSorties = Join-Path $PROJET_DIR 'baselineprofile\build\outputs\connected_android_test_additional_output'
if (Test-Path $dossierSorties) { Remove-Item -Recurse -Force $dossierSorties }

$codeRetour = Invoke-Gradle 'TESTS_PERF' @(
    $tache,
    "-Pandroid.testInstrumentationRunnerArguments.class=$CLASSE_TESTS",
    "-Pandroid.testInstrumentationRunnerArguments.pelliculePaquet=$PAQUET_BENCHMARK",
    "-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=$erreursIgnorees",
    <# Certains appareils (ex. BV8800, Android 11) ne recoivent pas l'ordre de purge du cache de
       shaders : demarrage a froid legerement optimiste, mais mesurable #>
    "-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.dropShaderCache.enable=false"
)

$fichierJson = Get-ChildItem -Path $dossierSorties -Recurse -Filter '*benchmarkData.json' -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($null -eq $fichierJson) {
    Write-Host "[PELLICULE] Aucun resultat de benchmark trouve (voir le journal Gradle)" -ForegroundColor Red
    exit 1
}

<# ---------- Lecture des resultats ---------- #>
$donnees = Get-Content $fichierJson.FullName -Raw | ConvertFrom-Json
$resultats = @{}
foreach ($benchmark in $donnees.benchmarks) {
    foreach ($nomMetrique in $METRIQUES_SUIVIES) {
        $metrique = $benchmark.metrics.$nomMetrique
        $echantillon = $benchmark.sampledMetrics.$nomMetrique
        if ($metrique) {
            $resultats["$($benchmark.name).$nomMetrique"] = [pscustomobject]@{ Mediane = [double]$metrique.median; Min = [double]$metrique.minimum; Max = [double]$metrique.maximum; P90 = $null; P99 = $null }
        } elseif ($echantillon) {
            $resultats["$($benchmark.name).$nomMetrique"] = [pscustomobject]@{ Mediane = [double]$echantillon.P50; Min = $null; Max = $null; P90 = [double]$echantillon.P90; P99 = [double]$echantillon.P99 }
        }
    }
}

<# ---------- Comparaison avec le rapport precedent du meme appareil ---------- #>
New-Item -ItemType Directory -Force $DOSSIER_RAPPORTS | Out-Null
$prefixeAppareil = ($modele -replace '[^A-Za-z0-9]', '_')
$precedent = Get-ChildItem -Path $DOSSIER_RAPPORTS -Filter "PELLICULE_PERF_*_$prefixeAppareil.json" -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | Select-Object -First 1
$anciens = @{}
if ($precedent) {
    (Get-Content $precedent.FullName -Raw | ConvertFrom-Json).PSObject.Properties | ForEach-Object { $anciens[$_.Name] = [double]$_.Value }
}

$horodatage = Get-Date -Format 'yyyy_MM_dd_HHmmss'
$lignes = New-Object System.Collections.Generic.List[string]
$lignes.Add("Pellicule - rapport de performance du $(Get-Date -Format 'yyyy-MM-dd HH:mm')")
$lignes.Add("Appareil : $modele ($env:ANDROID_SERIAL, $abi)$(if ($estEmulateur) { ' - EMULATEUR : chiffres indicatifs' })")
$lignes.Add("Build    : benchmarkStaging ($PAQUET_BENCHMARK)")
$lignes.Add("Reference: $(if ($precedent) { $precedent.Name } else { 'aucune (premier rapport)' })")
$lignes.Add('')
$lignes.Add(('{0,-50} {1,10} {2,10} {3,10} {4,12}' -f 'Mesure (ms)', 'Mediane', 'P90/Max', 'P99', 'Evolution'))
$nbRegressions = 0
$medianes = [ordered]@{}
foreach ($cle in ($resultats.Keys | Sort-Object)) {
    $valeur = $resultats[$cle]
    $medianes[$cle] = $valeur.Mediane
    $evolution = ''
    if ($anciens.ContainsKey($cle) -and $anciens[$cle] -gt 0) {
        $ecart = ($valeur.Mediane - $anciens[$cle]) * 100.0 / $anciens[$cle]
        $evolution = '{0:+0.0;-0.0} %' -f $ecart
        if ($ecart -gt $SEUIL_REGRESSION_POURCENT) { $evolution += ' (!)'; $nbRegressions++ }
    }
    $haut = if ($null -ne $valeur.P90) { $valeur.P90 } else { $valeur.Max }
    $lignes.Add(('{0,-50} {1,10:0.0} {2,10:0.0} {3,10} {4,12}' -f $cle, $valeur.Mediane, $haut, $(if ($null -ne $valeur.P99) { '{0:0.0}' -f $valeur.P99 } else { '' }), $evolution))
}
$lignes.Add('')
$lignes.Add('frameOverrunMs : depassement du delai d''image (negatif = dans les temps, positif = saccade).')
if ($nbRegressions -gt 0) { $lignes.Add("ATTENTION : $nbRegressions mesure(s) degradee(s) de plus de $SEUIL_REGRESSION_POURCENT % par rapport a la reference.") }

$rapportTexte = Join-Path $DOSSIER_RAPPORTS "PELLICULE_PERF_$($horodatage)_$prefixeAppareil.txt"
$rapportJson  = Join-Path $DOSSIER_RAPPORTS "PELLICULE_PERF_$($horodatage)_$prefixeAppareil.json"
$lignes | Set-Content -Encoding UTF8 $rapportTexte
$medianes | ConvertTo-Json | Set-Content -Encoding UTF8 $rapportJson
Copy-Item $fichierJson.FullName (Join-Path $DOSSIER_RAPPORTS "PELLICULE_PERF_$($horodatage)_$($prefixeAppareil)_brut.json")

$lignes | Out-Host
Write-Etape "Rapport : $rapportTexte"
if ($codeRetour -ne 0) { exit $codeRetour }
if ($nbRegressions -gt 0) { exit 2 }
exit 0

<# §==========§ FIN 11_TESTS_PERF.ps1 §==========§ #>
