package com.his.spi.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 挂号新增/修改入参
 */
@Data
public class AppointUpsertDTO {
    /**
     * 挂号记录ID，新增时为空，修改时必填
     */
    private Long id;

    /**
     * 患者主键ID
     */
    @NotNull(message = "患者主键不能为空")
    private Long patientId;

    /**
     * 排班ID
     */
    private Long scheduleId;

    /**
     * 就诊类型（号别）（1-初诊 2-复诊）
     */
    @NotNull(message = "就诊类型不能为空")
    @AllowedValues(values = {"1", "2"}, message = "就诊类型取值不合法")
    private Integer visitType;

    /**
     * 挂号来源（1-窗口挂号 2-自助机挂号 3-网上挂号 4-预约挂号；必填）
     */
    @NotNull(message = "请选择挂号来源")
    @AllowedValues(values = {"1", "2", "3", "4"}, message = "挂号来源不合法")
    private Integer registSource;

    /**
     * 就诊时段（HH:mm，30 分钟粒度；可选，校验必须落在所选班次时段内）
     */
    private String slotTime;

    /**
     * 时间片段ID（排班时段号源的ID，可选）：传了则按段扣号源并写段快照
     */
    private Long slotId;

    /**
     * 医保类型（如：在职职工、退休职工、城乡居民等）
     */
    private String medicalInsuranceType;
    /**
     * 医保卡号
     */
    private String medicalInsuranceNo;

    /**
     * 复诊关联的原病历ID
     */
    private Long revisitRecordId;

    /**
     * 复诊来源（1-当日回诊 2-医嘱复诊预约 3-患者自助复诊 4-随访计划复诊）。
     */
    @AllowedValues(values = {"1", "2", "3", "4"}, message = "复诊来源不合法")
    private Integer revisitSource;

    /**
     * 挂号备注（可选）：分诊加号写「分诊加号：原因」。服务端按列宽截断，不做长度校验。
     */
    private String remark;

    /**
     * 就诊科室ID（可选）。
     * <p>号源挂号由号源带出科室，不必传；<b>急诊科室挂号必须传</b> ——
     * 急诊不排号源（急诊没有「号」这个概念），凭科室直接挂急诊号（regist_type=3），
     * 医生由分诊台按当日急诊排班派单。
     */
    private Long deptId;

    /**
     * 就诊科室指引命中的规则ID（可选）：窗口按主诉取建议后采纳的那一条，仅留痕，不参与业务判断。
     */
    private Long triageRuleId;

    /**
     * 科室选择来源（1-患者自述 2-系统建议 3-导诊建议 4-复诊；可选）。
     * <p>用于统计建议采纳率与复盘「挂错科」：这一格填的是「这个科是谁定的」，不是业务状态。
     */
    @AllowedValues(values = {"1", "2", "3", "4"}, message = "科室选择来源不合法")
    private Integer deptPickSource;
}
