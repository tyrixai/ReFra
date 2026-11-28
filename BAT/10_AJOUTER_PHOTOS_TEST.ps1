<#
 * ============================================================
 * Fichier   : 10_AJOUTER_PHOTOS_TEST.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Genere 50 photos JPEG de test (4 albums, dates etalees) et les pousse sur l'appareil
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')
Add-Type -AssemblyName System.Drawing

$NB_PHOTOS        = 50
$DOSSIER_LOCAL    = Join-Path $PSScriptRoot 'PHOTOS_TEST'
$DOSSIER_APPAREIL = '/sdcard/Pictures/Pellicule_Test'
$ALBUMS           = @('Vacances', 'Famille', 'Captures', 'Divers')
<# Formats varies : paysage, portrait, panorama, tres grande photo (charge de decodage) #>
$FORMATS          = @(@(4000, 3000), @(3000, 4000), @(1920, 1080), @(1080, 1920), @(6000, 2000), @(6000, 4000))
$TAG_EXIF_DATE_ORIGINE = 0x9003
$TAG_EXIF_DATE_NUMERISATION = 0x9004
$TYPE_EXIF_ASCII  = 2
$QUALITE_JPEG     = 85

if (-not (Test-Path $ADB_EXE)) { Write-Host "[PELLICULE] adb introuvable" -ForegroundColor Red; exit 1 }

function New-ProprieteExifDate([int]$identifiant, [datetime]$date) {
    <# PropertyItem n'a pas de constructeur public : on cree une instance vide puis on la remplit #>
    $propriete = [System.Runtime.Serialization.FormatterServices]::GetUninitializedObject([System.Drawing.Imaging.PropertyItem])
    $octets = [System.Text.Encoding]::ASCII.GetBytes($date.ToString('yyyy:MM:dd HH:mm:ss') + [char]0)
    $propriete.Id = $identifiant
    $propriete.Type = $TYPE_EXIF_ASCII
    $propriete.Len = $octets.Length
    $propriete.Value = $octets
    return $propriete
}

<# Encodeur JPEG avec qualite explicite #>
$encodeurJpeg = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object { $_.MimeType -eq 'image/jpeg' }
$parametresJpeg = New-Object System.Drawing.Imaging.EncoderParameters 1
$parametresJpeg.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter ([System.Drawing.Imaging.Encoder]::Quality, [long]$QUALITE_JPEG)

if (Test-Path $DOSSIER_LOCAL) { Remove-Item -Recurse -Force $DOSSIER_LOCAL }
Write-Etape "Generation de $NB_PHOTOS photos dans $DOSSIER_LOCAL"
$dateDepart = (Get-Date).Date.AddDays(-400)
$aleatoire = New-Object System.Random 2026

