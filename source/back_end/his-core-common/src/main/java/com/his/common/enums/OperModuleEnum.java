package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 日志业务模块枚举（操作日志 / 审计日志的「模块」唯一口径）。
 *
 * <p>模块对齐系统左侧导航的一级业务域，不再取 Controller 上的 Swagger {@code @Tag}——
 * {@code @Tag} 是接口文档的功能分组，粒度是功能点/流程（如“住院手术闭环”），不能当模块落库。
 * Controller 用 {@code @OperModule} 显式标注归属域；未标注的写操作兜底 {@link #OTHER}。</p>
 *
 * <p>落库存 {@link #code}（稳定英文码），列表/详情展示走 {@code getLabel} 翻译，码值不随文案漂移。</p>
 */
@Getter
public enum OperModuleEnum {

    PORTAL("portal", "门户"),
    OPD("opd", "门（急）诊管理"),
    IPD("ipd", "住院管理"),
    NURSING("nursing", "护理管理"),
    OR("or", "手术麻醉"),
    MEDTECH("medtech", "医技医辅"),
    PHARMACY("pharmacy", "药品与药事"),
    QUALITY("quality", "医疗质量与病案"),
    PATIENT("patient", "患者中心"),
    ORG("org", "组织与资源"),
    ASSET("asset", "物资设备"),
    CHARGE("charge", "收费与结算"),
    INSURANCE("insurance", "医保管理"),
    SYSTEM("system", "系统管理"),
    REPORT("report", "报表统计"),
    SCHEDULE("schedule", "排班值守中心"),
    CHECKUP("checkup", "体检中心"),
    SCM("scm", "供应链管理"),
    TELEHEALTH("telehealth", "远程医疗"),
    NUTRITION("nutrition", "营养膳食"),
    WORKFLOW("workflow", "工作流"),
    AI("ai", "AI 能力"),
    /** 兜底：Controller 未标 {@code @OperModule} 或码值认不出时归此域，不伪装成合法业务域 */
    OTHER("other", "其他");

    private final String code;
    private final String label;

    OperModuleEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static OperModuleEnum fromCode(String code) {
        if (null == code) {
            return null;
        }
        for (OperModuleEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(String code) {
        OperModuleEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(String code, String defaultValue) {
        OperModuleEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(String code) {
        OperModuleEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
