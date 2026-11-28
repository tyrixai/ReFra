<#
 * ============================================================
 * Fichier   : 04_INSTALLER_DEBUG.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Installe l'APK debug correspondant a l'ABI de l'appareil branche (adb)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 *   - 2026-11-25 v002 : choix automatique de l'APK arm64-v8a / x86_64 selon l'appareil
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

if (-not (Test-Path $ADB_EXE)) {
    Write-Host "[PELLICULE] adb introuvable : $ADB_EXE" -ForegroundColor Red
    exit 1
}

Select-Appareil
$ErrorActionPreference = 'Continue'
$abiAppareil = "$(& $ADB_EXE shell getprop ro.product.cpu.abi 2>$null)".Trim()
if ([string]::IsNullOrWhiteSpace($abiAppareil)) {
    Write-Host "[PELLICULE] Aucun appareil detecte (telephone en debogage USB ou emulateur demarre ?)" -ForegroundColor Red
    exit 1
}
$abiApk = if ($abiAppareil -eq 'x86_64') { 'x86_64' } else { 'arm64-v8a' }
$dossierApk = Join-Path $PROJET_DIR "app\build\outputs\apk\$($abiApk)NoML\debug"

$apk = Get-ChildItem -Path $dossierApk -Filter '*.apk' -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($null -eq $apk) {
    Write-Host "[PELLICULE] Aucun APK debug $abiApk : lancer d'abord 02_BUILD_DEBUG.bat (cible $abiApk)" -ForegroundColor Red
    exit 1
}

Write-Etape "Appareil : ABI $abiAppareil -> APK $abiApk"
Write-Etape "Installation de $($apk.Name) (fr.tyrix.pellicule.debug)"
<# -d : autorise un versionCode inferieur. Chaque ABI a son versionCode (x86_64 se termine par 2,
   arm64 par 4) : passer de arm64 a x86_64 sur l'emulateur serait sinon refuse comme un « retour arriere ».
   Les donnees de l'appli sont conservees. #>
& $ADB_EXE install -r -d $apk.FullName
exit $LASTEXITCODE

<# §==========§ FIN 04_INSTALLER_DEBUG.ps1 §==========§ #>
