<#
 * ============================================================
 * Fichier   : 03_LINT.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Lance l'analyse lint sur la variante debug et indique le rapport HTML
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$codeRetour = Invoke-Gradle 'LINT' @(":app:lint$VARIANTE")

$rapports = Get-ChildItem -Path (Join-Path $PROJET_DIR 'app\build\reports') -Filter 'lint-results*.html' -ErrorAction SilentlyContinue
foreach ($rapport in $rapports) {
    Write-Etape "Rapport lint : $($rapport.FullName)"
}
exit $codeRetour

<# §==========§ FIN 03_LINT.ps1 §==========§ #>
