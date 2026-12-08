@echo off
setlocal
set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"
set "JAVA_HOME=%ROOT%\runtime\jdk"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "GRADLE_USER_HOME=%ROOT%\runtime\gradle"

if not exist "%JAVA_HOME%\bin\javaw.exe" (
  echo Could not find the bundled Java runtime at "%JAVA_HOME%".
  echo Re-extract the FantasyKonsole release so runtime\jdk is present.
  pause
  exit /b 1
)
if not exist "%ROOT%\FantasyKonsoleIDE.jar" (
  echo Could not find FantasyKonsoleIDE.jar next to this launcher.
  pause
  exit /b 1
)

if /I "%~1"=="--check" (
  "%JAVA_HOME%\bin\java.exe" ^
    "-Dkonsole.installDir=%ROOT%" ^
    "-Dkonsole.projectsDir=%ROOT%\Projects" ^
    "-Dkonsole.templateDir=%ROOT%\templates\fat" ^
    "-Dkonsole.liteTemplateDir=%ROOT%\templates\lite" ^
    "-Dkonsole.kotlincDir=%ROOT%\tools\kotlinc" ^
    "-Dkonsole.gradleUserHome=%GRADLE_USER_HOME%" ^
    -jar "%ROOT%\FantasyKonsoleIDE.jar" --check
  exit /b %ERRORLEVEL%
)

start "" "%JAVA_HOME%\bin\javaw.exe" ^
  "-Dkonsole.installDir=%ROOT%" ^
  "-Dkonsole.projectsDir=%ROOT%\Projects" ^
  "-Dkonsole.templateDir=%ROOT%\templates\fat" ^
  "-Dkonsole.liteTemplateDir=%ROOT%\templates\lite" ^
  "-Dkonsole.kotlincDir=%ROOT%\tools\kotlinc" ^
  "-Dkonsole.gradleUserHome=%GRADLE_USER_HOME%" ^
  -jar "%ROOT%\FantasyKonsoleIDE.jar"

endlocal
