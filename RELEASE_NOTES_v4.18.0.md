# 基米说 v4.18.0

本轮重点：深色模式动画白闪修复、手机端 Skills 管理、模型申请安装 Skills、工作目录删除/下载确认，以及 32/64 位兼容验证。

## Changes

- 修复深色模式切换页面时白色闪屏：Activity window background、Compose 根背景和 NavHost 过渡底色同步为当前主题背景色。
- 新增手机端 Skills 管理中心：设置页进入 `Skills`，可查看、启停、删除自定义 Skills。
- 支持手机端安装 Skills：
  - 手动新建 Skill。
  - 从 URL 安装 JSON / Markdown / 纯文本 Skill，下载上限 512KB。
  - 从本机文件安装 Skill。
- Skills 存储在本机 DataStore，不依赖账号和服务器。
- 模型会读取所有已启用 Skills，按关键词自动选择合适 Skill 并注入系统提示词。
- 模型可以申请安装新 Skill：输出 `<skill_install ...>...</skill_install>` 后，App 会展示确认卡片，用户确认后才安装。
- 工作目录动作扩展：
  - `<workspace_write path="...">...</workspace_write>`：写入/修改，确认后执行。
  - `<workspace_delete path="..."/>`：删除文件或目录，确认后执行。
  - `<workspace_download url="..." path="..."/>`：下载到工作目录，确认前会估算 Content-Length 并显示大小。
- 下载、删除、Skill 安装都会从对话正文中移除动作块，只保留确认卡片和执行结果记录。
- 版本号升级到 `4.18.0 (21)`。

## APK

- `release/app-release-v4.18-kimishuo-dark-skills-workspace-20260504-212302.apk`
- SHA-256: `1c0e445c5174d0a20e87cbfaff99731f872ef077b2b3691062e0e00a491607e7`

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
- `aapt dump badging`: `versionCode=21`, `versionName=4.18.0`, `label=基米说`
- ABI check: APK contains `armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`
- `adb devices`: no connected device, so no device-side install test was run.

## Skill Format

推荐 JSON：

```json
{
  "id": "research-report",
  "name": "研究报告",
  "description": "生成结构化研究报告",
  "keywords": ["研究", "报告", "调研"],
  "systemPrompt": "你是研究报告 Skill..."
}
```

也支持 Markdown / 纯文本：第一行 `# 标题` 会作为 Skill 名称，全文作为 Skill 指令。
