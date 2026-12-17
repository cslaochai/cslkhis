package com.his.patient.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 患者主索引查询入参（P5.1 EMPI）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PatientIndexQueryDTO extends PageParam {

    /**
     * 综合关键字：姓名 / 患者号 / 手机号 / 身份证号四者 OR
     */
    private String keyword;

    /**
     * 是否包含影子档案（已并入主档的）。
     * <p>默认 false —— 日常查患者看到影子档会让人重复建档；
     * 只有在"追溯/撤销合并"场景才需要打开。
     */
    private Boolean includeShadow;

    /**
     * 只筛某个匹配级别（重复检测用）：1-身份证相同 2-姓名+性别+生日 3-姓名+手机号 4-仅同名
     */
    private Integer matchLevel;

    /**
     * 是否只返回"存在疑似重复"的档案（重复检测用）
     */
    private Boolean duplicateOnly;

    /**
     * 重复检测是否把「仅姓名相同」也纳入候选（默认 false）。
     * <p>27.8 万份档案里同名组有 32567 组（造数姓名池小），逐组展开既无甄别力又把接口拖到秒级，
     * 所以默认只检「身份证 / 手机号 / 姓名+性别+生日」三种有甄别力的组合；
     * 确实要查同名噪声时由使用人显式勾选。
     */
    private Boolean nameOnly;

    /**
     * 只看缺身份证号的档案（「质量问题」清单里"缺证件"点进来时置 true）
     */
    private Boolean missingIdCard;
}
