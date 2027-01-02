# 参考 HFUTBox 后的能力升级

参考仓库：`ItzAoneHax/HFUTBox`，tag `v3.6.2`（2026-12-24）。
该仓库目前在 GitHub 上**没有声明 license**，因此本工程只参考接口行为/协议事实，没有复制其源代码、样式或资源。

## 已采用/独立实现

### 1. 慧新易校登录

旧 `logintype=sno` 已不可靠；改为：

1. `GET /berserker-secure/keyboard?type=Number|Standard&order=0`
2. 按安全键盘乱序表编码密码，格式 `<乱序串>$1$<uuid>`
3. `POST /berserker-auth/oauth/token`，`logintype=snoNew`

保留旧 `sno` 作为失败回退。

### 2. 校园卡数据

优先 `GET /berserker-app/ykt/tsm/getCampusCards`；失败回退旧 `queryCard`。
余额仍在本地 Keystore 之外，仅保存加密账号/会话（原有安全模型不变）。

### 3. 当前缴费项目 ID

2026-12-24 核对后的合肥校区项目：

| 项目 | feeitemid |
|---|---|
| 电费 | 408 |
| 浴室（凯路水控） | 448 |
| 洗衣机（智慧笑联） | 416 |

宣城浴室为 445（当前版本界面按合肥 448，保留后续扩展）。

### 4. 余额

- 电费 `408`：`campus/building/room` 绑定由设置页保存；返回 `map.surplusCharge`。
- 浴室 `448`：按手机号查询；`map.data.accountMoney + accountGivenMoney`（0.001 元）。
- 洗衣机 `416`：按手机号查询；`map.data.balance`。

### 5. 校园卡支付

参考学校 charge-app JS 2026-03 版签名方式：

- 请求参数追加 `APP_ID=56321`、`TIMESTAMP`、`SIGN_TYPE=SHA256`、`NONCE`。
- 除 `SIGN/SECRET_KEY` 外按 key 排序，`k=v&...&SECRET_KEY=...`，SHA256 大写作为 `SIGN`。
- 三步：下单 → `passwordMap` → 密码下标串。
- 支付密码只在本次调用内存中，不保存、不写日志。
- 网络失败/结果不明显示订单号，不自动重试。

### 6. 界面

- 生活缴费卡新增浴室热水、洗衣机。
- 新增“手机号/电费房间”设置。
- “去充值”进入 App 内校园卡支付；页面保留“改用学校官方充值页”兜底。
- v0.12.0 新增“外观 → 主题色”：晴空、翡翠湖、深海、鸢尾、海棠、落日六套；主色、深浅色表面、顶部渐变、机构封面、底部导航与小组件同步。配色数值参考 HFUTBox v3.6.2 的色板，用 Compose 独立实现。

### 7. 应用内更新

- v0.13.0 参考 HFUTBox 的 GitHub Releases 自动更新思路，独立用 Kotlin/OkHttp/Compose 实现：
  - “设置 → 版本与更新”手动检查；
  - 公开仓库 latest release，校验版本；
  - API asset 地址下载，失败回退 browser_download_url；
  - SHA-256、大小、包名、versionCode、签名校验；
  - FileProvider + 系统安装器覆盖安装，本地数据保留；
  - 不内置 GitHub token，不静默安装、不绕过系统确认。
- 详细流程与限制见 `docs/15-in-app-updates.md`。

### 8. 首页分组与成绩单（v0.24.0）

- 首页按“常用 / 教务 / 校园 / 教学”聚合，顶部 Hero 加入实时课程胶囊、校园卡隐藏/刷新和电费/水控/洗衣机余额条，常用服务用带动态徽标的 bento 卡片；独立 Compose 实现见 [30-hfutbox-style-home.md](30-hfutbox-style-home.md)。
- 成绩单复用既有统一身份认证会话，直接只读 EAMS5 学期/成绩表；页面不保存成绩、不提供 GPA 模拟或评教修改，见 [28-grades.md](28-grades.md)。
- 首页入口是用户主动导航；AI 只能打开成绩单/教务同步等白名单页面，不读取成绩给模型。

## 未采用

- WebVPN/验证码 OCR、图书馆、雨课堂（课表与考试后来通过直接访问 EAMS 的只读实现接入，见 [22-jiaowu-sync.md](22-jiaowu-sync.md)、[23-exam-sync.md](23-exam-sync.md)；成绩单也在 v0.24.0 通过直接 EAMS 只读接入，不是 WebVPN 路径）。
- 洗衣机完整下单/控制协议。
- 云运动多路线/自动执行（参考目录的路线文件与脚本未导入，边界见 [29-yun-run-multi-route-boundary.md](29-yun-run-multi-route-boundary.md)）。
- 任何来源不明的 APK 内嵌/自动代跑逻辑。
- 首页服务/卡片的用户自定义排序、专注计时、用电历史趋势等其余 HFUTBox 能力（见 `docs/30` 第 7 节）。
- 未复制 HFUTBox 的 UI/CSS/JS 源码或未授权资源。

## 验证记录

- 新登录：`snoNew` 成功；键盘编码后拿到 token。
- `getCampusCards` 成功读取余额。
- 电费 408 返回 39.55 度；浴室 448 返回 10.88 元；洗衣机 416 返回 13.30 元。
- `blade-pay/pay` 签名后 step1 成功创建订单、step2 拿到 `passwordMap`（未提交 step3，未实际扣款）。
- 安装/UI 真机验证受手机断开影响，见 `docs/07-device-notes.md` 对应记录。
