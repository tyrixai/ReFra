<#
 * ============================================================
 * Fichier   : 09_ARRETER_GRADLE.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Arrete les daemons Gradle (a lancer si un build reste bloque ou apres un changement de JDK)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$codeRetour = Invoke-Gradle 'ARRETER_GRADLE' @('--stop')
exit $codeRetour

<# §==========§ FIN 09_ARRETER_GRADLE.ps1 §==========§ #>
