package com.his.patient.support;

import com.his.common.util.TextUtil;

/**
 * 体检项目里的防疫/传染病判定。
 *
 * <p>只认字面命中：编码与名称任一命中即标记。宁可多拦一次让医生去确认报卡，
 * 也不能把乙肝表面抗原、梅毒、HIV、结核菌素试验这类项目按普通体检项静默放行。</p>
 */
public final class CheckupPublicHealthSupport {

    /**
     * 命中即视为防疫/传染病项目（编码大小写不敏感）
     */
    private static final String[] KEYWORDS = {
            "乙肝", "HBSAG", "表面抗原", "乙肝两对半", "乙肝五项",
            "梅毒", "TPPA", "TRUST", "RPR",
            "HIV", "艾滋", "获得性免疫缺陷",
            "结核", "PPD", "结核菌素", "T-SPOT",
            "丙肝", "HCV", "丙型肝炎",
            "核酸", "新冠", "SARS-COV",
            "疫苗", "防疫", "检疫",
            "淋球菌", "衣原体", "支原体"
    };

    private CheckupPublicHealthSupport() {
    }

    public static boolean isPublicHealth(String itemCode, String itemName) {
        String text = (nullToEmpty(itemCode) + " " + nullToEmpty(itemName)).toUpperCase();
        if (!TextUtil.hasText(text.trim())) {
            return false;
        }
        for (String keyword : KEYWORDS) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 结果是否阳性：异常标志=1，或结果值/小结里出现阳性表述。
     *
     * <p>不能只看 abnormal_flag——体检录入时医生常把 PPD 结果写成「阳性」却仍选「正常」，
     * 签发闸门如果只认标志位就会漏掉这一类。</p>
     */
    public static boolean isPositive(Integer abnormalFlag, String resultValue, String summaryText) {
        if (abnormalFlag != null && abnormalFlag == 1) {
            return true;
        }
        String text = nullToEmpty(resultValue) + " " + nullToEmpty(summaryText);
        return text.contains("阳性") || text.contains("强阳") || text.contains("+")
                || text.toUpperCase().contains("POSITIVE");
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}