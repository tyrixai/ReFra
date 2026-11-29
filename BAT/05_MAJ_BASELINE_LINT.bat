@echo off
REM ============================================================
REM Fichier : 05_MAJ_BASELINE_LINT.bat - lance 05_MAJ_BASELINE_LINT.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp005_MAJ_BASELINE_LINT.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 05_MAJ_BASELINE_LINT.bat §==========§
