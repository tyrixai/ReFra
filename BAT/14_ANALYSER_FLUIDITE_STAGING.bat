@echo off
REM ============================================================
REM Fichier : 14_ANALYSER_FLUIDITE_STAGING.bat - lance 14_ANALYSER_FLUIDITE.ps1 pour le build staging (Pellicule, Tyrix, 2026-11-28 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp014_ANALYSER_FLUIDITE.ps1" -Paquet fr.tyrix.pellicule.staging %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 14_ANALYSER_FLUIDITE_STAGING.bat §==========§
