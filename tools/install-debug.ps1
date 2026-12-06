param(
    [string]$Adb = "E:\DSH_WorkSpace\_toolchain\android-sdk\platform-tools\adb.exe",
    [string]$Apk = "E:\DSH_WorkSpace\HFUTPlus\app\build\outputs\apk\debug\app-debug.apk"
)

$ErrorActionPreference = "Stop"
$env:TEMP = "E:\DSH_WorkSpace\_toolchain\tmp"
$env:TMP = $env:TEMP

if (-not (Test-Path $Adb)) { throw "找不到 adb: $Adb" }
if (-not (Test-Path $Apk)) { throw "找不到 APK: $Apk，先运行 tools\build-debug.ps1" }

$devices = & $Adb devices
if ($devices -notmatch "`tdevice$") {
    throw "没有在线的 Android 设备。请打开 USB 调试并在手机上允许 RSA 指纹。"
}

Write-Host "安装 $Apk"
& $Adb install -r $Apk

Write-Host "启动应用"
& $Adb shell am start -n "com.hfutplus.companion/.MainActivity"

Start-Sleep -Seconds 2
$capture = Join-Path $PSScriptRoot "..\captures"
New-Item -ItemType Directory -Force $capture | Out-Null
$shot = Join-Path $capture "launch-$(Get-Date -Format 'yyyyMMdd-HHmmss').png"
& $Adb exec-out screencap -p > $shot
Write-Host "截图: $shot"
