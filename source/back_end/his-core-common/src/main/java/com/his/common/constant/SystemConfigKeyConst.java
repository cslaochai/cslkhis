package com.his.common.constant;

/**
 * 系统参数配置 key 的集中常量（覆盖 sys_config、sign_config 等业务参数表的 config_key）。
 * <p>
 * 原先各业务模块把 config_key 写成各自的 {@code private static final String}，散落各处且容易拼错，
 * 拼错时 {@code sysConfigMapper} 按 key 查不到配置会静默走兜底逻辑，不报错也看不出原因。
 * 所有 sys_config 的 key 统一收口到本类，业务侧只引用常量，不直接写字面量。
 */
public interface SystemConfigKeyConst {

    // ===== 急诊 =====

    /**
     * 急诊候诊超时催办的兜底接收人（配置值可以是用户名，也可以直接是员工ID）。
     * 收件人阶梯走到末级（医生 → 当班 → 科主任 → 总值班）仍无人时落到此处。
     */
    public static final String EMERGENCY_WAIT_FALLBACK_RECEIVER = "emergency.wait_fallback_receiver";

    /**
     * 急诊留观预警时长（小时）。
     */
    public static final String EMERGENCY_OBSERVATION_WARN_HOURS = "emergency.observation_warn_hours";

    /**
     * 急诊留观最大时长（小时），超过即超期。
     */
    public static final String EMERGENCY_OBSERVATION_MAX_HOURS = "emergency.observation_max_hours";

    /**
     * 急诊候诊分级催办时限的 key 前缀（如 emergency.wait_deadline_level1）。
     * 注意这是前缀，配合 {@code likeRight} / {@code startsWith} 使用，不是完整 key。
     */
    public static final String EMERGENCY_WAIT_DEADLINE_LEVEL_PREFIX = "emergency.wait_deadline_level";

    /**
     * 急诊候诊单「滞留收口」阈值（小时），默认 12。
     *
     * <p>候诊状态超过该时长仍没有任何流转（未接诊、未留观、未转住院、未离院）的单子，
     * 由日终结转统一收成「离院」并补 finish_time —— 不收的话它会永远挂在大屏上，
     * 候诊时长按分钟一直往上涨（实测有单挂到 996 分钟）。
     *
     * <p>不能按自然日收：急诊 24 小时开放，凌晨来的患者本来就跨日。
     */
    public static final String EMERGENCY_WAIT_STALE_CLOSE_HOURS = "emergency.wait_stale_close_hours";

    // ===== 检验危急值 =====

    /**
     * 危急值处理时限（分钟）。
     */
    public static final String LAB_CRITICAL_VALUE_DEADLINE_MINUTES = "lab.critical_value_deadline_minutes";

    /**
     * 危急值无人接收时的兜底接收人（配置值可以是用户名，也可以直接是员工ID）。
     */
    public static final String LAB_CRITICAL_VALUE_FALLBACK_RECEIVER = "lab.critical_value_fallback_receiver";

    // ===== 住院 / 床位 / 转诊 / 住院证 =====

    /**
     * 住院请假时长上限（小时）。
     */
    public static final String INPATIENT_LEAVE_MAX_HOURS = "inpatient.leave.max_hours";

    /**
     * 床位协调：等床多久没安排算超时（小时），超时才催办；重发间隔另算（service 内 24 小时）。
     */
    public static final String DUTY_COORD_BED_WAIT_HOURS = "duty.coord.bed_wait_hours";

    /**
     * 床位协调：转诊单待确认多久算超时（小时），超时才发催办；重发间隔另算（service 内 24 小时）。
     */
    public static final String DUTY_COORD_REFERRAL_PENDING_HOURS = "duty.coord.referral_pending_hours";

    /**
     * 床位最长可等待天数（超过按超期处理）。
     */
    public static final String BED_WAIT_MAX_DAYS = "bed.wait.max_days";

    /**
     * 住院证有效期（天）。
     */
    public static final String ADMISSION_ORDER_VALID_DAYS = "admission_order.valid_days";

    // ===== 门诊病历草稿催办（分级升级阈值，天） =====

    /**
     * 门诊草稿超期多少天升级到科室上级医师（副高及以上）/科室在职医生；未配置缺省 3 天。
     */
    public static final String EMR_DRAFT_LEADER_ESCALATE_DAYS = "emr.draft.leader_escalate_days";

    /**
     * 门诊草稿超期多少天升级到质控/医务岗（持病案质控工作台权限）；未配置缺省 7 天。
     */
    public static final String EMR_DRAFT_QC_ESCALATE_DAYS = "emr.draft.qc_escalate_days";

