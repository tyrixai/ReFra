<#
 * ============================================================
 * Fichier   : _COMMUN.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Variables et fonctions partagees par tous les scripts BAT\*.ps1
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

$ErrorActionPreference = 'Stop'

<# Chemins : le projet est le dossier parent de BAT\ #>
$PROJET_DIR   = Split-Path -Parent $PSScriptRoot
$LOGS_DIR     = Join-Path $PSScriptRoot 'LOGS'
$JTMP_DIR     = Join-Path $PROJET_DIR 'build\jtmp'
$SDK_DIR      = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$JBR_DIR      = 'C:\Program Files\Android\Android Studio\jbr'
$CMAKE_VERSION = '3.31.6'

<# Variante construite par defaut : telephone arm64, sans modeles IA embarques #>
$VARIANTE     = 'Arm64-v8aNoMLDebug'

<# Les scripts natifs (bash) lisent ANDROID_HOME ; format C:/... compris par Git Bash
   (sdk.dir de local.properties contient des \\ echappes que bash ne sait pas lire) #>
$env:ANDROID_HOME = $SDK_DIR -replace '\\', '/'

New-Item -ItemType Directory -Force $LOGS_DIR | Out-Null
New-Item -ItemType Directory -Force $JTMP_DIR | Out-Null

<# JDK d'Android Studio + contournement "Unable to establish loopback connection"
   (Java sous Windows cree un socket local dans le dossier temporaire) #>
if (Test-Path $JBR_DIR) { $env:JAVA_HOME = $JBR_DIR }
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=$JTMP_DIR -Djava.io.tmpdir=$JTMP_DIR"

<# Les taches natives lancent "bash" : il faut celui de Git for Windows, pas celui de WSL
   (C:\Windows\System32\bash.exe) qui ne comprend pas les chemins C:\...
   On place Git\bin et Git\usr\bin (tar, sha256sum, curl...) en tete du PATH. #>
$GIT_DIR = 'C:\Program Files\Git'
$commandeGit = Get-Command git.exe -ErrorAction SilentlyContinue
if ($commandeGit) {
    $candidatGit = Split-Path -Parent (Split-Path -Parent $commandeGit.Source)
    if (Test-Path (Join-Path $candidatGit 'bin\bash.exe')) { $GIT_DIR = $candidatGit }
}
if (Test-Path (Join-Path $GIT_DIR 'bin\bash.exe')) {
    $env:PATH = (Join-Path $GIT_DIR 'bin') + ';' + (Join-Path $GIT_DIR 'usr\bin') + ';' + $env:PATH
    <# Lu par app\build.gradle.kts (Java cherche System32 avant le PATH, d'ou le chemin absolu) #>
    $env:PELLICULE_BASH = Join-Path $GIT_DIR 'bin\bash.exe'
} else {
    Write-Host "[PELLICULE] ATTENTION : Git Bash introuvable, les libs natives ne compileront pas" -ForegroundColor Yellow
}

function Write-Etape([string]$message) {
    <# Affiche une etape horodatee (format YYYY-MM-DD HH:mm:ss) #>
    $horodatage = Get-Date -Format 'yyyy-MM-dd HH:mm:ss'
    Write-Host "[PELLICULE][$horodatage] $message" -ForegroundColor Cyan
}

$ADB_EXE = Join-Path $SDK_DIR 'platform-tools\adb.exe'

