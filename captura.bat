@echo off
chcp 65001 >nul
cd /d "%~dp0"

:: Generar nombre unico con fecha y hora (ej: captura_20261102_105500.png)
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "Get-Date -Format 'yyyyMMdd_HHmmss'"`) do set "SELLO=%%i"
if not defined SELLO set "SELLO=%RANDOM%"
set "ARCHIVO=captura_%SELLO%.png"

echo Capturando pantalla del dispositivo USB...
adb -d exec-out screencap -p > "%ARCHIVO%"

if %errorlevel% neq 0 (
    if exist "%ARCHIVO%" del /f /q "%ARCHIVO%"
    echo [ERROR] No se pudo tomar la captura. Verifica que el dispositivo este conectado.
    pause
    exit /b %errorlevel%
)

echo Captura guardada como: %ARCHIVO%
start "" "%ARCHIVO%"
