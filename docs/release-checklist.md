# GitHub 发布检查清单

## 首次建仓

```bash
git init
git add .
git commit -m "Initial open-source release"
git branch -M main
git remote add origin https://github.com/henrongyi/<repo-name>.git
git push -u origin main
```

## Release

建议 tag：

```text
v4.16.0-alpha
```

Release 标题：

```text
基米说 Jemmy 4.16.0 Alpha
```

上传资产：

- `release/app-release-v4.16-kimishuo-oss-fixes-20260504-155053.apk`
- `release/checksums.txt`

## 发布前确认

- `local.properties` 未提交。
- `.gradle/`、`build/`、`app/build/` 未提交。
- API Key 未提交。
- keystore / `.jks` 未提交。
- README 里截图路径已更新。
- Release Notes 已复制到 GitHub Release 描述。
