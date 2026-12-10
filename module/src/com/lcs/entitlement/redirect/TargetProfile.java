package com.lcs.entitlement.redirect;

import android.util.Base64;

import java.nio.charset.StandardCharsets;

/**
 * 目标画像：这是整个仓库里唯一需要按目标应用修改的地方。
 *
 * 所有字面量都以 base64 存放，避免源码里出现可直接 grep 的目标标识。
 * 定位方法见 docs/ANALYSIS.md —— 换目标时只改这一份常量即可，其余代码不动。
 */
public final class TargetProfile {

    private TargetProfile() {
    }

    private static String d(String b64) {
        return new String(Base64.decode(b64, Base64.NO_WRAP), StandardCharsets.UTF_8);
    }

    // ── 目标应用 ────────────────────────────────────────────────
    public static final String PKG = d("Y29tLmNhdGNoaW5nbm93Lm1hZGFtYWRh");
    /** 应用自定义 Application 子类；找不到时会退回 android.app.Application */
    public static final String APP_CLS =
            d("Y29tLmNhdGNoaW5nbm93Lm1hZGFtYWRhLk1hZGFtYWRhQXBwbGljYXRpb24=");

    // ── 混淆类名 ────────────────────────────────────────────────
    /** 偏好设置门面：isPro 与通用读取/写入都挂在它身上 */
    public static final String PREFS_CLS = d("cTIuejA=");
    /** 权益计算器：产出快照 */
    public static final String BILLING_CLS = d("SDIuYjI=");
    /** 权益快照数据类 */
    public static final String SNAPSHOT_CLS = d("SDIudw==");
    /** 套餐枚举 */
    public static final String PLAN_CLS = d("SDIudg==");
    /** 横幅状态枚举 */
    public static final String BANNER_CLS = d("SDIuWTE=");
    /** 购买回执数据类（可能不存在，取不到就跳过） */
    public static final String RECEIPT_CLS = d("SDIuRDI=");
    /** 跨进程权益 Provider */
    public static final String PROVIDER_CLS =
            d("Y29tLmNhdGNoaW5nbm93Lm1hZGFtYWRhLnB1cmNoYXNlLkVudGl0bGVtZW50U3RhdHVzUHJvdmlkZXI=");

    // ── 方法名 ─────────────────────────────────────────────────
    /** isPro() —— 无参返回 boolean */
    public static final String M_IS_PRO = d("cg==");
    /** 通用读取，参数为 key，返回 Object */
    public static final String M_GET_OBJ = d("eQ==");
    /** 通用读取，参数 key + 默认值，返回 boolean */
    public static final String M_GET_BOOL = d("Yw==");
    /** 通用读取，参数 key，返回 Boolean */
    public static final String M_GET_BBOX = d("ZA==");
    /** 通用读取，参数 key，返回 long */
    public static final String M_GET_LONG = d("cA==");
    /** 通用写入，参数 key + value */
    public static final String M_PUT = d("Qg==");
    /** 权益计算，参数为评估上下文，返回快照 */
    public static final String M_EVAL = d("Yw==");
    /** 加锁版的权益计算 */
    public static final String M_EVAL_LOCKED = d("Yg==");
    /** 当前活跃订单号 */
    public static final String M_ORDER = d("YQ==");
    /** ContentProvider.call */
    public static final String M_CALL = d("Y2FsbA==");
    /** Application.onCreate */
    public static final String M_ON_CREATE = d("b25DcmVhdGU=");
    /** Provider 的查询方法名 */
    public static final String CALL_GET_STATUS = d("Z2V0RW50aXRsZW1lbnRTdGF0dXM=");

    // ── 偏好键名 ────────────────────────────────────────────────
    public static final String K_PURCHASED = d("bWQucHVyY2hhc2Vk");
    public static final String K_UNTIL = d("bWQucHVyY2hhc2VkLnVudGls");
    public static final String K_PLAN = d("bWQucHVyY2hhc2VkLnBsYW4=");
    public static final String K_EVER = d("bWQucHVyY2hhc2VkLmV2ZXI=");

    // ── 偏好文件名 ──────────────────────────────────────────────
    public static final String P_PREFS = d("bWFkYW1hZGFfcHJlZnM=");
    public static final String P_LEASE = d("bWFkYW1hZGFfcHVyY2hhc2VfbGVhc2U=");

    // ── 租约字段 ────────────────────────────────────────────────
    public static final String L_PAID = d("aGFzX2V2ZXJfcGFpZF9kb21lc3RpYw==");
    public static final String L_EVICTED = d("ZXZpY3RlZA==");
    public static final String L_REVERIFY = d("cmV2ZXJpZnlfcmVxdWlyZWQ=");
    public static final String L_CLOCK = d("Y2xvY2tfc3VzcGljaW91cw==");
    public static final String L_ORDER = d("b3JkZXJfaWQ=");
    public static final String L_TERM = d("dGVybV9leHBpcmVzX2F0");
    public static final String L_LEASE_EXP = d("bGVhc2VfZXhwaXJlc19hdA==");
    public static final String L_LEASE_DUR = d("bGVhc2VfZHVyYXRpb24=");

    // ── 快照字段（单字母，R8 混淆产物）────────────────────────────
    /** isPro */
    public static final String F_PRO = d("YQ==");
    /** activeOrderId */
    public static final String F_ORDER = d("Yw==");
    /** finiteExpiryMillis */
    public static final String F_FINITE = d("ZQ==");
    /** planExpiresAtMillis */
    public static final String F_PLANEXP = d("aA==");
    /** hasPlaySubscription */
    public static final String F_PLAYSUB = d("Zg==");

    // ── 枚举常量字段 ────────────────────────────────────────────
    /** 套餐枚举的 LIFETIME 常量 */
    public static final String E_PLAN_LIFETIME = d("Yw==");
    /** 横幅枚举的 NONE 常量 */
    public static final String E_BANNER_NONE = d("YQ==");

    // ── 其它 ───────────────────────────────────────────────────
    public static final String LOG_TAG = "EntRedirect";
    /** 伪造的订单号，稳定值便于日志辨认 */
    public static final String FAKE_ORDER_ID = "ER-LIFETIME-0001";
}
