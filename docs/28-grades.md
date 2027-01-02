# 教务成绩单（v0.24.0）

v0.24.0 新增只读的“成绩单”页面。它复用已有统一身份认证会话，读取本人 EAMS5 成绩，不写 Room/DataStore、不保存成绩明细、不提供选课/评教/成绩修改。读取方式与 HFUTBox 的成绩单行为事实一致，但客户端和解析均为本仓库独立实现。

## 1. 入口

- 首页“常用 → 成绩单”和“教务 → 成绩单”。
- “我的 → 教务同步 → 查看成绩单”。
- AI 管家本地口令：“打开成绩单”“看看成绩”“打开GPA”“看看绩点”（只是页面命令，需要“打开/看看/去”等指令动词；不会读取成绩给模型，也不生成 GPA 预测）。

页面顶部是返回和刷新按钮；底部导航在全屏成绩单页隐藏，和教务同步页一致。

## 2. 读取流程

1. 复用 `PortalRepository` 中统一身份认证的加密会话；每次抓取前调用 `PortalCasClient.ensureEamsSession()` 为教务重新签发服务票据。
2. `EamsClient.fetchGradeSemesters()` 只读 `GET /for-std/grade/sheet`。
   - 页面通常 302 到 `/for-std/grade/sheet/semester-index/{dataId}`；`dataId` 从最终 URL 或页面 `var dataId = ...` 读取。
   - 学期列表在 `var semester = JSON.parse('...')` 的 JavaScript 字符串中。解析前先按 JS 字符串规则还原转义，再用 kotlinx.serialization 严格解析 JSON。
   - 按页面顺序保留已出分学期，取 `nameZh`（空则 `nameEn`）。
3. `EamsClient.fetchGradeSheet(dataId, semesterId)` 只读 `GET /for-std/grade/sheet/info/{dataId}?semester={id}`。
   - 用 Jsoup 解析 HTML 表格；先按表头“课程名称 / 课程代码 / 教学班 / 学分 / 绩点 / 成绩 / 成绩构成”定位列，表头变化时回退到 HFUTBox 使用的原始列顺序。
   - 成绩为 `--` 视为未出分；绩点为 `--` 视为无绩点；成绩构成保留原始文本。不执行页面脚本。
4. 最新学期如果“已出分课程”为 0 且仍有更早学期，自动回退读取一个更早学期（只回退一次）。用户仍可在学期下拉框手动切换。
5. 会话过期（CAS 登录页或教务登录页）时，仓库清掉失效 Cookie 并抛 `PortalSessionExpiredException`；页面显示“学校登录会话已过期”，提供“去教务登录”和“重试”。

## 3. 统计口径

与 HFUTBox 的行为事实一致：

| 指标 | 口径 |
|---|---|
| 总学分 | 已出分且学分 > 0 的课程学分之和（含不计绩点课程） |
| 加权均分 | 有绩点、成绩是数字、学分 > 0 的课程按学分加权；文字等级（优/良/中等）不参与 |
| 平均绩点 | 有绩点、学分 > 0 的课程按学分加权；**绩点 0 也算有效**，参与分母 |
| 已出分门数 | 非未出分且学分 > 0 的课程数 |
| 未出分门数 | 成绩为 `--` 的课程数（不受学分 > 0 限制） |

加权均分保留 1 位小数，平均绩点保留 2 位小数。数据只是当前页面读取结果，不做总评/评教/补考等计算。

## 4. 页面交互

- 顶部学期按钮在全屏页中切换学期；学年只有一个已出分学期时按钮禁用。
- 三格统计卡：加权均分、平均绩点、总学分。
- 课程搜索（名称/代码，本地过滤）；有未出分课程时显示“全部 / 已出分 / 未出分”筛选。
- 排序：默认、成绩从高到低、成绩从低到高、学分从高到低。非数字成绩与未出分在成绩排序中排最后，默认保持教务页面顺序。
- 点击课程打开只读详情：课程代码、教学班、学分、绩点、总评、成绩构成。
- 切换学期会重置搜索/筛选/排序，避免上学期“只看未出分”让新列表直接为空。
- 刷新按钮会重新读取学期列表。

## 5. 隐私与错误处理

- 成绩只保存在当前 `GradesViewModel` 内存中；离开页面即丢弃。没有写入 Room/DataStore，没有导出，没有写日志。
- 不把成绩加入 AI 上下文，也不允许 AI 操作成绩（AI 只能打开成绩单页）。
- 登录仍使用 `PortalCasClient`：密码不保存，Cookie/会话用 Android Keystore 加密；新版本未增加权限。
- 读取页面均为只读 GET；没有选课、评教、提交、修改教务数据的接口。
- 成绩单页面出现“学校登录会话已过期”时会清掉教务 Cookie；这是既有同步页一致的安全处理。需要重新登录时，登录由已有 `portal-sync` 页面完成，回到成绩单后点“重试”。

## 6. 代码地图

| 文件 | 职责 |
|---|---|
| `data/portal/PortalGradeModels.kt` | 学期、课程、统计与成绩表模型；`PortalGradeStats.from()` 统一统计口径 |
| `data/portal/PortalGradeParser.kt` | JS 字符串解码、严格 JSON 学期解析、HTML 成绩表解析 |
| `data/portal/EamsClient.kt` | 新增 `fetchGradeSemesters()`、`fetchGradeSheet()`，以及保留最终 URL 的 GET |
| `data/portal/PortalRepository.kt` | 会话检查/保存/失效处理，向 ViewModel 暴露两个只读方法 |
| `feature/portal/GradesViewModel.kt` | 状态机、自动回退一个学期、过期处理 |
| `feature/portal/GradesFilter.kt` | 纯本地搜索/状态筛选/排序，便于单测 |
| `feature/portal/GradesScreen.kt` | Compose 全屏页、学期下拉、统计、搜索/筛选/排序、详情弹窗 |
| `HFUTPlusApp.kt` / `SettingsScreen.kt` | 路由、我的页入口、AI 页面映射 |

## 7. 验证

- 单元测试：`PortalGradeParserTest` 10 项（含 JS 转义、空学期、坏 JSON、表头换序、绩点 0 统计、dataId 缺失等），`GradesFilterTest` 3 项。
- 自动化：`testDebugUnitTest` 122 项通过；`assembleDebug` 通过；Lint 通过（v0.24.0 最终验证时）。
- 真机（V2154A / Android 14）：从 v0.23.0（versionCode 28）覆盖安装到 v0.24.0（versionCode 29），未卸载、未清数据。已有统一身份认证会话有效时，成绩单页真实读取成功，显示学期、统计和课程列表；排序菜单可选择，真机实际验证了“成绩从高到低”排序与课程详情弹窗。
- 验证过程中教务会话随后过期，再进入成绩单显示“学校登录会话已过期”；“去教务登录”能打开验证码登录页。因为应用不保存统一身份认证密码，没有在真机上重新登录，之后需要本人重新登录后继续使用模拟/重复联调。
- V2564A 本轮未连接，仍为 v0.20.0。
- 未做：GPA 模拟器、成绩导出、评教/选课、WebVPN 路径、跨学期汇总。

## 8. 回退

Room 仍为 v3，没有数据库迁移，也没有新增加密文件。回退到 v0.23.0 会失去成绩单页面与 AI 的“成绩”口令；原有课表、考试倒数日、待办、校园卡、云运动与学习通 Cookie 不受影响。注意：v0.24.0 验证时失效的统一身份认证 Cookie 已在过期时由应用清除，回退不会恢复。
