@echo off
setlocal
set "KONSOLE_HOME=%~dp0"
set "JAVA_HOME=%KONSOLE_HOME%runtime"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "GRADLE_USER_HOME=%KONSOLE_HOME%gradle-home"
set "JAVA_OPTS=-Dkonsole.projectDir=""%KONSOLE_HOME%projects\Starter"" -Dkonsole.gradleUserHome=""%GRADLE_USER_HOME%"" -Dkonsole.offline=true"
cd /d "%KONSOLE_HOME%"
call "%KONSOLE_HOME%ide\bin\ide.bat"
