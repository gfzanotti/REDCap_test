@echo off
setlocal

set "JAR_NAME=e_crf-2.1.X.jar"
set "SCRIPT_DIR=%~dp0"
set "JAR_PATH=%SCRIPT_DIR%\%JAR_NAME%"

rem Se il bat e' in target\file_di_servizio, il jar si trova nella cartella superiore
if not exist "%JAR_PATH%" set "JAR_PATH=%SCRIPT_DIR%\..\%JAR_NAME%"

if not exist "%JAR_PATH%" (
    echo [ERRORE] Non trovo "%JAR_PATH%".
    echo Esegui prima: mvn clean package
    pause
    exit /b 1
)

rem Cerca automaticamente una versione Java 17
set "E_CRF_JAVA="

for /d %%D in ("C:\Program Files\Java\jdk-17.*") do (
    if exist "%%~D\bin\javaw.exe" (
        set "E_CRF_JAVA=%%~D\bin\javaw.exe"
    )
)

rem Individua l'eseguibile Java
if defined E_CRF_JAVA (
    set "JAVA_EXE=%E_CRF_JAVA%"
) else if defined JAVA_HOME (
    set "JAVA_EXE=%JAVA_HOME%\bin\javaw.exe"
) else (
    set "JAVA_EXE=javaw"
)

rem Percorso JavaFX
set "JAVAFX_PATH=C:\Program Files\Java\javafx-sdk-17.0.17\lib"

if not exist "%JAVAFX_PATH%" (
    echo [ERRORE] Non trovo la directory JavaFX:
    echo "%JAVAFX_PATH%"
    pause
    exit /b 1
)

echo Avvio e_crf con: %JAVA_EXE%
echo JavaFX: %JAVAFX_PATH%
echo Jar: %JAR_PATH%

start "" "%JAVA_EXE%" ^
    --module-path "%JAVAFX_PATH%" ^
    --add-modules javafx.controls,javafx.fxml,javafx.web ^
    -jar "%JAR_PATH%"

endlocal