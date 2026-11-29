<#
 * ============================================================
 * Fichier   : 01_COMPILER_KOTLIN.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Compile uniquement le code Kotlin (rapide, sans NDK) pour detecter les erreurs
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$codeRetour = Invoke-Gradle 'COMPILER_KOTLIN' @(":app:compile$($VARIANTE)Kotlin")
exit $codeRetour

<# §==========§ FIN 01_COMPILER_KOTLIN.ps1 §==========§ #>
