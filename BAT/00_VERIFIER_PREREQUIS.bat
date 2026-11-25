@echo off
REM ============================================================
REM Fichier : 00_VERIFIER_PREREQUIS.bat - lance 00_VERIFIER_PREREQUIS.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp000_VERIFIER_PREREQUIS.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 00_VERIFIER_PREREQUIS.bat §==========§
