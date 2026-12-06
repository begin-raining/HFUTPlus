# v0.3.0

- Date: 2026-12-07
- versionName: 0.3.0
- versionCode: 3
- APK SHA256: 0e142a51d9c369728a0d3413c07cf268c402972f762e6a6b9cc53e5afd8aa1bd

## Changes

- 账单明细自动缓存：最近 200 笔，支持离线查看。
- 电费余额（翡翠湖8号楼北楼照明）与水控余额自动读取。
- 电费/水控低于阈值时系统通知（每天最多一次）。
- 电费/水控充值页内 WebView。
- 课表页天气条；降雨概率 ≥50% 时提醒带伞。
- Room 数据库 v1 → v2 Migration，保留旧数据。

## Known issues

- 电费阈值来自学校配置；水控阈值当前固定 5 元。
- 天气按合肥市区坐标，非宿舍精确位置。
- 账单缓存最多 200 笔，历史更早记录未全量保存。
- 充值页依赖学校 H5；学校改版可能需要重新适配。

## Rollback

```powershell
git checkout v0.3.0
adb install -r releases\v0.3.0\app-debug.apk
```
