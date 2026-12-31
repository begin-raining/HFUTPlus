# 日程、待办、收集箱整合（v0.16.0）

v0.16.0 把原来分散在底部导航的“待办”真正收进“日程”Tab，并新增独立的“收集箱”分区：

- 日历：课程、当天待办、倒数日、月历；
- 待办：有安排的任务（无论有没有截止日期）；
- 收集箱：随手记的草稿，不安排时间，不属于“待办”。

## 数据模型：`bucket` 而不是“日期为空就是收集箱”

`TodoItem` / `TodoEntity` 新增 `bucket` 字段：

```kotlin
enum class TodoBucket(val label: String) {
    TODO("待办"),
    INBOX("收集箱"),
}
```

- 旧版本的所有待办在迁移后都是 `TODO`，包括没有截止日期的待办；这避免升级后把已有任务误丢进收集箱。
- 收集箱条目明确是 `INBOX`，即使它的 `dueDate` 为空，也不会自动被当成普通待办。
- 编辑器里的“放到：待办 / 收集箱”可以显式移动条目。
- 收集箱条目的 `dueDate` 会被清空（数据库写入时强制为空）；从收集箱切换到“待办”后，截止日期字段才会出现，可以再设置日期。

Room 数据库从 v2 升到 v3：

```sql
ALTER TABLE todos ADD COLUMN bucket TEXT NOT NULL DEFAULT 'TODO'
```

新 schema 在 `app/schemas/com.hfutplus.companion.data.local.AppDatabase/3.json`，实体字段用
`@ColumnInfo(defaultValue = "TODO")` 与迁移保持一致。旧数据不会被清空。

## 界面

### 日程页

顶部标题仍是“日程”，下面变成等宽的三段切换：**日历 / 待办 / 收集箱**。

- 只有“日历”分区显示“今天 / 月历”按钮、周/月导航和日期条；
- 左右滑动只绑定在日历内容上，在待办/收集箱里不会误改日历日期；
- 原来的“日程顶部待办按钮”和全屏 `todo` 路由都移除了；
- 首页快捷服务、首页待办卡片在跳转前写入 `AgendaSectionRequestStore` 的一次性请求，
  让日程 Tab 直接落到“待办”或“日历”分区；离开页面后再点底部“日程”仍可正常进入。

### 待办

- 顶部显示未完成/已完成数量，下面保留“全部 / 未完成 / 已完成”筛选。
- 右下角 `+` 打开添加对话框；可在对话框里直接选择放到待办或收集箱。
- 点条目的标题/备注区域打开编辑对话框；勾选框切换完成；垃圾桶删除。
- 支持标题、备注、截止日期、优先级、目标分区；日期格式仍是 `YYYY-MM-DD`，非法日期不会保存。
- 没有截止日期的待办仍显示“无日期”，因为“有没有日期”与“是不是收集箱”是两件事。

### 收集箱

- 顶部是常驻的快速输入框：“记点想法，点 + 收进来…”；提交后立即写入 `INBOX`，输入框清空。
- 条目与待办共用编辑器、完成状态、删除和筛选，但默认不显示“无日期”和低优先级标签。
- 点条目可编辑；在编辑器里把“放到”切成“待办”即可转为待办。
- 已完成/已处理的收集箱条目可切到“已完成”筛选查看。
- 收集箱条目不会出现在日历、首页待办卡片或 AI 上下文中；桌面小组件单独显示“收集箱 N 项”。

## 迁移与保留的数据

已在 vivo V2154A（Android 14）上从 v0.15.0（versionCode 19，Room v2）覆盖安装到
v0.16.0（versionCode 20，Room v3），验证：

- `PRAGMA user_version = 3`，`todos` 表包含 `bucket` 列，默认值 `'TODO'`；
- 原有 6 条待办迁移后全部是 `TODO`（其中 5 条未完成、1 条已完成），没有丢失；
- 新建收集箱条目、编辑改到“待办”、删除测试条目均成功，最终清理回 6 条原有待办；
- 首页校园卡/水电/课表等原有数据仍在。

## 回退注意

v0.16.0 的数据库版本是 3；直接安装 v0.15.0 或更早版本会因 Room 版本回退而无法打开
数据库。回退前需要：

- 先导出/备份数据（当前版本尚未提供应用内导出功能），或
- 接受清空本地数据后重装旧版。

旧版 APK 仍保存在历史 Release 和本机归档中，但版本回退不是“无损回滚”。

## 关联代码

- `core/model/Models.kt`：`TodoBucket`、`TodoItem.bucket`
- `data/local/Entities.kt`、`Mappers.kt`、`AppDatabase.kt`：字段与 Migration 2→3
- `feature/todo/TodoViewModel.kt`：按分区 + 筛选查询，新增/编辑时写入目标分区
- `feature/todo/TodoSection.kt`：嵌入日程页的待办/收集箱界面与编辑器
- `feature/agenda/AgendaScreen.kt`：三段切换、分区请求消费与日历手势
- `feature/agenda/AgendaSection.kt`：`AgendaSection` 与跨页面请求 store
- `feature/home/HomeScreen.kt`：只展示 `TODO` 分区的未完成待办
- `widget/TodayWidget.kt`：小组件分别统计待办和收集箱
- `data/assistant/AssistantContextBuilder.kt`：只把 `TODO` 分区的任务发送给 AI

## 校验

- `compileDebugKotlin`、`assembleDebug`、`testDebugUnitTest`、`lintDebug` 通过。
- 新增 `TodoMapperTest`：bucket 往返映射、旧数据默认 TODO、未知值回退 TODO。
- 真机记录见 `docs/07-device-notes.md`。
