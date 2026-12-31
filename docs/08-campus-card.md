# 慧新易校自动读取（已接通余额）

## 结论

余额自动读取已经跑通：

- 包名：`com.synjones.mobilegroup.ECampus`
- 服务地址：`http://121.251.19.62`（目前只有明文 HTTP，已限定放行）
- 登录：`POST /berserker-auth/oauth/token`，password grant
- 余额：`GET /berserker-app/ykt/tsm/queryCard`
- 鉴权头：`synjones-auth: bearer <access_token>`
- 余额字段：`data.card[0].db_balance`（分）+ `unsettle_amount`（分）

已用本人账号验证：返回 200，余额正确解析为元。

## 实现

```text
设置页输入学号/密码
  → CampusCardApi.login()
  → Android Keystore 加密保存账号/密码/token
  → queryCard()
  → SettingsRepository 写入余额
  → 课表/设置/小组件共享
```

- `CampusCardRepository`：登录、刷新、断开、状态流。
- `CampusCardSessionStore`：AES-GCM + Android Keystore，文件 `campus_card_secure.xml`。
- `CampusCardSyncWorker`：每 6 小时后台刷新；`MainActivity.onResume` 也会触发一次。
- 账号密码不写日志、不进 assets、不进 Room。

## 安全边界

- 这是**本人账号**的接入；余额、账单、水电余额、缴费和付款码都只对本人的慧新易校会话生效。
- 账号密码由用户在 App 内输入，保存在本机 Keystore 加密存储。
- token 约 70 天有效；过期后用保存的账号密码重新登录。
- 明文 HTTP 只对 `121.251.19.62` 放行，不全局开启 `usesCleartextTraffic`。
- 不绕过验证码、证书固定或设备绑定；如果学校后续改登录方式，需要重新适配。
- 付款码（v0.15.0）只做在线动态展示：不缓存离线批次、不写日志、不提供复制/分享，页面开启 `FLAG_SECURE` 截屏保护。详见 [校园卡付款码](18-campus-payment-code.md)。

## 还没做

- [x] 账单明细自动缓存（`/berserker-search/search/personal/turnover`）。
- [x] 电费余额（8号楼北楼照明）与水控余额。
- [x] 电费/水控充值页内 WebView。
- [x] 校园卡充值跳转支付宝校园派/校园一卡通（翡翠湖校区）。
- [x] 低余额系统通知（权限引导、每日去重、设置开关）。
- [x] 电费/水控阈值自定义。
- [x] 动态付款码（`batchGetBarCodeGet`，在线、每 60 秒轮换；v0.15.0）。
- [ ] 付款码离线批次（有意不做，避免可重复使用的支付凭据落盘）。
- [ ] 认证码（`paytype=1`）。
- [ ] 多卡/多账户切换。
- [ ] token 刷新失败时的用户引导。

## 下一阶段建议

1. 用同样的 OAuth token 抓 H5 `billList` 页面请求，补账单缓存。
2. 加通知渠道 + 阈值去重（每天最多一次）。
3. 抓 `cardRecharge` 的 H5 地址/Intent，做“去充值”深链。
4. 账单分类后，给未来的记账 App 留同步接口。
