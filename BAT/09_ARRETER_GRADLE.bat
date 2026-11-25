@echo off
REM ============================================================
REM Fichier : 09_ARRETER_GRADLE.bat - lance 09_ARRETER_GRADLE.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp009_ARRETER_GRADLE.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 09_ARRETER_GRADLE.bat §==========§
