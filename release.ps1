$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$props = Get-Content gradle.properties
$version = ($props | Where-Object { $_ -match '^mod_version=' }) -replace '^mod_version=', ''
$mc = ($props | Where-Object { $_ -match '^minecraft_version=' }) -replace '^minecraft_version=', ''
$jarName = "System22-$version+$mc.jar"
$auth = Join-Path $PSScriptRoot '..\system22-auth'

function Kv([string[]]$kvArgs, [string]$binding = 'INSTALLS') {
    Push-Location $auth
    try {
        $out = & npx wrangler kv @kvArgs --binding $binding --remote
        if ($LASTEXITCODE -ne 0) { throw "wrangler kv $($kvArgs[0..2] -join ' ') failed" }
        return ($out -join "`n")
    } finally { Pop-Location }
}

function KeyList([string]$raw) { $raw.Substring($raw.IndexOf('[')) | ConvertFrom-Json }

$src = Get-Content (Join-Path $auth 'src\index.js') -Raw
function SetIds([string]$name) {
    if ($src -notmatch "(?s)const $name = new Set\(\[(.*?)\]\);") { throw "$name not found in system22-auth\src\index.js" }
    [regex]::Matches($Matches[1], '"([0-9a-f]{32})"') | ForEach-Object { $_.Groups[1].Value }
}
$inCode = @(SetIds 'WHITELIST')
$revoked = @(SetIds 'REVOKED')

$wl = @{}; $blocked = @{}
foreach ($k in (KeyList (Kv @('key', 'list') 'BLACKLIST'))) {
    if ($k.name -like 'wl:*') { $wl[$k.name.Substring(3)] = $k.metadata.ign } else { $blocked[$k.name] = $true }
}
$installs = @{}
foreach ($k in (KeyList (Kv @('key', 'list', '--prefix', 'install:')))) { if ($k.metadata.uuid) { $installs[$k.metadata.uuid] = $k.metadata } }

$players = @(@($inCode) + @($wl.Keys) | Sort-Object -Unique |
    Where-Object { $_ -match '^[0-9a-f]{32}$' -and $revoked -notcontains $_ -and -not $blocked[$_] } |
    ForEach-Object {
        $ign = $installs[$_].ign
        if (-not $ign) { $ign = $wl[$_] }
        if (-not $ign) { try { $ign = (Invoke-RestMethod "https://sessionserver.mojang.com/session/minecraft/profile/$_").name } catch { } }
        [pscustomobject]@{ uuid = $_; ign = $ign; version = $installs[$_].version }
    })
if ($players.Count -eq 0) { throw 'No whitelisted players found' }

Write-Host '====================================='
Write-Host " Publishing System22 $version to the updater"
Write-Host ' One tagged jar each for:'
foreach ($p in $players) {
    $name = if ($p.ign) { $p.ign } else { $p.uuid }
    $has = if ($p.version) { "on $($p.version)" } else { 'no install yet, send them build\libs\' + $name + ' by hand' }
    Write-Host "   $name ($has)"
}
Write-Host " Players on 0.0.5+ with Minecraft $mc get offered their own jar"
Write-Host '====================================='
if ((Read-Host 'Type yes to continue') -ne 'yes') { exit 1 }

& .\gradlew.bat clean build
if ($LASTEXITCODE -ne 0) { throw 'Build failed' }

$metaFile = Join-Path $env:TEMP 'system22-update.json'
foreach ($p in $players) {
    $folder = if ($p.ign) { $p.ign } else { $p.uuid }
    & .\gradlew.bat jar "-Pfor=$($p.uuid)" "-PforName=$folder"
    if ($LASTEXITCODE -ne 0) { throw "Tagged build for $($p.ign) failed" }
    $jar = Join-Path $PSScriptRoot "build\libs\$folder\$jarName"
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

$names = [ordered]@{}
foreach ($p in $players) { if ($p.ign) { $names[$p.uuid] = $p.ign } }
$release = [ordered]@{
    version     = $version
    mc          = $mc
    tagged      = @($players | ForEach-Object { $_.uuid })
    names       = $names
    publishedAt = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
} | ConvertTo-Json -Compress
Set-Content -NoNewline -Encoding ascii -LiteralPath $metaFile -Value $release
Kv @('key', 'put', 'update:meta', '--path', $metaFile) | Out-Null

$inboxFile = Join-Path $env:TEMP 'system22-inbox.json'
$utf8 = New-Object System.Text.UTF8Encoding $false
$note = [pscustomobject][ordered]@{
    id     = "update-$version"
    text   = "&fSystem22 &b$version &fis out. Restart your game to update."
    ts     = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    update = $version
}
$inSection = $false
$noteLines = @(foreach ($l in (Get-Content -Encoding utf8 'src\main\resources\assets\system22\changelog.txt')) {
    $t = $l.Trim()
    if ($t -match '^\d+(\.\d+)+$') { $inSection = $t -eq $version; continue }
    if ($inSection -and $t -like 'Note:*') { $t }
})
$news = @(for ($i = 0; $i -lt $noteLines.Count; $i++) {
    [pscustomobject][ordered]@{
        id   = "note-$version-$i"
        text = '&eNote:&f' + $noteLines[$i].Substring(5)
        ts   = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    }
})
$ids = @($note.id) + @($news | ForEach-Object { $_.id })
$boxes = @(KeyList (Kv @('key', 'list', '--prefix', 'inbox:')) | ForEach-Object { $_.name })
foreach ($p in $players) {
    $key = "inbox:$($p.uuid)"
    $box = $null
    if ($boxes -contains $key) {
        $raw = Kv @('key', 'get', $key)
        $box = $raw.Substring($raw.IndexOf('{')) | ConvertFrom-Json
    }
    $old = @(if ($box) { $box.messages | Where-Object { $_ -and $ids -notcontains $_.id } })
    $reset = if ($box) { $box.resetName } else { $null }
    $out = [ordered]@{ messages = @(@($old) + $note + $news | Select-Object -Last 20); resetName = $reset }
    [System.IO.File]::WriteAllText($inboxFile, (ConvertTo-Json $out -Depth 5 -Compress), $utf8)
    Kv @('key', 'put', $key, '--path', $inboxFile, '--ttl', '604800') | Out-Null
}
Write-Host "Queued the update message and $($news.Count) changelog note(s) for $($players.Count) players"

Write-Host '====================================='
Write-Host " Published $version"
Write-Host " $release"
Write-Host '====================================='
