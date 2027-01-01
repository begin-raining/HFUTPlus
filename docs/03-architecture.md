# 架构与扩展点

## 技术栈

| 层 | 选择 | 原因 |
|---|---|---|
| 语言 | Kotlin 2.2 | Android 主流、协程/Flow 生态成熟 |
| UI | Jetpack Compose + Material 3 | 声明式、易复刻卡片/网格、迭代快 |
| 架构 | MVVM + 单向数据流 | UI 只读 State，事件向上 |
| 本地库 | Room | SQLite 的类型安全封装，支持 Flow |
| 设置 | DataStore Preferences | 轻量、异步、无 SharedPreferences 坑 |
| 后台 | WorkManager | 小组件刷新、后续提醒，兼容 Doze |
| 小组件 | Glance | Compose 风格 App Widget |
| 网络 | Retrofit + OkHttp + kotlinx.serialization | 主流、可替换、易写拦截器 |
| HTML 解析 | Jsoup 1.18.3（MIT） | 解析教务/门户静态页面表格，不执行脚本 |
| DI | 手写 `AppContainer` | 当前规模足够；学习者能看清依赖图 |

## 分层

```text
┌──────────────────────────────────────────────┐
│ Compose UI (feature/*)                        │
│  Screen → ViewModel → UiState                 │
└──────────────────────┬───────────────────────┘
                       │ Flow / suspend
┌──────────────────────▼───────────────────────┐
│ Repository (data/repository)                  │
│  CourseRepository / TodoRepository            │
│  SettingsRepository                           │
└───────────────┬──────────────────┬────────────┘
                │                  │
┌───────────────▼──────┐  ┌────────▼────────────┐
│ Room (data/local)    │  │ DataStore           │
│  courses/sessions/   │  │ semester/card/AI    │
│  todos               │  │                     │
└──────────────────────┘  └─────────────────────┘

外部系统（未来）：
  CampusCardGateway → 慧新易校适配器
  LedgerGateway     → 记账 App
  AssistantGateway  → 大模型
  DshBridgeGateway  → 电脑端 DSH
```

## 关键设计

### 1. 离线优先，单一事实源

课表和待办以 Room 为唯一事实源。网络只负责“同步到 Room”，UI 永远读 Room。这样：

- 断网可用。
- 接口失败不影响已缓存数据。
- 导入可以先写临时表/事务，再切换。

### 2. 时间不是字符串

- `LocalDate` 表示日期，`LocalTime` 表示节次时间。
- 数据库存 `epochDay`，避免时区/格式问题。
- “当前周”由 `第 1 周周一 + 今天` 计算，绝不硬编码。
- `WeekPattern` 负责解析 `1-16`、`1-16单`、`1,3,5-9`。

### 3. 课程与时间段分离

`courses` 存课程元数据（名称、教师、颜色）；`sessions` 存“某天第几节、哪几周、哪个教室”。

一门课可能有多个时间段，一个时间段也可能换教室（未来可加 `room` 到 session 级别，现在已经如此）。

### 4. UI 三模式共享数据

- 课表模式：按周 × 天 × 节次渲染。
- 日程模式：按天筛选 session + todo，渲染时间线。
- 待做模式：只读 todo，按截止日期/优先级排序。

三个 ViewModel 都从同一个 repository 组合 Flow，不复制数据。

### 5. 外部接口用端口隔离

`core/model/Ports.kt` 定义纯 Kotlin 接口：

```kotlin
interface CampusCardGateway { ... }
interface LedgerGateway { ... }
interface AssistantGateway { ... }
interface DshBridgeGateway { ... }
```

当前全部注入 `Unconfigured*` 空实现，UI 读 `isConfigured`，避免“看起来能点，其实没接”。

### 6. 小组件

- `TodayWidget` 直接读 Room/DataStore 的快照。
- `WidgetUpdateScheduler` 每 30 分钟刷新一次；`MainActivity.onResume` 也会触发一次。
- 小组件点击打开 `MainActivity`。
- 不在小组件里做网络请求；未来同步完成后再刷新。

## 数据库 Schema（v1）

```sql
courses(
  id INTEGER PK AUTOINCREMENT,
  name TEXT NOT NULL,
  teacher TEXT NOT NULL,
  colorIndex INTEGER NOT NULL
)

sessions(
  id INTEGER PK AUTOINCREMENT,
  courseId INTEGER NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
  dayOfWeek INTEGER NOT NULL,      -- 1=周一, 7=周日
  startPeriod INTEGER NOT NULL,    -- 1..12
  endPeriod INTEGER NOT NULL,
  room TEXT NOT NULL,
  weeks TEXT NOT NULL              -- "1-16", "1-16单"
)

todos(
  id INTEGER PK AUTOINCREMENT,
  title TEXT NOT NULL,
  notes TEXT NOT NULL,
  dueDateEpochDay INTEGER NULL,
  priority INTEGER NOT NULL,       -- 1低 2中 3高
  isDone INTEGER NOT NULL,
  createdAtEpochDay INTEGER NOT NULL
)
```

迁移策略：v1 之后每次 schema 变化都写 `Migration`，禁止 `fallbackToDestructiveMigration`。

## 线程与生命周期

- Room 查询返回 `Flow`，在 `viewModelScope` 中 `stateIn(WhileSubscribed(5s))`。
- 写操作 `viewModelScope.launch`，Room 自己切 IO。
- 种子数据在 `AppContainer` 的 IO scope 中执行，只执行一次（DataStore `seeded` 标记）。
- 小组件 `CoroutineWorker` 中读 Flow 的 `first()`。

## 为什么现在不拆多模块

当前代码量小，单模块 + 清晰包边界更容易学习和调试。等出现以下信号再拆：

- 编译时间明显变长（>2 分钟）。
- 多人协作，feature 之间频繁冲突。
- 需要复用课表组件到第二个 App。
- 需要单独的动态特性/插件。

拆分顺序建议：`:core:model` → `:core:designsystem` → `:data` → `:feature:timetable` → `:feature:agenda` → `:feature:todo`。

## 安全

- 不存学校密码。
- 未来会话存储用 Android Keystore + 加密 DataStore；禁止明文 SharedPreferences。
- 网络日志只在 debug 构建开启，且脱敏。
- 备份规则排除安全存储文件。
- 大模型请求发送最少必要上下文；先给用户预览“将发送什么”。

## 测试策略

- 单元测试：`WeekPattern`、`TimeUtils`、导入解析器、余额阈值。
- Room 测试：DAO 关系、级联删除、排序。
- Compose UI 测试：课表周切换、待办添加/完成、设置保存。
- 手动验收：真机冷启动、断网、旋转、深色模式、小组件。

## 构建与版本

- `compileSdk 36` / `targetSdk 36` / `minSdk 26`。
- JDK 21。
- AGP 8.13.2 + Gradle 8.13。
- 依赖版本集中在 `gradle/libs.versions.toml`。
- `local.properties` 不入库。
