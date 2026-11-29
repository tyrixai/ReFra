@echo off
REM ============================================================
REM Fichier : 17_PROFILER_DEFILEMENT.bat - lance 17_PROFILER_DEFILEMENT.ps1 (Pellicule, Tyrix, 2026-11-28 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp017_PROFILER_DEFILEMENT.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 17_PROFILER_DEFILEMENT.bat §==========§
