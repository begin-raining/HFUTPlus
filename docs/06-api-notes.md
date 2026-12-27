# API 调研记录

> 状态：未验证。以下只是公开资料与待确认问题，不是已跑通的接口。

## 教务系统（已实测）

- 入口：WebVPN → 校内系统 → **教务系统（学生）**。
- 登录链路：WebVPN 登录 → CAS 统一身份认证（账号 + 密码 + 验证码）→ 教务系统“从新门户登录” → EAMS5 首页。
- 课表页：`/eams5-student/for-std/course-table/info/<planId>`。
- 页面由服务端渲染；课表表格的每个课程单元格可被 UI 自动化读取，字段包括：
  - 课程代码（如 `1400091B-034`）
  - 课程名
  - 教室（部分课程为空）
  - 周次表达式（如 `11~18周`、`7~9,11,14周`、`6~8(双)周`）
  - 星期（`1`..`7`）
  - 节次（如 `(3,4)`）
- 学期：2026-2027 学年第一学期，起始日期 2026-09-07，第 13 周为 2026-11-30 ~ 12-06。
- 已导入 16 门课、30 个时间段；第 1 周/第 13 周已与页面核对。
- 作息：1-2 节 08:00-09:40，3-4 节 10:00-11:40，5-6 节 14:00-15:40，7-8 节 16:00-17:40。

待确认：

- [ ] 课表是否还有 JSON/XHR 接口，能否避免解析 HTML。
- [ ] 调休/节假日/实践周如何表示。
- [ ] 成绩、考试、学籍页面的接口形状（以后做扩展时再看）。

## 慧新易校（已接通余额）

- Android 包名：`com.synjones.mobilegroup.ECampus`。
- 启动 Activity：`com.synjones.mobilegroup.main.MainActivity`。
- 服务地址：`http://121.251.19.62`（明文 HTTP，已通过 network-security-config 只放行该地址）。
- 登录：
  - `POST /berserker-auth/oauth/token`
  - form：`username`、`password`、`grant_type=password`、`scope=all`、`loginFrom=app`、`logintype=sno`、`device_token=h5`
  - 固定 Basic 客户端头（客户端公开标识，不是用户密码）
- 余额：
  - `GET /berserker-app/ykt/tsm/queryCard?synAccessSource=app`
  - header：`synjones-auth: bearer <access_token>`
  - 余额 = `data.card[0].db_balance` + `unsettle_amount`，单位分。
- token：约 70 天有效；过期后用保存的账号密码重新登录。
- 已登录状态下的可见信息：
  - 账户余额、总资产（首页/我的）。
  - 账单：本月支出/收入、逐笔消费（时间、商户、金额）。
  - 统计：每日支出、支出分类（当前只有“消费”一类）。
- 已实现：
  - App 内输入学号/密码；
  - Android Keystore 加密保存；
  - 每 6 小时后台刷新 + 打开应用刷新；
  - 余额写入共享设置，桌面小组件可读。
- 已接通：
  - 账单：`/berserker-search/search/personal/turnover`（分页，金额分）。
  - 电费：`feeitemid=408`，`getThirdData` 返回 `surplusCharge`（度）。
  - 浴室：`feeitemid=448`，`getThirdData` 按手机号返回 `accountMoney`（0.001 元）。
  - 洗衣机：`feeitemid=416`，`getThirdData` 按手机号返回 `balance`（元）。
  - 充值：`/charge/feeitem/toAppitem?feeitemid=408|448|416` 或 `blade-pay/pay` 三步支付。
  - 登录：`berserker-secure/keyboard` + `logintype=snoNew`。
- 还未确认：
  - [ ] 支付完成后的订单状态回查。
  - [ ] 洗衣机完整下单/控制协议。
  - [ ] 电费空调/照明双表及历史用量。

> 本次登录只用于本人授权调试，没有把账号、密码或 token 写入仓库/日志。WebVPN 会话已退出，相关标签页已关闭。

## HFUT+ 小程序

待确认：

- [ ] 后端域名（可能通过微信 request 合法域名，无法直接看到）。
- [ ] 登录方式：微信授权 / 学号密码 / 门户 Cookie。
- [ ] 课表接口与字段。
- [ ] 待办是否云端同步，还是本地存储。
- [ ] 成绩、活动、个人页的数据来源。
- [ ] 是否有分享/深链 scheme。

## 慧新易校

待确认：

- [ ] Android 包名、版本、启动 Activity。
- [ ] 登录方式（手机号/学号/校园卡）。
- [ ] 余额、用量、交易接口。
- [ ] 充值深链/URL scheme。
- [ ] 是否有 H5 充值页可直接打开。
- [ ] 通知/提醒是否必须依赖后台轮询。

## 大模型

v0.5.0 已实现：

- 默认 `https://api.deepseek.com/chat/completions`，模型 `deepseek-chat`。
- Base URL/模型可改，兼容 OpenAI `/chat/completions`。
- 非流式；超时 60s。
- API Key 存 Android Keystore，不入库、不写日志。
- 发送前展示上下文摘要/预览；课表/待办/余额/天气可分别关闭。
- 未配置/断网/401/限流时降级到本地规则：
  课表、空档、待办、余额、水电、天气。
- 模型只读；写操作确认流计划 v0.6.0。

本地 Ollama 不作为手机端默认：手机跑模型不现实；如要局域网电脑，后续可作为 OpenAI 兼容 Base URL 接入。

## DSH 远程桥

待确认：

- [ ] DSH 是否有本地 HTTP API/WebSocket？端口、鉴权方式。
- [ ] 是否只能通过 GUI 操作？能否调用 CLI/任务队列？
- [ ] 远程网络方案：局域网 / Tailscale / 反代 + TLS。
- [ ] 允许的命令白名单与审计要求。

## 数据契约草案

### 课表导入 JSON（v0）

```json
{
  "semester": {
    "name": "2026-2027 学年第一学期",
    "startDate": "2026-09-07",
    "totalWeeks": 20
  },
  "courses": [
    {
      "name": "概率论与数理统计",
      "teacher": "",
      "colorIndex": 0,
      "sessions": [
        {
          "dayOfWeek": 1,
          "startPeriod": 3,
          "endPeriod": 4,
          "room": "翠三教204",
          "weeks": "1-16"
        }
      ]
    }
  ]
}
```

### 校园卡快照

```json
{
  "balance": 28.50,
  "usages": [
    { "label": "本月食堂", "value": "¥ 320.00" },
    { "label": "本月洗浴", "value": "¥ 18.50" }
  ],
  "updatedAt": "2026-12-06T21:40:00+08:00"
}
```

### AI 动作

```json
{
  "type": "add_todo",
  "title": "周五前交算法作业",
  "dueDate": "2026-12-11",
  "priority": "high",
  "requiresConfirmation": true
}
```