for ($numero = 1; $numero -le $NB_PHOTOS; $numero++) {
    $album = $ALBUMS[($numero - 1) % $ALBUMS.Count]
    $format = $FORMATS[($numero - 1) % $FORMATS.Count]
    $largeur = $format[0]; $hauteur = $format[1]
    <# Dates etalees sur ~13 mois, avec plusieurs photos certains jours #>
    $datePrise = $dateDepart.AddDays([math]::Floor(($numero - 1) * 8)).AddHours(9 + $aleatoire.Next(0, 10)).AddMinutes($aleatoire.Next(0, 60))
    $teinte = (($numero * 37) % 360)

    $image = New-Object System.Drawing.Bitmap $largeur, $hauteur
    $dessin = [System.Drawing.Graphics]::FromImage($image)
    $dessin.SmoothingMode = 'AntiAlias'
    $couleurA = [System.Drawing.Color]::FromArgb(255, [int](128 + 127 * [math]::Sin($teinte * [math]::PI / 180)), [int](128 + 127 * [math]::Sin(($teinte + 120) * [math]::PI / 180)), [int](128 + 127 * [math]::Sin(($teinte + 240) * [math]::PI / 180)))
    $couleurB = [System.Drawing.Color]::FromArgb(255, [int]($couleurA.B / 2), [int]($couleurA.R / 2), [int]($couleurA.G / 2))
    $rectangle = New-Object System.Drawing.Rectangle 0, 0, $largeur, $hauteur
    $degrade = New-Object System.Drawing.Drawing2D.LinearGradientBrush $rectangle, $couleurA, $couleurB, ([single]($numero * 17 % 360))
    $dessin.FillRectangle($degrade, $rectangle)

    <# Formes aleatoires : donnent du detail a decoder et a afficher #>
    for ($forme = 0; $forme -lt 25; $forme++) {
        $pinceau = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(90, $aleatoire.Next(256), $aleatoire.Next(256), $aleatoire.Next(256)))
        $taille = $aleatoire.Next([int]($largeur / 20), [int]($largeur / 4))
        $dessin.FillEllipse($pinceau, $aleatoire.Next($largeur), $aleatoire.Next($hauteur), $taille, $taille)
        $pinceau.Dispose()
    }

    $police = New-Object System.Drawing.Font 'Segoe UI', ([single]($hauteur / 9)), ([System.Drawing.FontStyle]::Bold)
    $policeDate = New-Object System.Drawing.Font 'Segoe UI', ([single]($hauteur / 22))
    $blanc = [System.Drawing.Brushes]::White
    $dessin.DrawString(('{0:000}' -f $numero), $police, $blanc, [single]($largeur * 0.06), [single]($hauteur * 0.55))
    $dessin.DrawString("Pellicule test - $album - $($datePrise.ToString('yyyy-MM-dd HH:mm'))", $policeDate, $blanc, [single]($largeur * 0.06), [single]($hauteur * 0.82))
    $dessin.Dispose(); $degrade.Dispose(); $police.Dispose(); $policeDate.Dispose()

    $image.SetPropertyItem((New-ProprieteExifDate $TAG_EXIF_DATE_ORIGINE $datePrise))
    $image.SetPropertyItem((New-ProprieteExifDate $TAG_EXIF_DATE_NUMERISATION $datePrise))

    $dossierAlbum = Join-Path $DOSSIER_LOCAL $album
    New-Item -ItemType Directory -Force $dossierAlbum | Out-Null
    $nomFichier = "PELLICULE_TEST_{0:000}_{1}.jpg" -f $numero, $datePrise.ToString('yyyy_MM_dd')
    $cheminFichier = Join-Path $dossierAlbum $nomFichier
    $image.Save($cheminFichier, $encodeurJpeg, $parametresJpeg)
    $image.Dispose()
    (Get-Item $cheminFichier).LastWriteTime = $datePrise
    if ($numero % 10 -eq 0) { Write-Etape "$numero / $NB_PHOTOS" }
}

Select-Appareil
$ErrorActionPreference = 'Continue'
$abiAppareil = "$(& $ADB_EXE shell getprop ro.product.cpu.abi 2>$null)".Trim()
if ([string]::IsNullOrWhiteSpace($abiAppareil)) {
    Write-Host "[PELLICULE] Photos generees, mais aucun appareil detecte : relancer avec l'emulateur demarre." -ForegroundColor Yellow
    exit 1
}

Write-Etape "Envoi vers $DOSSIER_APPAREIL (anciennes photos de test remplacees)"
& $ADB_EXE shell rm -rf $DOSSIER_APPAREIL | Out-Null
& $ADB_EXE shell mkdir -p $DOSSIER_APPAREIL | Out-Null
foreach ($album in $ALBUMS) {
    & $ADB_EXE push (Join-Path $DOSSIER_LOCAL $album) "$DOSSIER_APPAREIL/" | Out-Null
}

Write-Etape "Indexation MediaStore"
$fichiersAppareil = & $ADB_EXE shell "find $DOSSIER_APPAREIL -name '*.jpg'"
foreach ($fichier in $fichiersAppareil) {
    $fichier = "$fichier".Trim()
    if ($fichier) {
        & $ADB_EXE shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file://$fichier" | Out-Null
    }
}
Start-Sleep -Seconds 3
<# Pas de clause --where : les guillemets imbriques passent mal de PowerShell 5.1 a adb ; on filtre ici #>
$nbIndexees = (& $ADB_EXE shell content query --uri content://media/external/images/media --projection relative_path |
    Select-String 'Pellicule_Test').Count
Write-Etape "Photos de test indexees par MediaStore : $nbIndexees / $NB_PHOTOS"
if ($nbIndexees -lt $NB_PHOTOS) {
    Write-Host "[PELLICULE] Indexation incomplete : patienter quelques secondes ou redemarrer l'emulateur, puis relancer Pellicule." -ForegroundColor Yellow
}
exit 0

<# §==========§ FIN 10_AJOUTER_PHOTOS_TEST.ps1 §==========§ #>
