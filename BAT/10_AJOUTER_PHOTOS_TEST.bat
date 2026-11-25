@echo off
REM ============================================================
REM Fichier : 10_AJOUTER_PHOTOS_TEST.bat - lance 10_AJOUTER_PHOTOS_TEST.ps1 (Pellicule, Tyrix, 2026-11-25 v001)
REM ============================================================
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp010_AJOUTER_PHOTOS_TEST.ps1" %*
set CODE_RETOUR=%ERRORLEVEL%
echo.
echo Code retour : %CODE_RETOUR%
pause
exit /b %CODE_RETOUR%
REM §==========§ FIN 10_AJOUTER_PHOTOS_TEST.bat §==========§
