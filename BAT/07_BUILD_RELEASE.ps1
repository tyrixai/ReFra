<#
 * ============================================================
 * Fichier   : 07_BUILD_RELEASE.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Construit l'APK release signe (arm64, sans ML) puis verifie la signature
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

$KEYSTORE_DEFAUT  = Join-Path $env:USERPROFILE '.pellicule\pellicule-release.jks'
$ALIAS_DEFAUT     = 'pellicule'
$VARIANTE_RELEASE = 'Arm64-v8aNoMLRelease'
$APKSIGNER_BAT    = Join-Path $SDK_DIR 'build-tools\37.0.0\apksigner.bat'

function ConvertTo-TexteClair([Security.SecureString]$secret) {
    <# Le mot de passe saisi masque n'existe en clair que dans la memoire de ce processus #>
    $pointeur = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointeur) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointeur) }
}

<# Valeurs deja presentes dans l'environnement = pas de question (usage automatise) #>
if ([string]::IsNullOrWhiteSpace($env:SIGNING_STORE_FILE)) {
    $saisie = Read-Host "Chemin du keystore [$KEYSTORE_DEFAUT]"
    $env:SIGNING_STORE_FILE = if ([string]::IsNullOrWhiteSpace($saisie)) { $KEYSTORE_DEFAUT } else { $saisie }
}
if (-not (Test-Path $env:SIGNING_STORE_FILE)) {
    Write-Host "[PELLICULE] Keystore introuvable : $env:SIGNING_STORE_FILE (lancer 06_CREER_KEYSTORE.bat)" -ForegroundColor Red
    exit 1
}
if ([string]::IsNullOrWhiteSpace($env:SIGNING_KEY_ALIAS)) {
    $saisie = Read-Host "Alias de la cle [$ALIAS_DEFAUT]"
    $env:SIGNING_KEY_ALIAS = if ([string]::IsNullOrWhiteSpace($saisie)) { $ALIAS_DEFAUT } else { $saisie }
}
if ([string]::IsNullOrWhiteSpace($env:SIGNING_STORE_PASSWORD)) {
    $env:SIGNING_STORE_PASSWORD = ConvertTo-TexteClair (Read-Host "Mot de passe du keystore" -AsSecureString)
}
if ([string]::IsNullOrWhiteSpace($env:SIGNING_KEY_PASSWORD)) {
    <# Keystore PKCS12 : le mot de passe de la cle est le meme que celui du keystore #>
    $env:SIGNING_KEY_PASSWORD = $env:SIGNING_STORE_PASSWORD
}

try {
    $codeRetour = Invoke-Gradle 'BUILD_RELEASE' @(":app:assemble$VARIANTE_RELEASE")
} finally {
    <# Les mots de passe ne survivent pas au script #>
    Remove-Item Env:SIGNING_STORE_PASSWORD, Env:SIGNING_KEY_PASSWORD -ErrorAction SilentlyContinue
}

if ($codeRetour -eq 0) {
    $apk = Get-ChildItem -Path (Join-Path $PROJET_DIR 'app\build\outputs\apk\arm64-v8aNoML\release') -Filter '*.apk' |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($apk) {
        Write-Etape "APK release : $($apk.FullName)"
        Write-Etape "Verification de la signature :"
        <# JAVA_TOOL_OPTIONS fait ecrire a Java un message sur stderr, que PowerShell 5.1
           prend pour une erreur : on le retire et on lit stderr comme du texte ordinaire #>
        Remove-Item Env:JAVA_TOOL_OPTIONS -ErrorAction SilentlyContinue
        $ErrorActionPreference = 'Continue'
        & $APKSIGNER_BAT verify --verbose --print-certs $apk.FullName 2>&1 |
            ForEach-Object { "$_" } |
            Where-Object { $_ -match 'Verifies|DOES NOT VERIFY|ERROR|scheme v2|scheme v3\)|DN:|SHA-256 digest' } |
            Out-Host
        if ($LASTEXITCODE -ne 0) { $codeRetour = $LASTEXITCODE }
    }
}
exit $codeRetour

<# §==========§ FIN 07_BUILD_RELEASE.ps1 §==========§ #>
