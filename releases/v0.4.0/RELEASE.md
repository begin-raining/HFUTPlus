# v0.4.0

- Date: 2026-12-07
- versionName: 0.4.0
- versionCode: 4
- APK SHA256: 7f3903d1e3a7a0b9da85fcfe7fc1ad1a74a6eddb2b0d817242c00c458227937e

## Changes

- 校园卡“去充值”不再提示“待接入”，改为支付宝校园派/校园一卡通引导。
- 引导中明确“合肥工业大学 · 翡翠湖校区”，提供复制“校园一卡通”搜索词。
- 电费/水控提醒阈值可编辑，保存后立即生效。
- 账单新增单笔详情，以及餐饮/购物/生活缴费/学习分类统计。
- 修复 Android 11+ 无法检测支付宝的问题（manifest `<queries>`）。

## Known issues

- 支付宝没有公开稳定的校园卡小程序 scheme，因此打开支付宝首页后需按引导搜索。
- 账单分类是关键词规则，不是学校官方分类。
- 账单仍只缓存最近 200 笔。

## Rollback

```powershell
git checkout v0.4.0
adb install -r releases\v0.4.0\app-debug.apk
```
