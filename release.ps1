$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$props = Get-Content gradle.properties
$version = ($props | Where-Object { $_ -match '^mod_version=' }) -replace '^mod_version=', ''
$mc = ($props | Where-Object { $_ -match '^minecraft_version=' }) -replace '^minecraft_version=', ''
$jarName = "System22-$version+$mc.jar"
$auth = Join-Path $PSScriptRoot '..\system22-auth'

function Kv([string[]]$kvArgs) {
    Push-Location $auth
    try {
        $out = & npx wrangler kv @kvArgs --binding INSTALLS --remote
        if ($LASTEXITCODE -ne 0) { throw "wrangler kv $($kvArgs[0..2] -join ' ') failed" }
        return ($out -join "`n")
    } finally { Pop-Location }
}

$raw = Kv @('key', 'list', '--prefix', 'install:')
$records = $raw.Substring($raw.IndexOf('[')) | ConvertFrom-Json
$players = @($records | ForEach-Object { $_.metadata } | Where-Object { $_.allowed -and $_.uuid -match '^[0-9a-f]{32}$' })
if ($players.Count -eq 0) { throw 'No whitelisted players found in the install records' }

Write-Host '====================================='
Write-Host " Publishing System22 $version to the updater"
Write-Host " One tagged jar each for: $(($players | ForEach-Object { if ($_.ign) { $_.ign } else { $_.uuid } }) -join ', ')"
Write-Host " Players on 0.0.5+ with Minecraft $mc get offered their own jar"
Write-Host '====================================='
if ((Read-Host 'Type yes to continue') -ne 'yes') { exit 1 }

& .\gradlew.bat clean build
if ($LASTEXITCODE -ne 0) { throw 'Build failed' }

$metaFile = Join-Path $env:TEMP 'system22-update.json'
foreach ($p in $players) {
    & .\gradlew.bat jar "-Pfor=$($p.uuid)"
    if ($LASTEXITCODE -ne 0) { throw "Tagged build for $($p.ign) failed" }
    $jar = Join-Path $PSScriptRoot "build\libs\$($p.uuid)\$jarName"
    if (-not (Test-Path -LiteralPath $jar)) { throw "Expected jar not found: $jar" }

    $meta = [ordered]@{
        version = $version
        mc      = $mc
        size    = (Get-Item -LiteralPath $jar).Length
        sha256  = (Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash.ToLower()
    } | ConvertTo-Json -Compress
    Set-Content -NoNewline -Encoding ascii -LiteralPath $metaFile -Value $meta

    Kv @('key', 'put', "update:jar:$($p.uuid)", '--path', $jar) | Out-Null
    Kv @('key', 'put', "update:meta:$($p.uuid)", '--path', $metaFile) | Out-Null
    Write-Host "Uploaded $($p.ign) ($($p.uuid))"
}

$release = [ordered]@{
    version     = $version
    mc          = $mc
    tagged      = @($players | ForEach-Object { $_.uuid })
    publishedAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
} | ConvertTo-Json -Compress
Set-Content -NoNewline -Encoding ascii -LiteralPath $metaFile -Value $release
Kv @('key', 'put', 'update:meta', '--path', $metaFile) | Out-Null

Write-Host '====================================='
Write-Host " Published $version"
Write-Host " $release"
Write-Host '====================================='
