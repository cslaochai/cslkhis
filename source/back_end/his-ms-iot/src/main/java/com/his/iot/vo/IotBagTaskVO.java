package com.his.iot.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 换瓶待办：设备事件 + 绑定反查出来的床位/患者，护士站按它去床旁换药。
 * <p>
 * 不是新表，是「设备告警里能落到具体患者的那几条」的视图：
 * 输液泵报余量不足/输空，且当前绑着在院患者，才进这个清单。
 */
@Data
@Schema(description = "换瓶待办")
public class IotBagTaskVO implements Serializable {

    @Schema(description = "事件ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long eventId;

    @Schema(description = "设备编号", example = "PUMP-05")
    private String deviceNo;

    @Schema(description = "事件码", example = "INFUSION_DONE")
    private String eventCode;

    @Schema(description = "事件码文案", example = "输液结束")
    private String eventCodeText;

    @Schema(description = "事件级别（1-提示 2-警告 3-严重）")
    private Integer level;

    @Schema(description = "事件级别文案")
    private String levelText;

    @Schema(description = "事件描述", example = "剩余液量耗尽，等待换瓶")
    private String detail;

    @Schema(description = "告警时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime ts;

    @Schema(description = "已等待秒数（告警到现在的时长，用于判断该不该升级催促）", example = "185")
    private Long waitSeconds;

    @Schema(description = "患者ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    @Schema(description = "住院就诊ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    @Schema(description = "床位号", example = "08")
    private String bedNo;

    @Schema(description = "病区ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long wardId;

    @Schema(description = "病区名称")
    private String wardName;

    @Schema(description = "科室ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    @Schema(description = "科室名称")
    private String deptName;
}
