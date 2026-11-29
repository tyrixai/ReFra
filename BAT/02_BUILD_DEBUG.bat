@echo off
REM ============================================================
REM Fichier : 02_BUILD_DEBUG.bat - lance 02_BUILD_DEBUG.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp002_BUILD_DEBUG.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 02_BUILD_DEBUG.bat §==========§
