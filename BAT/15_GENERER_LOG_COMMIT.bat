@echo off
REM ============================================================
REM Fichier : 15_GENERER_LOG_COMMIT.bat - lance 15_GENERER_LOG_COMMIT.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp015_GENERER_LOG_COMMIT.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 15_GENERER_LOG_COMMIT.bat §==========§
