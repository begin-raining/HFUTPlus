param(
    [string]$Adb = "E:\DSH_WorkSpace\_toolchain\android-sdk\platform-tools\adb.exe",
    [string]$OutDir = "E:\DSH_WorkSpace\HFUTPlus\captures"
)

$ErrorActionPreference = "Stop"
$env:TEMP = "E:\DSH_WorkSpace\_toolchain\tmp"
$env:TMP = $env:TEMP
New-Item -ItemType Directory -Force $OutDir | Out-Null

if (-not (Test-Path $Adb)) {
    throw "找不到 adb：$Adb。先安装 Android platform-tools，或修改 -Adb 参数。"
}

$devices = & $Adb devices
if ($devices -notmatch "device$") {
    throw "没有在线的 Android 设备。请连接 USB、打开 USB 调试，并在手机上允许 RSA 指纹。"
}

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$dir = Join-Path $OutDir $stamp
New-Item -ItemType Directory -Force $dir | Out-Null

Write-Host "采集到 $dir"

& $Adb exec-out screencap -p > (Join-Path $dir "screen.png")
& $Adb shell uiautomator dump /sdcard/window.xml | Out-Null
& $Adb pull /sdcard/window.xml (Join-Path $dir "window.xml") | Out-Null
& $Adb shell dumpsys activity activities > (Join-Path $dir "activities.txt")
& $Adb shell dumpsys window windows > (Join-Path $dir "windows.txt")
& $Adb shell pm list packages > (Join-Path $dir "packages.txt")
& $Adb shell getprop > (Join-Path $dir "getprop.txt")
& $Adb shell wm size > (Join-Path $dir "wm-size.txt")
& $Adb shell wm density > (Join-Path $dir "wm-density.txt")

$summary = @"
时间: $stamp
设备:
$(& $Adb devices -l | Out-String)

当前界面:
$(& $Adb shell dumpsys activity activities | Select-String -Pattern 'mResumedActivity|topResumedActivity' | Out-String)
"@
$summary | Set-Content -Path (Join-Path $dir "summary.txt") -Encoding UTF8

Write-Host "完成：screen.png / window.xml / activities.txt / packages.txt"
