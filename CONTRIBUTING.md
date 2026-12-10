# 适配新版本

目标应用升级后 R8 混淆名会变，模块会报 `fail:` 而不是崩溃。适配流程：

1. 按 `docs/ANALYSIS.md` 重新定位类名与方法名
2. 只改 `module/src/com/lcs/entitlement/redirect/TargetProfile.java`
3. `bash build.sh` 编译
4. `logcat | grep EntRedirect` 确认六层全部 `ok`

# 提交前自查

不要提交以下内容：

- 任何 keystore / 签名文件（`.gitignore` 已覆盖）
- 构建产物 `.build/`、`dist/`
- 反编译工作区 `work/`、`sources/`、`smali/`、`classes.dex`
- 你自己的密钥、token、设备路径、账号信息
- 目标应用的原始 APK

`git status --short` 应该只列出源码、文档、脚本。
