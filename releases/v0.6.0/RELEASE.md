# v0.6.0

- Date: 2026-12-07
- versionName: 0.6.0
- versionCode: 7
- APK SHA256: f9adc9aa0d57324940d23b4955c3be02e06081a22486a8358e0274f87a6cb2b0

## Changes

- DeepSeek 主用 + 小米 MiMo 备用，主用失败自动切换。
- 两套 Key 分开保存在 Keystore，可在设置页分别配置/清除。
- 模型回答标注实际使用方（DeepSeek / 小米 MiMo）。
- 新增写操作提案：添加待办、修改截止日期、完成待办。
- 写操作必须弹确认框，确认后写入 Room；取消不落库。
- 测试：15 条单元测试；真机实测主用、备用、添加待办确认流。

## Known issues

- 备用切换只在主用失败时触发；不会做多模型投票。
- 提醒时间仍只有日期，没有“几点几分”的定时通知。
- 模型可能提出重复待办，确认框会原样展示，用户可取消。

## Rollback

```powershell
git checkout v0.6.0
adb install -r releases\v0.6.0\app-debug.apk
```
