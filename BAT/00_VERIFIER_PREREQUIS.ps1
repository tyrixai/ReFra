<#
 * ============================================================
 * Fichier   : 00_VERIFIER_PREREQUIS.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Verifie JDK, SDK, NDK, CMake, local.properties et adb avant un build
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$NB_ERREURS = 0
function Test-Prerequis([string]$libelle, [bool]$present, [string]$conseil) {
    if ($present) {
        Write-Host "  [OK]      $libelle" -ForegroundColor Green
    } else {
        Write-Host "  [MANQUE]  $libelle" -ForegroundColor Red
        Write-Host "            -> $conseil" -ForegroundColor Yellow
        $script:NB_ERREURS++
    }
}

$ndkVersion = Get-NdkVersion
Write-Etape "Verification des prerequis (projet : $PROJET_DIR)"

Test-Prerequis "JDK Android Studio ($JBR_DIR)" (Test-Path (Join-Path $JBR_DIR 'bin\java.exe')) `
    "Installer Android Studio"
Test-Prerequis "SDK Android ($SDK_DIR)" (Test-Path $SDK_DIR) `
    "Android Studio > Settings > Android SDK"
Test-Prerequis "Plateforme android-37" (Test-Path (Join-Path $SDK_DIR 'platforms\android-37*')) `
    "SDK Platforms : cocher Android API 37"
Test-Prerequis "NDK $ndkVersion" (Test-Path (Join-Path $SDK_DIR "ndk\$ndkVersion")) `
    "SDK Tools > Show Package Details > NDK (Side by side) $ndkVersion"
Test-Prerequis "CMake $CMAKE_VERSION" (Test-Path (Join-Path $SDK_DIR "cmake\$CMAKE_VERSION\bin\cmake.exe")) `
    "SDK Tools > Show Package Details > CMake $CMAKE_VERSION"
Test-Prerequis "bash (Git for Windows, pour les scripts natifs)" ($null -ne (Get-Command bash -ErrorAction SilentlyContinue)) `
    "Installer Git for Windows et mettre bash dans le PATH"
Test-Prerequis "curl (telechargement des sources natives)" ($null -ne (Get-Command curl.exe -ErrorAction SilentlyContinue)) `
    "curl.exe est fourni par Windows 10+ ; verifier le PATH"
Test-Prerequis "local.properties" (Test-Path (Join-Path $PROJET_DIR 'local.properties')) `
    "Ouvrir le projet une fois dans Android Studio, ou creer sdk.dir=... a la main"
Test-Prerequis "adb (pour installer sur le telephone)" (Test-Path (Join-Path $SDK_DIR 'platform-tools\adb.exe')) `
    "SDK Tools > Android SDK Platform-Tools"

Write-Host ""
if ($NB_ERREURS -eq 0) {
    Write-Host "[PELLICULE] Tous les prerequis sont presents." -ForegroundColor Green
} else {
    Write-Host "[PELLICULE] $NB_ERREURS prerequis manquant(s)." -ForegroundColor Red
}
exit $NB_ERREURS

<# §==========§ FIN 00_VERIFIER_PREREQUIS.ps1 §==========§ #>
