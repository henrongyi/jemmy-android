# JemmyChat

JemmyChat 是一个 Android 端多模型 AI 助手，面向手机端聊天、联网检索、文件输入、工作目录、Skills、MCP 和辅助模型协作。

> 当前状态：Alpha。项目已经可以安装测试，但模型兼容、搜索体验、交互细节和辅助能力仍在持续完善。

## 主要特点

- **一键拉取模型**：在供应商里填好 Key 和 Base URL 后，可直接拉取模型并在列表里管理。
- **模型能力测试**：支持探测模型是否能聊天、看图、生成图像、语音、联网和工具调用。
- **辅助模型配置**：可为视觉识别、图像生成、标题生成、TTS、realtime 等能力单独指定模型。
- **搜索由客户端执行**：先分析，再搜索，再归纳，搜索结果和来源会展示在聊天记录里。
- **MCP 服务器**：支持配置本地/远程工具服务器，便于扩展文件、自动化和外部能力。
- **Skills**：支持安装、启停、删除 `SKILL.md` 风格技能。
- **本地优先**：对话、Key、设置和工作目录默认保存在本机。
- **持续维护**：项目还在早期阶段，后续会继续升级稳定性、兼容性和交互细节。

## 截图

| 首页 | 设置页 | 对话页 |
| --- | --- | --- |
| <img src="docs/images/01-home-light.jpg" width="240" alt="首页截图"> | <img src="docs/images/02-settings-light.jpg" width="240" alt="设置页截图"> | <img src="docs/images/03-chat-light.jpg" width="240" alt="对话页截图"> |

## 快速开始

1. 安装 APK 或自行编译。
2. 进入设置，添加模型供应商。
3. 拉取模型并选择默认模型。
4. 可选：配置搜索服务、辅助模型、MCP 和 Skills。
5. 回到首页开始聊天。

## 构建

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

## 下载与发布

建议在 GitHub Release 同时提供：

- Release APK
- `checksums.txt`
- 简短的更新说明

如果你准备把仓库公开，建议把仓库展示名改为 `JemmyChat`，并补充 `Topics`：

- `android`
- `kotlin`
- `jetpack-compose`
- `ai-assistant`
- `chat`
- `mcp`
- `skills`
- `openai-compatible`

## 隐私

请阅读 [PRIVACY.md](PRIVACY.md)。

## 安全

请阅读 [SECURITY.md](SECURITY.md)。

## 贡献

请阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 许可

本项目使用 Apache License 2.0，见 [LICENSE](LICENSE)。
