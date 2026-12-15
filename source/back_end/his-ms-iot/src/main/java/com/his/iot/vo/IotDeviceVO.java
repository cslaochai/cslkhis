package com.his.iot.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 设备档案下拉/清单（设备编号、名称、归属与位置）。实时值仍由遥测接口提供。
 */
@Data
@Schema(description = "物联网设备档案")
public class IotDeviceVO implements Serializable {

    @Schema(description = "设备编号", example = "FRIDGE-01")
    private String deviceNo;

    @Schema(description = "设备类型", example = "coldchain")
    private String deviceType;

    @Schema(description = "供电方式：mains 插电 / mains_backup 插电+后备电池 / battery 电池·换电 / battery_dock 电池·回桩充电",
            example = "mains_backup")
    private String powerType;

    @Schema(description = "设备名称")
    private String deviceName;

    @Schema(description = "归属科室")
    private String deptName;

    @Schema(description = "安装位置")
    private String location;

    @Schema(description = "点位层级（1-区域报警 2-终端监测，仅气体点位）")
    private Integer pointLevel;

    @Schema(description = "点位层级文案")
    private String pointLevelText;

    @Schema(description = "气体区域类型（1-手术部 2-ICU 3-抢救室 4-PACU 5-内镜 6-产房 7-新生儿 8-血透 9-介入 10-高压氧 11-普通病区）")
    private Integer areaType;

    @Schema(description = "气体区域类型文案")
    private String areaTypeText;

    @Schema(description = "手术间ID（Long 防精度丢失，区域点为空）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;

    @Schema(description = "点位位号（支路覆盖的间/床区间，或吊塔/治疗带位号）")
    private String pointNo;

    @Schema(description = "气源支路（二级减压箱/立管）")
    private String supplySource;

    @Schema(description = "固定安装床位号（仅床垫/在床监测类设备）")
    private String bedNo;

    @Schema(description = "资产台账绑定的设备台账ID（asset/robot 类型，Long 防精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;

    @Schema(description = "启用状态（1-启用 0-停用）")
    private Integer enabled;
}
