@echo off
setlocal
cd /d "%~dp0"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
call "%~dp0run-app.cmd" server
if errorlevel 1 exit /b 1
java -jar "%~dp0server\target\server.jar" --headless %*
exit /b %ERRORLEVEL%
