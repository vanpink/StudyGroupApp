@echo off
setlocal
cd /d "%~dp0"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
call "%~dp0run-app.cmd" client
if errorlevel 1 exit /b 1
java -jar "%~dp0client\target\client.jar" %*
exit /b %ERRORLEVEL%
