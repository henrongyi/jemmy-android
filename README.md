# 基米说 Jemmy

基米说（Jemmy）是一个 Android 端多模型 AI 助手。它的目标不是再做一个网页壳聊天 App，而是把第三方 OpenAI-compatible 中转站、多家官方 API、联网检索、文件输入、本地工作目录和手机端 Skills 放进一个轻量、可自托管、可二次开发的移动客户端里。

> 当前状态：Alpha。项目已经可以日常测试，但模型兼容、联网读取、文件工具和交互细节仍在快速迭代。

## 核心竞争力

- **移动端优先**：基米说从 Android 手势、底部输入框、历史页、设置页和深浅色主题开始设计，不是桌面端简单缩放。
- **中转站友好**：支持 OpenAI-compatible、Responses、Anthropic fallback、自定义 Base URL 和模型拉取，目标是适配尽可能多的第三方中转站。
- **多模型统一入口**：内置 OpenAI、Anthropic、Gemini、DeepSeek、Grok/xAI、Ollama，也支持自定义 OpenAI / Anthropic 提供商。
- **联网由客户端执行**：模型需要实时信息时，App 负责搜索、读取网页、整理来源，再把结果交给模型，回答里可以展示联网痕迹。
- **受控工作目录**：模型可以申请写入、删除、下载文件，但所有动作都限制在 App 工作目录或用户选择目录内，并且执行前需要用户确认。
- **手机端 Skills**：兼容 Claude Code / opencode / agentskills 风格的 `SKILL.md`，支持在手机里安装、启停、删除，让模型按任务调用不同能力。
- **本地优先、无账号绑定**：API Key、对话、Skills、全局指令和工作目录设置保存在本机，不依赖基米说服务器账号。
- **开源可改**：项目结构保持普通 Android / Kotlin / Compose 工程形态，方便自己换图标、改主题、接新 Provider 或加工具。

## 功能概览

- 多模型 API：OpenAI-compatible、Anthropic、Gemini、DeepSeek、Grok/xAI、Ollama、自定义中转站。
- 模型选择：聊天页直接切换模型，并保存为默认选择。
- 联网检索：支持自动/手动联网，检索过程会写入思考/来源面板。
- 图片/文件：支持图片、相机和任意文件输入，文本类文件会提取内容摘录。
- 工作目录：支持 App 私有目录和用户选择的外部目录，写入/删除/下载前确认。
- Skills：支持内置 Skills、自定义 Skills、URL 安装、文件安装、启停、删除。
- 对话历史：支持历史列表、搜索、新建对话和基础管理。
- 全局指令：设置一次后，所有模型和所有对话都会优先遵守。
- 主题：内置 Claude 风格和 DeepSeek 风格，支持跟随系统、浅色、深色。

## 界面预览

截图建议放在 `docs/images/`。你可以把当前这 7 张截图按下面文件名保存；文件名匹配后，下面的预览表会在 GitHub README 中自动显示：

| 页面 | 建议文件名 | 说明 |
| --- | --- | --- |
| 新对话首页 | `docs/images/01-new-chat-dark.jpg` | 顶部导航、模型入口、联网悬浮按钮、底部输入框。 |
| 历史对话 | `docs/images/02-chats-dark.jpg` | 搜索历史、新建对话、设置入口、批量管理入口。 |
| 设置上半部分 | `docs/images/03-settings-top-dark.jpg` | 全局指令、工作目录、API 连接、主题设置。 |
| 设置下半部分 | `docs/images/04-settings-bottom-dark.jpg` | 联网、思考显示、API 提供商、Skills、隐私和关于。 |
| Skills 管理 | `docs/images/05-skills-dark.jpg` | 新建、URL 安装、文件安装、启停 Skills。 |
| API 提供商 | `docs/images/06-providers-dark.jpg` | 内置 Provider 和自定义 Provider。 |
| 对话效果 | `docs/images/07-chat-answer-dark.jpg` | 思考面板、复制按钮、模型回答展示。 |

| 新对话首页 | 历史对话 | 设置 | Skills |
| --- | --- | --- | --- |
| <img src="docs/images/01-new-chat-dark.jpg" width="210" alt="新对话首页"> | <img src="docs/images/02-chats-dark.jpg" width="210" alt="历史对话"> | <img src="docs/images/03-settings-top-dark.jpg" width="210" alt="设置页"> | <img src="docs/images/05-skills-dark.jpg" width="210" alt="Skills 管理"> |

| 设置下半部分 | API 提供商 | 对话效果 |
| --- | --- | --- |
| <img src="docs/images/04-settings-bottom-dark.jpg" width="210" alt="设置下半部分"> | <img src="docs/images/06-providers-dark.jpg" width="210" alt="API 提供商"> | <img src="docs/images/07-chat-answer-dark.jpg" width="210" alt="对话效果"> |

## 按钮说明

完整交互说明见 [docs/interaction-guide.md](docs/interaction-guide.md)。

### 新对话页

