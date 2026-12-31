# 应用内更新与数据保留

状态：v0.13.0 新增手动检查；v0.15.0 增加前台自动检测（应用启动/回前台时，每 12 小时最多一次），仍不做后台静默下载或安装。

## 更新源

- 仓库：`begin-raining/HFUTPlus`（已设为 Public）
- 接口：`GET https://api.github.com/repos/begin-raining/HFUTPlus/releases/latest`
- 源可在 `app/build.gradle.kts` 的 `UPDATE_REPO` 修改；换成“公开更新仓库”时只改这一处。
- App 不内置任何 GitHub token、Cookie 或账号。仓库必须保持可匿名读取 Releases。

## 流程

1. 读取 latest release，用 `tag_name` 与当前 `BuildConfig.VERSION_NAME` 比较。
2. 只取 APK 资产；有 `preview` 包时优先正式包。
3. 从 GitHub API 的 asset `digest` 取 SHA-256；同时记录文件大小。
4. 下载时优先使用 API asset 地址（`api.github.com`→资产 CDN），失败再尝试
   `browser_download_url`；只接受 HTTPS 的 `github.com`、`api.github.com`、
   `*.githubusercontent.com`，重定向也逐跳校验，最多 6 跳。
5. 边下边算 SHA-256，先写 `.part`，校验大小和摘要通过后才改名为 APK。
6. 用 `PackageManager.getPackageArchiveInfo` 检查：包名必须相同、`versionCode`
   必须大于当前版本、签名证书摘要必须与已安装应用一致。
7. 校验 `REQUEST_INSTALL_PACKAGES` / “安装未知应用”权限；用 FileProvider 把
   `filesDir/updates/...apk` 以 `content://` URI 交给系统安装器，由用户确认。
8. 安装器默认覆盖升级同一个包名；**不能先卸载旧版本**，否则数据才会丢。

## 自动检测（v0.15.0）

- `MainActivity.onResume` 调用 `UpdateRepository.checkForUpdatesIfDue()`；
- 上次检查时间保存在 `SharedPreferences("update_check")`，12 小时内不重复请求 GitHub；
- 检测结果继续使用同一个 `UpdateState`；发现新版本时底部“我的”Tab 的图标出现小圆点；
- 只有“发现有更新”是自动的；下载、校验、交给系统安装器都需要用户在“版本与更新”里点击；
- 没有后台 WorkManager 定期拉取，不申请额外权限，不静默安装；
- 如果手机网络访问不了 GitHub，自动检查会把 `UpdateState` 停在错误状态；下次 12 小时后或用户手动点击时再试，不影响本地数据。

## 安全边界

- 不静默安装、不绕过系统安装确认、不申请 root，也不使用设备管理员。
- 不在 APK 里放更新 token；不做私有仓库鉴权。
- 更新包只从 GitHub 官方 HTTPS 域下载；SHA-256 来自 GitHub Release API，
  即使走备用下载地址也必须校验摘要。
- `verifyApk` 会再次检查包名/versionCode/签名，防止装错包或签名变化。
- FileProvider 只暴露 `filesDir/updates/` 下的文件，且只读。

## 数据保留的前提

- **同一签名密钥**：所有可互相覆盖的版本必须用同一签名。当前版本沿用本机
  debug keystore；该 keystore 不在 Git 中，需要单独备份。
- **versionCode 单调递增**：每次发布都 +1，否则 Android 会拒绝安装。
- **不要卸载旧版**：系统覆盖安装才会保留 Room、DataStore、Keystore 中的加密信息。
- Room schema 变更仍须提供正确的 Migration；数据“没被清除”不等于数据库结构自动兼容。
- 如果以后改用新的正式签名密钥，旧安装无法原地升级，必须卸载旧版一次（会清数据），
  这属于签名迁移，不是本模块的 bug。

## 与 Google Play In-App Updates 的区别

Google Play 的 In-App Updates API 适用于通过 Play 分发的应用，由 Play 负责下载、
签名和安装；本项目未上架 Play，且面向国内直接安装场景，所以采用开源的
GitHub Releases + 系统安装器方案。两者都不应该自己静默覆盖安装。

## 发布新版本

1. 递增 `versionCode` 和 `versionName`，更新 CHANGELOG 和文档。
2. 构建、单测、Lint，生成 `releases/vX.Y.Z/`。
3. commit、打 tag，push `main` 和 tag。
4. 创建 GitHub Release（必须公开），上传 `app-debug.apk`、`SHA256.txt`、`RELEASE.md`。
5. 确认 release 的 APK asset 带 `sha256` digest；已安装旧版的 App 点击“检查更新”即可更新。
6. 真机确认升级后课表、待办、主题、校园卡登录/水电绑定仍在。

## 已知限制

- 目前是前台自动检测，不是真正的后台定时任务；只有打开应用或回到前台且已超过 12 小时才会检查。
- 每次是完整 APK 下载，不是差分包；当前约 26 MB。
- 手机网络必须能访问 GitHub API 和 release asset CDN；国内网络如无法访问，
  需要开启手机 VPN。API 可达但 CDN 不可达时，下载会提示网络错误。
- 当前 APK 使用 debug 签名；正式对外长期分发前适合换成受控的 release keystore，
  但切换会导致旧安装不能原地升级，需要单独规划。

## 验证

单元测试：`UpdateVersionTest`、`GitHubReleaseParserTest`（版本比较、APK 选取、
digest 解析、域名白名单）。

真机验证记录见 `docs/07-device-notes.md`。

2026-12-28 实测：v0.12.0（含更新模块的测试包）在 vivo V2154A 上检测到 v0.13.0，
下载并校验通过后，首次进入“安装未知应用”授权，授权返回自动打开系统安装器；
vivo 的未备案风险提示由用户确认后继续安装，覆盖升级成功，版本变为
`0.13.0 / versionCode 17`。更新后测试待办、测试倒数日、海棠主题和校园卡/生活缴费绑定
均保留；测试项目已清理并恢复晴空浅色。

2026-12-31 实测（V2154A，Android 14）：v0.15.0 安装后，`shared_prefs/update_check.xml`
中出现 `last_check_epoch_millis`，说明 `onResume` 自动检查已执行。当时仓库最新 Release
不高于当前版本，所以没有可验证的“发现新版本”小圆点；下载与安装仍保持手动确认。
本轮真机安装使用 ADB 覆盖安装并保留数据，未重新走一遍系统更新器流程。
