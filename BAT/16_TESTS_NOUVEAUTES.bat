@echo off
REM ============================================================
REM Fichier : 16_TESTS_NOUVEAUTES.bat - lance 16_TESTS_NOUVEAUTES.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp016_TESTS_NOUVEAUTES.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 16_TESTS_NOUVEAUTES.bat §==========§
