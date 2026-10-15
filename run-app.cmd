@echo off
setlocal
cd /d "%~dp0"
if /i "%~1"=="server" goto valid
if /i "%~1"=="client" goto valid
echo Usage: run-app.cmd server^|client
exit /b 1
:valid
set "APP_MODULE=%~1"
if defined JAVA_HOME (
    if not exist "%JAVA_HOME%\bin\java.exe" (
        echo JAVA_HOME must point to a JDK 17 or newer.
        exit /b 1
    )
    set "PATH=%JAVA_HOME%\bin;%PATH%"
)
where java >nul 2>nul
if errorlevel 1 (
    echo Install JDK 17+ and set JAVA_HOME or PATH.
    exit /b 1
)
where mvn >nul 2>nul
if errorlevel 1 (
    echo Maven was not found in PATH.
    exit /b 1
)
rem Reuse packaged jars so opening another client never rewrites a running server.jar.
rem Build the complete reactor on first run: client integration tests depend on server at test scope.
if exist "%~dp0server\target\server.jar" if exist "%~dp0client\target\client.jar" exit /b 0
echo Building application jars. After source changes, stop the apps and run mvn clean package.
call mvn -q package -DskipTests
if errorlevel 1 exit /b 1
exit /b 0
