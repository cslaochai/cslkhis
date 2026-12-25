package com.his.pharmacy.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * CSSD 器械包需求单实体（689 号脚本新增）。
 *
 * <p>一行一只包，同一台手术多只包共用 demand_group_no。与 {@link BizCssdPack} 分工：
 * 本表表达「这台手术要哪几个包、到了没有、谁签的」，包实例只表达物理周转状态。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_cssd_demand")
public class BizCssdDemand extends BaseEntity {

    /** 需求批次号（同台手术多只包共用，yyyyMMdd+4位流水） */
    private String demandGroupNo;

    /** 手术申请单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long applyId;
    /** 手术申请单号（快照） */
    private String applyNo;
    /** 住院就诊ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;
    /** 患者ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;
    /** 患者姓名（快照） */
    private String patientName;

    /** 申请科室ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    /** 申请科室名称（快照） */
    private String deptName;

    /** 手术间（快照） */
    private String operationRoom;
    /** 计划术式（快照） */
    private String plannedOperationName;
    /** 计划开始时间（排台时间） */
    private LocalDateTime plannedStartTime;

    /** 器械包模板ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId;
    /** 器械包编码（快照） */
    private String templateCode;
    /** 器械包名称（快照） */
    private String packName;
    /** 需求数量 */
    private Integer qty;

    /** 配包后绑定的器械包实例ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long packId;
    /** 器械包条码（快照） */
    private String packNo;

    /** 需求状态（0-待配包 1-已配包 2-已发放 3-已签收 4-已回收 5-已取消） */
    private Integer status;

    /** 送达方式（1-人工 2-机器人 3-气动物流） */
    private Integer deliveryType;

    /** 配包人 */
    private String prepBy;
    /** 配包完成时间 */
    private LocalDateTime prepTime;
    /** 发放人 */
    private String issueBy;
    /** 发放时间 */
    private LocalDateTime issueTime;
    /** 签收人 */
    private String signBy;
    /** 签收时间 */
    private LocalDateTime signTime;
    /** 回收确认人 */
    private String receiveBy;
    /** 回收确认时间 */
    private LocalDateTime receiveTime;

    /** 取消原因 */
    private String cancelReason;
    /** 备注 */
    private String remark;

    /** 删除标志（0-正常 1-删除） */
    private Integer delFlag;
}
