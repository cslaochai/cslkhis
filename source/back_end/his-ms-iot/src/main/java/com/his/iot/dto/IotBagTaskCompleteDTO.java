package com.his.iot.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 换瓶执行入参：护士到床旁换上新袋后提交。
 * <p>
 * 只带「换哪条告警、新袋多少毫升」，患者/床位/在院身份一律由设备绑定反查，
 * 不让调用方传 admissionId、bedNo——前端传什么就认什么，等于把患者归属交给页面。
 */
@Data
@Schema(description = "换瓶执行入参")
public class IotBagTaskCompleteDTO implements Serializable {

    @Schema(description = "换瓶待办对应的事件ID", example = "2104148440035360770")
    @NotNull(message = "事件ID不能为空")
    private Long eventId;

    @Schema(description = "新袋容量（ml），不传按 300 处理", example = "300")
    private Double newBagVolumeMl;

    @Schema(description = "换瓶说明", example = "08床 第二袋 0.9%氯化钠 250ml")
    private String remark;
}
