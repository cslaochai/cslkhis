package com.his.clinical.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableLogic;


/**
 * 慢病建档/认定实体（M1）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_chronic_record")
public class BizChronicRecord extends BaseEntity {
    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;



    /**
     * 档案编号
     */
    private String recordNo;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 患者号
     */
    private String patientNo;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 慢病编码（ICD-10）
     */
    private String diseaseCode;

    /**
     * 慢病名称
     */
    private String diseaseName;

    /**
     * 认定医生ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    /**
     * 认定医生姓名
     */
    private String doctorName;

    /**
     * 认定科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 认定科室名称
     */
    private String deptName;

    /**
     * 认定状态（0-待认定 1-已认定 2-已取消）
     */
    private Integer confirmStatus;

    /**
     * 认定时间
     */
    private LocalDateTime confirmTime;

    /**
     * 有效期起始日（认定日）
     */
    private LocalDate validFrom;

    /**
     * 有效期截止日：到期未复审即失去长处方资格；NULL 视为不限期（历史数据）
     */
    private LocalDate validTo;

    /**
     * 累计复审次数
     */
    private Integer reviewCount;

    /**
     * 最近一次复审时间
     */
    private LocalDateTime lastReviewTime;

    /**
     * 长处方终止标志（0-正常 1-已终止）。
     *
     * <p>《湖南省长期处方管理实施细则》第二十二条：不符合条件的终止使用长期处方，
     * 停用后再次使用按首次开具管理。终止只停长处方资格，档案（随访、复审）继续有效 ——
     * 与「作废(confirmStatus=2)」的区别就在这里。再次开出长处方后由开方侧置回 0。
     */
    private Integer longRxStopFlag;

    /**
     * 终止长处方时间
     */
    private LocalDateTime longRxStopTime;

    /**
     * 终止长处方原因
     */
    private String longRxStopReason;

    /**
     * 终止长处方操作人姓名
     */
    private String longRxStopBy;

    /**
     * 终止长处方操作人ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long longRxStopById;

    /**
     * 作废原因：作废是「这条档案不该存在」的管理动作，与终止长处方一样要能追溯
     */
    private String cancelReason;

    /**
     * 作废操作人姓名
     */
    private String cancelBy;

    /**
     * 作废操作人ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long cancelById;

    /**
     * 作废时间
     */
    private LocalDateTime cancelTime;
}
