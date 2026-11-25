@echo off
REM ============================================================
REM Fichier : 04_INSTALLER_DEBUG.bat - lance 04_INSTALLER_DEBUG.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp004_INSTALLER_DEBUG.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 04_INSTALLER_DEBUG.bat §==========§
