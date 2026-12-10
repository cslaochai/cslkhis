package com.his.inpatient.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 保存出院交接单入参（同一入院只保留一张，重复保存即更新）。
 */
@Data
public class DischargeHandoverSaveDTO implements Serializable {

    /**
     * 入院ID
     */
    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    /**
     * 离院类型（1-普通离院 2-转院 3-转社区 4-死亡）
     */
    @NotNull(message = "离院类型不能为空")
    @AllowedValues(values = {"1", "2", "3", "4"}, message = "离院类型取值不合法")
    private Integer handoverType;

    /**
     * 去向（转院/转社区填写接收机构）
     */
    private String destination;

    /**
     * 陪送人姓名
     */
    private String accompanyName;

    /**
     * 陪送人与患者关系
     */
    private String accompanyRelation;

    /**
     * 陪送人电话
     */
    private String accompanyPhone;

    /**
     * 随身物品清点说明
     */
    private String belongings;

    /**
     * 物品已清点确认（0-否 1-是）
     */
    @AllowedValues(values = {"0", "1"}, message = "物品清点标志取值不合法")
    private Integer belongingsConfirmed;

    /**
     * 患者/家属签字
     */
    private String patientSign;

    /**
     * 床位终末处理（0-未处理 1-已通知 2-已终末消毒）
     */
    @AllowedValues(values = {"0", "1", "2"}, message = "床位终末处理取值不合法")
    private Integer bedCleanStatus;

    /**
     * 交接状态（1-待交接 2-已完成）
     */
    @AllowedValues(values = {"1", "2"}, message = "交接状态取值不合法")
    private Integer handoverStatus;

    /**
     * 备注
     */
    private String remark;
}