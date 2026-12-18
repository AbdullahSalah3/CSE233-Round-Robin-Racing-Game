@echo off
setlocal
for %%I in ("%~dp0..") do set "PROJECT_DIR=%%~fI"
pushd "%PROJECT_DIR%" || exit /b 1
call "%PROJECT_DIR%\mvnw.cmd" -q package
if errorlevel 1 goto :failure
java -cp "%PROJECT_DIR%\target\classes" racing.app.Main %*
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%

:failure
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%