# v0.10.0

- Date: 2026-12-28
- versionName: 0.10.0
- versionCode: 13
- APK SHA256: e4c7cfeba4d077aea529e5afb756ded02b071f3283f911f7074eac29e3cc074f

## Changes

- 登录升级为 `snoNew` + 安全键盘编码，旧 `sno` 回退。
- 校园卡查询改用 `getCampusCards`，旧 `queryCard` 回退。
- 缴费项目更新：电费 408、浴室 448、洗衣机 416。
- 新增浴室热水、洗衣机余额；可设置手机号和电费房间。
- 新增校园卡直接支付（`blade-pay/pay` 三步 + H5 客户端签名）；密码不保存。
- 官方 H5 充值页保留为兜底。

## Known issues

- 微信/学习通/成绩/雨课堂等 HFUTBox 其他功能未纳入。
- 直接支付只完成了签名后的 step1/step2 接口验证，没有提交 step3，没有真实扣款测试。
- 构建时测试手机断连，APK 尚未覆盖安装到手机；需重连后做 UI 点验。
- 浴室/洗衣机需要现在设置页填写手机号；默认手机号为空。

## Rollback

```powershell
git checkout v0.10.0
adb install -r releases\v0.10.0\app-debug.apk
```
