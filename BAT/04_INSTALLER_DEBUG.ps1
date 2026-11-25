<#
 * ============================================================
 * Fichier   : 04_INSTALLER_DEBUG.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Installe le dernier APK debug construit sur le telephone branche (adb)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$ADB_EXE = Join-Path $SDK_DIR 'platform-tools\adb.exe'
if (-not (Test-Path $ADB_EXE)) {
    Write-Host "[PELLICULE] adb introuvable : $ADB_EXE" -ForegroundColor Red
    exit 1
}

$apk = Get-ChildItem -Path (Join-Path $PROJET_DIR 'app\build\outputs\apk') -Recurse -Filter '*debug*.apk' -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($null -eq $apk) {
    Write-Host "[PELLICULE] Aucun APK debug : lancer d'abord 02_BUILD_DEBUG.bat" -ForegroundColor Red
    exit 1
}

Write-Etape "Appareils connectes :"
& $ADB_EXE devices
Write-Etape "Installation de $($apk.Name) (fr.tyrix.pellicule.debug)"
& $ADB_EXE install -r $apk.FullName
exit $LASTEXITCODE

<# §==========§ FIN 04_INSTALLER_DEBUG.ps1 §==========§ #>
