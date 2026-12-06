# v0.5.0

- Date: 2026-12-07
- versionName: 0.5.0
- versionCode: 5
- APK SHA256: 837983ae7002e0e7f4d6106d2f7e86d79462234db68131e688c91acddc8275b2

## Changes

- 第 5 个“管家”Tab：聊天、快速提问、上下文摘要/预览。
- 默认 DeepSeek，支持 OpenAI 兼容 Base URL/模型。
- API Key 存 Android Keystore，可清除；不写日志/DataStore。
- 未配置模型时自动本地回答课表、空档、待办、余额、水电、天气。
- 隐私开关：课表/待办/余额/天气分别控制是否发送。
- 新增 5 条本地规则单元测试（总计 15 条）。

## Known issues

- 第一版非流式输出。
- 需要自己的模型 API Key 才能验证云端回答；本地模式无需 Key。
- 写操作（加待办/提醒）尚未开放，计划 v0.6.0。

## Rollback

```powershell
git checkout v0.5.0
adb install -r releases\v0.5.0\app-debug.apk
```
