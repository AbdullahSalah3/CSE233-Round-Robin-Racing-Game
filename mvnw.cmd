@echo off
setlocal
set "PROJECT_DIR=%~dp0"
for /f "usebackq tokens=1,* delims==" %%A in (`findstr /b "distributionUrl=" "%PROJECT_DIR%.mvn\wrapper\maven-wrapper.properties"`) do set "MAVEN_URL=%%B"
if not defined MAVEN_URL (
    echo Maven distributionUrl is missing from .mvn\wrapper\maven-wrapper.properties 1>&2
    exit /b 1
)
for %%F in ("%MAVEN_URL%") do set "MAVEN_ARCHIVE=%%~nxF"
set "MAVEN_VERSION=%MAVEN_ARCHIVE:apache-maven-=%"
set "MAVEN_VERSION=%MAVEN_VERSION:-bin.zip=%"
set "MAVEN_CACHE=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%"
set "MAVEN_HOME=%MAVEN_CACHE%\apache-maven-%MAVEN_VERSION%"
if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    if not exist "%MAVEN_CACHE%" mkdir "%MAVEN_CACHE%"
    echo Downloading Maven %MAVEN_VERSION%...
    powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference = 'Stop'; Invoke-WebRequest -Uri '%MAVEN_URL%' -OutFile '%MAVEN_CACHE%\maven.zip'; Expand-Archive -LiteralPath '%MAVEN_CACHE%\maven.zip' -DestinationPath '%MAVEN_CACHE%' -Force; Remove-Item -LiteralPath '%MAVEN_CACHE%\maven.zip'"
    if errorlevel 1 exit /b 1
)
if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    echo Maven distribution was not extracted correctly. 1>&2
    exit /b 1
)
call "%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%