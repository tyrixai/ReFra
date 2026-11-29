@echo off
REM ============================================================
REM Fichier : 13_FLUIDITE_ADB.bat - lance 13_FLUIDITE_ADB.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp013_FLUIDITE_ADB.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 13_FLUIDITE_ADB.bat §==========§
