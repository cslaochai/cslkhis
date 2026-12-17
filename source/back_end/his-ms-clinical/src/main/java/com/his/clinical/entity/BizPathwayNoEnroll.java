package com.his.clinical.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 临床路径不入径登记（一次住院一条，登记原因供不入径率统计）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_pathway_noenroll")
public class BizPathwayNoEnroll extends BaseEntity implements Serializable {

    /** 逻辑删除标志（0-正常 1-已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;

    /** 入院ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /** 患者ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /** 患者编号（快照） */
    private String patientNo;

    /** 患者姓名（快照） */
    private String patientName;

    /** 入院科室ID（快照） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 入院科室名称（快照） */
    private String deptName;

    /** 入院诊断（快照） */
    private String diagnosis;

    /** 不入径原因类型（1-不符合准入标准 2-患者拒绝 3-合并症/禁忌 4-费用/经济原因 5-其他） */
    private Integer reasonType;

    /** 原因说明 */
    private String reason;

    /** 登记人（员工ID） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recorderId;

    /** 登记人姓名 */
    private String recorderName;

    /** 登记时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime recordTime;
}