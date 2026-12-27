# v0.12.0

- Date: 2026-12-28
- versionName: 0.12.0
- versionCode: 16
- APK SHA256: f7b619b77bb84014d1c4ea3f0a86198adb662aa2ebef6f0dfb84d115d3be0d5f

## Changes

- 新增“外观 → 主题色”六套渐变配色：晴空、翡翠湖、深海、鸢尾、海棠、落日，默认晴空。
- 主色、浅/深色表面、纸张背景、页面顶部渐变、机构封面、底部导航同步切换；课程卡颜色保持不变。
- 桌面小组件跟随主题色和深浅模式；选择保存到 DataStore，旧版本升级默认晴空。
- 真机验证：六套 × 浅色/深色全部切换检查；选择在重启/覆盖安装后保留；主题色对比度检查通过。

## Rollback

```powershell
git checkout v0.12.0
adb install -r releases\v0.12.0\app-debug.apk
```
