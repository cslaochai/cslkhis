package com.his.iot.dto;

import com.his.iot.support.IotDeviceType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 绑定关系查询条件。deviceType 为空=全部类型。
 */
@Data
@Schema(description = "设备绑定关系查询")
public class IotBindQueryDTO implements Serializable {

    @Schema(description = "设备类型，空=全部", example = "infusion")
    @IotDeviceType
    private String deviceType;
}
