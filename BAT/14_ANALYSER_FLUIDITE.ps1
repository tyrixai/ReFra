<#
 * ============================================================
 * Fichier   : 14_ANALYSER_FLUIDITE.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Recupere le journal de fluidite hors ligne du telephone et en fait un rapport par ecran
 * Auteur    : Tyrix
 * Cree le   : 2026-11-28
 * Histo     :
 *   - 2026-11-28 v001 : creation
 *   - 2026-11-28 v002 : separation avec / sans option vignettes seules
 *   - 2026-11-28 v003 : section blocages du thread principal (DetecteurGel)
 *   - 2026-11-28 v004 : option -Paquet ; build non debug lu dans Android/data (copie externe)
 * ============================================================
#>

param([string]$CheminZip = '', [string]$Paquet = 'fr.tyrix.pellicule.debug')

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

<# Utilisation :
   1. installer Pellicule debug (02 + 04), debrancher, utiliser l'appli normalement (defiler les onglets...)
   2. rebrancher, lancer ce script : il recupere files/logs/PELLICULE_FLUIDITE_*.csv et analyse.
   Lecture directe possible seulement pour un build debug (run-as) ; pour un build release,
   exporter les journaux depuis l'ecran Diagnostic et passer le zip en parametre. #>
$DOSSIER_RAPPORTS = Join-Path $PSScriptRoot 'RAPPORTS_PERF'
$horodatage       = Get-Date -Format 'yyyy_MM_dd_HHmmss'
$dossierBrut      = Join-Path $DOSSIER_RAPPORTS "FLUIDITE_HORS_LIGNE_$horodatage"
New-Item -ItemType Directory -Force $dossierBrut | Out-Null
$ErrorActionPreference = 'Continue'

