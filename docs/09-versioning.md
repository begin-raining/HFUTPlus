# 版本与回退规范

## 版本号

采用 SemVer：

- `MAJOR`：不兼容的数据/接口大改。
- `MINOR`：新功能，向后兼容。
- `PATCH`：修复、小 UI 调整。

Android 的 `versionCode` 必须单调递增；`versionName` 与 Git tag 一致，例如 `0.2.0` ↔ `v0.2.0`。

## 每次发布必须做

1. 更新 `app/build.gradle.kts`：
   - `versionCode` +1
   - `versionName` 改成新版本
2. 更新 `CHANGELOG.md`。
3. 构建 + 单测 + Lint。
4. 运行 `powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools\release.ps1 -Version X.Y.Z`：
   - 复制 APK 到 `releases/vX.Y.Z/`
   - 生成 `SHA256.txt`
   - 从模板生成 `RELEASE.md`
5. `git add` / `git commit` / `git tag vX.Y.Z`。
6. push `main` 与 tag：`git push origin main vX.Y.Z`。
7. 创建 GitHub Release，上传 `app-debug.apk`、`SHA256.txt`、`RELEASE.md`。
   公开仓库的最新 release 就是 App 内更新源；确认 APK asset 带 SHA-256 digest。
8. 真机验证：安装旧版或测试版 → App 内检查更新 → 下载 → 系统安装 → 数据仍在；
   保留上一版 APK，不覆盖。

相关更新实现、安全边界和数据保留条件见 `docs/15-in-app-updates.md`。

发布签名必须保持不变：自更新要求同包名、同签名、递增的 `versionCode`。本项目的签名
keystore 不提交到 Git，必须单独备份；换签名会导致旧安装不能原地升级。

## 回退

源码：

```powershell
git checkout v0.1.0
```

App：

```powershell
adb install -r releases\v0.1.0\app-debug.apk
```

如果新版本改了 Room schema，回退旧 APK 可能无法读取新数据库。此类版本必须：

- 提供 Migration；
- 或在 `RELEASE.md` 标注“回退前需清空数据/导出备份”。

## 分支建议

- `main`：可发布。
- `feat/*`：单个功能。
- `fix/*`：修复。
- `experiment/*`：抓包/逆向实验，不直接进 main。

## 不放进 Git 的东西

- `local.properties`
- `build/`
- `captures/`
- `analysis/`
- `releases/**/*.apk`（保留在本机）
- 账号、密码、token、cookie、HAR
