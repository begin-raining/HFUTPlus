# v0.8.0 回退说明

## 当前版本

```text
v0.8.0
versionCode=10
APK: releases/v0.8.0/app-debug.apk
SHA256: 858fbf6093320fe7204b60553497d1aba950d18c7e1025d59bcd52562779e326
```

## 上一版

```text
v0.7.0
versionCode=9
APK: releases/v0.7.0/app-debug.apk
SHA256: 49b278bfa9995239414578afa60c919b4c8d3b4ad657c00a386ea136d82f7aee
```

v0.8.0 没有修改 Room schema，新增的是独立的 DataStore 文件 `yun_settings` 和 Keystore 加密的 `yun_secure.xml`。回退到 v0.7.0 时旧版本会忽略这两个文件，不会破坏课表/待办/账单数据库。

## 源码回退

```powershell
cd E:\DSH_WorkSpace\HFUTPlus
git checkout v0.7.0
```

## App 回退

```powershell
adb install -r releases\v0.7.0\app-debug.apk
```

如果旧版启动异常，再清云运动新数据（会保留课表/待办/账单）：

```powershell
adb shell pm clear com.hfutplus.companion
```

注意：`pm clear` 会清空所有应用数据，包括课表/待办/账单；一般不需要。

## 校验

```powershell
(Get-FileHash releases\v0.8.0\app-debug.apk -Algorithm SHA256).Hash
(Get-FileHash releases\v0.7.0\app-debug.apk -Algorithm SHA256).Hash
```

## 留存规则

- `releases/v0.7.0/` 和 `releases/v0.8.0/` 同时保留，不覆盖旧版。
- APK 不进入 Git；`RELEASE.md`、`SHA256.txt`、本文件进入 Git。
- 回退源码使用 Git tag；回退 App 使用对应 release 目录里的 APK。
