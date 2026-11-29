@echo off
REM ============================================================
REM Fichier : 06_CREER_KEYSTORE.bat - lance 06_CREER_KEYSTORE.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp006_CREER_KEYSTORE.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 06_CREER_KEYSTORE.bat §==========§
