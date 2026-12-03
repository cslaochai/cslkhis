package com.his.iot.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 换瓶执行回执：告诉调用方这次换瓶落到了哪台泵、关了哪几条告警、指令有没有真的发出去。
 * <p>
 * {@code cmdSent=false} 表示下行通道没通（broker 未配置/连接失败）：告警不会销，
 * 泵也收不到恢复指令，必须让调用方看到失败，不能悄悄当成功。
 */
@Data
@Schema(description = "换瓶执行回执")
public class IotBagTaskCompleteVO implements Serializable {

    @Schema(description = "事件ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long eventId;

    @Schema(description = "设备编号", example = "PUMP-05")
    private String deviceNo;

    @Schema(description = "住院就诊ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    @Schema(description = "床位号", example = "08")
    private String bedNo;

    @Schema(description = "新袋容量（ml）", example = "300")
    private Double newBagVolumeMl;

    @Schema(description = "本次一并销警的告警条数", example = "2")
    private Integer closedEvents;

    @Schema(description = "恢复输注指令是否已下发")
    private Boolean cmdSent;

    @Schema(description = "指令流水号")
    private String requestId;
}
