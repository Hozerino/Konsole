@echo off
setlocal
set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"
set "JAVA_HOME=%ROOT%\runtime\jdk"
set "RUNNER_JAR=%ROOT%\Runner\konsole_runner.jar"

if not exist "%JAVA_HOME%\bin\java.exe" (
  echo Could not find the bundled Java runtime at "%JAVA_HOME%".
  echo Re-extract the FantasyKonsoleRunner folder so runtime\jdk is present.
  pause
  exit /b 1
)
if not exist "%RUNNER_JAR%" (
  echo Could not find the Konsole runner at "%RUNNER_JAR%".
  pause
  exit /b 1
)
if "%~1"=="" (
  "%JAVA_HOME%\bin\java.exe" -jar "%RUNNER_JAR%"
  exit /b %ERRORLEVEL%
)
if /I "%~1"=="--game-dir" goto game_dir
if /I "%~1"=="--cartridge" goto cartridge
if not "%~2"=="" (
  echo Pass one cartridge path or --game-dir followed by a project folder.
  pause
  exit /b 2
)
if not exist "%~f1" (
  echo Cartridge not found: "%~f1"
  pause
  exit /b 2
)

"%JAVA_HOME%\bin\java.exe" -jar "%RUNNER_JAR%" --cartridge "%~f1"
goto report_result

:cartridge
if "%~2"=="" (
  echo Missing cartridge path after --cartridge.
  pause
  exit /b 2
)
if not "%~3"=="" (
  echo Pass exactly one cartridge path after --cartridge.
  pause
  exit /b 2
)
if not exist "%~f2" (
  echo Cartridge not found: "%~f2"
  pause
  exit /b 2
)
"%JAVA_HOME%\bin\java.exe" -jar "%RUNNER_JAR%" --cartridge "%~f2"
goto report_result

:game_dir
if "%~2"=="" (
  echo Missing project folder after --game-dir.
  pause
  exit /b 2
)
if not "%~3"=="" (
  echo Pass exactly one project folder after --game-dir.
  pause
  exit /b 2
)
if not exist "%~f2\." (
  echo Game project folder not found: "%~f2"
  pause
  exit /b 2
)
"%JAVA_HOME%\bin\java.exe" -jar "%RUNNER_JAR%" --game-dir "%~f2"

:report_result
set "EXIT_CODE=%ERRORLEVEL%"
if not "%EXIT_CODE%"=="0" pause
exit /b %EXIT_CODE%
