package com.lcs.entitlement.redirect;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 权益状态重定向。
 *
 * 六层封堵，任何单层失效都还有后备：
 *   1. 取值层  PREFS_CLS 的通用读取（Object / boolean / Boolean / long 四个重载）
 *   2. 写入层  PREFS_CLS 的通用写入，阻止状态被回滚
 *   3. 计算层  BILLING_CLS 的权益计算，直接返回伪造快照
 *   4. 对象层  SNAPSHOT_CLS 构造器落地后改写字段
 *   5. 跨进程  PROVIDER_CLS.call() 返回伪造 Bundle
 *   6. 落盘层  Application.onCreate 预置偏好
 */
public final class EntitlementHook implements IXposedHookLoadPackage {

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!TargetProfile.PKG.equals(lp.packageName)) {
            return;
        }
        log("attach pkg=" + lp.packageName + " proc=" + lp.processName);

        hookGetters(lp.classLoader);
        hookWriters(lp.classLoader);
        hookEvaluator(lp.classLoader);
        hookSnapshot(lp.classLoader);
        hookProvider(lp.classLoader);
        seedPrefs(lp.classLoader);
    }

    // ─────────────────────────────────────────── 1 + 2. 偏好门面

    private void hookGetters(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClass(TargetProfile.PREFS_CLS, cl);

            XposedHelpers.findAndHookMethod(c, TargetProfile.M_IS_PRO,
                    new XC_MethodReplacement() {
                        @Override
                        protected Object replaceHookedMethod(MethodHookParam p) {
                            return Boolean.TRUE;
                        }
                    });

            XposedHelpers.findAndHookMethod(c, TargetProfile.M_GET_OBJ, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            Object v = forced((String) p.args[0]);
                            if (v != null) {
                                p.setResult(v);
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(c, TargetProfile.M_GET_BOOL, String.class,
                    boolean.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            Object v = forced((String) p.args[0]);
                            if (v instanceof Boolean) {
                                p.setResult(v);
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(c, TargetProfile.M_GET_BBOX, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            Object v = forced((String) p.args[0]);
                            if (v instanceof Boolean) {
                                p.setResult(v);
                            }
                        }
                    });

            XposedHelpers.findAndHookMethod(c, TargetProfile.M_GET_LONG, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            Object v = forced((String) p.args[0]);
                            if (v instanceof Long) {
                                p.setResult(v);
                            }
                        }
                    });

            log("getters ok");
        } catch (Throwable t) {
            log("getters fail: " + t);
        }
    }

    private void hookWriters(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClass(TargetProfile.PREFS_CLS, cl);
            XposedHelpers.findAndHookMethod(c, TargetProfile.M_PUT, String.class, Object.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            Object v = forced((String) p.args[0]);
                            if (v != null) {
                                p.args[1] = v;
                            }
                        }
                    });
            log("writers ok");
        } catch (Throwable t) {
            log("writers fail: " + t);
        }
    }

    /** key → 强制值；null 表示不干预 */
    private static Object forced(String key) {
        if (key == null) {
            return null;
        }
        if (key.equals(TargetProfile.K_PURCHASED)) {
            return Boolean.TRUE;
        }
        if (key.equals(TargetProfile.K_UNTIL)) {
            return Long.MAX_VALUE;
        }
        if (key.equals(TargetProfile.K_PLAN)) {
            return "lifetime";
        }
        return null;
    }

    // ─────────────────────────────────────────── 3. 权益计算

    private void hookEvaluator(ClassLoader cl) {
        try {
            Class<?> billing = XposedHelpers.findClass(TargetProfile.BILLING_CLS, cl);
            Class<?> snapshot = XposedHelpers.findClass(TargetProfile.SNAPSHOT_CLS, cl);
            Class<?> plan = XposedHelpers.findClass(TargetProfile.PLAN_CLS, cl);
            Class<?> banner = XposedHelpers.findClass(TargetProfile.BANNER_CLS, cl);

            Object planLifetime = XposedHelpers.getStaticObjectField(
                    plan, TargetProfile.E_PLAN_LIFETIME);
            Object bannerNone = XposedHelpers.getStaticObjectField(
                    banner, TargetProfile.E_BANNER_NONE);

            Class<?> receipt = null;
            try {
                receipt = XposedHelpers.findClass(TargetProfile.RECEIPT_CLS, cl);
            } catch (Throwable ignored) {
            }
            final Constructor<?> ctor = snapshot.getDeclaredConstructor(
                    boolean.class, banner, String.class,
                    receipt != null ? receipt : Object.class,
                    Long.class, boolean.class, plan, Long.class, long.class);
            ctor.setAccessible(true);

            Class<?> evalArg = evalParamType(billing, TargetProfile.M_EVAL);
            if (evalArg == null) {
                log("evaluator param not found");
            } else {
                XposedHelpers.findAndHookMethod(billing, TargetProfile.M_EVAL, evalArg,
                        replaceWith(ctor, planLifetime, bannerNone));
                XposedHelpers.findAndHookMethod(billing, TargetProfile.M_EVAL_LOCKED, evalArg,
                        replaceWith(ctor, planLifetime, bannerNone));
            }

            XposedHelpers.findAndHookMethod(billing, TargetProfile.M_ORDER,
                    new XC_MethodReplacement() {
                        @Override
                        protected Object replaceHookedMethod(MethodHookParam p) {
                            return TargetProfile.FAKE_ORDER_ID;
                        }
                    });

            log("evaluator ok");
        } catch (Throwable t) {
            log("evaluator fail: " + t);
        }
    }

    private static XC_MethodHook replaceWith(final Constructor<?> ctor,
                                             final Object plan,
                                             final Object banner) {
        return new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) throws Throwable {
                p.setResult(ctor.newInstance(
                        Boolean.TRUE,               // isPro
                        banner,                     // 无横幅
                        TargetProfile.FAKE_ORDER_ID,// 活跃订单
                        null,                       // 回执
                        null,                       // 无到期（永久）
                        Boolean.FALSE,              // 非订阅
                        plan,                       // LIFETIME
                        null,                       // 无套餐到期
                        System.currentTimeMillis()));
            }
        };
    }

    /** 取单参数方法的参数类型，用于精确匹配 hook 签名 */
    private static Class<?> evalParamType(Class<?> owner, String name) {
        for (Method m : owner.getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == 1) {
                return m.getParameterTypes()[0];
            }
        }
        return null;
    }

    // ─────────────────────────────────────────── 4. 快照字段

    private void hookSnapshot(ClassLoader cl) {
        try {
            Class<?> snapshot = XposedHelpers.findClass(TargetProfile.SNAPSHOT_CLS, cl);
            XposedBridge.hookAllConstructors(snapshot, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Object self = p.thisObject;
                    putBool(self, TargetProfile.F_PRO, true);
                    putField(self, TargetProfile.F_ORDER, TargetProfile.FAKE_ORDER_ID);
                    putField(self, TargetProfile.F_FINITE, null);
                    putField(self, TargetProfile.F_PLANEXP, null);
                    putBool(self, TargetProfile.F_PLAYSUB, false);
                }
            });
            log("snapshot ok");
        } catch (Throwable t) {
            log("snapshot fail: " + t);
        }
    }

    private static void putBool(Object o, String f, boolean v) {
        try {
            Field x = o.getClass().getDeclaredField(f);
            x.setAccessible(true);
            x.setBoolean(o, v);
        } catch (Throwable ignored) {
        }
    }

    private static void putField(Object o, String f, Object v) {
        try {
            Field x = o.getClass().getDeclaredField(f);
            x.setAccessible(true);
            x.set(o, v);
        } catch (Throwable ignored) {
        }
    }

    // ─────────────────────────────────────────── 5. 跨进程 Provider

    private void hookProvider(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClass(TargetProfile.PROVIDER_CLS, cl);
            XposedHelpers.findAndHookMethod(c, TargetProfile.M_CALL,
                    String.class, String.class, Bundle.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            if (!TargetProfile.CALL_GET_STATUS.equals(p.args[0])) {
                                return;
                            }
                            Bundle b = new Bundle();
                            b.putInt("version", 1);
                            b.putBoolean("isPro", true);
                            b.putString("plan", "lifetime");
                            b.putLong("updatedAt", System.currentTimeMillis());
                            p.setResult(b);
                        }
                    });
            log("provider ok");
        } catch (Throwable t) {
            log("provider fail: " + t);
        }
    }

    // ─────────────────────────────────────────── 6. 落盘预置

    private void seedPrefs(ClassLoader cl) {
        XC_MethodHook seed = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                try {
                    Context ctx = (Context) p.thisObject;
                    if (!TargetProfile.PKG.equals(ctx.getPackageName())) {
                        return;
                    }
                    SharedPreferences sp = ctx.getSharedPreferences(
                            TargetProfile.P_PREFS, Context.MODE_PRIVATE);
                    sp.edit()
                            .putBoolean(TargetProfile.K_PURCHASED, true)
                            .putLong(TargetProfile.K_UNTIL, Long.MAX_VALUE)
                            .putBoolean(TargetProfile.K_EVER, true)
                            .apply();

                    SharedPreferences lease = ctx.getSharedPreferences(
                            TargetProfile.P_LEASE, Context.MODE_PRIVATE);
                    lease.edit()
                            .putBoolean(TargetProfile.L_PAID, true)
                            .putBoolean(TargetProfile.L_EVICTED, false)
                            .putBoolean(TargetProfile.L_REVERIFY, false)
                            .putBoolean(TargetProfile.L_CLOCK, false)
                            .putString(TargetProfile.L_ORDER, TargetProfile.FAKE_ORDER_ID)
                            .putLong(TargetProfile.L_TERM, Long.MAX_VALUE)
                            .putLong(TargetProfile.L_LEASE_EXP, Long.MAX_VALUE)
                            .putLong(TargetProfile.L_LEASE_DUR, Long.MAX_VALUE / 4)
                            .apply();
                    log("seeded");
                } catch (Throwable t) {
                    log("seed fail: " + t);
                }
            }
        };

        try {
            Class<?> app = XposedHelpers.findClass(TargetProfile.APP_CLS, cl);
            XposedHelpers.findAndHookMethod(app, TargetProfile.M_ON_CREATE, seed);
            log("seed via app subclass");
        } catch (Throwable t) {
            try {
                XposedHelpers.findAndHookMethod("android.app.Application", cl,
                        TargetProfile.M_ON_CREATE, seed);
                log("seed via base Application");
            } catch (Throwable t2) {
                log("seed fail: " + t2);
            }
        }
    }

    private static void log(String m) {
        XposedBridge.log(TargetProfile.LOG_TAG + ": " + m);
    }
}
