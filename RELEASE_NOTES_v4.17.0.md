# 基米说 v4.17.0

本轮是测试发布版，重点修复交互和稳定性问题，等待真机测试通过后再上传 GitHub。

## Changes

- 页面切换加入横向滑入/滑出过渡，使用接近 AIme 的 `slideInHorizontally + fadeIn` 组合，而不是无动画路由切换。
- 历史记录页顶部按钮重新排布：右侧不再堆设置/管理按钮，统一移到左侧，按钮尺寸保持 48dp/24dp。
- 新对话创建时写入上一次选择的默认模型，避免退出重进后回到模型列表第一个模型。
- 首页快速模型列表会保留上一次选择的模型，即使该模型不在前 24 个模型里。
- 相机入口增加运行时权限申请、FileProvider/系统相机异常兜底，避免点击相机直接闪退。
- 设置页字体标识改为 `Noto Sans CJK SC (OFL-1.1)`，并补充第三方字体授权说明。
- 增加第一版内置 Skills：Markdown 文档、HTML 页面、CSV 表格、幻灯片大纲、JSON 数据，通过系统提示词和工作目录确认写入实现。

## APK

- `release/app-release-v4.17-kimishuo-animation-camera-skills-20260504-192340.apk`
- SHA-256: `42fa2386c3aa1122af5d4afa38bd205f255e4b3ff6e43613ff1cbc8690700460`

## Verification

- `./gradlew :app:assembleDebug`: passed
- `./gradlew :app:assembleRelease`: passed
- `apksigner verify --verbose --print-certs`: v2/v3 passed
- `zipalign -c -p 4`: passed
- `aapt dump badging`: `versionCode=20`, `versionName=4.17.0`, `label=基米说`
- No connected adb device was available, so no device-side install test was run.
