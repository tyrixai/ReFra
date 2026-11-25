@echo off
REM ============================================================
REM Fichier : 01_COMPILER_KOTLIN.bat - lance 01_COMPILER_KOTLIN.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp001_COMPILER_KOTLIN.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 01_COMPILER_KOTLIN.bat §==========§
