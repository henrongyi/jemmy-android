# GitHub 上传步骤

本文件用于把当前发布文件夹上传到已有仓库：

- 仓库：`https://github.com/henrongyi/jemmy-android.git`
- 当前本地发布文件夹：`/home/henry/Desktop/kimishuo-jemmy-open-source-release-20260504-222958`

## 1. 先补截图

把截图保存到：

```bash
/home/henry/Desktop/kimishuo-jemmy-open-source-release-20260504-222958/docs/images/
```

推荐命名：

```text
01-new-chat-dark.jpg
02-chats-dark.jpg
03-settings-top-dark.jpg
04-settings-bottom-dark.jpg
05-skills-dark.jpg
06-providers-dark.jpg
07-chat-answer-dark.jpg
```

如果你想让 README 直接显示截图，把 `README.md` 里的示例截图引用保留即可；如果截图文件还没放进去，GitHub 会显示破图。

## 2. 克隆线上仓库到临时上传目录

```bash
cd /home/henry/Desktop
git clone https://github.com/henrongyi/jemmy-android.git jemmy-android-upload
```

如果目录已经存在：

```bash
cd /home/henry/Desktop/jemmy-android-upload
git pull
```

## 3. 同步当前发布文件夹

如果线上仓库里没有你手写但当前发布文件夹没有的文件，可以用 `--delete` 保持完全一致：

```bash
rsync -a --delete --exclude '.git' \
  /home/henry/Desktop/kimishuo-jemmy-open-source-release-20260504-222958/ \
  /home/henry/Desktop/jemmy-android-upload/
```

如果你不确定线上仓库里有没有额外文件，先不用 `--delete`：

```bash
rsync -a --exclude '.git' \
  /home/henry/Desktop/kimishuo-jemmy-open-source-release-20260504-222958/ \
  /home/henry/Desktop/jemmy-android-upload/
```

## 4. 检查改动

```bash
cd /home/henry/Desktop/jemmy-android-upload
git status
```

重点确认这些文件在改动里：

```text
README.md
docs/interaction-guide.md
docs/images/README.md
docs/github-upload-steps.md
RELEASE_NOTES_v4.19.0.md
release/app-release-v4.19-kimishuo-interrupt-skills-download-20260504-222711.apk
release/checksums.txt
```

## 5. 提交

```bash
git add .
git commit -m "Update Jemmy v4.19 release"
```

如果提示身份未知：

```bash
git config user.name "henrongyi"
git config user.email "henry81286012@outlook.com"
git commit -m "Update Jemmy v4.19 release"
```

## 6. 推送

```bash
git push
```

GitHub 不支持密码推送，需要使用 GitHub Personal Access Token。输入密码时粘贴 token。

## 7. 创建 Release

在 GitHub 网页：

1. 打开仓库 `henrongyi/jemmy-android`。
2. 点击右侧或顶部的 `Releases`。
3. 点击 `Draft a new release`。
4. Tag 填：`v4.19.0`。
5. Title 填：`基米说 Jemmy v4.19.0`。
6. 描述可以复制 `RELEASE_NOTES_v4.19.0.md` 内容。
7. 上传 APK：`release/app-release-v4.19-kimishuo-interrupt-skills-download-20260504-222711.apk`。
8. 上传 `release/checksums.txt`。
9. 点击 `Publish release`。
