package com.his.spi.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 一瓶待输液的处方组合（门诊输液站「待接单」任务）。
 *
 * <p>口径：一个 (处方ID, 组合组号) = 一瓶。医生开方时同组药物混配在同一瓶，
 * 输液站按瓶接单、按瓶计一次静脉输液费。</p>
 */
@Data
public class IvBottleVO implements Serializable {

    /**
     * 处方ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long prescriptionId;

    /**
     * 处方号
     */
    private String prescriptionNo;

    /**
     * 组合组号（空/0 = 整单默认一组）
     */
    private Integer comboGroup;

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
     * 性别（1-男 2-女 9-未知）
     */
    private Integer gender;

    /**
     * 年龄
     */
    private Integer age;

    /**
     * 挂号ID（本次就诊）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long registId;

    /**
     * 开单科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 开单科室名称
     */
    private String deptName;

    /**
     * 开单医师姓名
     */
    private String doctorName;

    /**
     * 缴费时间
     */
    private LocalDateTime payTime;

    /**
     * 是否需要皮试（0-否 1-是，组内任一条要求即需要）
     */
    private Integer needSkinTest;

    /**
     * 药品摘要（药名拼接，列表与输液单快照共用）
     */
    private String drugSummary;

    /**
     * 瓶内药品明细
     */
    private List<IvBottleDrugVO> drugs;
}