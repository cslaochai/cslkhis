package com.his.medicaltech.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableLogic;


/**
 * 门诊输液单（M10）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_outp_infusion")
public class BizOutpInfusion extends BaseEntity {
    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;



    /**
     * 输液单号
     */
    private String infusionNo;

    /**
     * 来源治疗记录ID（G19 执行打卡行，可空）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long treatmentRecordId;

    /**
     * 来源处方ID（医生开立的静滴处方；签到建单的唯一依据）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long prescriptionId;

    /**
     * 来源处方号（列表直接显示，免去逐行回查处方）
     */
    private String prescriptionNo;

    /**
     * 处方组合组号（一组=一瓶；空/0 = 整单默认一组）
     */
    private Integer comboGroup;

    /**
     * 挂号ID（本次就诊，输液费记账的 encounterId）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long registId;

    /**
     * 药品明细快照（药名/规格/单次剂量/数量，供护士逐条核对）
     */
    private String drugDetail;

    /**
     * 开单科室名称
     */
    private String deptName;

    /**
     * 开单科室ID（输液费的收入归属科室）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 开单医师姓名
     */
    private String doctorName;

    /**
     * 签到时间（患者到输液室接单的时刻）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime signTime;

    /**
     * 输液费计费状态（BillingStatusEnum：0-未计费 1-已计费 2-计费失败 3-无需计费）
     */
    private Integer chargeStatus;

    /**
     * 记账行ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long feeRecordId;

    /**
     * 输液费金额
     */
    private java.math.BigDecimal chargeAmount;

    /**
     * 计费失败原因
     */
    private String chargeFailReason;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 患者编号
     */
    private String patientNo;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 性别
     */
    private Integer gender;

    /**
     * 年龄
     */
    private Integer age;

    /**
     * 输注内容摘要（药名/组数，文本快照）
     */
    private String drugSummary;

    /**
     * 座位ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long seatId;

    /**
     * 座位号
     */
    private String seatNo;

    /**
     * 皮试记录ID（需皮试的药物判读阴性后才可开始）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long skinTestId;

    /**
     * 状态（1-待皮试 2-待输注 3-输液中 4-已完成 5-已取消）
     */
    private Integer status;

    /**
     * 开始输注时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /**
     * 起始滴速（滴/分）
     */
    private Integer dripRate;

    /**
     * 结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /**
     * 不良反应（0-无 1-有）
     */
    private Integer adverseFlag;

    /**
     * 不良反应描述
     */
    private String adverseDesc;

    /**
     * 责任护士ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nurseId;

    /**
     * 责任护士姓名
     */
    private String nurseName;

    /**
     * 取消原因
     */
    private String cancelReason;
}
