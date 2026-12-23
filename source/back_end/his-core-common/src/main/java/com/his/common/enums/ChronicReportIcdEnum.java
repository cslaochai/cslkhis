package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 慢性病发现口径（公卫上报 · 慢性病条线）。
 * <p>
 * 值 = 门诊诊断编码前缀 + 上报用病种名。公卫科按这三个前缀从门诊病历里发现慢病应报病例，
 * 与传染病报卡按 {@code sys_infectious_disease.icd10} 前缀发现应报病例同构：
 * 上游数据是门诊诊断，下游是对方系统的一张表，中间这一层就是口径本身。
 * <p>
 * 只收「公卫条线要求上报」的三个病种。高血压只取 I10（原发性高血压），I11 高血压性心脏病按并发症走其他条线。
 */
@Getter
public enum ChronicReportIcdEnum {

    HYPERTENSION("I10", "高血压"),
    DIABETES_TYPE_2("E11", "2型糖尿病"),
    DIABETES_TYPE_1("E10", "1型糖尿病");

    private final String prefix;
    private final String label;

    ChronicReportIcdEnum(String prefix, String label) {
        this.prefix = prefix;
        this.label = label;
    }

    /**
     * 按诊断编码前缀识别慢病口径；非慢病编码或空值返回 {@code null}。
     * 复合码（如 {@code A01.002+G01*}）按首个主码前缀判断。
     */
    public static ChronicReportIcdEnum ofDiagnosisCode(String diagnosisCode) {
        if (StringUtils.isBlank(diagnosisCode)) {
            return null;
        }
        String code = diagnosisCode.trim();
        for (ChronicReportIcdEnum item : values()) {
            if (code.startsWith(item.prefix)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示口径：命中→病种名；空/脏值→空串（前端展示用，不返回 null）。
     */
    public static String labelOfDiagnosisCode(String diagnosisCode) {
        ChronicReportIcdEnum item = ofDiagnosisCode(diagnosisCode);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 门诊病历诊断编码的匹配正则，形如 {@code ^(I10|E11|E10)}，供候选查询直接绑定。
     */
    public static String prefixRegex() {
        return "^(" + Arrays.stream(values())
                .map(ChronicReportIcdEnum::getPrefix)
                .collect(Collectors.joining("|")) + ")";
    }
}
