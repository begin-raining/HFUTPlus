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
  AssistantScreen.kt        聊天界面
  AssistantViewModel.kt     会话状态、模型/本地切换
  LocalAssistant.kt         离线规则回答
data/assistant/
  AssistantContextBuilder.kt
  AssistantKeyStore.kt      Key 的 Keystore 加密存储
  OpenAiCompatibleAssistantGateway.kt
```

`AssistantGateway` 仍然是可替换接口；`AppContainer` 负责装配。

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

这样“没配模型”不是不可用，只是不能问开放问题。

## 学习通通知同步

v0.7.0 新增 `StudyNotificationListener`：

- 用户在系统“通知使用权”里授权；
- 只监听 `com.chaoxing.mobile` / `com.chaoxing.mobile.student` 的系统通知；
- 把标题/正文转成待办，备注标记“来自学习通通知”；
- 不登录学习通、不读取收件箱接口；
- 只有学习通实际发出系统推送时才会触发；没有推送的消息不会同步。

设置页可以开关和跳转授权页。

## 隐私与写操作

v0.5.0 只读；v0.6.0 加入结构化动作：

```json
{"type":"add_todo","title":"整理概率论错题","due":"..."}
{"type":"due_todo","todo_id":123,"due":"..."}
{"type":"complete_todo","todo_id":123}
```

模型只能返回提案；App 弹“确认执行这些操作？”，确认后才写入 Room。  
本地规则模式不会产生写操作。

## 测试

- 本地规则：`LocalAssistantTest`（待办、水控低余额、天气带伞、上下文摘要/预览）。
- 模型接口需要用户自己的 Key 才能做真机联调；未配置时只验证本地模式。

## 限制

- 第一版非流式，长回答会等完整响应。
- 上下文没有做 token 精确计数，只做了条数/课程数截断。
- 离线规则是关键词匹配，不是自然语言理解。
- 不内置共享 Key；如果以后多人使用，应走自己的后端代理，而不是把 Key 打进 APK。
- 模型上下文里的“今天”使用 Asia/Shanghai；v0.5.0 曾用 UTC，v0.5.1 已修复。
