# v0.13.0

- Date: 2026-12-28
- versionName: 0.13.0
- versionCode: 17
- APK SHA256: ee203b29f740d456d0a28e0fcb5703074b96ba00723ea86453f2c845632696d6

## Changes

- 设置新增“版本与更新”，可手动检查 GitHub Releases 并拉起系统安装器。
- 更新包校验 SHA-256、大小、包名、versionCode 和签名；只允许 GitHub HTTPS 更新域。
- 无需 GitHub token；源码仓库切换为 Public，App 匿名读取公开 Releases。
- 覆盖安装保留课表、待办、主题、校园卡登录与生活缴费绑定，不会先卸载旧版。
- 注意：v0.12.0 及之前的版本没有更新模块，需要手动安装一次 v0.13.0；之后可在 App 内更新。
- 参考 HFUTBox 的 GitHub Releases 更新流程，使用 Kotlin/OkHttp/Compose 独立实现。

## Rollback

```powershell
git checkout v0.13.0
adb install -r releases\v0.13.0\app-debug.apk
```