| 按钮 | 作用 |
| --- | --- |
| 左上角三条杠 | 进入历史对话页。 |
| 顶部模型/标题区域 | 展示当前聊天入口和当前模型语境。 |
| 右上角星光 | 开启/关闭思考过程与工具痕迹显示。 |
| 右上角搜索 | 搜索当前对话内容。 |
| 右侧悬浮地球 | 开启/关闭联网检索。 |
| 输入框左下角加号 | 添加图片、相机拍照或选择文件。 |
| 模型胶囊按钮 | 在聊天中切换模型。 |
| 发送按钮 | 发送消息；生成中会变成停止按钮。 |

### 历史对话页

| 按钮 | 作用 |
| --- | --- |
| 返回箭头 | 回到当前对话。 |
| 齿轮 | 进入设置页。 |
| 勾选列表 | 进入历史对话编辑/批量管理模式。 |
| 搜索框 | 搜索历史对话标题和内容。 |
| 右下角新对话 | 创建一个新的空对话。 |

### 设置页

| 入口 | 作用 |
| --- | --- |
| 全局指令 | 设置所有对话、所有模型都要遵守的系统级偏好。 |
| 工作目录 | 选择模型可读写的受限目录。 |
| API 连接 / API 提供商 | 配置 Key、Base URL、拉取模型。 |
| 颜色模式 | 跟随系统、浅色、深色。 |
| 配色方案 | Claude / DeepSeek 主题切换。 |
| 联网 | 控制是否允许客户端搜索和读取网页。 |
| 思考显示 | 控制是否展示思考过程、联网来源和工具痕迹。 |
| Skills | 安装、启停、删除手机端 Skills。 |
| 隐私条款 / 关于我们 | 查看项目隐私说明和项目信息。 |

## 下载

当前测试 APK 位于本仓库的 `release/` 目录，也可以作为 GitHub Release 附件上传：

- `release/app-release-v4.19-kimishuo-interrupt-skills-download-20260504-222711.apk`
- SHA-256: `a79ed1f783b7c7b747edd8af519c899ca431b4703da95d0f050b0980dcd3e331`

如果系统安装器安装失败，请反馈：手机型号、Android 版本、安装器报错、是否已安装旧版本、是否通过 MT/Shizuku 能安装。

## 配置 API

1. 打开 App。
2. 进入历史对话页。
3. 点击齿轮进入设置。
4. 进入 `API 提供商`。
5. 填入 API Key 和 Base URL。
6. 拉取模型。
7. 回到聊天页，点击输入框里的模型胶囊切换模型。

常见 Base URL：

| Provider | Base URL |
| --- | --- |
| OpenAI | `https://api.openai.com/v1` |
| DeepSeek | `https://api.deepseek.com/v1` |
| Grok / xAI | `https://api.x.ai/v1` |
| Gemini | `https://generativelanguage.googleapis.com/v1beta` |
| Anthropic | `https://api.anthropic.com/v1` |
| Ollama | `http://localhost:11434/v1` |

第三方中转站通常填写对方提供的 OpenAI-compatible 地址，例如 `https://example.com/v1`。如果能拉模型但不能对话，请在 Issue 中附上 Provider 类型、Base URL 形态、模型 ID、错误提示和中转站文档链接。

## Skills 使用

基米说支持三种安装方式：

- 在设置页 `Skills` 中手动新建。
- 输入 GitHub 仓库、目录、`SKILL.md` 或 raw URL 安装。
- 从手机文件选择器导入本地 Skill 文件。

兼容目标：Claude Code / opencode / agentskills 风格 `SKILL.md`。当前重点兼容指令和 frontmatter；如果某个 Skill 依赖外部脚本、MCP、二进制工具，基米说不会直接执行这些危险能力，只会把 Skill 指令安全地交给模型。

## 自行编译

环境要求：

- Android Studio 或命令行 Android SDK
- JDK 17
- Android SDK 35

构建：

```bash
./gradlew :app:assembleRelease
```

调试构建：

```bash
./gradlew :app:assembleDebug
```

注意：

- 不要提交 `local.properties`。
- 不要提交 API Key、keystore、`.jks`、`.env`、构建中间产物。
- 正式长期发布前建议使用固定 release keystore。

## 已知问题

- 当前 APK 使用本机 debug keystore 签名，适合 GitHub 测试分发；长期正式发布建议换固定 release keystore。
- 部分第三方中转站可能有非标准接口，需要继续收集兼容案例。
- 联网检索依赖外部搜索/网页服务，网络环境会影响可用性。
- 文件能力目前是受限工作目录模型，不是完整沙箱 Linux 环境。
- Skills 目前重点兼容 `SKILL.md` 指令，不执行任意 shell 脚本。

## 路线图

- 更稳定的中转站兼容层。
- 更细的联网过程展示和来源管理。
- 更完整的文件读写确认 UI。
- 对话文件夹、批量整理和搜索体验优化。
- 更正式的 release 签名和自动化构建。

## 隐私

请阅读 [PRIVACY.md](PRIVACY.md)。

## 安全

请阅读 [SECURITY.md](SECURITY.md)。

## 贡献

请阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。

## License

本项目使用 Apache License 2.0，见 [LICENSE](LICENSE)。

## 作者说

作者本人为高中生 会半吊子编程，这个项目创意由作者想出，大模型负责代码，50%代码为deepseek所写，后经历了gpt5.5 claude opus4.7 kimik2.6的增加删改写出，作者会不定时维护更新
