# Codex Android

[English](README.en.md) · [连接指南](docs/connection-guide.md)

Codex Android 是一款非官方原生 Android 客户端。连接电脑上的 Codex App Server 后，你可以在手机上新建任务、继续会话、审批操作和查看代码差异。命令和文件操作在电脑上执行。

> [!WARNING]
> 本项目不是 OpenAI 官方产品，与 OpenAI 没有关联或背书
>
> 项目目前处于早期开发阶段，功能和兼容性可能随 Codex app-server 演进而调整

## 截图

| 页面 | 深色模式 | 浅色模式 |
| --- | --- | --- |
| 会话与流式活动 | <img src="docs/images/conversation.png" alt="Codex Android 深色模式会话页面" width="300"> | <img src="docs/images/conversation-light.png" alt="Codex Android 浅色模式会话页面" width="300"> |
| 侧边栏最近会话 | <img src="docs/images/recent-conversations.png" alt="Codex Android 深色模式侧边栏最近会话" width="300"> | <img src="docs/images/recent-conversations-light.png" alt="Codex Android 浅色模式侧边栏最近会话" width="300"> |
| 限额圆环详情 | <img src="docs/images/rate-limit-details.png" alt="Codex Android 深色模式限额圆环展开详情" width="300"> | <img src="docs/images/rate-limit-details-light.png" alt="Codex Android 浅色模式限额圆环展开详情" width="300"> |

## 项目状态

- 最低支持 Android 8.0（API 26）
- 在[本仓库的 Releases](https://github.com/ligb888/codex-android/releases) 查看已发布的 APK。若尚未发布，可按[构建](#构建)说明从源码生成 APK。
- app-server WebSocket 传输本身仍是实验性接口，不建议用于生产环境

## 功能

- 添加、编辑、删除并切换多个 Codex 服务端
- 使用 Android Keystore 加密保存 capability token
- 按项目分组或按列表显示会话，记住上次的显示方式。支持搜索、恢复、重命名、分叉、归档和删除会话
- 保存新任务和会话草稿，并选择服务端项目目录提交任务
- 流式展示回复、推理、计划、命令执行、文件修改和工具活动
- 在历史消息内快捷回复异步提问，并接收后台提问通知
- 排队发送下一回合消息，撤销待发送消息或撤回到草稿编辑
- 按文件查看本轮汇总差异，并区分终端输入与命令输出
- 查看子代理的任务、状态与结果，打开子会话并返回父会话
- 处理命令、文件、权限审批、用户问题和 MCP 确认请求
- 配置模型、思考深度、人格、审批策略、审批者和沙箱权限。新任务按服务器记住模型和思考深度
- 支持设备图片、图片地址、Skills、Apps、Plugins、快捷短语和 Shell 输入
- 预览、保存和分享服务端文件与图片
- 查看账号、使用额度和 Token 用量，并管理 Skills、Plugins 与 MCP 服务
- 支持任务完成与待审批通知
- 支持中文、英文和浅色、深色外观。首次启动根据系统设置选择，之后可在侧栏「⋮ → 设置」中更改

## 使用要求

- 运行应用需要 Android 8.0 或更高版本
- 服务端需要提供与当前客户端兼容的 Codex app-server
- Android 设备需要能够访问服务端 WebSocket 地址
- 手机与电脑需在同一可信局域网内，或通过加密通道连接

## 配置服务端

1. 在电脑上确认 Codex CLI 能正常对话，按[连接指南](docs/connection-guide.md)生成令牌并启动服务。
2. 在手机侧栏选择「添加服务器」，填写电脑的 WebSocket 地址和能力令牌，测试连接后保存。
3. 点「新建任务」，选择电脑上的项目目录，先发一条只读请求确认路径。

## 安全说明

- `ws://` 不提供传输加密，令牌和消息内容可能被同一网络中的其他设备截获
- 远程连接请使用 `wss://`、SSH 端口转发或 加密私网
- 不要将 app-server 直接暴露在公共网络或不可信的共享网络中
- capability token 仅用于客户端到 app-server 的连接认证，不要复用 Codex 账号凭据或 OpenAI API Key
- capability token 在 Android 设备上使用 Android Keystore 和 AES-GCM 加密保存

## 构建

构建环境要求

- JDK 26
- Android SDK 37
- 使用仓库提供的 Gradle Wrapper，无需单独安装 Gradle

构建 Debug APK。Windows PowerShell 用户请将下文的 `./gradlew` 换成 `.\gradlew.bat`。

```bash
./gradlew :app:assembleDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`

通过 Android SDK Platform Tools 安装 APK

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

运行单元测试

```bash
./gradlew :app:testDebugUnitTest
```

## 连接异常排查

生产版本通过 Logcat 的 `CodexConnection` 标签记录连接失败、非主动断开、请求超时和会话恢复失败，正常连接、消息收发和主动取消不记录

```bash
adb logcat -d -v threadtime 'CodexConnection:W' '*:S'
```

日志包含连接编号、服务器内部 ID、失败阶段与耗时、恢复进度、待响应请求数及事件消费状态，同一连接的终止异常只记录一次，同类请求超时或恢复失败按连接和操作限频至每分钟一次，不输出地址、Token、消息正文、请求参数或原始异常消息

## 协议

客户端使用省略 `jsonrpc` 字段的 JSON-RPC 2.0 消息，并在每条连接上完成 `initialize` 和 `initialized` 握手

承载 Android 连接的 WebSocket 传输由上游标记为 experimental 和 unsupported

协议详情参见 [Codex App Server 文档](https://learn.chatgpt.com/docs/app-server) 和 [Codex app-server 源码](https://github.com/openai/codex/tree/main/codex-rs/app-server)

## 技术栈

- Kotlin 2.3 与 Android Gradle Plugin 9 内置 Kotlin
- Jetpack Compose 与 Material 3
- Navigation Compose 类型安全路由
- Coroutines 与 StateFlow
- Room 与 DataStore Preferences
- Android Keystore AES-GCM
- Java-WebSocket
- kotlinx.serialization JSON

## 工程结构

```text
app/src/main/java/com/hebo/codex
├── data/local     本地数据库、服务端配置与 Token 加密
├── data/remote    WebSocket、JSON-RPC 与协议映射
├── domain         仓库、会话状态与业务模型
└── ui             Compose 页面、组件与主题
```

## 贡献

欢迎通过 Issue 报告问题或提出建议，也欢迎提交 Pull Request。涉及较大范围的功能或架构调整时，建议先通过 Issue 讨论方案

## 许可证

本项目基于 [Apache License 2.0](LICENSE) 开源
