package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 住院患者列表的「看谁」范围（住院医生站左栏切换用）。
 * <p>
 * 只决定列表口径，不替代科室数据权限：越权仍由服务端 {@code DeptScopeService} 收口。
 */
@Getter
public enum InpatientPatientScopeEnum {

    /** 我主管（含本医疗组），医师日常默认 */
    MINE("MINE", "我主管"),
    /** 本科室（含子病区）全部在院患者，科主任/护士站查看用 */
    DEPT("DEPT", "本科室");

    private final String code;
    private final String label;

    InpatientPatientScopeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static InpatientPatientScopeEnum fromCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        for (InpatientPatientScopeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(String code) {
        InpatientPatientScopeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(String code, String defaultValue) {
        InpatientPatientScopeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }
}
