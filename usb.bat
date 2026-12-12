@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo [1/3] Verificando conexion USB...
adb -d get-state >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] No se detecto ningun dispositivo por USB o requiere autorizacion.
    pause
    exit /b %errorlevel%
)

echo [2/3] Compilando APK (Debug)...
call gradlew assembleDebug
if %errorlevel% neq 0 (
    echo [ERROR] Fallo la compilacion de Gradle.
    pause
    exit /b %errorlevel%
)

echo [3/3] Instalando en dispositivo USB...
adb -d install -r app\build\outputs\apk\debug\app-debug.apk
if %errorlevel% neq 0 (
    echo [ERROR] Fallo al instalar en el dispositivo.
    pause
    exit /b %errorlevel%
)

echo.
echo ========================================
echo Listo! Aplicacion compilada e instalada por USB.
echo ========================================
pause
