package com.his.clinical.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 超时草稿补交入参（统一待办里就地补写并提交门诊病历）
 *
 * <p>为什么不是复用 {@link MedicalRecordSaveDTO} 走结诊：结诊是一次的原子动作，
 * 它要收口挂号/叫号队列、按处方与申请单生成 L1 记账行、生成病案首页与随访任务；
 * 而补交面对的是「几天前就已就诊结束、只是病历还挂在草稿」的病历——那次就诊的
 * 队列早已完结、费用该收的也收过了。把补交塞进结诊口径，等于二次生成收费与归档，
 * 还会把处方「先删后增」洗一遍。所以补交只定稿病历正文本身：正文 + 状态 + 签名 + 质控，
 * 处方、费用、挂号状态一概不动（各自既有流程不变）。
 *
 * <p>字段范围＝门诊病历正文里医生还能补的部分；患者/挂号/科室/医生归属一律取库里既有事实，
 * 不允许把病历改挂到别的患者或别的医生名下。
 */
@Data
public class OverdueRecordSubmitDTO implements Serializable {

    /**
     * 病历ID（必填，必须是仍为草稿的那份）
     */
    @NotNull(message = "病历ID不能为空")
    private Long recordId;

    /**
     * 主诉。结诊门槛：必填（见 EmrServiceImpl#requireSubmitFields）
     */
    private String chiefComplaint;

    /**
     * 现病史
     */
    private String presentIllness;

    /**
     * 过敏史
     */
    private String allergyHistory;

    /**
     * 既往史
     */
    private String pastHistory;

    /**
     * 个人史
     */
    private String personalHistory;

    /**
     * 家族史
     */
    private String familyHistory;

    /**
     * 婚育史（国标门诊病历不要求，按需填）
     */
    private String marriageHistory;

    /**
     * 体温，单位：℃
     */
    private String temperature;

    /**
     * 脉搏，单位：次/分
     */
    private String pulse;

    /**
     * 呼吸，单位：次/分
     */
    private String respiration;

    /**
     * 收缩压，单位：mmHg
     */
    private String systolicPressure;

    /**
     * 舒张压，单位：mmHg
     */
    private String diastolicPressure;

    /**
     * 专科检查
     */
    private String specialistExam;

    /**
     * 辅助检查
     */
    private String auxiliaryExam;

    /**
     * 诊断（诊断结论原文）
     */
    private String diagnosis;

    /**
     * 诊断编码（ICD-10 编码）
     */
    private String diagnosisCode;

    /**
     * 诊断名称（ICD-10 名称）
     */
    private String diagnosisName;

    /**
     * 处理意见（治疗方案）
     */
    private String treatmentPlan;

    /**
     * 已知晓定稿质控否决项、仍要提交：被否决项拦下后医生选「仍要提交」时带 true 重发
     */
    private Boolean forceSubmit;

    /**
     * 签名 PIN（软签二次确认）：签名人本人输入，明文不入库
     */
    private String pin;
}
