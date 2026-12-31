# 校园卡付款码（v0.15.0）

状态：已实现，并在 vivo V2154A（Android 14）上使用本人慧新易校账号完成在线验证：接口返回 20 位动态码、二维码生成、每 60 秒轮换、退出清理和 `FLAG_SECURE` 均正常。真实校园卡终端消费仍需用户本人确认，终端是否接受尚未验证。

## 入口

- 首页 → 快捷服务 → 付款码
- 我的 → 校园卡 → 付款码
- 付款码是独立全屏页面，不显示底部导航，右上角可刷新

## 接口

沿用已经验证过的慧新易校 OAuth 会话，不新增登录方式：

1. `GET /berserker-app/ykt/tsm/getCampusCards`
   - 从 `data.card[0].account` 取得校园卡账户
2. `GET /berserker-app/ykt/tsm/batchGetBarCodeGet?account=<account>&payacc=<account>&paytype=2`
   - `paytype=2` 是付款码；`paytype=1` 是认证码（本版未做）
   - 鉴权：`synjones-auth: bearer <access_token>`
3. 响应字段（参考 HFUTBox 对官方 App 行为的记录）：
   - `data.retcode`：`"0"` 表示成功
   - `data.barcode`：字符串数组，每项为一个 20 位动态码
   - `data.expires`：批次有效期（秒）
   - 失败时读取 `data.errmsg` / `data.msg`

实现位于：

- `data/campuscard/CampusCardApi.kt`：`fetchPaymentCodeBatch()`、`parsePaymentCodeBatch()`
- `data/campuscard/CampusCardRepository.kt`：`fetchPaymentCodes()`
- `data/campuscard/CampusPaymentCode.kt`：内存批次模型

## 展示与轮换

- 使用 ZXing `core` 生成二维码，同时在二维码下方展示每 5 位一组的数字码。
- 每 60 秒切换到批次中的下一个码；整批用完后自动向学校接口重新取一批。
- 页面 `ON_PAUSE`（切换页面或退到后台）时停止轮换并清空当前批次；`ON_RESUME` 时重新获取。
- 右上角或“立即刷新”按钮会立刻丢弃当前批次并重新获取。
- 仅展示付款码（`paytype=2`），不展示认证码，也不提供付款码排序/离线码。

## 安全边界

这个功能处理的是**支付凭据**，因此有意不完整复刻 HFUTBox 的全部能力：

- 只显示当前已连接账号本人的动态码；不生成、不修改、不解析支付报文。
- 不缓存离线码、不写入 Room / DataStore / SharedPreferences；不提供“预取离线码”或离线展示。
- 不打印付款码、不写日志；批次模型的 `toString()` 只输出数量和时间，不输出码值。
- 不提供复制、分享、保存图片入口。
- 页面期间给 Activity 加 `FLAG_SECURE`，禁止截屏/录屏，并在最近任务中隐藏内容；离开页面时恢复。
- 二维码使用黑码 + 白底，不把动态码嵌入任何统计或分析 SDK。
- 页面标题和说明会提示“仅限本人使用 / 请勿截图或转发”。

未做离线码不是为了少写代码，而是离线批次本身就是可重复使用的支付凭据；本项目不保存它。

## 解析容错

- API 同时兼容外层 `code=200/0`、`success=true`，以及内层 `retcode`（字符串或数字）。
- 没有外层包装、直接返回 `retcode/barcode/expires` 的响应也可以解析。
- `expires` 支持数字或字符串；缺失按 0 处理。
- 401 映射为登录失效，可触发一次重新登录；其他业务错误保留服务端错误文字。
- 空码批次直接当作失败，不展示空二维码。

## 单元测试

`CampusCardApiTest` 覆盖：

- 嵌套 `data` 的批次解析；
- 扁平 `retcode` 响应的兼容；
- 空批次拒绝；
- 业务错误信息保留；
- 批次 `toString()` 不暴露码值。

## 真机验证记录（2026-12-31，V2154A）

已通过：

- 首页快捷服务和“我的 → 校园卡”两个入口都能打开付款码。
- 页面显示了 1 个 20 位数字码并成功生成二维码，页面同时显示最近同步的校园卡余额和刷新倒计时。
- 等待 60 秒以上后数字码发生变化（轮换成功），刷新倒计时重新开始；未等待整批耗尽后的 20 分钟重取流程。
- 页面打开时窗口属性包含 `FLAG_SECURE`（`fl=... SECURE ...`），退出后该标志消失。
- 退出页面后，`logcat` 中没有出现 20 位连续数字；付款码页面不写偏好设置和数据库。
- 未做：真实校园卡终端扫码消费（需要用户本人操作）、断网失败态手动验证、整批耗尽后的自动取码。

终端支付前建议用户本人先做一次小额验证；不要把该功能宣传为“已可在终端使用”。
