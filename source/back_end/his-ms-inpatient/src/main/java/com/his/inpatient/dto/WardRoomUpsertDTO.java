package com.his.inpatient.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 病室新增/修改入参（id 为空=新增）
 */
@Data
public class WardRoomUpsertDTO implements Serializable {

    /**
     * 病室ID（空=新增）
     */
    private Long id;

    /**
     * 病区ID
     */
    @NotNull(message = "病区不能为空")
    private Long wardId;

    /**
     * 房间号（病区内唯一）
     */
    @NotBlank(message = "房间号不能为空")
    @Size(max = 16, message = "房间号过长")
    private String roomNo;

    /**
     * 房间名称（可空）
     */
    @Size(max = 64, message = "房间名称过长")
    private String roomName;

    /**
     * 房间类型（1-单人间 2-双人间 3-三人间 4-四人间及以上 5-隔离间）
     */
    @NotNull(message = "房间类型不能为空")
    @AllowedValues(values = {"1", "2", "3", "4", "5"}, message = "房间类型取值不合法")
    private Integer roomType;

    /**
     * 排序号（空=排到该病区末尾）
     */
    private Integer sortNo;

    /**
     * 状态（0-停用 1-启用）
     */
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注过长")
    private String remark;
}
