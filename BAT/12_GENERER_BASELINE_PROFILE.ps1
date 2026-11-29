<#
 * ============================================================
 * Fichier   : 12_GENERER_BASELINE_PROFILE.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Regenere le baseline profile (methodes precompilees a l'installation des builds release)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

<# Le profil decrit les classes et methodes du trajet demarrage -> chronologie -> visionneuse.
   Android les compile en code natif des l'installation (au lieu de les interpreter puis JIT) :
   demarrage et premiers defilements plus rapides. A relancer apres une fusion amont. #>
$CLASSE_GENERATEUR = 'com.dot.baselineprofile.BaselineProfileGenerator'
$DOSSIER_PROFIL_RELEASE = Join-Path $PROJET_DIR 'app\src\release\generated\baselineProfiles'

Select-Appareil
$ErrorActionPreference = 'Continue'
if ([string]::IsNullOrWhiteSpace($env:ANDROID_SERIAL)) {
    Write-Host "[PELLICULE] Aucun appareil detecte" -ForegroundColor Red
    exit 1
}
$abi = "$(& $ADB_EXE shell getprop ro.product.cpu.abi 2>$null)".Trim()
$saveurAbi = if ($abi -eq 'x86_64') { 'X86_64' } else { 'Arm64-v8a' }
$variante = "$($saveurAbi)NoMLRelease"
$erreursIgnorees = if ($env:ANDROID_SERIAL -like 'emulator-*') { 'EMULATOR,LOW-BATTERY,UNLOCKED' } else { 'LOW-BATTERY,UNLOCKED' }

$codeRetour = Invoke-Gradle 'BASELINE_PROFILE' @(
    ":app:generate$($variante)BaselineProfile",
    "-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=BaselineProfile",
    "-Pandroid.testInstrumentationRunnerArguments.class=$CLASSE_GENERATEUR",
    "-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=$erreursIgnorees"
)
if ($codeRetour -ne 0) { exit $codeRetour }

<# Le plugin ecrit le profil dans le source set de la variante ; on le recopie dans src/release
   pour qu'il s'applique a TOUTES les variantes release (toutes ABI, avec ou sans ML). #>
$dossierGenere = Get-ChildItem -Path (Join-Path $PROJET_DIR 'app\src') -Directory -Recurse -Filter 'baselineProfiles' |
    Where-Object { $_.FullName -like "*$($saveurAbi.ToLower())*NoMLRelease*" -or $_.FullName -like "*NoMLRelease*" } |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($null -eq $dossierGenere) {
    Write-Host "[PELLICULE] Profil genere introuvable dans app\src\*\generated\baselineProfiles" -ForegroundColor Red
    exit 1
}
New-Item -ItemType Directory -Force $DOSSIER_PROFIL_RELEASE | Out-Null
foreach ($fichier in Get-ChildItem $dossierGenere.FullName -Filter '*.txt') {
    Copy-Item $fichier.FullName (Join-Path $DOSSIER_PROFIL_RELEASE $fichier.Name) -Force
    Write-Etape "$($fichier.Name) : $((Get-Content $fichier.FullName | Measure-Object -Line).Lines) lignes -> $DOSSIER_PROFIL_RELEASE"
}
exit 0

<# §==========§ FIN 12_GENERER_BASELINE_PROFILE.ps1 §==========§ #>
