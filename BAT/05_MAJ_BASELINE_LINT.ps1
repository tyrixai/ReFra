<#
 * ============================================================
 * Fichier   : 05_MAJ_BASELINE_LINT.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Regenere app\lint-baseline.xml (fige la dette lint de l'amont ; a relancer apres un merge amont)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$codeRetour = Invoke-Gradle 'MAJ_BASELINE_LINT' @(":app:updateLintBaseline$VARIANTE")
exit $codeRetour

<# §==========§ FIN 05_MAJ_BASELINE_LINT.ps1 §==========§ #>
