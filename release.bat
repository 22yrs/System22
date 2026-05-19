@echo off
setlocal enabledelayedexpansion

:: Read mod_version from gradle.properties
for /f "tokens=2 delims==" %%a in ('findstr "^mod_version=" gradle.properties') do set MOD_VERSION=%%a
for /f "tokens=2 delims==" %%a in ('findstr "^minecraft_version=" gradle.properties') do set MC_VERSION=%%a

set TAG=v%MOD_VERSION%
set JAR=build\libs\System22-%MOD_VERSION%+%MC_VERSION%.jar

echo =====================================
echo  Releasing System22 %TAG%
echo  Jar: %JAR%
echo =====================================
echo.

set /p NOTES="Release notes (one line, or leave blank): "
echo.

call .\gradlew.bat clean build
if errorlevel 1 (
    echo [ERROR] Build failed. Aborting release.
    goto :end
)

if not exist "%JAR%" (
    echo [ERROR] Expected jar not found: %JAR%
    goto :end
)

if "%NOTES%"=="" (
    gh release create %TAG% "%JAR%" --title "%TAG%" --generate-notes
) else (
    gh release create %TAG% "%JAR%" --title "%TAG%" --notes "%NOTES%"
)

if errorlevel 1 (
    echo [ERROR] gh release create failed.
    goto :end
)

echo.
echo =====================================
echo  Released %TAG%
echo =====================================

:end
endlocal
