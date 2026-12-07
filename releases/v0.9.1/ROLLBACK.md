# v0.9.1 回退说明

## 当前版本

```text
v0.9.1
versionCode=12
APK: releases/v0.9.1/app-debug.apk
SHA256: 0075e22bb0e94dc4bbab67627526c8d47bbd48c70b2a3baa96efbfa343523eec
```

## 上一版

```text
v0.9.0
versionCode=11
APK: releases/v0.9.0/app-debug.apk
SHA256: 1d56060063d683b18171d3a3fe62a48e391abeee1feb3a570174517af9cd9633
```

## 更早稳定版

```text
v0.8.0
versionCode=10
APK: releases/v0.8.0/app-debug.apk
SHA256: 858fbf6093320fe7204b60553497d1aba950d18c7e1025d59bcd52562779e326
```

v0.9.x 没有修改 Room schema；新增的云运动数据是独立的 DataStore / SharedPreferences / `filesDir/yun_routes/`，回退旧版不会破坏课表、待办、账单数据库。

## 源码回退

```powershell
cd E:\DSH_WorkSpace\HFUTPlus
git checkout v0.9.0
```

## App 回退

```powershell
adb install -r releases\v0.9.0\app-debug.apk
```

## 校验

```powershell
(Get-FileHash releases\v0.9.1\app-debug.apk -Algorithm SHA256).Hash
(Get-FileHash releases\v0.9.0\app-debug.apk -Algorithm SHA256).Hash
(Get-FileHash releases\v0.8.0\app-debug.apk -Algorithm SHA256).Hash
```

## 留存规则

- `releases/v0.7.0/`、`v0.8.0/`、`v0.9.0/`、`v0.9.1/` 同时保留，不覆盖旧版。
- APK 不进入 Git；`RELEASE.md`、`SHA256.txt`、本文件进入 Git。
- 回退源码使用 Git tag；回退 App 使用对应 release 目录里的 APK。
