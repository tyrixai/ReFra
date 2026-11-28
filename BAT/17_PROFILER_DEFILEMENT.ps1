<#
 * ============================================================
 * Fichier   : 17_PROFILER_DEFILEMENT.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Profile le thread principal pendant un defilement automatique de la chronologie
 * Auteur    : Tyrix
 * Cree le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : creation
 * ============================================================
 * Utilise le profileur integre (ProfileurThreadPrincipal) : fonctionne sans Perfetto ni
 * 'am profile' (tous deux inutilisables sur GrapheneOS). L'appli doit deja etre installee
 * (04_INSTALLER_DEBUG) et avoir l'acces aux photos.
 * Exemple : 17_PROFILER_DEFILEMENT.bat -Paquet fr.tyrix.pellicule.debug -Secondes 20
#>
param([string]$Paquet = 'fr.tyrix.pellicule.debug', [int]$Secondes = 20)

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$ACTIVITE         = 'com.dot.gallery.Launcher_ReFra'
$DELAI_SECONDES   = 8
$DOSSIER_RAPPORTS = Join-Path $PSScriptRoot 'RAPPORTS_PERF'
$PAUSE_GESTE_MS   = 700

Select-Appareil
$ErrorActionPreference = 'Continue'
if ([string]::IsNullOrWhiteSpace($env:ANDROID_SERIAL)) { Write-Host "[PELLICULE] Aucun appareil detecte" -ForegroundColor Red; exit 1 }

& $ADB_EXE shell input keyevent KEYCODE_WAKEUP | Out-Null
Start-Sleep -Seconds 1
if ("$(& $ADB_EXE shell dumpsys window)" -match 'isKeyguardShowing=true') {
    Write-Host "[PELLICULE] Telephone verrouille : deverrouille-le puis relance." -ForegroundColor Yellow
    exit 3
}
$taille = "$(& $ADB_EXE shell wm size)" -replace '.*?(\d+)x(\d+).*', '$1 $2'
$largeur, $hauteur = $taille -split ' ' | ForEach-Object { [int]$_ }
$xGeste = [int]($largeur / 2); $yHaut = [int]($hauteur * 0.30); $yBas = [int]($hauteur * 0.75)

Write-Etape "Lancement de $Paquet : capture de $Secondes s apres $DELAI_SECONDES s de chargement"
& $ADB_EXE shell am force-stop $Paquet | Out-Null
& $ADB_EXE shell am start -W -n "$Paquet/$ACTIVITE" --ei pellicule_profiler_secondes $Secondes --ei pellicule_profiler_delai_secondes $DELAI_SECONDES | Out-Null
Start-Sleep -Seconds $DELAI_SECONDES
& $ADB_EXE shell dumpsys gfxinfo $Paquet reset | Out-Null

<# Allers-retours jusqu'a la fin de la capture #>
$finCapture = (Get-Date).AddSeconds($Secondes)
$versLeBas = $true
while ((Get-Date) -lt $finCapture) {
    for ($passe = 0; $passe -lt 4 -and (Get-Date) -lt $finCapture; $passe++) {
        if ($versLeBas) { & $ADB_EXE shell input swipe $xGeste $yBas $xGeste $yHaut 120 | Out-Null }
        else { & $ADB_EXE shell input swipe $xGeste $yHaut $xGeste $yBas 120 | Out-Null }
        Start-Sleep -Milliseconds $PAUSE_GESTE_MS
    }
    $versLeBas = -not $versLeBas
}
Start-Sleep -Seconds 4
$statistiques = & $ADB_EXE shell dumpsys gfxinfo $Paquet | Where-Object { $_ -match 'Total frames|Janky frames:|50th percentile|90th percentile|99th percentile|Slow UI' }

<# Recuperation : run-as si build debuggable, sinon copie du stockage externe de l'appli #>
New-Item -ItemType Directory -Force $DOSSIER_RAPPORTS | Out-Null
$nom = "$(& $ADB_EXE shell run-as $Paquet ls files/logs 2>$null | Where-Object { $_ -like 'PELLICULE_PROFIL_*' } | Sort-Object | Select-Object -Last 1)".Trim()
$local = $null
if ($nom) {
    $local = Join-Path $DOSSIER_RAPPORTS $nom
    & $ADB_EXE exec-out run-as $Paquet cat "files/logs/$nom" > $local
} else {
    $nom = "$(& $ADB_EXE shell ls /sdcard/Android/data/$Paquet/files/logs 2>$null | Where-Object { $_ -like 'PELLICULE_PROFIL_*' } | Sort-Object | Select-Object -Last 1)".Trim()
    if ($nom) { $local = Join-Path $DOSSIER_RAPPORTS $nom; & $ADB_EXE pull "/sdcard/Android/data/$Paquet/files/logs/$nom" $local | Out-Null }
}
if (-not $local) { Write-Host "[PELLICULE] Aucun profil trouve (Trace inactif ? appli fermee pendant la capture ?)" -ForegroundColor Red; exit 2 }
Add-Content -Path $local -Value "`n== STATISTIQUES D'IMAGES PENDANT LA CAPTURE (gfxinfo) =="
$statistiques | ForEach-Object { Add-Content -Path $local -Value "   $($_.Trim())" }
Get-Content $local -TotalCount 60 | Out-Host
Write-Etape "Profil : $local"
exit 0

<# §==========§ FIN 17_PROFILER_DEFILEMENT.ps1 §==========§ #>
