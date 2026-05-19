@echo off
setlocal

echo =====================================
echo  Building System22 for 1.21.11
echo =====================================
call .\gradlew.bat clean build
if errorlevel 1 (
    echo [ERROR] Build failed.
    goto :end
)

echo.
echo =====================================
echo  Done! Jars are in build\libs\
echo  System22-0.0.1+1.21.11.jar
echo  System22-0.0.1+1.21.11-sources.jar
echo =====================================

:end
endlocal
