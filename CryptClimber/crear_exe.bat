@echo off
setlocal EnableExtensions EnableDelayedExpansion
chcp 65001 >nul
cd /d "%~dp0"

echo ==========================================
echo   Generador automatico de CryptClimber.exe
echo ==========================================
echo.

set "JDK_BIN="
if defined JAVA_HOME (
    set "JH=!JAVA_HOME:"=!"
    if "!JH:~-1!"=="\" set "JH=!JH:~0,-1!"
    if exist "!JH!\bin\javac.exe" if exist "!JH!\bin\jar.exe" if exist "!JH!\bin\jpackage.exe" set "JDK_BIN=!JH!\bin"
)
if not defined JDK_BIN if exist "%USERPROFILE%\.jdks\temurin-25.0.3\bin\javac.exe" if exist "%USERPROFILE%\.jdks\temurin-25.0.3\bin\jar.exe" if exist "%USERPROFILE%\.jdks\temurin-25.0.3\bin\jpackage.exe" set "JDK_BIN=%USERPROFILE%\.jdks\temurin-25.0.3\bin"
if not defined JDK_BIN if exist "C:\Program Files\Java\jdk-24\bin\javac.exe" if exist "C:\Program Files\Java\jdk-24\bin\jar.exe" if exist "C:\Program Files\Java\jdk-24\bin\jpackage.exe" set "JDK_BIN=C:\Program Files\Java\jdk-24\bin"
if not defined JDK_BIN for /d %%d in ("C:\Program Files\Java\jdk-*") do (
    if not defined JDK_BIN if exist "%%~fd\bin\javac.exe" if exist "%%~fd\bin\jar.exe" if exist "%%~fd\bin\jpackage.exe" set "JDK_BIN=%%~fd\bin"
)
if not defined JDK_BIN for /d %%d in ("C:\Program Files\Eclipse Adoptium\jdk-*") do (
    if not defined JDK_BIN if exist "%%~fd\bin\javac.exe" if exist "%%~fd\bin\jar.exe" if exist "%%~fd\bin\jpackage.exe" set "JDK_BIN=%%~fd\bin"
)
if not defined JDK_BIN for /d %%d in ("%USERPROFILE%\.jdks\*") do (
    if not defined JDK_BIN if exist "%%~fd\bin\javac.exe" if exist "%%~fd\bin\jar.exe" if exist "%%~fd\bin\jpackage.exe" set "JDK_BIN=%%~fd\bin"
)

if defined JDK_BIN (
    set "PATH=!JDK_BIN!;!PATH!"
    echo Usando JDK: !JDK_BIN!
    echo.
)

where javac >nul 2>&1 || (
    echo [ERROR] No se encontro javac. Instala un JDK 17 o superior y anadelo al PATH.
    pause
    exit /b 1
)
where jar >nul 2>&1 || (
    echo [ERROR] No se encontro jar. Necesitas el JDK completo ^(no solo JRE^).
    pause
    exit /b 1
)
where jpackage >nul 2>&1 || (
    echo [ERROR] No se encontro jpackage. Necesitas JDK 16 o superior en el PATH.
    pause
    exit /b 1
)
if not exist "src" (
    echo [ERROR] No existe la carpeta src junto a este archivo.
    echo Pon crear_exe.bat en la raiz del proyecto ^(al lado de la carpeta src^).
    pause
    exit /b 1
)

if exist "out" rmdir /s /q "out"
if exist "dist-input" rmdir /s /q "dist-input"
if exist "dist-output" rmdir /s /q "dist-output"
if exist "dist-output" (
    echo [ERROR] No se pudo borrar dist-output. Cierra CryptClimber.exe si esta abierto.
    pause
    exit /b 1
)
mkdir "out"
mkdir "dist-input"
if exist "sources.txt" del /q "sources.txt"

echo [1/4] Buscando archivos .java y clase principal...
set "ROOT=%CD%"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"

for /r "src" %%f in (*.java) do (
    set "full=%%f"
    set "rel=!full:%ROOT%\=!"
    set "rel=!rel:\=/!"
    >>"sources.txt" echo "!rel!"
)

if not exist "sources.txt" (
    echo [ERROR] No se encontraron archivos .java dentro de src.
    goto :fail
)

set "MAIN_FILE="
for /f "delims=" %%f in ('findstr /s /m /c:"static void main(" "src\*.java"') do (
    if not defined MAIN_FILE set "MAIN_FILE=%%f"
)
if not defined MAIN_FILE (
    echo [ERROR] No se encontro ningun metodo main dentro de src.
    goto :fail
)

for %%f in ("!MAIN_FILE!") do set "CLS_NAME=%%~nf"
set "PKG_NAME="
for /f "tokens=1,2" %%a in ('findstr /r /c:"^[ ]*package " "!MAIN_FILE!"') do (
    if "%%a"=="package" if not defined PKG_NAME set "PKG_NAME=%%b"
)
if defined PKG_NAME (
    set "PKG_NAME=!PKG_NAME:;= !"
    for /f "tokens=1" %%p in ("!PKG_NAME!") do set "PKG_NAME=%%p"
    set "MAIN_CLASS=!PKG_NAME!.!CLS_NAME!"
) else (
    set "MAIN_CLASS=!CLS_NAME!"
)
echo       Clase principal: !MAIN_CLASS!

echo [2/4] Compilando codigo Java...
javac -d out @sources.txt
if errorlevel 1 (
    echo [ERROR] La compilacion fallo. Revisa los errores mostrados arriba.
    goto :fail
)

echo [3/4] Creando CryptClimber.jar...
jar --create --file "dist-input\CryptClimber.jar" --main-class "!MAIN_CLASS!" -C out .
if errorlevel 1 (
    echo [ERROR] No se pudo crear CryptClimber.jar.
    goto :fail
)

echo [4/4] Generando CryptClimber.exe...
set "ICON_OPT="
if exist "icono.ico" set "ICON_OPT=--icon icono.ico"

jpackage --type app-image --name CryptClimber --input dist-input --main-jar CryptClimber.jar --main-class "!MAIN_CLASS!" --dest dist-output !ICON_OPT!
if errorlevel 1 (
    echo [ERROR] jpackage fallo. Revisa los errores mostrados arriba.
    goto :fail
)

if exist "sources.txt" del /q "sources.txt"
echo.
echo ==========================================
echo   LISTO: dist-output\CryptClimber\CryptClimber.exe
echo ==========================================
start "" "dist-output\CryptClimber"
pause
exit /b 0

:fail
if exist "sources.txt" del /q "sources.txt"
echo.
pause
exit /b 1