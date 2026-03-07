@echo off
setlocal
set JAR=gamebot-1.0.jar
set TARGET_DIR=target
set DIST_DIR=distr

if exist mvnw.cmd (set "MVN=mvnw.cmd" & goto :mvn_ok)
if defined MAVEN_HOME if exist "%MAVEN_HOME%\bin\mvn.cmd" (set "MVN=%MAVEN_HOME%\bin\mvn.cmd" & goto :mvn_ok)
set MVN=mvn
where mvn >nul 2>&1
if errorlevel 1 goto :mvn_fail
:mvn_ok
goto :mvn_done
:mvn_fail
echo Maven not found. Set PATH or MAVEN_HOME. See below.
echo.
echo 1. Install Maven from https://maven.apache.org/download.cgi
echo 2. MAVEN_HOME = folder with Maven, e.g. C:\tools\maven
echo 3. Add to PATH: %%MAVEN_HOME%%\bin
exit /b 1
:mvn_done

echo Building JAR with Maven...
call "%MVN%" clean package -q -DskipTests
if errorlevel 1 (
  echo Maven build failed.
  exit /b 1
)

if not exist "%TARGET_DIR%\%JAR%" (
  echo JAR not found: %TARGET_DIR%\%JAR%
  exit /b 1
)

echo Creating exe. Wait 1-2 minutes...
where jpackage >nul 2>&1
if errorlevel 1 (
  echo jpackage not found. Add JDK bin to PATH. Run: java -jar %TARGET_DIR%\%JAR%
  exit /b 1
)

set "INPUT_DIR=%CD%\%TARGET_DIR%"
set "DEST_DIR=%CD%\%DIST_DIR%"
if exist "%DEST_DIR%" rmdir /s /q "%DEST_DIR%"
mkdir "%DEST_DIR%"
jpackage -t app-image -n GameBot -i "%INPUT_DIR%" --main-jar %JAR% --main-class Main -d "%DEST_DIR%" --app-version 1.0

if errorlevel 1 (
  echo jpackage failed. Run: java -jar %TARGET_DIR%\%JAR%
  exit /b 1
)

echo Done. Launching...
start "" "%DEST_DIR%\GameBot\GameBot.exe"
endlocal
