@echo off
REM ============================================================
REM Fichier : 07_BUILD_RELEASE.bat - lance 07_BUILD_RELEASE.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp007_BUILD_RELEASE.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 07_BUILD_RELEASE.bat §==========§
