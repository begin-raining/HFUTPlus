# 版本归档

每个可回退版本一个目录：

```text
releases/
  v0.1.0/
    app-debug.apk
    SHA256.txt
    RELEASE.md
  v0.2.0/
    ...
```

- `app-debug.apk` 保留在本机，默认不进 Git（避免仓库被 20MB+ 二进制撑大）。
- `RELEASE.md` / `SHA256.txt` 进 Git，记录该版本的来源和校验值。
- Git tag `vX.Y.Z` 对应同一份源码；回退源码用 `git checkout vX.Y.Z`。
- 回退 App 直接安装对应目录的 APK；升级/降级前先确认数据兼容。

## 发布流程

```powershell
# 1. 修改 app/build.gradle.kts 的 versionCode/versionName
# 2. 构建并测试
.\tools\build-debug.ps1

# 3. 归档（脚本未签名，Windows 默认策略会拦截）
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\tools\release.ps1 -Version 0.2.0

# 4. 提交并打 tag
git add .
git commit -m "release: v0.2.0"
git tag v0.2.0
```

## 回退示例

```powershell
git checkout v0.1.0
adb install -r releases\v0.1.0\app-debug.apk
```

> 课表/待办数据库在升级时不要随意清空；如果新版本改了 Room schema，必须提供 Migration。
