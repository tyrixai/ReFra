<#
 * ============================================================
 * Fichier   : 15_GENERER_LOG_COMMIT.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Regenere LOG_COMMIT.md (historique des commits Pellicule depuis la base amont 5.2.2)
 * Auteur    : Tyrix
 * Cree le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$TAG_BASE_AMONT = '5.2.2'
$FICHIER_SORTIE = Join-Path $PROJET_DIR 'LOG_COMMIT.md'

<# git ecrit en UTF-8 : on le lit en UTF-8 (sinon les accents des messages sont abimes) #>
[Console]::OutputEncoding = [Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'
Push-Location $PROJET_DIR
try {
    $gradle = Get-Content (Join-Path $PROJET_DIR 'app\build.gradle.kts') -Raw
    $versionName = [regex]::Match($gradle, 'versionName = "([^"]+)"').Groups[1].Value
    $versionCode = [regex]::Match($gradle, 'versionCode = (\d+)').Groups[1].Value
    $commits = & git log "$TAG_BASE_AMONT..HEAD" --no-merges --date=short --format='%cd|%h|%s'
    $nonCommites = (& git status --porcelain --untracked-files=no | Measure-Object).Count
} finally {
    Pop-Location
}

$lignes = New-Object System.Collections.Generic.List[string]
$lignes.Add('# Pellicule - LOG_COMMIT')
$lignes.Add('')
$lignes.Add("Version courante : **$versionName** (versionCode $versionCode) - base amont Gallery $TAG_BASE_AMONT")
$lignes.Add("Genere le $(Get-Date -Format 'yyyy-MM-dd HH:mm') par ``BAT\15_GENERER_LOG_COMMIT.bat`` - ne pas modifier a la main.")
if ($nonCommites -gt 0) { $lignes.Add("Attention : $nonCommites fichier(s) modifie(s) non encore commite(s) au moment de la generation.") }
$lignes.Add('')
$lignes.Add('Le hash court (colonne Commit) est celui affiche dans l''application (Nouveautes Pellicule, Diagnostic) et ecrit dans les journaux.')
$lignes.Add('')
$jourCourant = ''
foreach ($commit in $commits) {
    $date, $hash, $message = "$commit" -split '\|', 3
    if ($date -ne $jourCourant) {
        $lignes.Add('')
        $lignes.Add("## $date")
        $lignes.Add('')
        $lignes.Add('| Commit | Message |')
        $lignes.Add('|---|---|')
        $jourCourant = $date
    }
    $messageCourt = ($message -replace '^\[PELLICULE\] \d{4}-\d{2}-\d{2} - ', '') -replace '\|', '/'
    $lignes.Add("| ``$hash`` | $messageCourt |")
}

[IO.File]::WriteAllLines($FICHIER_SORTIE, $lignes, (New-Object Text.UTF8Encoding $false))
Write-Etape "LOG_COMMIT.md : $(@($commits).Count) commit(s) depuis $TAG_BASE_AMONT -> $FICHIER_SORTIE"
exit 0

<# §==========§ FIN 15_GENERER_LOG_COMMIT.ps1 §==========§ #>
