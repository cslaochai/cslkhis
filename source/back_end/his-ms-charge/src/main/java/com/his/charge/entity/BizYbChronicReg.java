package com.his.charge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableLogic;


/**
 * 门诊慢特病人员备案（谁办的备案 = register_emp_name，服务端默认回填当前登录人）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_yb_chronic_reg")
public class BizYbChronicReg extends BaseEntity {
    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;



    /**
     * 长期有效在唯一键辅助列上的兜底值
     */
    public static final LocalDate LONG_TERM_KEY = LocalDate.of(9999, 12, 31);

    /**
     * 申请/备案单号（MT+yyyyMMdd+4位）
     */
    private String regNo;

    /**
     * 申请来源（1-医生申请 2-窗口受理）
     */
    private Integer sourceType;

    /**
     * 申请人ID
     */
    private Long applicantEmpId;

    /**
     * 申请人姓名
     */
    private String applicantName;

    /**
     * 申请科室ID
     */
    private Long applyDeptId;

    /**
     * 申请科室名称
     */
    private String applyDeptName;

    /**
     * 提交时间
     */
    private LocalDateTime submitTime;

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 患者姓名快照
     */
    private String patientName;

    /**
     * 患者编号快照
     */
    private String patientNo;

    /**
     * 医保卡号快照
     */
    private String medicalInsuranceNo;

    /**
     * 病种目录ID
     */
    private Long catalogId;

    /**
     * 病种编码快照
     */
    private String diseaseCode;

    /**
     * 病种名称快照
     */
    private String diseaseName;

    /**
     * 病种类别快照（1-慢性 2-特殊）
     */
    private Integer diseaseType;

    /**
     * 诊断科室ID
     */
    private Long certifyDeptId;

    /**
     * 诊断科室名称
     */
    private String certifyDeptName;

    /**
     * 诊断医师姓名
     */
    private String certifyDoctorName;

    /**
     * 诊断日期
     */
    private LocalDate certifyDate;

    /**
     * 诊断依据（病历摘要/检验结果/出院小结，必填）
     */
    private String certifyBasis;

    /**
     * 审核/备案经办机构ID
     */
    private Long registerDeptId;

    /**
     * 备案经办机构名称
     */
    private String registerDeptName;

    /**
     * 备案经办人ID（外部机构人员可为空）
     */
    private Long registerEmpId;

    /**
     * 备案经办人姓名（必填：谁办的备案）
     */
    private String registerEmpName;

    /**
     * 备案日期
     */
    private LocalDate registerDate;

    /**
     * 待遇生效日
     */
    private LocalDate validStart;

    /**
     * 待遇终止日（NULL=长期）
     */
    private LocalDate validEnd;

    /**
     * 唯一键辅助列 = COALESCE(validEnd, 9999-12-31)
     */
    private LocalDate validEndKey;

    /**
     * 状态（字典 his_yb_chronic_status：0-待审核 1-有效 2-已终止 3-已驳回）
     */
    private Integer regStatus;

    /**
     * 注销原因
     */
    private String cancelReason;

    /**
     * 注销经办人
     */
    private String cancelBy;

    /**
     * 注销时间
     */
    private LocalDateTime cancelTime;

    /**
     * 驳回原因
     */
    private String rejectReason;

    /**
     * 驳回经办人
     */
    private String rejectBy;

    /**
     * 驳回时间
     */
    private LocalDateTime rejectTime;
}
