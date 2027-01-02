# 教学平台：学习通只读读取（v0.23.0）

v0.23.0 在“我的”新增“教学平台”入口。页面包含作业、通知、课件、雨课堂四个页签；本文件说明学习通只读部分，雨课堂的安全边界单独见 [雨课堂签到原理与边界](27-yuketang-checkin-principle.md)。

> 状态说明：代码、解析器和页面已实现；但真机没有登录学习通账号，因此**作业/通知/课件的真实接口数据尚未用本人账号验证**。下面列出已验证与未验证内容，避免把“已写协议”误当成“已联调”。

## 1. 入口与流程

1. “我的 → 教学平台 → 打开”，进入全屏页面。
2. 作业 / 通知 / 课件页签在未登录时显示“连接学习通”。
3. 点“登录学习通”，打开 App 内置 WebView 的系统登录页：`https://passport2.chaoxing.com/login?fid=&newversion=true&refer=https%3A%2F%2Fi.chaoxing.com`。
4. 用户在网页中自行完成登录（手机号/密码/扫码等由学习通网页决定）。
5. 页面每约 0.9 秒检查一次各域名的 Cookie 是否出现 `_uid`、`_d` 或 `uf`；出现时提示“已检测到登录”。用户点击“读取数据”。
6. App 用这批 Cookie 请求学习通课程列表：
   - 成功：把 Cookie 用 Android Keystore 加密保存，关闭登录页；
   - 失败：留在登录页并显示错误，不改已保存状态。
7. 读取成功后的 Cookie 只供 OkHttp 的只读 API 使用；App 还会清掉 WebView 自己的 Cookie 库，避免同一份登录态在 WebView 明文存储中残留。
8. 页面右上角“退出”会清空本机保存的学习通 Cookie 和 WebView Cookie（有确认框），并清掉本页内存中的课程/作业/通知/课件。

登录页使用系统 WebView 默认 UA，开启 JavaScript / DOM Storage，关闭文件与 content 访问；没有注入脚本读取输入框，没有保存密码。`CookieManager.setAcceptThirdPartyCookies` 仅用于让登录页正常跳转。

## 2. 只读接口

端点与页面结构事实来自 2026-11 的公开协议记录与开源项目参考（见第 6 节）；App 内独立实现，不提交任何写学习通数据的请求。

| 功能 | 请求 | 解析 |
|---|---|---|
| 课程列表 | `GET https://mooc1-api.chaoxing.com/mycourse/backclazzdata?view=json&getTchClazzType=1&mcode=` | 读取 `channelList[].content`（对象或 JSON 字符串）、`content.course.data[]` 的 `id/name`、班级 `id`、`teacherfactor`、`cpi` |
| 作业列表 | `GET https://mooc1-api.chaoxing.com/phone/moocAnalysis/workList?courseId=…&classId=…` | Jsoup 读取 `dt[data]`：`h3` 标题、`status` 1=未交/2=已过期/3=待批阅/4=已完成、`p` 发布时间、相对/绝对链接 |
| 作业详情 | 作业列表里的 `/work/phone/task-work?...` | Jsoup 文本读取“开始时间/截止时间/结束时间/成绩”；相对链接补全到 `mooc1-api.chaoxing.com` |
| 通知 | `GET https://notice.chaoxing.com/apis/other/getNoticeList?type=2&crossOrigin=true&pageSize=50[&lastGetId=…]` | 读取 `data.notices.list[]` 的 id/title/content/sendTime/isread；按 `lastGetId` 最多翻 3 页并去重 |
| 教师课件 | `GET https://mobilelearn.chaoxing.com/v2/apis/activePlan/getStudentCourseWareList?DB_STRATEGY=COURSEID&STRATEGY_PARA=courseId&classId=…&courseId=…&page=1&pageSize=50&parentFolderId=…&keyWord=&search=0&createUid=-1&orderByCreateTime=-1&_=…` | 读取 `data.list[]` 的 id/name/title/type/isFolder/size/creator/createTime；文件夹可用其 id 继续读取子项 |

响应约定：

- 课程、通知必须是 `result=1` 的 JSON；若返回登录页 HTML 或 `result` 不为 1，抛出 `StudySessionExpiredException`，页面切回“会话已失效”并清掉本机会话，等待重新登录。
- 作业/课件接口若返回 HTML 登录页、401/403、含“滑动完成拼图/访问过于频繁”的验证页，也会变成明确的重新登录或安全验证错误，不显示空数据冒充成功。
- 课程列表/作业列表读取按 4 并发请求，单课程失败进入 `warnings`，像“部分课程读取失败”一样展示，不阻塞其他课程。作业均从列表开始解析；只有未交作业会再请求详情补截止时间，最多 80 个详情请求。
- 所有日期按设备本地时区解析；年份缺失的日期按当前年份处理（“截止时间”若明显早于现在会按跨年处理），这些细节在解析器单测里覆盖。

