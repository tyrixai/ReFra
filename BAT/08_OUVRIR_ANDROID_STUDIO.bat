@echo off
REM ============================================================
REM Fichier : 08_OUVRIR_ANDROID_STUDIO.bat - lance 08_OUVRIR_ANDROID_STUDIO.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM Pas de pause en cas de succes : la fenetre se ferme une fois Android Studio lance.
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp008_OUVRIR_ANDROID_STUDIO.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
if not "%CODE_RETOUR%"=="0" (
    echo.
    echo Code retour : %CODE_RETOUR%
    pause
)
exit /b %CODE_RETOUR%
REM §==========§ FIN 08_OUVRIR_ANDROID_STUDIO.bat §==========§
