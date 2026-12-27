# 真机验收记录

## 设备

- 型号：vivo V2564A
- Android：16（SDK 36）
- 分辨率：1440 × 3168
- 密度：640 dpi（约 360dp 宽）
- 连接方式：USB 调试，`adb devices` 可见
- 当前安装包：`com.hfutplus.companion` / 0.1.0

## 已验证

- `adb install --no-streaming -r -t --user 0 app-debug.apk` 可安装。
- 冷启动成功，首屏“第 13 周”真实课表正常渲染。
- 已对照教务系统核对第 1 周/第 13 周课程、教室、周次。
- 已核对作息：1-2 节 08:00-09:40，3-4 节 10:00-11:40，5-6 节 14:00-15:40，7-8 节 16:00-17:40。
- 课表：7 天 × 12 节、课程卡片、日期、当前周、周切换。
- 日程：周日期条、当天课程空状态、当天/逾期待办。
- 待做：列表、筛选、完成状态、添加弹窗。
- 我的：外观切换（浅色/深色/跟随系统）、学期设置、校园卡占位、关于。
- 深色模式：顶部渐变已修复，网格线可见。
- 小组件 provider 已注册（`dumpsys appwidget` 可见 `TodayWidgetReceiver`）。
- 最终版已覆盖安装，真实课表数据保留。
- 慧新易校自动读取已验证：App 内输入学号/密码 → 登录 → `queryCard` → 余额 106.23 元写入设置页。
- 账号/密码/token 只存在 `campus_card_secure.xml`，AES-GCM + Android Keystore；`run-as` 检查未发现明文。
- 低余额通知已验证：临时把阈值调到高于余额，系统通知成功出现；随后恢复阈值 30 元。
- v0.3.0 接口已用本人账号实测：账单 214 笔/本月支出 132.57 元；电费剩余 59.99 度；水控余额 1.84 元；天气 API 返回 15.1°C、降雨概率 100%。
- v0.3.0 已在真机安装点验：账单页 200 笔、本月支出 132.57 元；电费 59.99 度；水控 1.84 元；充值 WebView 能打开电费/水控缴费页；课表天气条显示“毛毛雨 15°、降雨概率 100%”。
- v0.3.0 通知实测：降雨通知 id=4201、水控低余额 id=4103 均成功 post；通知通道 `weather_rain`、`utility_low_balance` 已创建。
- v0.4.0 实测：账单分类（餐饮 88.80/其他 28.00/学习 15.50）、单笔详情；电费阈值改为 12.50 后立即生效，再恢复 10.00；校园卡“去充值”能打开支付宝，Android 11+ 需在 manifest 加 `<queries>` 才能检测到支付宝。
- v0.5.0/v0.5.1 真机点验：第 5 个“管家”Tab、5 个底部导航、本地规则回答、AI 配置弹窗、Key 保存状态均正常。
- v0.5.1 云模型实测：DeepSeek 返回“今天周一有 3 门课”，上下文日期已使用 Asia/Shanghai；此前 v0.5.0 误用 UTC 回答成“周日”，已修复。
- v0.6.0 实测：主用 DeepSeek 正常；临时把主用 Base URL 改坏后自动切到小米 MiMo；模型提案“添加交概率论作业（截止 12-08，高优先级）”，确认后出现在待做列表；测试待办已删除。
- v0.6.1 实测：课表左侧显示 08:00/08:55/10:00/10:55/14:00/14:55/15:50/16:45；日程显示 08:00-09:40、10:00-11:40；课表左滑到第 15 周、日程左滑到 12/09。
- v0.7.0 实测：学习通通知监听服务已在系统“通知使用权”中启用（`enabled_notification_listeners` 可见）；设置页“通知读取已授权”并打开开关。未伪造学习通真实通知，因此转待办链路待收到真实推送后验证。
- v0.10.0 接口实测：新 `snoNew` 登录成功；`getCampusCards` 返回余额；电费 408=39.55 度、浴室 448=10.88 元、洗衣机 416=13.30 元；`blade-pay/pay` 带签名 step1/step2 成功（未提交 step3，未扣款）。
- v0.10.0/v0.11.0 构建 APK 时 ADB 设备断开，尚未完成真机安装/UI 点验；手机重连后需先确认 APK 更新、生活缴费绑定页、新配色和倒数日。
- 双 Key 在 `assistant_secure.xml` 中为密文；源码/Git 无明文 Key。
- 慧新易校包名：`com.synjones.mobilegroup.ECampus`；账单/统计界面已看，账单接口还未接。

## 本机注意

- 当前 Windows 用户的 `C:\Users\huang\.android` 对部分 Java 进程写入受限，构建时用：
  `-Duser.home=E:\DSH_WorkSpace\_toolchain\userhome`。
- `adb` 写 `C:\Users\huang\AppData\Local\Temp\adb.log` 会失败，运行前设置：
  `$env:TEMP = 'E:\DSH_WorkSpace\_toolchain\tmp'`。
- vivo 覆盖安装可能弹系统确认；如果返回 `INSTALL_FAILED_ABORTED: User rejected permissions`，需要在手机上点“允许/安装”，不要绕过。
- 截屏用 `adb shell screencap -p /sdcard/x.png` + `adb pull`，不要用 PowerShell `>` 重定向（会写成 UTF-16 导致图片损坏）。

## 截图

- `docs/images/app-light.png`
- `docs/images/app-week1.png`
- `docs/images/app-agenda.png`
- `docs/images/app-todo.png`
