<#
 * ============================================================
 * Fichier   : 02_BUILD_DEBUG.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Construit l'APK debug sans ML pour telephone (arm64) ou emulateur (x86_64)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 *   - 2026-11-25 v002 : choix de la cible arm64-v8a / x86_64
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$abiCible = Get-CibleAbi
$variante = Get-VarianteDebug $abiCible
Write-Etape "Cible : $abiCible (variante $variante)"

<# Premier build d'une ABI : les libs natives (libheif, libraw...) sont telechargees et compilees, c'est long #>
$codeRetour = Invoke-Gradle 'BUILD_DEBUG' @(":app:assemble$variante")

if ($codeRetour -eq 0) {
    $apk = Get-ChildItem -Path (Join-Path $PROJET_DIR "app\build\outputs\apk\$($abiCible)NoML\debug") -Filter '*.apk' -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($apk) { Write-Etape "APK : $($apk.FullName)" }
}
exit $codeRetour

<# §==========§ FIN 02_BUILD_DEBUG.ps1 §==========§ #>
