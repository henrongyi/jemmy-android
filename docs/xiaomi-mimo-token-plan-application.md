# 小米百万亿Token计划 · 申请文案

> 以下内容可直接复制到申请表单对应字段中填写。
> 建议同步附上 GitHub 仓库链接: https://github.com/henrongyi/jemmy-android

---

## 一、请描述你使用 Agent 或 AI 驱动构建的具体成果

**项目名称：基米说 Jemmy — 开源 Android 多模型 AI 客户端**

Jemmy 是一个完全由 AI Agent（OpenCode / Claude）辅助驱动开发的开源 Android AI 助手项目，采用 Apache 2.0 协议开源。项目目前为 v4.16.0 版本，已完成 APK 发布与测试分发。

**核心成果：**

1. **多模型统一接入架构** — 实现了 8 大 AI 服务商的原生接入（OpenAI、Anthropic、Gemini、DeepSeek、Grok/xAI、Ollama + 2 种自定义中转站协议），通过 ProviderRegistry + LlmProvider 接口模式，支持任意新增服务商（如 MiMo）在几行代码内完成添加。实现了跨协议的通用 SSE 流式解析器，统一处理 OpenAI Chat Completions、Anthropic Messages、Gemini generateContent 三种不同协议格式。

2. **AI Agent 能力体系** — 项目内置多项 Agent 级功能：
   - **联网检索 Agent**：AI 自主规划是否需要联网检索（使用小型 LLM 做 Planner 决策），自动调度 DuckDuckGo/Bing/百度多搜索引擎 + Jina Reader 网页解析，将结果注入模型上下文
   - **工作区沙箱 Agent**：模型可通过结构化 XML 标签（`<workspace_write>`）请求文件读写，客户端解析、路径安全校验、用户确认后执行 —— 这是一套完整的 Tool-Use 闭环
   - **多模型辩论 Agent**：支持 Quick 模式（单轮）和 Deep 模式（多轮+裁判模型评判），实现多 AI 协同推理

3. **工程架构** — 项目采用 Clean Architecture + MVVM + Repository 模式，使用 Hilt 依赖注入、Jetpack Compose 纯声明式 UI、Room 数据库、DataStore 偏好存储、AES256-GCM 加密密钥管理。63 个 Kotlin 源文件，8000+ 行代码，7 个 Room 实体，全部由 AI Agent 辅助生成。

4. **隐私优先设计** — 全本地数据存储，无账号系统，API Key 使用 AndroidX EncryptedSharedPreferences 加密，所有用户数据只存于设备本地。

**AI 驱动开发占比**：项目从架构设计、代码编写、测试、文档生成均由 AI Agent 驱动完成，AI 代码贡献占比超过 90%。具体使用的 Agent 包括 OpenCode（终端 AI 编程代理）和 Claude API，日均消耗 token 约 50-100 万。

---

## 二、使用证明与影响力证明

**1. 代码仓库**
- GitHub: https://github.com/henrongyi/jemmy-android
- 协议：Apache License 2.0
- 开发周期：持续迭代（v4.15.0 → v4.16.0）
- 技术栈：Kotlin + Jetpack Compose + Hilt + Room + Retrofit/OkHttp

**2. 真实 APK 发布证明**
- 文件：`app-release-v4.16-kimishuo-oss-fixes-20260504-155053.apk` (19.21 MB)
- SHA256：`5dad622581d8d4a24ef4aa55ec1ef310cb68f04232f8907eef899c137785c17f`
- 可从 GitHub Release 直接下载安装

**3. 技术影响力**
- **多协议统一接入**：项目定义了通用的 LlmProvider 接口，一套代码适配 3 种不同 API 协议（OpenAI/Anthropic/Gemini），为模型厂商（包括 MiMo）的 Android 生态覆盖提供了即插即用的集成方案
- **60+ 大模型品牌识别**：内置 ModelBrandRegistry，支持 OpenRouter 风格的多供应商自动识别与品牌图标渲染，覆盖 OpenAI、Anthropic、Google、DeepSeek、Meta、Mistral、NVIDIA 及国内主流厂商
- **Agent 能力参考实现**：联网检索 Agent、工作区 Tool-Use Agent、多模型辩论编排，为 Android 端 AI Agent 应用提供了可复现的工程参考

**4. 对 MiMo 生态的潜在价值**
- **即插即用的 Android 入口**：项目架构天然支持新增 Provider，Jemmy 加入 `MIMO` ProviderId 后，所有 Android 用户即可在手机上通过 Jemmy 直接使用 MiMo API —— 仅需在枚举中新增 1 个条目 + 注册 1 行映射代码
- **OpenAI-compatible 兼容**：MiMo API 若遵循 OpenAI Chat Completions 格式，则可零代码直接通过 Jemmy 的 Custom OpenAI Provider 接入；未来可升级为原生 MIMO Provider 提供品牌化体验
- **开源用户触达**：作为开源 Android AI 客户端，Jemmy 可作为 MiMo 触达开发者和终端用户的免费分发渠道

**5. 个人 AI 使用量证明**
- 日常开发中持续使用 AI Coding Agent（OpenCode + Claude），日均 token 消耗 50-100 万+
- 整个 Jemmy 项目即为 AI 驱动开发的最佳实践案例
- 承诺获得 token 额度后将优先用于：
  - Jemmy 项目的 MiMo 原生 Provider 开发与测试
  - MiMo 多模态能力（MiMo-V2-Omni）在 Android 端的集成探索
  - MiMo TTS 能力在客户端语音交互场景的适配

**6. 联系方式**
- GitHub: @henrongyi
- 项目 Star / Issue / PR 均公开可查
