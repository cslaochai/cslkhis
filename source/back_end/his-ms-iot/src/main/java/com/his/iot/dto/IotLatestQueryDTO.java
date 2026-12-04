package com.his.iot.dto;

import com.his.iot.support.IotDeviceType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 设备最新值查询条件。
 * <p>
 * {@code deviceType} 为空表示注册表内全部设备类型一起查（运维总览页用）。取值白名单不再抄在 DTO 里，
 * 由 {@link IotDeviceType} 直接查 {@link com.his.iot.support.DeviceTypeSchema}，注册表加类型 DTO 无需同步。
 */
@Data
@Schema(description = "设备最新值查询")
public class IotLatestQueryDTO implements Serializable {

    @Schema(description = "设备类型，空=全部", example = "infusion")
    @IotDeviceType
    private String deviceType;

    @Schema(description = "归属科室ID，空=按当前岗位授权科室收口；越权科室直接拒绝")
    private Long deptId;
}