<# ---------- Recuperation ---------- #>
$modele = 'inconnu'
if ($CheminZip) {
    Expand-Archive -Path $CheminZip -DestinationPath $dossierBrut -Force
} else {
    Select-Appareil
    if ([string]::IsNullOrWhiteSpace($env:ANDROID_SERIAL)) { Write-Host "[PELLICULE] Aucun appareil detecte" -ForegroundColor Red; exit 1 }
    $modele = "$(& $ADB_EXE shell getprop ro.product.model)".Trim()
    $paquet = $Paquet
    if ("$(& $ADB_EXE shell pm list packages $paquet)" -notmatch [regex]::Escape($paquet)) {
        Write-Host "[PELLICULE] $paquet absent du telephone (option -Paquet fr.tyrix.pellicule.staging pour le build staging)" -ForegroundColor Red
        exit 1
    }
    $debuggable = "$(& $ADB_EXE shell dumpsys package $paquet)" -match 'DEBUGGABLE'
    if ($debuggable) {
        <# Build debug : lecture directe du dossier prive (run-as) #>
        $fichiers = & $ADB_EXE shell run-as $paquet ls files/logs | Where-Object { $_ -like 'PELLICULE_FLUIDITE_*.csv' }
        foreach ($fichier in $fichiers) {
            $nom = "$fichier".Trim()
            <# exec-out : copie binaire exacte (UTF-8 preserve), sans conversion de fins de ligne #>
            $destination = Join-Path $dossierBrut $nom
            $processus = Start-Process -FilePath $ADB_EXE -ArgumentList @('exec-out', 'run-as', $paquet, 'cat', "files/logs/$nom") `
                -RedirectStandardOutput $destination -NoNewWindow -Wait -PassThru
            Write-Etape "Recupere : $nom ($((Get-Item $destination).Length) octets)"
        }
    } else {
        <# Build staging / release : run-as refuse ; l'appli ecrit une copie dans son dossier externe #>
        $dossierExterne = "/sdcard/Android/data/$paquet/files/logs"
        $fichiers = & $ADB_EXE shell ls $dossierExterne 2>$null | Where-Object { $_ -like 'PELLICULE_FLUIDITE_*.csv' }
        foreach ($fichier in $fichiers) {
            $nom = "$fichier".Trim()
            & $ADB_EXE pull "$dossierExterne/$nom" (Join-Path $dossierBrut $nom) | Out-Null
            Write-Etape "Recupere (copie externe) : $nom ($((Get-Item (Join-Path $dossierBrut $nom)).Length) octets)"
        }
    }
}

$csv = Get-ChildItem $dossierBrut -Filter 'PELLICULE_FLUIDITE_*.csv' -Recurse
if (-not $csv) { Write-Host "[PELLICULE] Aucun journal de fluidite (l'appli a-t-elle ete utilisee ? build debug ou mode debogage actif ?)" -ForegroundColor Red; exit 1 }
$lignes = $csv | ForEach-Object { Import-Csv -Path $_.FullName -Delimiter ';' -Encoding UTF8 }
$culture = [Globalization.CultureInfo]::InvariantCulture
function ConvertTo-Nombre($texte) { $valeur = 0.0; if ([double]::TryParse("$texte", [Globalization.NumberStyles]::Float, $culture, [ref]$valeur)) { return $valeur }; return 0.0 }

<# ---------- Analyse ---------- #>
$fenetres = $lignes | Where-Object { $_.type -eq 'FENETRE' }
$rapport = New-Object System.Collections.Generic.List[string]
$rapport.Add("Pellicule - fluidite hors ligne, rapport du $(Get-Date -Format 'yyyy-MM-dd HH:mm')")
$rapport.Add("Appareil : $modele")
$rapport.Add("Versions : " + (($lignes | Select-Object -ExpandProperty version -Unique) -join ' | '))
$rapport.Add("Periode  : $(($lignes | Select-Object -First 1).horodatage) -> $(($lignes | Select-Object -Last 1).horodatage)")
$rapport.Add("Vignettes seules : " + (($fenetres | ForEach-Object { if ($_.vignettes_seules) { $_.vignettes_seules } else { 'false' } } | Select-Object -Unique) -join ', '))
$rapport.Add("Mode leger : " + (($fenetres | Select-Object -ExpandProperty mode_leger -Unique) -join ', ') + " ; thermique : " + (($lignes | Select-Object -ExpandProperty thermique -Unique) -join ', '))
$rapport.Add('')
$rapport.Add(('{0,-28} {1,7} {2,8} {3,7} {4,7} {5,7} {6,7} {7,7}  {8}' -f 'Ecran', 'Images', 'Sacc.%', 'p50', 'p90', 'p99', 'Pire', 'Gelees', 'Cause dominante des saccades'))
<# Mesures avec l'option « vignettes seules » separees, pour comparer avec / sans lecture des photos #>
foreach ($groupe in ($fenetres | Group-Object { if ($_.vignettes_seules -eq 'true') { "$($_.ecran) [vignettes]" } else { $_.ecran } } | Sort-Object { ($_.Group | Measure-Object -Property images -Sum).Sum } -Descending)) {
    $totalImages = ($groupe.Group | ForEach-Object { ConvertTo-Nombre $_.images } | Measure-Object -Sum).Sum
    if ($totalImages -le 0) { continue }
    $totalSaccades = ($groupe.Group | ForEach-Object { ConvertTo-Nombre $_.saccadees } | Measure-Object -Sum).Sum
    <# Centiles : moyenne ponderee par le nombre d'images de chaque fenetre (approximation) #>
    $pondere = { param($colonne) ($groupe.Group | ForEach-Object { (ConvertTo-Nombre $_.$colonne) * (ConvertTo-Nombre $_.images) } | Measure-Object -Sum).Sum / $totalImages }
    $pire = ($groupe.Group | ForEach-Object { ConvertTo-Nombre $_.pire_ms } | Measure-Object -Maximum).Maximum
    $gelees = ($groupe.Group | ForEach-Object { ConvertTo-Nombre $_.gelees } | Measure-Object -Sum).Sum
    $causes = $groupe.Group | Where-Object { $_.cause -and $_.cause -ne 'aucune' } | Group-Object cause | Sort-Object Count -Descending
    $causeTexte = if ($causes) { ($causes | ForEach-Object { "$($_.Name) x$($_.Count)" }) -join ', ' } else { 'aucune saccade' }
    $rapport.Add(('{0,-28} {1,7:0} {2,8:0.0} {3,7:0.0} {4,7:0.0} {5,7:0.0} {6,7:0} {7,7:0}  {8}' -f $groupe.Name, $totalImages, ($totalSaccades * 100 / $totalImages), (& $pondere 'p50_ms'), (& $pondere 'p90_ms'), (& $pondere 'p99_ms'), $pire, $gelees, $causeTexte))
}
$rapport.Add('')
$demarrages = $lignes | Where-Object { $_.type -eq 'DEMARRAGE' } | ForEach-Object { ConvertTo-Nombre $_.duree_ms }
if ($demarrages) { $rapport.Add(('Demarrages a froid : {0} mesure(s), mediane {1:0} ms, max {2:0} ms' -f $demarrages.Count, (($demarrages | Sort-Object)[[int](($demarrages.Count - 1) / 2)]), ($demarrages | Measure-Object -Maximum).Maximum)) }
foreach ($groupe in ($lignes | Where-Object { $_.type -eq 'OUVERTURE' } | Group-Object ecran)) {
    $durees = $groupe.Group | ForEach-Object { ConvertTo-Nombre $_.duree_ms } | Sort-Object
    $rapport.Add(('Ouverture {0,-24} : {1} fois, mediane {2:0} ms, max {3:0} ms' -f $groupe.Name, $durees.Count, $durees[[int](($durees.Count - 1) / 2)], $durees[-1]))
}

<# ---------- Blocages du thread principal (DetecteurGel) ---------- #>
$blocages = @($lignes | Where-Object { $_.type -eq 'BLOCAGE' })
$rapport.Add('')
if ($blocages.Count -eq 0) {
    $rapport.Add('Blocages du thread principal : aucun releve (detecteur absent de cette version, ou aucun blocage > 200 ms).')
} else {
    $totalBloque = ($blocages | ForEach-Object { ConvertTo-Nombre $_.duree_ms } | Measure-Object -Sum).Sum
    $rapport.Add(('Blocages du thread principal (> 200 ms) : {0} blocage(s), {1:0.0} s au total. Fonctions en cause :' -f $blocages.Count, ($totalBloque / 1000)))
    $rapport.Add(('  {0,-58} {1,6} {2,9} {3,8}  {4}' -f 'Fonction de l''appli (Classe.methode:ligne)', 'Nb', 'Total ms', 'Max ms', 'Ecrans'))
    $parFonction = $blocages | Group-Object { if ($_.detail -match '^appli=(.+?) \(\d+/\d+\)') { $matches[1] } else { '?' } } |
        Sort-Object { ($_.Group | ForEach-Object { ConvertTo-Nombre $_.duree_ms } | Measure-Object -Sum).Sum } -Descending
    foreach ($groupe in ($parFonction | Select-Object -First 15)) {
        $durees = $groupe.Group | ForEach-Object { ConvertTo-Nombre $_.duree_ms }
        $ecrans = ($groupe.Group | Select-Object -ExpandProperty ecran -Unique) -join ','
        $rapport.Add(('  {0,-58} {1,6} {2,9:0} {3,8:0}  {4}' -f $groupe.Name, $groupe.Count, ($durees | Measure-Object -Sum).Sum, ($durees | Measure-Object -Maximum).Maximum, $ecrans))
    }
    $rapport.Add('  (pile complete de chaque blocage : PELLICULE_LOG_*.txt, lignes [GEL])')
}
$rapport.Add('')
$rapport.Add('Lecture : Sacc.% = images plus longues que 2 x le delai de l''ecran ; p50/p90/p99/Pire en ms ;')
$rapport.Add('Gelees = images > 700 ms. Cause : interface = calcul Compose/Kotlin (mise en page, recomposition),')
$rapport.Add('envoi_gpu = transfert des vignettes vers le GPU, gpu = rendu GPU (flou, effets).')

$fichierRapport = Join-Path $DOSSIER_RAPPORTS "PELLICULE_FLUIDITE_HORS_LIGNE_$($horodatage)_$($modele -replace '[^A-Za-z0-9]', '_').txt"
$rapport | Set-Content -Encoding UTF8 $fichierRapport
$rapport | Out-Host
Write-Etape "Rapport : $fichierRapport (journaux bruts : $dossierBrut)"
exit 0

<# §==========§ FIN 14_ANALYSER_FLUIDITE.ps1 §==========§ #>
