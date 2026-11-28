@echo off
REM ============================================================
REM Fichier : 12_GENERER_BASELINE_PROFILE.bat - lance 12_GENERER_BASELINE_PROFILE.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp012_GENERER_BASELINE_PROFILE.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 12_GENERER_BASELINE_PROFILE.bat §==========§