function Select-Appareil {
    <# Plusieurs appareils branches (telephone + emulateur) : adb exige de choisir.
       Le choix est place dans ANDROID_SERIAL, lu par adb ET par Gradle (tests connectes).
       PELLICULE_APPAREIL (numero de serie) permet un usage automatise. #>
    if (-not (Test-Path $ADB_EXE)) { return }
    $ErrorActionPreference = 'Continue'
    if (-not [string]::IsNullOrWhiteSpace($env:PELLICULE_APPAREIL)) { $env:ANDROID_SERIAL = $env:PELLICULE_APPAREIL; return }
    $series = @(& $ADB_EXE devices 2>$null | Select-Object -Skip 1 | Where-Object { $_ -match '\tdevice$' } | ForEach-Object { ($_ -split "`t")[0] })
    if ($series.Count -eq 0) { return }
    if ($series.Count -eq 1) { $env:ANDROID_SERIAL = $series[0]; return }
    Write-Host "[PELLICULE] Plusieurs appareils branches :" -ForegroundColor Cyan
    for ($index = 0; $index -lt $series.Count; $index++) {
        $modele = "$(& $ADB_EXE -s $series[$index] shell getprop ro.product.model 2>$null)".Trim()
        Write-Host ("  {0} = {1} ({2})" -f ($index + 1), $modele, $series[$index])
    }
    $saisie = Read-Host "Appareil [defaut : 1]"
    $choix = 0
    if ([int]::TryParse($saisie, [ref]$choix) -and $choix -ge 1 -and $choix -le $series.Count) {
        $env:ANDROID_SERIAL = $series[$choix - 1]
    } else {
        $env:ANDROID_SERIAL = $series[0]
    }
    Write-Etape "Appareil choisi : $env:ANDROID_SERIAL"
}

function Get-CibleAbi {
    <# ABI cible : PELLICULE_ABI si defini (usage automatise), sinon question avec
       une valeur par defaut deduite de l'appareil branche (emulateur x86_64 ou telephone arm64).
       Un APK arm64 sur emulateur x86_64 tourne en traduction binaire : tres lent. #>
    <# Toujours choisir l'appareil d'abord : sinon ANDROID_SERIAL reste vide et Gradle vise TOUS
       les appareils branches (correction 2026-11-28) #>
    Select-Appareil
    if (-not [string]::IsNullOrWhiteSpace($env:PELLICULE_ABI)) { return $env:PELLICULE_ABI }
    $abiAppareil = ''
    if (Test-Path $ADB_EXE) {
        $ErrorActionPreference = 'Continue'
        $abiAppareil = "$(& $ADB_EXE shell getprop ro.product.cpu.abi 2>$null)".Trim()
    }
    $defaut = if ($abiAppareil -eq 'x86_64') { 'x86_64' } else { 'arm64-v8a' }
    $saisie = Read-Host "Cible : 1 = telephone (arm64-v8a), 2 = emulateur (x86_64) [defaut : $defaut]"
    switch ($saisie) {
        '1' { return 'arm64-v8a' }
        '2' { return 'x86_64' }
        default { return $defaut }
    }
}

function Get-VarianteDebug([string]$abi) {
    <# Nom de variante Gradle (saveur ABI + saveur NoML + type de build) #>
    if ($abi -eq 'x86_64') { return 'X86_64NoMLDebug' }
    return 'Arm64-v8aNoMLDebug'
}

function Get-NdkVersion {
    <# Lit la version de NDK epinglee dans gradle.properties #>
    $ligne = Select-String -Path (Join-Path $PROJET_DIR 'gradle.properties') -Pattern '^refra\.ndkVersion=(.+)$'
    if ($ligne) { return $ligne.Matches[0].Groups[1].Value.Trim() }
    return $null
}

function Invoke-Gradle([string]$nomJournal, [string[]]$arguments) {
    <# Lance gradlew.bat, ecrit la sortie a l'ecran ET dans BAT\LOGS\<nom>_YYYY_MM_DD_HHmmss.txt #>
    $horodatage = Get-Date -Format 'yyyy_MM_dd_HHmmss'
    $journal = Join-Path $LOGS_DIR "$($nomJournal)_$horodatage.txt"
    Write-Etape "gradlew $($arguments -join ' ')"
    Write-Etape "Journal : $journal"
    Push-Location $PROJET_DIR
    try {
        $ErrorActionPreference = 'Continue'
        & .\gradlew.bat --console=plain @arguments 2>&1 | ForEach-Object { "$_" } | Tee-Object -FilePath $journal | Out-Host
        $codeRetour = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($codeRetour -eq 0) {
        Write-Host "[PELLICULE] OK" -ForegroundColor Green
    } else {
        Write-Host "[PELLICULE] ECHEC (code $codeRetour) - voir $journal" -ForegroundColor Red
    }
    return $codeRetour
}

<# §==========§ FIN _COMMUN.ps1 §==========§ #>
