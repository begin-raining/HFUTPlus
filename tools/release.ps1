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
    throw "Version must be X.Y.Z (for example 0.2.0)"
}
if (-not (Test-Path $apk)) {
    throw "APK not found: $apk. Run tools\build-debug.ps1 first."
}

$buildText = Get-Content $buildFile -Raw
$versionName = [regex]::Match($buildText, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
$versionCode = [regex]::Match($buildText, 'versionCode\s*=\s*(\d+)').Groups[1].Value
if ($versionName -ne $Version) {
    throw "build.gradle.kts versionName=$versionName does not match -Version $Version"
}

$dir = Join-Path $root "releases\v$Version"
if ((Test-Path $dir) -and -not $Force) {
    throw "Release already exists: $dir. Add -Force to overwrite."
}
New-Item -ItemType Directory -Force $dir | Out-Null

Copy-Item $apk (Join-Path $dir "app-debug.apk") -Force
$hash = (Get-FileHash (Join-Path $dir "app-debug.apk") -Algorithm SHA256).Hash.ToLower()
"$hash  app-debug.apk" | Set-Content (Join-Path $dir "SHA256.txt") -Encoding ASCII

$date = Get-Date -Format "yyyy-MM-dd"

$releaseLines = @(
    "# v$Version",
    "",
    "- Date: $date",
    "- versionName: $Version",
    "- versionCode: $versionCode",
    "- APK SHA256: $hash",
    "",
    "## Changes",
    "",
    "(Update CHANGELOG.md and describe user-visible changes here.)",
    "",
    "## Rollback",
    "",
    '```powershell',
    "git checkout v$Version",
    "adb install -r releases\v$Version\app-debug.apk",
    '```'
)
$releaseLines -join "`n" | Set-Content (Join-Path $dir "RELEASE.md") -Encoding UTF8

Write-Host "Archived: $dir"
Write-Host "SHA256: $hash"
Write-Host "Next: update CHANGELOG.md, git add/commit, then git tag v$Version"
