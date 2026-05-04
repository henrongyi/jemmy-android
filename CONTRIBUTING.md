# 贡献指南

欢迎提交 Issue 和 Pull Request。

## 提 Issue

请说明：

- 你遇到的问题
- 复现步骤
- 期望行为
- 实际行为
- App 版本
- Android 版本和设备型号

## 提 PR

建议：

- 一个 PR 只解决一个明确问题。
- 不要提交无关格式化。
- 不要提交 API Key、签名文件、构建产物。
- 修改联网、中转站、文件读写相关代码时，请说明安全边界。

## 本地构建

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```