    // ===== 电子签名 / 可信时间戳（sys_config 表，sign. 前缀键） =====

    /**
     * 签名时间来源：1=本机时钟 2=院内授时 3=第三方 TSA。
     */
    public static final String SIGN_TIME_SOURCE = "sign.time_source";

    /**
     * 签名证书有效期（天）。
     */
    public static final String SIGN_CERT_VALID_DAYS = "sign.cert.valid_days";

    /**
     * 证书自动签发开关（true/false 或 1/0）。
     */
    public static final String SIGN_CERT_AUTO_ISSUE = "sign.cert.auto_issue";

    /**
     * 软签签名 PIN 的免输入时长（分钟）：一次校验通过后，这段时间内继续签名不必再输 PIN。
     */
    public static final String SIGN_PIN_TTL_MINUTES = "sign.pin.ttl_minutes";

    // ===== 医院基础信息（sys_config 表） =====

    /**
     * 医院名称。
     */
    public static final String HOSPITAL_NAME = "hospital.name";

    /**
     * 医院地址。
     */
    public static final String HOSPITAL_ADDRESS = "hospital.address";

    /**
     * 医院联系电话。
     */
    public static final String HOSPITAL_PHONE = "hospital.phone";

    /**
     * 医院邮箱。
     */
    public static final String HOSPITAL_EMAIL = "hospital.email";

    /**
     * DRG 结算默认启用的分组方案版本
     */
    public static final String DRG_DEFAULT_VERSION = "drg.default_version";

    // ===== 医保按病种付费（DRG / DIP 结算切换） =====

    /**
     * 住院结算主付费方式：DRG / DIP 二选一（一主一备，按统筹区选定后切换）
     */
    public static final String MEDPAY_MODE = "medpay.mode";

    /**
     * DIP 结算默认启用的病种库版本（与 biz_dip_disease.version 对应）
     */
    public static final String DIP_DEFAULT_VERSION = "dip.default_version";

    /**
     * DIP 结算点值（元/分值，统筹区公布）；未配置时结算金额与盈亏不计算，保持 NULL
     */
    public static final String DIP_POINT_VALUE = "dip.point_value";

    /**
     * DRG 结算费率（元/权重，统筹区公布）；未配置时 DRG 结算金额与盈亏不计算，保持 NULL
     */
    public static final String DRG_RATE = "drg.rate";

    // ===== 住院欠费管控（阈值进「参数设置」，欠费口径 = 记账 − 已结算收款） =====

    /**
     * 欠费预警线（元）：单次住院欠费达到该值才发欠费提醒（站内信 + 告警），未达线只提示不催缴
     */
    public static final String CHARGE_ARREARS_WARN_LINE = "charge.arrears.warn_line";

    /**
     * 欠费停费线（元）：欠费达到该值且停费开关打开时，拦截择期检查/检验/治疗类新开医嘱
     */
    public static final String CHARGE_ARREARS_STOP_LINE = "charge.arrears.stop_line";

    /**
     * 停费管控开关（1-开启 0-关闭）：关闭时欠费只提示不拦截
     */
    public static final String CHARGE_ARREARS_STOP_ENABLED = "charge.arrears.stop_enabled";

    /**
     * 停费费用类别（逗号分隔码值，对应 ArrearsFeeClassEnum）：药品/手术/输血不受此配置影响，永不拦截
     */
    public static final String CHARGE_ARREARS_STOP_CLASSES = "charge.arrears.stop_classes";

    /**
     * 绿色通道免停费（1-开启 0-关闭）：胸痛/卒中/创伤中心患者住院期间不停费、不催缴
     */
    public static final String CHARGE_ARREARS_GREEN_CHANNEL_EXEMPT = "charge.arrears.green_channel_exempt";

    // ===== 手术排台最小间隔（参数设置可改，急诊台不套） =====

    /**
     * 同一人（主刀/助手/麻醉/巡回/洗手）相邻两台之间的最小接台间隔（分钟），未配置按 30 分钟。
     *
     * <p>下台、更衣、跨楼转运、重新洗手消毒上台的实际耗时；排台只拦「时间重叠」是不够的，
     * 端点相接等于允许 0 分钟接台，真人做不到。
     */
    public static final String OPERATION_PERSON_HANDOVER_MINUTES = "operation.person.handover.minutes";

    /**
     * 同一手术间相邻两台之间的最小清场周转（分钟），未配置按 45 分钟。
     *
     * <p>撤台、房间消毒、铺台、下一台器械与患者入室；与「人」的接台间隔是两件事，取值不同。
     */
    public static final String OPERATION_ROOM_TURNOVER_MINUTES = "operation.room.turnover.minutes";
}
