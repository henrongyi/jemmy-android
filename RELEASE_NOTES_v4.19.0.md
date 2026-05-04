# 基米说 v4.19.0

本轮重点：修复询问 Skills / 下载 / GitHub 时卡住、补齐可中断生成、增强手机端 Skills 安装兼容、加入消息复制/选择、增加思考显示开关。

## Fixed

- 修复 Skills、下载、GitHub 相关问题会被客户端规则强制触发长链路联网检索，导致对话长时间停在“思考中”的问题。
- 修复停止按钮只能取消 UI 状态、旧请求仍可能继续写回消息的问题。
- 修复被中断的 assistant 占位消息可能进入历史上下文，导致下一轮对话串到上一次未完成回答的问题。
- 为 OpenAI-compatible、Gemini、Anthropic 流式回调补充取消判断，停止后不再向已关闭通道继续写事件。
- 修复普通“Skills 是什么 / 下载功能怎么用”这类问题也触发联网规划的误判。

## Added

- 回答中发送按钮在生成时作为停止按钮使用：停止后删除当前 assistant 占位回答和思考内容，保留用户消息，下一轮从干净上下文继续。
- 对话页顶部新增“思考显示”开关，也可在设置页控制；关闭后隐藏思考/联网来源面板。
- 用户消息支持长按选择；用户和模型消息都增加“复制”按钮。
- 聊天中直接识别 Skill 安装 URL：用户要求安装 Claude Code / opencode / agentskills 风格 Skill 且带 URL 时，App 先抓取 `SKILL.md`，再显示确认卡片，确认后才安装。
- Skills URL 安装增强：支持 GitHub 仓库、目录、blob、raw URL，并递归发现仓库内多个 `SKILL.md`。
- Skills Markdown 解析增强：支持 `---` frontmatter 中的 `name`、`description`、`when_to_use` / `when-to-use`、`keywords`。

## Changed

- 联网搜索客户端改为短超时，避免单个搜索引擎或网页读取拖住整个回答。
- 下载到工作目录改用独立下载客户端，搜索短超时不再影响较大文件下载。
- 联网触发条件收紧：只有明确搜索、实时信息、URL、GitHub/仓库等意图才进入联网规划。
- 联网结果读取来源数量减少，优先读取用户直接给的网址和前两个搜索结果，降低卡顿风险。
- 版本号升级到 `4.19.0 (22)`。

## APK

- `release/app-release-v4.19-kimishuo-interrupt-skills-download-20260504-222711.apk`
- SHA-256: `a79ed1f783b7c7b747edd8af519c899ca431b4703da95d0f050b0980dcd3e331`

## Compatibility

APK 内包含以下 ABI 原生库目录：

- `armeabi-v7a`
- `arm64-v8a`
- `x86`
- `x86_64`

因此本包是通用 APK，覆盖常见 32 位和 64 位 Android 设备。最低系统版本仍为 Android 8.0 / API 26。

## Verification

- `./gradlew :app:assembleDebug`: passed
- `./gradlew :app:assembleRelease`: passed
- `apksigner verify --verbose --print-certs`: v2/v3 passed
- `zipalign -c -p 4`: passed
- `aapt dump badging`: `versionCode=22`, `versionName=4.19.0`, `label=基米说`
- ABI check: APK contains `armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`
- `adb devices`: no connected device, so no device-side install test was run.
