# AI 管家

## 为什么内置，不拆独立 App

AI 管家的价值来自“知道课表、待办、余额、水电、天气”。这些数据都在主 App 的 Room/DataStore 中，拆成独立 App 会引入：

- 数据同步/跨进程读取；
- 重复登录与权限；
- 两套通知/小组件；
- 两个 APK 的版本兼容。

所以当前采用：**一个 APK + 逻辑独立的 `feature/assistant` 模块 + 第 5 个底部 Tab**。  
如果以后要面向非合工大学生，或需要常驻后台 agent，再通过 `AssistantGateway` 抽出独立端。

## 结构

```text
feature/assistant/
  AssistantScreen.kt        聊天界面、图片预览、确认框
  AssistantViewModel.kt     会话状态、模型/本地切换、动作确认、页面导航事件
  AssistantImageLoader.kt   系统 Photo Picker 选图后的 EXIF/缩放/JPEG 压缩
  LocalAssistant.kt         离线规则回答和本地命令
data/assistant/
  AssistantContextBuilder.kt
  AssistantKeyStore.kt      Key 的 Keystore 加密存储
  AssistantRequestFactory.kt 文本/多模态请求体和系统提示词
  AssistantReplyParser.kt  reply + actions 解析
  OpenAiCompatibleAssistantGateway.kt
core/model/AssistantPage.kt AI 可打开的页面白名单
```

`AssistantGateway` 仍然是可替换接口；`AppContainer` 负责装配。完整的用户使用方法、命令示例和边界见 [AI 管家使用与安全能力](25-ai-assistant-usage.md)。

## 上下文

只发送必要信息：

```text
学期/周次、当前时间
本周课程
未完成待办（最多 20 条）
校园卡余额、电费、水控
天气
```

不含：学号、密码、token、完整账单、剪贴板、相册。

设置页可以分别关闭“课表/待办/余额/天气”的发送。聊天页顶部会显示“将发送：…”，点击可预览完整文本。

v0.22.0 起，用户主动点图片按钮并选择的单张图片会随当条消息发送（压缩、纠正 EXIF 方向、转为 JPEG 后以 `image_url` data URL 形式）；未点发送不会上传，也不进入常驻上下文或数据库。

## 模型配置

默认 DeepSeek：

```text
Base URL: https://api.deepseek.com
模型: deepseek-chat
```

也支持任何 OpenAI 兼容的 `/chat/completions` 端点。

已验证的小米 MiMo 配置：

```text
Base URL: https://api.xiaomimimo.com/v1
模型: mimo-v2.6-pro
```

v0.6.0 支持主用/备用两套配置，Key 分开加密保存：

- 主用：DeepSeek `https://api.deepseek.com` / `deepseek-chat`
- 备用：小米 MiMo `https://api.xiaomimimo.com/v1` / `mimo-v2.6-pro`

主用失败（Key 无效、限流、断网、5xx）会自动尝试备用；回答下方标注实际使用的模型。

API Key：

- 只保存在 `assistant_secure.xml`，AES-GCM + Android Keystore；
- 不进入 Room、DataStore、日志、Git；
- 云备份/设备迁移排除；
- 设置页可清除。

## 本地降级

没有 Key、模型关闭、断网、401/超时等情况，自动使用 `LocalAssistant`：

- 今天/明天/指定星期几的课；
- 本周空档；
- 未完成待办；
- 校园卡/电费/水控；
- 天气/是否带伞。

v0.22.0 起，本地命令还可以不经过模型：

- “打开课表”“去日程”“打开待办”“我要跑步”“打开账单”“打开倒数日”“打开考试同步”“打开成绩单”等白名单页面，本地识别后直接切换；
- “加个待办：明天交概率论作业”（或今天/后天/显式 `截止 YYYY-MM-DD`）生成待办提案，确认后写入；收集箱用“加个收集箱：买水”；
- 付款码、充值/缴费/支付、登录/密码/验证码、自动跑步/代跑、自动签到、清空数据、安装更新等口令只返回手动操作提示，不执行。

这样“没配模型”不是不可用，只是不能问开放问题、识别图片或处理复杂日期。详细命令表见 [AI 管家使用与安全能力](25-ai-assistant-usage.md)。

## 学习通通知同步

v0.7.0 新增 `StudyNotificationListener`：

- 用户在系统“通知使用权”里授权；
- 只监听 `com.chaoxing.mobile` / `com.chaoxing.mobile.student` 的系统通知；
- 把标题/正文转成待办，备注标记“来自学习通通知”；
- 不登录学习通、不读取收件箱接口；
- 只有学习通实际发出系统推送时才会触发；没有推送的消息不会同步。

设置页可以开关和跳转授权页。

## 隐私与写操作

v0.5.0 只读；v0.6.0 加入结构化动作；v0.22.0 扩展为：

```json
{"type":"open_page","page":"timetable"}
{"type":"add_todo","title":"整理概率论错题","due":"...","bucket":"TODO|INBOX"}
{"type":"due_todo","todo_id":123,"due":"..."}
{"type":"complete_todo","todo_id":123}
{"type":"add_countdown","title":"放假","date":"..."}
```

模型只能返回提案；App 弹“确认执行这些操作？”，确认后才写入 Room 或倒数日，或者打开白名单页面。未知动作、危险页面和非法日期会被解析器忽略。

本地命令里的页面切换不需要确认（明确、可预测、不会执行写操作）；本地生成的可选待办/收集箱提案仍先确认。付款码、充值、登录/密码、自动执行、删除和安装更新不在动作集合内。

本地/模型上下文均不包含账号凭据或完整密码；图片是单独的用户授权附件，只有点发送时才上传。图片中的文字不会被当作指令，模型只能用它们作为资料。

## 测试

- 本地规则：`LocalAssistantTest`（待办、水控低余额、天气带伞、上下文摘要/预览）。
- 本地命令：`LocalAssistantCommandTest`（白名单页面、普通问题不误触、明确日期添加待办/收集箱、拒绝资金/账号/自动执行口令）。
- 请求与解析：`AssistantRequestFactoryTest`（文本/图片请求体、提示词）、`AssistantReplyParserTest`（页面、待办、倒数日、未知动作、畸形字段）。
- 模型接口需要用户自己的 Key 才能做真机联调；未配置时只验证本地模式和图片本地回退。v0.22.0 真机未配置模型，实际识图与模型动作没有进行云端口径验证。

## 限制

- 非流式，长回答会等完整响应。
- 上下文没有做 token 精确计数，只做了条数/课程数截断。
- 离线规则是关键词/短口令匹配，不是自然语言理解；复杂日期表达交给模型。
- 不内置共享 Key；如果以后多人使用，应走自己的后端代理，而不是把 Key 打进 APK。
- 模型上下文里的“今天”使用 Asia/Shanghai；v0.5.0 曾用 UTC，v0.5.1 已修复。
- 图片识别要求所选模型支持 OpenAI 兼容的 `image_url` 输入；默认主用 DeepSeek chat 等纯文本模型可能不支持，需在设置中更换为支持视觉的模型。每张图片只属于当前消息，不参与后续多轮上下文。
- 支付码、充值/缴费、账号登录、自动跑步/签到、删除数据、安装更新不在 AI 可执行范围；这是产品边界，不是功能缺口。
