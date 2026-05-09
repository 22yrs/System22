@echo off
setlocal

echo =====================================
echo  Building System22 for 1.21.11
echo =====================================
copy /Y gradle-1.21.11.properties gradle.properties >nul
call .\gradlew.bat clean build
if errorlevel 1 (
    echo [ERROR] 1.21.11 build failed.
    goto :restore
)

:: Save both 1.21.11 jars to temp before clean wipes them
copy /Y "build\libs\System22-1.21.11-0.0.1.jar"         "%TEMP%\System22-1.21.11-0.0.1.jar"         >nul
copy /Y "build\libs\System22-1.21.11-0.0.1-sources.jar" "%TEMP%\System22-1.21.11-0.0.1-sources.jar" >nul

echo.
echo =====================================
echo  Building System22 for 1.21.10
echo =====================================
copy /Y gradle-1.21.10.properties gradle.properties >nul
call .\gradlew.bat clean build
if errorlevel 1 (
    echo [ERROR] 1.21.10 build failed.
    goto :restore
)

:: Restore both 1.21.11 jars alongside the 1.21.10 jars
copy /Y "%TEMP%\System22-1.21.11-0.0.1.jar"         "build\libs\System22-1.21.11-0.0.1.jar"         >nul
copy /Y "%TEMP%\System22-1.21.11-0.0.1-sources.jar" "build\libs\System22-1.21.11-0.0.1-sources.jar" >nul

echo.
echo =====================================
echo  Done! Jars are in build\libs\
echo  System22-1.21.11-0.0.1.jar
echo  System22-1.21.11-0.0.1-sources.jar
echo  System22-1.21.10-0.0.1.jar
echo  System22-1.21.10-0.0.1-sources.jar
echo =====================================

:restore
:: Always restore default gradle.properties to 1.21.10
copy /Y gradle-1.21.10.properties gradle.properties >nul

endlocal
