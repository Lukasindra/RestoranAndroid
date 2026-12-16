@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0setup-gradle.ps1"
if errorlevel 1 echo Setup gagal. Periksa README, Java, dan koneksi internet.
pause
