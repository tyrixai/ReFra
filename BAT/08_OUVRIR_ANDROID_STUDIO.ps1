<#
 * ============================================================
 * Fichier   : 08_OUVRIR_ANDROID_STUDIO.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Ouvre le projet dans Android Studio avec l'environnement de build Pellicule
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$STUDIO_EXE = 'C:\Program Files\Android\Android Studio\bin\studio64.exe'
if (-not (Test-Path $STUDIO_EXE)) {
    Write-Host "[PELLICULE] Android Studio introuvable : $STUDIO_EXE" -ForegroundColor Red
    exit 1
}

<# _COMMUN.ps1 a deja place Git Bash en tete du PATH et defini PELLICULE_BASH et ANDROID_HOME :
   Android Studio et ses builds Gradle en heritent (libs natives compilables depuis l'IDE).
   JAVA_TOOL_OPTIONS est retire : il deplacerait le dossier temporaire de l'IDE lui-meme
   dans build\jtmp, qu'un "Clean" effacerait. #>
Remove-Item Env:JAVA_TOOL_OPTIONS -ErrorAction SilentlyContinue

$processusStudio = Get-Process -Name 'studio64' -ErrorAction SilentlyContinue
if ($processusStudio) {
    Write-Host "[PELLICULE] Android Studio est deja ouvert : le projet s'ouvrira dans cette instance," -ForegroundColor Yellow
    Write-Host "            SANS l'environnement Pellicule. Pour builder les libs natives depuis l'IDE," -ForegroundColor Yellow
    Write-Host "            fermer Android Studio puis relancer ce script." -ForegroundColor Yellow
}

Write-Etape "Ouverture de $PROJET_DIR dans Android Studio"
Start-Process -FilePath $STUDIO_EXE -ArgumentList "`"$PROJET_DIR`""
exit 0

<# §==========§ FIN 08_OUVRIR_ANDROID_STUDIO.ps1 §==========§ #>
