# 基米说 Jemmy 4.16.0

这是基米说的第一个开源发布准备版本。

## 本版重点

- 模型选择现在会持久保存。
- 开启联网后，发送消息会立即显示用户消息和 AI 占位回复，不再等检索完成才出现。
- Grok/xAI 默认地址修正为 `https://api.x.ai/v1`。
- 首页选择模型不再创建空对话。
- 内置铅笔猫图标。

## APK

- 文件：`app-release-v4.16-kimishuo-oss-fixes-20260504-155053.apk`
- SHA256：`5dad622581d8d4a24ef4aa55ec1ef310cb68f04232f8907eef899c137785c17f`
- 包名：`com.alloy.chat`
- 版本：`4.16.0 (19)`

## 已知问题

- 当前仍使用 debug keystore 签名，适合测试分发。
- 长期正式发布前建议生成固定 release keystore。
- 第三方中转站兼容性仍需收集更多真实案例。
