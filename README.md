# madamada-vip

玛嗒玛嗒（マダマダ / 마다마다）Android 输入法的 Pro 权益解锁模块，LSPosed 实现。

## 适配版本

| 项目 | 值 |
|---|---|
| 应用名称 | 玛嗒玛嗒 / マダマダ / 마다마다 |
| 应用包名 | `com.catchingnow.madamada` |
| **适配版本** | **1.6.3** |
| versionCode | 15 |
| targetSdk | 36（Android 16） |
| minSdk | 31（Android 12） |
| 架构 | 无 native 库，纯 Java/Kotlin + Compose |
| 模块包名 | `com.lcs.entitlement.redirect` |
| 模块版本 | 1.0 |

**仅适配 1.6.3。** 其它版本 R8 混淆名不同，模块会加载失败（不会崩溃，日志报 `fail:`），
需按 [`docs/ANALYSIS.md`](docs/ANALYSIS.md) 重新定位后改 `TargetProfile.java`。

验证环境：LSPosed 2.0.1 (7639) Zygisk 模式，Android 15 / KernelSU。

---

## 解锁了什么

原版把功能分三层：完全免费 / 试用层限制 / Pro。Pro 只门控下面三项，
文案取自应用自己的 `localization`（简/繁/日/韩四语一致）：

| 功能 | 免费/试用 | 解锁后 |
|---|---|---|
| **词典** | 同时只能启用有限个（`pw_benefit_packs_sub` "试用版最多开启 %d 个"） | 不限数量，全部可开 |
| **键盘外观** | 只能用内置配色 | 自定义皮肤：照片背景、按键配色、文字颜色、透明度、毛玻璃、模糊、暗化 |
| **自动生词本** | 不记录，只有手动收藏 | 输入时自动记录生词与读音，可按遗忘曲线复习、导出、生成分享卡片 |

副带效果：升级页（Paywall）不再拦截、首页状态显示为已解锁、设置里的 Pro 入口变成
已激活状态。共有 10 处 `isPro` 门控点，全部被覆盖。

## 效果

- 首次启动完成引导后直接进入主界面，不再跳付费墙
- 设置 → 词典：可以全部勾选
- 设置 → 外观：自定义皮肤页可编辑、保存、导出
- 词库页：打字自动进生词本，复习功能可用
- 桌面小组件（词卡/词表）正常渲染，因为它们走 ContentProvider 读权益

## 实现

六层封堵，任何单层失效仍有效：

| 层 | 目标 | 做法 |
|---|---|---|
| 取值 | `q2.z0` 的四个通用读取重载 | 按 key 强制返回 `true` / `Long.MAX_VALUE` |
| 写入 | `q2.z0.B(key, value)` | 拦截写入，防止应用回滚状态 |
| 计算 | `H2.b2.c(E)` / `b(E)` | 直接返回伪造的 `EntitlementSnapshot` |
| 对象 | `H2.w` 全部构造器 | 构造后改写 `isPro`、清空到期字段 |
| 跨进程 | `EntitlementStatusProvider.call()` | 返回 `isPro=true` 的 Bundle |
| 落盘 | `Application.onCreate` | 预置两个 prefs 文件 |

细节见 [`docs/ANALYSIS.md`](docs/ANALYSIS.md)：那里写了怎么从 APK 自己找出这些混淆名。

## 下载

到 [Releases](https://github.com/ffzzovo/madamada-vip/releases/latest) 下载
`entitlement-redirect-1.0.apk`，或用命令行：

```bash
adb install -r entitlement-redirect-1.0.apk
```

> Release 里的 APK 用项目自带的 debug 密钥签名。如果你要自己编，签名不同不影响功能，
> 但同签名才能覆盖安装——先卸载旧版本再装新的。

## 使用

1. LSPosed 管理器 → 模块 → 启用「Entitlement Redirect」
2. 作用域勾选「玛嗒玛嗒」（模块内已预置 `xposedscope` 数组，通常自动勾上）
3. 强制停止玛嗒玛嗒，重新打开
4. 看日志确认：`logcat | grep EntRedirect`
   ```
   EntRedirect: attach pkg=com.catchingnow.madamada proc=com.catchingnow.madamada
   EntRedirect: getters ok
   EntRedirect: evaluator ok
   EntRedirect: snapshot ok
   EntRedirect: provider ok
   EntRedirect: seeded
   ```

## 自己编译

需要 JDK 17、Android build-tools 34、Xposed API 82：

```bash
export BT=/path/to/build-tools/34.0.0
export ANDROID_JAR=/path/to/platforms/android-34/android.jar
export XP_API=/path/to/api-82.jar       # de/robv/android/xposed
bash build.sh
```

产物在 `dist/entitlement-redirect.apk`。首次运行会自动生成 `debug.keystore`（已 gitignore）。

`scripts/package_apk.py` 负责最后打包：`resources.arsc` 保持不压缩并 4 字节对齐，
等价 `zipalign -p 4`。之所以自己实现，是因为部分 aarch64 环境下 SDK 自带的
`zipalign` 是 x86-64 二进制无法执行。

## 适配其它版本

改 `module/src/com/lcs/entitlement/redirect/TargetProfile.java` 一个文件即可，
里面全是明文常量，按 `docs/ANALYSIS.md` 的步骤重新定位后替换。

R8 的混淆名跨版本会变（`q2.z0` → 可能是别的），单字母字段名（`F_*`）尤其容易变，
必须以 smali 里 `iget` / `iput` 的实际引用为准。

模块对类找不到是容错的：每个 hook 独立 try/catch，日志里会写明哪一层 `fail:`，
其余层照常工作。

## 已知限制

- 类名硬编码，目标大版本更新后需要重新适配
- 没有处理签名校验——1.6.3 本身没有全局签名校验，只有 Provider 里一处
  `checkSignatures` 用于限制同签名应用互调，不影响 Hook
- 无 native 层依赖（目标无 `lib/`），若后续版本引入 JNI 校验需要额外处理

## License

MIT
