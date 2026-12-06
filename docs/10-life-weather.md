# 账单、生活缴费、充值与天气

## 账单缓存

接口：

- `GET /berserker-search/search/personal/turnover?size=50&current=1`
- header：`synjones-auth: bearer <access_token>`
- 字段：
  - `orderId`：唯一订单号
  - `tranamt`：金额，单位分
  - `typeFrom`：`1` 收入，其他为支出
  - `turnoverType` / `resume`：类型与商户
  - `jndatetimeStr` / `effectdateStr`：时间
- 本地 Room `bills` 表，按 `orderId` 幂等 upsert；当前最多拉 4 页 × 50 笔。

## 电费

入口：`/charge/feeitem/toAppitem?feeitemid=1`

- 配置：`GET /charge/feeitem/singleFeeitem?feeitemid=1`
  - `sceneinfo` 形如 `campus:1sh#...;building:226#...;room:8169#...`
  - `feeitemImplBean.value` 里的 `electricwarn` 是学校配置的低电量阈值（当前 10 度）
- 查询：`POST /charge/feeitem/getThirdData`
  - form：`feeitemid=1&type=IEC&level=3&campus=...&building=...&room=...`
  - 返回 `map.surplusCharge`，单位度。
- 鉴权：`Authorization: Basic Y2hhcmdlOmNoYXJnZV9zZWNyZXQ=` + `synjones-auth`。

当前绑定：合肥校区 · 翡翠湖8号楼北楼照明。默认阈值 10 度，可在设置页修改；首次读取时仍以学校 `electricwarn` 作为默认值。

## 水控

入口：`/charge/feeitem/toAppitem?feeitemid=222`

- 配置：`GET /charge/feeitem/singleFeeitem?feeitemid=222`
  - `sceneinfo` 里的 `telPhone` 用于查询
- 查询：`POST /charge/feeitem/getThirdData`
  - form：`feeitemid=222&type=IEC&level=1&telPhone=...`
  - `map.data.accountMoney` 单位是 0.001 元，`1840` = 1.84 元。
- 默认阈值 5 元，可在设置页修改。

## 充值深链

“去充值”打开 App 内 WebView：

`http://121.251.19.62/charge/feeitem/toAppitem?feeitemid=1`（电费）
`http://121.251.19.62/charge/feeitem/toAppitem?feeitemid=222`（水控）

请求带：

- `Authorization: Basic Y2hhcmdlOmNoYXJnZV9zZWNyZXQ=`
- `synjones-auth: bearer <access_token>`

服务端 302 到 `/charge-app/?...&token=...`，WebView 继续完成支付页。token 只在内存/WebView 中使用，不写日志。

## 天气

- 数据：Open-Meteo，无需 API Key。
- 坐标：合肥 31.8206, 117.2272。
- 字段：当前温度、天气代码、今日最高/最低、降雨概率。
- 降雨判定：天气代码属于降雨类，或降雨概率 ≥ 50%。
- UI：课表页顶部天气条；设置页可开关降雨提醒。
- 通知：每天最多一次；WorkManager 每 3 小时刷新，打开 App 也会刷新。

## 校园卡充值

学校官方渠道是支付宝：

> 支付宝 → 校园派（或搜索「校园一卡通」）→ 合肥工业大学 · 翡翠湖校区 → 姓名、学号 → 充值

支付宝没有公开稳定的校园卡小程序 scheme，所以 App 直接打开支付宝首页，并给出上述路径 + 复制搜索词按钮。

## 尚未做

- 电费历史用量曲线。
- 水控充值页若改为外部 H5，需要再确认 URL 参数。
- 账单分类规则还是关键词匹配，不是学校官方分类。
