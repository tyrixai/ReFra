<#
 * ============================================================
 * Fichier   : 06_CREER_KEYSTORE.ps1
 * Projet    : Pellicule (fork de IacobIonut01/Gallery)
 * Role      : Cree (une seule fois) le keystore de signature release, HORS du depot
 * Auteur    : Tyrix
 * Cree le   : 2026-11-25
 * Histo     :
 *   - 2026-11-25 v001 : creation
 * ============================================================
#>

. (Join-Path $PSScriptRoot '_COMMUN.ps1')

<# Emplacement par defaut : %USERPROFILE%\.pellicule\pellicule-release.jks (jamais dans le projet) #>
$KEYSTORE_DEFAUT = Join-Path $env:USERPROFILE '.pellicule\pellicule-release.jks'
$ALIAS_DEFAUT    = 'pellicule'
$KEYTOOL_EXE     = Join-Path $JBR_DIR 'bin\keytool.exe'

$cheminKeystore = Read-Host "Chemin du keystore [$KEYSTORE_DEFAUT]"
if ([string]::IsNullOrWhiteSpace($cheminKeystore)) { $cheminKeystore = $KEYSTORE_DEFAUT }
$aliasCle = Read-Host "Alias de la cle [$ALIAS_DEFAUT]"
if ([string]::IsNullOrWhiteSpace($aliasCle)) { $aliasCle = $ALIAS_DEFAUT }

if (Test-Path $cheminKeystore) {
    Write-Host "[PELLICULE] Le keystore existe deja : $cheminKeystore (rien n'est ecrase)" -ForegroundColor Yellow
    exit 1
}
New-Item -ItemType Directory -Force (Split-Path -Parent $cheminKeystore) | Out-Null

Write-Etape "keytool va demander le mot de passe (2 fois). NOTE-LE en lieu sur :"
Write-Etape "sans ce keystore et son mot de passe, aucune mise a jour de l'appli installee ne sera possible."
& $KEYTOOL_EXE -genkeypair -v `
    -keystore $cheminKeystore `
    -storetype PKCS12 `
    -alias $aliasCle `
    -keyalg RSA -keysize 4096 `
    -validity 10000 `
    -dname 'CN=Tyrix, O=Pellicule'
$codeRetour = $LASTEXITCODE

if ($codeRetour -eq 0) {
    Write-Host "[PELLICULE] Keystore cree : $cheminKeystore (alias $aliasCle)" -ForegroundColor Green
    Write-Host "[PELLICULE] Sauvegarde-le hors de ce PC (cle USB, coffre-fort de mots de passe)." -ForegroundColor Green
}
exit $codeRetour

<# §==========§ FIN 06_CREER_KEYSTORE.ps1 §==========§ #>
