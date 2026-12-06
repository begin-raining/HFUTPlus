$ErrorActionPreference = "Stop"

$project = "E:\DSH_WorkSpace\HFUTPlus"
$jdk = "E:\DSH_WorkSpace\_toolchain\jdk\jdk-21.0.13.1+2"
$sdk = "E:\DSH_WorkSpace\_toolchain\android-sdk"
$userHome = "E:\DSH_WorkSpace\_toolchain\userhome"

$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:GRADLE_USER_HOME = "E:\DSH_WorkSpace\_toolchain\gradle-home"
$env:TEMP = "E:\DSH_WorkSpace\_toolchain\tmp"
$env:TMP = $env:TEMP

Set-Location $project

Write-Host "构建 debug APK..."
& .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --console=plain `
    "-Duser.home=$userHome"

$apk = Join-Path $project "app\build\outputs\apk\debug\app-debug.apk"
Write-Host "APK: $apk"
Get-Item $apk | Select-Object FullName, Length, LastWriteTime
