@echo off
setlocal
cd /d "%~dp0"
set "REVIEW_JAVA=java"
if defined JAVA_HOME set "REVIEW_JAVA=%JAVA_HOME%\bin\java.exe"
if /i "%~1"=="client" goto client
if "%~1"=="" goto server
if /i "%~1"=="server" goto server
echo Usage: run-review.cmd server ^| client
exit /b 2

:server
if not exist "server\target\server.jar" goto build
if exist "runtime\review\server.properties" goto startServer
"%REVIEW_JAVA%" -cp "server\target\server.jar" vn.edu.studygroup.server.review.ReviewWorkspace "runtime\review"
if errorlevel 1 exit /b 1
:startServer
"%REVIEW_JAVA%" -jar "server\target\server.jar" --gui --config "runtime\review\server.properties"
exit /b %ERRORLEVEL%

:client
if not exist "client\target\client.jar" goto build
if not exist "runtime\review\server.properties" (
    echo Run run-review.cmd server first.
    exit /b 1
)
"%REVIEW_JAVA%" "-Duser.home=%CD%\runtime\review\client-home" -jar "client\target\client.jar" --config "runtime\review\client.properties"
exit /b %ERRORLEVEL%

:build
echo From the project root, run mvn -B -ntp clean package with JDK 17 or later.
exit /b 1
