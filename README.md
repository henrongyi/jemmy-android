# 基米说 Jemmy

基米说（Jemmy）是一个 Android 端 AI 助手，目标是把多模型 API、第三方 OpenAI-compatible 中转站、联网检索、文件输入和本地工作目录能力放进一个轻量移动客户端里。

> 当前状态：Alpha。项目已可测试使用，但第三方中转站、联网读取、文件处理和 UI 交互仍会继续迭代。

## 功能

- 多模型 API：支持 OpenAI-compatible、Anthropic、Gemini、DeepSeek、Grok/xAI、Ollama 和自定义中转站。
- 模型选择：聊天页切换模型后会保存为默认选择，直到用户下一次切换。
- 第三方中转站：支持自定义 Base URL 和模型拉取。
- 联网检索：开启后客户端会判断是否需要搜索，并把检索结果注入给模型回答。
- 图片/文件：支持选择图片、相机拍照和文件输入，非图片文件会提取文本预览。
- 工作目录：支持 App 私有工作目录或用户选择的外部目录，写入前需要用户确认。
- 对话历史：支持历史对话、搜索、标题生成和基础管理。
- 主题：内置 Claude 风格和 DeepSeek 风格主题，支持深浅色。

## 截图

截图建议放在 `docs/images/`，然后在这里引用：

```md
![Home](docs/images/home.png)
![Chat](docs/images/chat.png)
![Settings](docs/images/settings.png)
```

## 下载

GitHub Release 里上传 APK：

- `app-release-v4.16-kimishuo-oss-fixes-20260504-155053.apk`

如果系统安装器安装失败，请反馈：手机型号、Android 版本、安装器报错、是否已安装旧版本。

## 配置 API

1. 打开 App。
2. 进入设置。
3. 进入 API 提供商。
4. 填入 API Key 和 Base URL。
5. 拉取模型。
6. 回到聊天页选择模型。

常见 Base URL：

| Provider | Base URL |
| --- | --- |
| OpenAI | `https://api.openai.com/v1` |
| DeepSeek | `https://api.deepseek.com/v1` |
| Grok / xAI | `https://api.x.ai/v1` |
| Gemini | `https://generativelanguage.googleapis.com/v1beta` |
| Anthropic | `https://api.anthropic.com/v1` |
| Ollama | `http://localhost:11434/v1` |

第三方中转站通常填写对方提供的 OpenAI-compatible 地址，例如 `https://example.com/v1`。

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
- 不要提交 API Key、keystore、`.jks`、`.env`、构建产物。
- 正式长期发布前建议使用固定 release keystore。

## 已知问题

- 当前 APK 使用本机 debug keystore 签名，适合 GitHub 测试分发；长期正式发布建议换固定 release keystore。
- 部分第三方中转站可能有非标准接口，需要继续收集兼容案例。
- 联网检索依赖外部搜索/网页服务，网络环境会影响可用性。
- 文件能力目前是受限工作目录模型，不是完整沙箱 Linux 环境。

## 路线图

- 更稳定的中转站兼容层。
- 更细的联网过程展示。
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
