@echo off
setlocal
for /f "tokens=2 delims==" %%v in ('findstr /b minecraft_version gradle.properties') do set MCVER=%%v

echo =====================================
echo  Building System22 for %MCVER%
echo =====================================
call .\gradlew.bat clean build
if errorlevel 1 (
    echo [ERROR] Build failed.
    goto :end
)

echo.
echo =====================================
echo  Done! Jars are in build\libs\
dir /b build\libs\*.jar
echo =====================================

:end
endlocal
