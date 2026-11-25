<#
 * ============================================================
 * Fichier   : 02_BUILD_DEBUG.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Construit l'APK debug arm64 sans ML (necessite NDK + CMake) et affiche son chemin
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

<# Premier build : les libs natives (libheif, libraw...) sont telechargees et compilees, c'est long #>
$codeRetour = Invoke-Gradle 'BUILD_DEBUG' @(":app:assemble$VARIANTE")

if ($codeRetour -eq 0) {
    $apks = Get-ChildItem -Path (Join-Path $PROJET_DIR 'app\build\outputs\apk') -Recurse -Filter '*.apk' |
        Sort-Object LastWriteTime -Descending
    foreach ($apk in $apks) {
        Write-Etape "APK : $($apk.FullName)"
    }
}
exit $codeRetour

<# §==========§ FIN 02_BUILD_DEBUG.ps1 §==========§ #>
