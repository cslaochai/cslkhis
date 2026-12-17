package com.his.clinical.support;

import com.his.common.enums.DiagnosisFitEnum;
import lombok.Data;

/**
 * 诊断适配判定结论：相符 / 性别矛盾 / 年龄矛盾 / 无法判定。
 *
 * <p>「无法判定」与「相符」必须分开：前者是条件不足（性别年龄未知、精度不够、规则未配置），
 * 后者是判过且通过。任何把无法判定渲染成"通过"的调用方都在用沉默冒充校验。
 */
@Data
public class DiagnosisFitVerdict {

    /**
     * 结论
     */
    private DiagnosisFitEnum fit;

    /**
     * 命中的规则编码（无法判定时为空）
     */
    private String ruleCode;

    /**
     * 命中的限定词（性别矛盾时为专属词，年龄矛盾时为诊断词/编码段）
     */
    private String hitTerm;

    /**
     * 给医生看的核对说明
     */
    private String message;

    /**
     * 规则依据（规则库 standard 原样带出）
     */
    private String basis;

    public static DiagnosisFitVerdict matched() {
        DiagnosisFitVerdict verdict = new DiagnosisFitVerdict();
        verdict.setFit(DiagnosisFitEnum.MATCH);
        return verdict;
    }

    public static DiagnosisFitVerdict notJudged(String message) {
        DiagnosisFitVerdict verdict = new DiagnosisFitVerdict();
        verdict.setFit(DiagnosisFitEnum.NOT_JUDGED);
        verdict.setMessage(message);
        return verdict;
    }

    public static DiagnosisFitVerdict conflict(DiagnosisFitEnum fit, String ruleCode, String hitTerm,
                                               String message, String basis) {
        DiagnosisFitVerdict verdict = new DiagnosisFitVerdict();
        verdict.setFit(fit);
        verdict.setRuleCode(ruleCode);
        verdict.setHitTerm(hitTerm);
        verdict.setMessage(message);
        verdict.setBasis(basis);
        return verdict;
    }

    /**
     * 是否构成矛盾：相符与无法判定之外都算矛盾
     */
    public boolean isConflict() {
        return fit != null && fit != DiagnosisFitEnum.MATCH && fit != DiagnosisFitEnum.NOT_JUDGED;
    }
}
