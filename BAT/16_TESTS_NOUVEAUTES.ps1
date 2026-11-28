<#
 * ============================================================
 * Fichier   : 16_TESTS_NOUVEAUTES.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Teste que la nouvelle version est declaree partout et que son texte s'affiche dans l'appli
 * Auteur    : Tyrix
 * Cree le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

<# 1. Test unitaire (sans appareil) : versionName, assets/changelog/<versionCode>.md et ChangeLog.kt concordent
   2. Test d'interface (appareil branche) : carte et ecran What's new, ecran Nouveautes Pellicule #>
$codeUnitaire = Invoke-Gradle 'TESTS_NOUVEAUTES_UNITAIRES' @(':app:testArm64-v8aNoMLDebugUnitTest', '--tests', 'fr.tyrix.pellicule.nouveautes.*')
if ($codeUnitaire -ne 0) {
    Write-Host "[PELLICULE] Test unitaire en echec : rapport app\build\reports\tests\" -ForegroundColor Red
    exit $codeUnitaire
}

$abi = Get-CibleAbi
$saveurAbi = if ($abi -eq 'x86_64') { 'X86_64' } else { 'Arm64-v8a' }
<# leaveApksInstalledAfterRun : sinon Gradle desinstalle Pellicule debug apres le test,
   et ses donnees (journaux, reglages) seraient effacees #>
$codeInterface = Invoke-Gradle 'TESTS_NOUVEAUTES_INTERFACE' @(
    ":app:connected$($saveurAbi)NoMLDebugAndroidTest",
    '-Pandroid.testInstrumentationRunnerArguments.class=fr.tyrix.pellicule.nouveautes.NouveautesAffichageTest',
    '-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true'
)
if ($codeInterface -ne 0) {
    Write-Host "[PELLICULE] Test d'interface en echec : rapport app\build\reports\androidTests\connected\" -ForegroundColor Red
    exit $codeInterface
}
Write-Host "[PELLICULE] Nouveautes : declarees partout et affichees correctement." -ForegroundColor Green
exit 0

<# §==========§ FIN 16_TESTS_NOUVEAUTES.ps1 §==========§ #>
