@echo off
REM ============================================================
REM Fichier : 11_TESTS_PERF.bat - lance 11_TESTS_PERF.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp011_TESTS_PERF.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 11_TESTS_PERF.bat §==========§
