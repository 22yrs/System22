$ErrorActionPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
Add-Type -AssemblyName System.Runtime.WindowsRuntime
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.Net.Http
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$http = New-Object System.Net.Http.HttpClient
$http.Timeout = [TimeSpan]::FromSeconds(5)
$asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1
function Await($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $t.Wait(-1) | Out-Null; $t.Result }
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [type[]]@([Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime]))
$volOk = $true
try {
    Add-Type -ErrorAction Stop -TypeDefinition @'
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Runtime.InteropServices;
public static class AppVol {
    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class Enumerator {}
    [Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceEnumerator { int EnumAudioEndpoints(); [PreserveSig] int GetDefaultAudioEndpoint(int flow, int role, out IMMDevice dev); }
    [Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDevice { [PreserveSig] int Activate(ref Guid iid, int ctx, IntPtr p, [MarshalAs(UnmanagedType.IUnknown)] out object o); }
    [Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionManager2 { int GetAudioSessionControl(); int GetSimpleAudioVolume(); [PreserveSig] int GetSessionEnumerator(out IAudioSessionEnumerator e); }
    [Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionEnumerator { [PreserveSig] int GetCount(out int n); [PreserveSig] int GetSession(int i, out IAudioSessionControl2 c); }
    [Guid("bfb7ff88-7239-4fc9-8fa2-07c950be9c6d"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionControl2 { int a(); int b(); int c(); int d(); int e(); int f(); int g(); int h(); int i(); int j(); int k(); [PreserveSig] int GetProcessId(out int pid); }
    [Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface ISimpleAudioVolume { [PreserveSig] int SetMasterVolume(float v, ref Guid ctx); [PreserveSig] int GetMasterVolume(out float v); }
    static List<ISimpleAudioVolume> Find(string name) {
        var r = new List<ISimpleAudioVolume>();
        IMMDevice dev;
        if (((IMMDeviceEnumerator)new Enumerator()).GetDefaultAudioEndpoint(0, 1, out dev) != 0) return r;
        Guid iid = typeof(IAudioSessionManager2).GUID;
        object o;
        if (dev.Activate(ref iid, 23, IntPtr.Zero, out o) != 0) return r;
        IAudioSessionEnumerator en;
        if (((IAudioSessionManager2)o).GetSessionEnumerator(out en) != 0) return r;
        int n;
        en.GetCount(out n);
        for (int i = 0; i < n; i++) {
            IAudioSessionControl2 c;
            int pid;
            if (en.GetSession(i, out c) != 0 || c.GetProcessId(out pid) != 0 || pid == 0) continue;
            try { if (string.Equals(Process.GetProcessById(pid).ProcessName, name, StringComparison.OrdinalIgnoreCase)) r.Add((ISimpleAudioVolume)c); } catch {}
        }
        return r;
    }
    public static int Get(string name) {
        foreach (var v in Find(name)) { float f; if (v.GetMasterVolume(out f) == 0) return (int)Math.Round(f * 100); }
        return -1;
    }
    public static void Set(string name, int pct) {
        Guid g = Guid.Empty;
        foreach (var v in Find(name)) v.SetMasterVolume(Math.Max(0, Math.Min(100, pct)) / 100f, ref g);
    }
}
'@
} catch { $volOk = $false }
$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
$art = $args[0]
$clock = [Diagnostics.Stopwatch]::StartNew()
$desired = $null; $pSent = 0; $pLast = -100000; $pTries = 0; $lastKey = ''; $lastOut = ''; $cover = ''; $tries = 0; $next = 0; $look = $null; $artists = ''; $vol = -1; $volNext = 0; $hold = 0
$in = New-Object System.IO.StreamReader([Console]::OpenStandardInput())
$read = $in.ReadLineAsync()
function Norm($s) { ($s -replace '\s*[\(\[-].*$', '').Trim().ToLowerInvariant() }
function Esc($s) { if ($null -eq $s) { return '' }; $s.Replace('\', '\\').Replace('"', '\"').Replace("`t", ' ').Replace("`r", '').Replace("`n", ' ') }
while ($true) {
    $s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1
    if (-not $s) { $s = $mgr.GetCurrentSession() }
    $app = if ($s) { [IO.Path]::GetFileNameWithoutExtension(($s.SourceAppUserModelId -split '!')[-1]) }
    while ($read.IsCompleted) {
        $cmd = $read.Result
        if ($null -eq $cmd) { exit }
        if ($s) {
            switch -Regex ($cmd) {
                '^toggle$' { [void]$s.TryTogglePlayPauseAsync() }
                '^play$' { $desired = 'Playing'; $pSent = -100000; $pTries = 0 }
                '^pause$' { $desired = 'Paused'; $pSent = -100000; $pTries = 0 }
                '^next$' { [void]$s.TrySkipNextAsync() }
                '^prev$' { [void]$s.TrySkipPreviousAsync() }
                '^seek (\d+)$' { [void]$s.TryChangePlaybackPositionAsync([long]$matches[1] * 10000) }
                '^vol (\d+)$' { if ($volOk) { [AppVol]::Set($app, [int]$matches[1]); $volNext = 0 } }
            }
        }
        $read = $in.ReadLineAsync()
    }
    if ($s -and $desired) {
        $since = $clock.ElapsedMilliseconds - $pLast
        if ($s.GetPlaybackInfo().PlaybackStatus.ToString() -eq $desired) { if ($since -ge 1200) { $desired = $null } }
        elseif ($clock.ElapsedMilliseconds - $pSent -ge 600) {
            if ($pTries -ge 5) { $desired = $null }
            else {
                $op = if ($desired -eq 'Playing') { $s.TryPlayAsync() } else { $s.TryPauseAsync() }
                [void](Await $op ([bool]))
                $pSent = $clock.ElapsedMilliseconds; $pLast = $pSent; $pTries++
            }
        }
    }
    if ($s) {
        $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
        $key = "$($p.Title)|$($p.Artist)|$($p.AlbumTitle)"
        if ($key -ne $lastKey) {
            $lastKey = $key; $tries = 0; $next = 0; $artists = ''; $step = 1
            $look = if ($p.Artist -and $p.Title) { $http.GetStringAsync('https://api.deezer.com/search?limit=10&q=' + [Uri]::EscapeDataString("$($p.Artist) $($p.Title)")) }
            $hold = $clock.ElapsedMilliseconds + 1500
        }
        if ($look -and $look.IsCompleted) {
            $r = if ($look.Status -eq 'RanToCompletion') { $look.Result | ConvertFrom-Json }
            $look = $null
            if ($r -and $step -eq 1) {
                $hit = $r.data | Where-Object { $_.artist.name -eq $p.Artist -and (Norm $_.title) -eq (Norm $p.Title) } | Select-Object -First 1
                if ($hit) { $step = 2; $look = $http.GetStringAsync("https://api.deezer.com/track/$($hit.id)") }
            } elseif ($r -and $r.contributors) {
                $artists = ($r.contributors | ForEach-Object { $_.name } | Select-Object -Unique) -join ', '
            }
        }
        if ($tries -lt 3 -and $clock.ElapsedMilliseconds -ge $next -and $p.Thumbnail) {
            $tries++; $next = $clock.ElapsedMilliseconds + 1500
            try {
                $rs = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
                $img = [System.Drawing.Image]::FromStream($asStream.Invoke($null, @($rs)))
                $bmp = New-Object System.Drawing.Bitmap 256, 256
                $gr = [System.Drawing.Graphics]::FromImage($bmp)
                $gr.InterpolationMode = 'HighQualityBicubic'
                $sq = [Math]::Min($img.Width, $img.Height)
                $gr.DrawImage($img, (New-Object System.Drawing.Rectangle 0, 0, 256, 256), [int](($img.Width - $sq) / 2), [int](($img.Height - $sq) / 2), $sq, $sq, 'Pixel')
                $bmp.Save($art, [System.Drawing.Imaging.ImageFormat]::Png)
                $cover = "$key#$tries"
                $gr.Dispose(); $bmp.Dispose(); $img.Dispose()
            } catch {}
        }
        if (-not $volOk) { $vol = -2 } elseif ($clock.ElapsedMilliseconds -ge $volNext) { $vol = [AppVol]::Get($app); $volNext = $clock.ElapsedMilliseconds + 1000 }
        $t = $s.GetTimelineProperties()
        $pb = $s.GetPlaybackInfo()
        $c = if ($cover.StartsWith("$key#")) { $cover } else { '' }
        $out = '{"title":"' + (Esc $p.Title) + '","artist":"' + (Esc $(if ($artists) { $artists } else { $p.Artist })) + '","playing":' + ($pb.PlaybackStatus -eq 'Playing').ToString().ToLower() +
            ',"pos":' + [long]$t.Position.TotalMilliseconds + ',"dur":' + [long]($t.EndTime - $t.StartTime).TotalMilliseconds +
            ',"at":' + $t.LastUpdatedTime.ToUnixTimeMilliseconds() + ',"vol":' + $vol + ',"cover":"' + (Esc $c) +
            '","album":"' + (Esc $p.AlbumTitle) + '","mainArtist":"' + (Esc $p.Artist) + '"}'
    } else { $out = '{}' }
    if ($out -ne $lastOut -and -not ($look -and $clock.ElapsedMilliseconds -lt $hold)) { [Console]::Out.WriteLine($out); [Console]::Out.Flush(); $lastOut = $out }
    $wait = if ($look -and -not $look.IsCompleted) { @($read, $look) } else { @($read) }
    [void][Threading.Tasks.Task]::WaitAny([Threading.Tasks.Task[]]$wait, 250)
}
