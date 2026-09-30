@echo off
setlocal

for /f "tokens=2 delims==" %%a in ('findstr "^mod_version=" gradle.properties') do set MOD_VERSION=%%a
for /f "tokens=2 delims==" %%a in ('findstr "^minecraft_version=" gradle.properties') do set MC_VERSION=%%a

set JAR=%CD%\build\libs\System22-%MOD_VERSION%+%MC_VERSION%.jar
set META=%TEMP%\system22-update.json
set AUTH=%~dp0..\system22-auth

echo =====================================
echo  Publishing System22 %MOD_VERSION% to the updater
echo  Every 0.0.5+ player on %MC_VERSION% gets offered this jar
echo =====================================
echo.

set /p OK="Type yes to continue: "
if /i not "%OK%"=="yes" goto :end

call .\gradlew.bat clean build
if errorlevel 1 (
    echo [ERROR] Build failed. Aborting release.
    goto :end
)

if not exist "%JAR%" (
    echo [ERROR] Expected jar not found: %JAR%
    goto :end
)

powershell -NoProfile -Command "$f = Get-Item -LiteralPath $env:JAR; [ordered]@{version=$env:MOD_VERSION; mc=$env:MC_VERSION; size=$f.Length; sha256=(Get-FileHash -LiteralPath $f.FullName -Algorithm SHA256).Hash.ToLower()} | ConvertTo-Json -Compress | Set-Content -NoNewline -Encoding ascii -LiteralPath $env:META"
if errorlevel 1 (
    echo [ERROR] Could not write update info.
    goto :end
)

pushd "%AUTH%"
call npx wrangler kv key put update:jar --path "%JAR%" --binding INSTALLS --remote
if errorlevel 1 (
    popd
    echo [ERROR] Jar upload failed.
    goto :end
)
call npx wrangler kv key put update:meta --path "%META%" --binding INSTALLS --remote
set FAIL=%errorlevel%
popd
if not "%FAIL%"=="0" (
    echo [ERROR] Update info upload failed.
    goto :end
)

echo.
echo =====================================
echo  Published %MOD_VERSION%
type "%META%"
echo.
echo =====================================

:end
endlocal
