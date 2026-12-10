package com.lcs.entitlement.redirect;

/**
 * 目标画像：整个项目里唯一需要按具体应用修改的文件。
 *
 * 当前值对应「玛嗒玛嗒」(com.catchingnow.madamada) 1.6.3 (versionCode 15)。
 * 换版本或换应用时，按下表逐项替换；定位方法见 docs/ANALYSIS.md。
 *
 * 字段名（F_*）是 R8 混淆产物，跨版本会变，必须以 smali 里的 iput/iget 实际引用为准。
 */
public final class TargetProfile {

    private TargetProfile() {
    }

    // ── 目标应用 ────────────────────────────────────────────────
    public static final String PKG = "com.catchingnow.madamada";
    /** 应用自定义 Application 子类；找不到时自动退回 android.app.Application */
    public static final String APP_CLS = "com.catchingnow.madamada.MadamadaApplication";
    /** 目标版本，仅用于日志与文档对照 */
    public static final String VERSION = "1.6.3 (15)";

    // ── 混淆类名 ────────────────────────────────────────────────
    /** 偏好设置门面：isPro 与通用读取/写入都挂在它身上 */
    public static final String PREFS_CLS = "q2.z0";
    /** 权益计算器：产出快照 */
    public static final String BILLING_CLS = "H2.b2";
    /** 权益快照数据类 EntitlementSnapshot */
    public static final String SNAPSHOT_CLS = "H2.w";
    /** 套餐枚举 NONE / LIFETIME / MONTHLY / HALF_YEAR */
    public static final String PLAN_CLS = "H2.v";
    /** 横幅枚举 NONE / EXPIRED / EVICTED */
    public static final String BANNER_CLS = "H2.Y1";
    /** 购买回执数据类（取不到时自动降级，不影响主流程） */
    public static final String RECEIPT_CLS = "H2.D2";
    /** 跨进程权益 Provider */
    public static final String PROVIDER_CLS =
            "com.catchingnow.madamada.purchase.EntitlementStatusProvider";

    // ── 方法名 ─────────────────────────────────────────────────
    /** isPro() —— 无参返回 boolean */
    public static final String M_IS_PRO = "r";
    /** 通用读取，参数为 key，返回 Object */
    public static final String M_GET_OBJ = "y";
    /** 通用读取，参数 key + 默认值，返回 boolean */
    public static final String M_GET_BOOL = "c";
    /** 通用读取，参数 key，返回 Boolean */
    public static final String M_GET_BBOX = "d";
    /** 通用读取，参数 key，返回 long */
    public static final String M_GET_LONG = "p";
    /** 通用写入，参数 key + value */
    public static final String M_PUT = "B";
    /** 权益计算，参数为评估上下文，返回快照 */
    public static final String M_EVAL = "c";
    /** 加锁版的权益计算 */
    public static final String M_EVAL_LOCKED = "b";
    /** 当前活跃订单号 */
    public static final String M_ORDER = "a";
    /** ContentProvider.call */
    public static final String M_CALL = "call";
    /** Application.onCreate */
    public static final String M_ON_CREATE = "onCreate";
    /** Provider 的查询方法名 */
    public static final String CALL_GET_STATUS = "getEntitlementStatus";

    // ── 偏好键名 ────────────────────────────────────────────────
    public static final String K_PURCHASED = "md.purchased";
    public static final String K_UNTIL = "md.purchased.until";
    public static final String K_PLAN = "md.purchased.plan";
    public static final String K_EVER = "md.purchased.ever";

    // ── 偏好文件名 ──────────────────────────────────────────────
    public static final String P_PREFS = "madamada_prefs";
    public static final String P_LEASE = "madamada_purchase_lease";

    // ── 租约字段 ────────────────────────────────────────────────
    public static final String L_PAID = "has_ever_paid_domestic";
    public static final String L_EVICTED = "evicted";
    public static final String L_REVERIFY = "reverify_required";
    public static final String L_CLOCK = "clock_suspicious";
    public static final String L_ORDER = "order_id";
    public static final String L_TERM = "term_expires_at";
    public static final String L_LEASE_EXP = "lease_expires_at";
    public static final String L_LEASE_DUR = "lease_duration";

    // ── 快照字段（单字母，R8 产物）────────────────────────────────
    /** isPro */
    public static final String F_PRO = "a";
    /** activeOrderId */
    public static final String F_ORDER = "c";
    /** finiteExpiryMillis */
    public static final String F_FINITE = "e";
    /** planExpiresAtMillis */
    public static final String F_PLANEXP = "h";
    /** hasPlaySubscription */
    public static final String F_PLAYSUB = "f";

    // ── 枚举常量字段 ────────────────────────────────────────────
    /** 套餐枚举的 LIFETIME 常量 */
    public static final String E_PLAN_LIFETIME = "c";
    /** 横幅枚举的 NONE 常量 */
    public static final String E_BANNER_NONE = "a";

    // ── 其它 ───────────────────────────────────────────────────
    public static final String LOG_TAG = "EntRedirect";
    /** 伪造的订单号，稳定值便于日志辨认 */
    public static final String FAKE_ORDER_ID = "ER-LIFETIME-0001";
}
