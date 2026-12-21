package com.his.common.enums;

import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 质控对象来自哪张表。
 */
@Getter
public enum QcRecordSourceEnum {

    /**
     * 门诊病历
     */
    OUTPATIENT("OUTPATIENT", "门诊病历", "biz_medical_record"),

    /**
     * 住院文书（住院病历文书）
     */
    INPATIENT("INPATIENT", "住院文书", "biz_inpatient_record"),

    /**
     * 病案首页（整案质控）。
     * <p>只在「应有而整份缺失」这类缺陷上用：出院记录一份都没建时没有任何文书主键可挂，
     * 缺陷属于这次住院的整份病案，挂病案首页才是它真正的载体。
     * 码值 16 字符以内（record_source 是 varchar(16)）。
     */
    INPAT_SUMMARY("INPAT_SUMMARY", "病案首页", "biz_inpatient_summary");

    private final String code;

    private final String label;

    private final String tableName;

    QcRecordSourceEnum(String code, String label, String tableName) {
        this.code = code;
        this.label = label;
        this.tableName = tableName;
    }

    public static QcRecordSourceEnum fromCode(String code) {
        if (null == code) {
            return null;
        }
        for (QcRecordSourceEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(String code) {
        QcRecordSourceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(String code, String defaultValue) {
        QcRecordSourceEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(String code) {
        QcRecordSourceEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
