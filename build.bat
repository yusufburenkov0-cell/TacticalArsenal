@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"
echo ==========================================
echo       TACTICAL ARSENAL - СБОРКА МОДА
echo ==========================================
echo.
where java >nul 2>nul
if errorlevel 1 (
  echo ОШИБКА: Java не найдена. Установи JDK 21.
  pause
  exit /b 1
)
set "GRADLE_VERSION=8.14.3"
set "TOOLS_DIR=%~dp0.tools"
set "GRADLE_HOME=%TOOLS_DIR%\gradle-%GRADLE_VERSION%"
set "GRADLE_EXE=%GRADLE_HOME%\bin\gradle.bat"
if not exist "%GRADLE_EXE%" (
  echo Скачиваю Gradle %GRADLE_VERSION%...
  if not exist "%TOOLS_DIR%" mkdir "%TOOLS_DIR%"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%TOOLS_DIR%\gradle.zip'"
  if errorlevel 1 (
    echo Не удалось скачать Gradle. Проверь интернет.
    pause
    exit /b 1
  )
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -LiteralPath '%TOOLS_DIR%\gradle.zip' -DestinationPath '%TOOLS_DIR%' -Force"
  if errorlevel 1 (
    echo Не удалось распаковать Gradle.
    pause
    exit /b 1
  )
)
echo.
echo Собираю мод. Первый запуск может занять несколько минут...
call "%GRADLE_EXE%" --no-daemon build
if errorlevel 1 (
  echo.
  echo СБОРКА НЕ УДАЛАСЬ. Пришли мне текст ошибки или скриншот.
  pause
  exit /b 1
)
echo.
echo ГОТОВО! JAR находится в папке build\libs
explorer "%~dp0build\libs"
pause
