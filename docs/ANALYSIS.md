# 定位流程：从 APK 找出需要填进 TargetProfile 的名字

本文只讲**方法**，不含任何具体目标标识。换成你自己的目标时按顺序走一遍，
把结果填进 `module/src/com/lcs/entitlement/redirect/TargetProfile.java`。

## 0. 准备

```bash
apktool d -f -o work app.apk          # 或 jadx -d out app.apk
baksmali d classes.dex -o smali       # 需要看字节码时
```

如果是 App Bundle 拆出来的安装包，外层是 zip，里面还有 `base.apk` + split，
先解外层再处理 `base.apk`。

## 1. 找权益相关的字符串

```bash
python3 - <<'EOF'
import re
d = open('classes.dex','rb').read()
strs = sorted({s.decode('utf8','replace') for s in re.findall(rb'[ -~]{4,}', d)})
for k in ['purchased','entitlement','isPro','subscription','paywall','plan']:
    print('==', k, len([s for s in strs if k.lower() in s.lower()]))
EOF
```

重点看这几类：

| 线索 | 含义 |
|---|---|
| `<prefix>.purchased` 之类带前缀的键名 | 偏好里的权益标记，直接就是 hook 目标 |
| `EntitlementSnapshot(...)` 的 `toString` | 快照类，字段顺序能直接读出来 |
| `getEntitlementStatus` | 跨进程 Provider 的方法名 |
| `pw_benefit_*` / `paywall_*` | 升级页文案，能看出 Pro 到底门控了什么 |

## 2. 顺藤摸瓜找类

```bash
# 谁引用了那个键名
grep -rn '"<prefix>.purchased"' smali/ | head
# 谁引用了 Provider
grep -rn 'EntitlementStatusProvider' smali/ | head
```

在 jadx 输出里 `grep -rn 'm8330r()' sources/` 之类，能拿到所有门控点调用位置。
门控点的**数量**就是"解锁了几项功能"的直接证据——每个调用点对应 UI 里的一处限制。

## 3. 确认方法签名

```bash
awk '/^\.method public final r\(\)Z/,/^\.end method/' smali/<PREFS_CLS_PATH>.smali
```

必须确认参数类型和返回类型，`findAndHookMethod` 的签名错一个字符就静默失败。
单参数方法建议用反射枚举拿参数类型（模块里 `evalParamType()` 就是这么做的），
比硬编码类名稳。

## 4. 枚举门控点

```bash
grep -rn '<PREFS_GETTER>()' sources/ | wc -l   # isPro 的调用点数量
grep -rn '<prefix>.purchased.until' sources/   # 到期时间的使用点
```

每个调用点对应一处功能限制。把调用点附近的 UI 字符串对上，
就能写出"解锁了什么"的清单——README 里那张表就是这么来的。

## 5. 检查有没有反制

```bash
# 签名校验
grep -rn 'checkSignatures\|getPackageInfo\|signatures' sources/ | head
# 反调试 / 反注入
python3 -c "
import re;d=open('classes.dex','rb').read()
for k in [b'xposed',b'frida',b'ptrace',b'TracerPid',b'isDebuggerConnected']:
    print(k, d.count(k))"
# native 层
unzip -l app.apk | grep 'lib/'
```

- `checkSignatures` 只出现在"校验调用方是不是同签名"的位置，属于防越权，不是防 Hook
- `lib/` 为空说明全部逻辑在 Java 层，hook 就够
- 如果命中 `ptrace` / `TracerPid`，需要额外处理反调试

## 6. 填进 TargetProfile

| 常量 | 从哪来 |
|---|---|
| `PKG` | `aapt dump badging` 的 `package: name=` |
| `APP_CLS` | Manifest 的 `application android:name` |
| `PREFS_CLS` | 引用偏好键名的那个类 |
| `BILLING_CLS` | 产出快照的类（搜快照类名） |
| `SNAPSHOT_CLS` | `toString` 里带 `isPro=` 的类 |
| `PLAN_CLS` / `BANNER_CLS` | 快照构造器的枚举参数类型 |
| `PROVIDER_CLS` | Manifest 里 `android:authorities` 对应的 provider 类 |
| `F_*` / `E_*` | 单字母字段名，看 smali 的 `iput` / `sget-object` |

**字段名最容易错。** R8 会按类内声明顺序分配 `a`、`b`、`c`…，但顺序和源码无关，
必须以 smali 里的 `iget-boolean v0, p0, LX;->a:Z` 实际引用为准，
再对照构造器的参数顺序确认哪个字段是 `isPro`。

## 7. 验证

```bash
# 装模块
pm install -r entitlement-redirect.apk
# LSPosed 里启用 + 勾作用域，然后强停目标
am force-stop <PKG>
# 看日志
logcat | grep EntRedirect
```

正常会依次打印 `getters ok` / `evaluators ok` / `snapshot ok` / `provider ok` / `seeded`。
哪一行是 `fail:` 就说明对应类名或方法签名对不上，回第 3 步重查。
