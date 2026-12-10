# madamada-vip

Android 输入法应用的**权益状态重定向**研究，以 LSPosed 模块形式实现。

模块本身不含任何具体目标信息：目标包名、混淆后的类名与方法名全部抽象成配置常量，
按 [`docs/ANALYSIS.md`](docs/ANALYSIS.md) 的流程自己定位后填入即可。

---

## 这个模块做什么

很多输入法把功能分成免费层和订阅层，本地用一份"快照"（snapshot）记录当前处于哪一层，
再由 UI 各处读这个快照决定要不要弹升级页。本模块做的是把这层判断的**输入**换掉：

| 领域 | 效果 |
|---|---|
| **多词典并行** | 试用层对同时启用的词典数量有上限，模块解除该上限 |
| **外观自定义** | 试用层只能选内置配色；模块开放自定义皮肤（照片背景、按键配色、透明度） |
| **词汇记事** | 试用层不会记录自动生词；模块开启自动记录与后续复习 |
| 通用 | 升级页不再拦截，状态行显示为已解锁状态 |

> 具体是哪几项取决于目标版本里 `isPro` 实际门控了什么。本仓库只提供重定向机制，
> 门控清单由你自己 dump 后确认，见 `docs/ANALYSIS.md` 的「枚举门控点」一节。

## 结构

```
module/
  AndroidManifest.xml        模块声明（xposedmodule / scope 用 @array/scope）
  res/values/arrays.xml      作用域数组，填目标包名
  assets/xposed_init         入口类全名
  src/…/TargetProfile.java   ★ 唯一需要改的文件：包名 + 混淆类名 + 键名
  src/…/EntitlementHook.java 挂载逻辑
  src/…/ModuleEntry.java     xposed_init 入口
build/build.sh               编译 + dex + 链接 + 对齐 + 签名
docs/ANALYSIS.md             定位方法（怎么从 APK 找出下面这些名字）
```

## 快速开始

```bash
# 1. 改配置
$EDITOR module/src/com/lcs/entitlement/TargetProfile.java

# 2. 编译（需要 JDK17、Android build-tools、Xposed API 82）
export BT=/path/to/android-sdk/build-tools/34.0.0
export ANDROID_JAR=/path/to/platforms/android-34/android.jar
export XP_API=/path/to/api-82.jar
bash build/build.sh

# 3. 产物
ls dist/*.apk
```

安装后在 LSPosed 管理器启用模块、勾选目标应用作用域，强制停止目标进程再打开。

## 设计要点

**多个入口同时封堵。** 只改一个 `isPro()` getter 通常不够：应用内部有缓存快照、
有跨进程 ContentProvider、有偏好写入回滚。模块按 5 层下手：

1. **取值层** —— 偏好门面的通用读取方法按 key 强制返回值（布尔、long、Object 三个重载）
2. **写入层** —— 拦截偏好写入，防止应用把状态写回未解锁
3. **计算层** —— 权益计算器返回伪造快照
4. **对象层** —— 快照类构造器落地后再改一次字段，兜住直接 new 出来的路径
5. **跨进程层** —— ContentProvider 的 `call()` 直接返回伪造 Bundle（桌面小组件走这条）
6. **落盘层** —— Application 启动时把偏好预置一次

**容错。** 每个 hook 独立 try/catch，类名对不上时只在日志里记一行，不影响其它 hook。
目标版本升级后通常只有部分类名变化，剩余 hook 仍能生效。

**日志。** 全部走 `XposedBridge.log`，tag 见 `TargetProfile.LOG_TAG`。

## 兼容性

- 目标 SDK 31+，模块 `minSdk 26`
- LSPosed 2.0.x 验证通过（Zygisk 模式）
- 无 native 层校验依赖；若目标带签名校验或反调试，需另行处理

## 免责

仅供学习 Android 应用状态管理与 Hook 技术。请在你拥有或获授权的设备与副本上使用。
