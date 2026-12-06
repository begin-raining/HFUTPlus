$ErrorActionPreference = "Continue"

$jdk = "E:\DSH_WorkSpace\_toolchain\jdk\jdk-21.0.13.1+2"
$sdk = "E:\DSH_WorkSpace\_toolchain\android-sdk"
$adb = Join-Path $sdk "platform-tools\adb.exe"

$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:GRADLE_USER_HOME = "E:\DSH_WorkSpace\_toolchain\gradle-home"
$env:TEMP = "E:\DSH_WorkSpace\_toolchain\tmp"
$env:TMP = $env:TEMP
$env:Path = "$jdk\bin;$env:Path"

Write-Host "== Java =="
if (Test-Path "$jdk\bin\java.exe") { & "$jdk\bin\java.exe" -version 2>&1 } else { Write-Host "缺少 JDK 21: $jdk" }

Write-Host "`n== Android SDK =="
Write-Host "SDK: $sdk"
Get-ChildItem "$sdk\platforms" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name
Get-ChildItem "$sdk\build-tools" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Name

Write-Host "`n== ADB =="
if (Test-Path $adb) {
    & $adb version
    & $adb devices -l
} else {
    Write-Host "缺少 adb: $adb"
}

Write-Host "`n== Project =="
Write-Host "工作目录: E:\DSH_WorkSpace\HFUTPlus"
Write-Host "构建: .\gradlew.bat :app:assembleDebug"
