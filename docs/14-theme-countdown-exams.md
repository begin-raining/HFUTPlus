# 主题配色、倒数日与考试信息来源

## 考试信息：HFUTBox 是自动读取，不是本人录入

参考 `HFUTBox v3.6.2` 的 `js/webvpn.js`：

1. 通过 WebVPN 登录学校信息门户；
2. 进入 EAMS5：`/eams5-student/neusoft-sso/login`；
3. GET `/eams5-student/for-std/exam-arrange`；
4. 解析 HTML 表格，列顺序是：

```text
课程名称 | 时间 | 地点 | 教学楼 | 校区
```

5. 结果写 `localStorage: portal.e5.exams`，带时间戳缓存。

所以 HFUTBox 的考试安排是**自动读取教务系统**，不是本人手填。

它的“倒数日”页面则把两类数据合并：

- 手动录入的倒数日（四六级、放假、论文答辩等）；
- `E5.cachedExams()` 里的考试缓存，自动生成考试倒计时。

## 当前 HFUTPlus 的实现

v0.11.0 先实现手动倒数日：

- 新建/编辑/删除；
- 日期、名称、颜色、置顶；
- 四六级/期末复习/放假/论文答辩预设；
- “我的”页面显示最近一个倒数日；
- 本地 SharedPreferences 保存，离线可用。

v0.19.0 接入统一身份认证与 EAMS5 只读课表后，v0.20.0 已接入考试安排读取：
复用同一份加密登录会话，直接读 EAMS5 的 `exam-arrange` 表格，解析课程、日期时间、考场、楼宇和校区，先预览差异，再由用户确认写入倒数日。考试条目带“教务”来源，手动倒数日不被覆盖。详见 [23-exam-sync.md](23-exam-sync.md)。

HFUTBox 的考试读取走 WebVPN；HFUTPlus 当前直接访问校内 EAMS5（HTTPS CAS 登录，教务地址仅 HTTP）。这不需要 WebVPN，但所在网络拦截教务服务器时会连接失败。没有复制 HFUTBox 的 WebVPN/JS 代码；会话与安全存储是独立实现的。尚未接入 WebVPN 兜底、验证码自动识别和成绩等其它信息门户模块。

## 主题配色

### v0.11.x 的固定配色

v0.11.0 先引入了固定的一套 iOS 风格变量，保留 HFUTPlus 的页面结构：

- 浅色背景：`#F4F6FB`
- 浅色卡片：`#FFFFFF`
- 主色：`#345DD5`
- 辅助绿色：`#34C759`
- 强调橙色：`#FF9F0A`
- 危险红：`#FF3B30`
- 深色背景：`#101521`
- 深色卡片：`#1B2232`
- 深色主色：`#91B4FF`

### v0.12.0 的多主题色

参考 HFUTBox v3.6.2 的 `js/appearance.js`（色板数据）和 `css/appearance.css`（派生变量思路），
HFUTPlus 用 Compose 重新实现。每套色板包含：名称、主色、夜间前景色、封面渐变起止色、浅色纸张背景。

| 名称 | 主色 | 夜间前景 | 封面起点 | 封面终点 | 浅色背景 |
|---|---|---|---|---|---|
| 晴空 | `#225BCC` | `#97BAFF` | `#2246B3` | `#398BF5` | `#F2F6FC` |
| 翡翠湖 | `#08735F` | `#65DCCA` | `#075950` | `#159885` | `#EFF7F5` |
| 深海 | `#02678D` | `#78D9FF` | `#0C496D` | `#0C9CB1` | `#EFF6FA` |
| 鸢尾 | `#6944C4` | `#C6AAFF` | `#4E319F` | `#9371ED` | `#F6F3FC` |
| 海棠 | `#B03465` | `#FF9DC1` | `#8F255E` | `#E56789` | `#FCF3F6` |
| 落日 | `#AB4415` | `#FFB486` | `#99351E` | `#ED8742` | `#FCF5EF` |

| 浅色预览 | 深色预览 |
|---|---|
| ![六套主题色浅色预览](images/theme-light.png) | ![六套主题色深色预览](images/theme-dark.png) |

实现位置：

- `core/model/Models.kt`：`ThemeAccent` 枚举（只保存名字，不依赖 Compose）。
- `core/design/Theme.kt`：色板数据、`ThemePalette`、浅色/深色 `ColorScheme`、顶部渐变和封面渐变。
- `SettingsRepository`：`theme_accent`（DataStore，旧版本缺少该键时回退到 `SKY`）。
- “我的 → 外观 → 主题色”：六个渐变色圆点 + 选中勾 + 名称，整个圆点列可访问（RadioButton 语义）。

派生规则：

- 浅色：`background = paper`、`primary = solid`、`primaryContainer = solid 11% + white`；
- 深色：`background = #101622`、`primary = night`、卡片/填充色由 `start` 与 `night` 轻度混色；
- 主色文字、选中底色和按钮文字都按各色板重新计算；对六套配色的主色文字对、选中方块文字对检查了对比度，最低约 5.2:1；
- 课程卡颜色、成功绿、警告橙、危险红不随主题色变化，避免语义丢失；
- 桌面小组件读取同样的色板与深浅模式。

这只复用配色数值和变量关系，没有复制 HFUTBox 的 CSS/JS 代码或页面结构。参考仓库仍未声明 license。

## 没有照搬的功能

- 雨课堂自动签到/答题
- 洗衣机完整下单控制
- WebVPN 成绩/图书馆/学工（课表和考试已通过独立的直连 EAMS 方案接入，不是 WebVPN 路径）
- 各类番茄钟、灵感签、绩点模拟、食堂转盘
- HFUTBox 外观编辑器中的封面场景、图标风格、字体、字号、间距、动效开关（当前只实现主题色、深浅模式和小组件联动）

这些功能要么依赖未公开/易变接口，要么与当前校园管家主线关系不大，或者存在账号/安全问题，不批量搬入。