## 3. 页面行为

- **作业**：按未交、待批阅、已完成、已过期排序；展示课程名、标题、状态、截止时间和已获取的成绩。未交且已过期的日期用错误色提示，距离截止 24 小时内的用强调色。
- **通知**：按收件箱顺序展示标题、正文摘要、发送时间；未读有圆点/“未读”标签。
- **课件**：先选课程，再进入教师课件根目录；文件夹可逐级进入、点“上一级/课程列表”返回。文件只展示名称、类型、大小、创建者/时间，不在本页下载或预览。
- 顶部刷新只刷新当前页签；切换页签不会重复加载已加载的数据。页面水平滑动时不会触发底部 Tab 的横滑（该页面是全屏子路由）。
- 左上角返回只退出教学平台，不销毁后台会话；重新进入会继续使用加密保存的学习通 Cookie。

## 4. 本地存储与隐私

- `study_secure.xml`：学习通 Cookie 列表用 `KeystoreStringCipher`（alias `hfutplus_study`）以 AES-GCM 加密；不保存学号、手机号、密码或验证码。
- `study_yuketang_manual.xml`：雨课堂页签的手动勾选记录（见 docs/27），属于非敏感本地记录，不参与网络请求。
- `backup_rules.xml` / `data_extraction_rules.xml` 额外排除了 `study_secure.xml` 和 `app_webview` WebView 数据目录；不把登录 Cookie 带进云备份或设备迁移。
- 没有新增权限、第三方依赖或明文 HTTP 域名；页面不显示 Cookie 值，也不把 Cookie 写进日志。
- “退出学习通”会清除 `study_secure.xml` 的 Cookie、WebView Cookie 以及页面内存数据；课表、待办、倒数日、雨课堂手动勾选不删除。

## 5. 测试与真机验证

- 自动化：新增 `ChaoxingParsersTest`（7 项：课程 JSON 对象/字符串、失败 result、作业状态/链接/日期、作业详情截止/成绩、通知与分页游标、课件文件夹/文件、登录页识别）。
- 既有 `LocalAssistantCommandTest` 增加“打开学习通/教学平台/雨课堂”的本地命令断言；总计 `testDebugUnitTest` 106 项通过，`lintDebug`、`assembleDebug` 通过。
- 真机（V2154A / Android 14）：从 v0.22.0（versionCode 27）覆盖安装到 v0.23.0（versionCode 28），未卸载、未清数据；Room v3，16 门课 / 30 个时间段 / 6 条待办 / 5 条考试倒数日保留。
  - 已验证：“我的 → 教学平台”入口、未登录引导、四个页签、雨课堂页签在周六的“今天没有课”状态。
  - 已验证：点“登录学习通”后，真实学习通登录页（手机号/密码、隐私政策、验证码登录入口）在内置 WebView 加载；未登录时点“读取数据”得到“学习通会话无效”错误并留在登录页，取消后回到未登录引导。
  - **未验证**：由于没有学习通账号登录态，作业、通知、课件、文件夹、真实课程/解析结果都没有在真机上读取成功；需要用户在内置 WebView 登录后再补做。V2564A 本轮未连接，仍停留在 v0.20.0。
  - `logcat -b crash -d` 为空。
- 当前发现的接口事实来自公开开源记录；学校/超星一旦改变 HTML 或接口，解析器可能需要更新。这是外部依赖的已知维护成本。

## 6. 参考与许可

- [siye4366/xxt-Tool](https://github.com/siye4366/xxt-Tool)（MIT）：学习通课程、作业、考试列表与详情页的实测抓包事实；本项目用这些事实独立用 Kotlin 重写请求和解析，测试 fixture 的页面形态参考其 MIT 测试用例。
- [superdaobo/mini-hbut](https://github.com/superdaobo/mini-hbut)（GPL-3.0）：仅参考其协议文档中的 `getNoticeList`、教师课件与会话失效特征事实；未复制其源代码。
- [HFUTBox](https://github.com/ItzAoneHax/HFUTBox)（参考目录无 LICENSE）：只参考其功能事实（如雨课堂模块），未复制任何 JS/CSS/资源。
- 本项目包含第三方协议的独立实现和测试样例；完整 MIT 许可见根目录 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 7. 后续可做（不属于 v0.23.0）

- 在获得真实登录后核对接口字段并补充响应 fixture。
- 读取学习通考试/测验列表、课程章节、班级资料（目前只有教师课件接口）。
- 课件文件的安全预览/下载（仍只读，不提交作业或考试）。
- 通知详情与教务通知聚合；此版仅学习通收件箱列表。
- 将已验证的学习通数据接入 AI 上下文（目前 AI 只能打开教学平台页面，不能读取其内容）。
