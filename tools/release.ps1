param(
    [Parameter(Mandatory = $true)]
    [string]$Version,
    [switch]$Force
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
$buildFile = Join-Path $root "app\build.gradle.kts"

if ($Version -notmatch '^\d+\.\d+\.\d+$') {
    throw "Version 必须是 X.Y.Z，例如 0.2.0"
}
if (-not (Test-Path $apk)) {
    throw "找不到 APK：$apk，先运行 tools\build-debug.ps1"
}

$buildText = Get-Content $buildFile -Raw
$versionName = [regex]::Match($buildText, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
$versionCode = [regex]::Match($buildText, 'versionCode\s*=\s*(\d+)').Groups[1].Value
if ($versionName -ne $Version) {
    throw "build.gradle.kts 的 versionName=$versionName，与 -Version $Version 不一致"
}

$dir = Join-Path $root "releases\v$Version"
if ((Test-Path $dir) -and -not $Force) {
    throw "归档已存在：$dir；确认要覆盖时加 -Force"
}
New-Item -ItemType Directory -Force $dir | Out-Null

Copy-Item $apk (Join-Path $dir "app-debug.apk") -Force
$hash = (Get-FileHash (Join-Path $dir "app-debug.apk") -Algorithm SHA256).Hash.ToLower()
"$hash  app-debug.apk" | Set-Content (Join-Path $dir "SHA256.txt") -Encoding ASCII

$commit = "unknown"
try { $commit = (git -C $root rev-parse --short HEAD 2>$null) } catch { }
$date = Get-Date -Format "yyyy-MM-dd"

@"
# v$Version

- 日期：$date
- 版本名：$Version
- versionCode：$versionCode
- Git commit：$commit
- APK SHA256：``$hash``

## 内容

（请补充本版本的用户可见变化；同时更新 CHANGELOG.md）

## 回退

``````powershell
git checkout v$Version
adb install -r releases\v$Version\app-debug.apk
``````
"@ | Set-Content (Join-Path $dir "RELEASE.md") -Encoding UTF8

Write-Host "已归档：$dir"
Write-Host "SHA256：$hash"
Write-Host "下一步：更新 CHANGELOG.md，git add/commit，然后 git tag v$Version"
