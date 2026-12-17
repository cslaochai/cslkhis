package com.his.inpatient.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 床位新增/修改入参（bedId 为空=新增）
 *
 * <p>床号不强制前端传：留空时服务端按「房间号-床序」自动生成，避免手填出重号。
 */
@Data
public class WardBedUpsertDTO implements Serializable {

    /**
     * 床位ID（空=新增）
     */
    private Long bedId;

    /**
     * 病区ID
     */
    @NotNull(message = "病区不能为空")
    private Long wardId;

    /**
     * 病室ID
     */
    @NotNull(message = "房间不能为空")
    private Long roomId;

    /**
     * 床位号（空=按房间号自动生成）
     */
    @Size(max = 16, message = "床位号过长")
    private String bedNo;

    /**
     * 床位类型（normal-普通 ICU-重症 VIP-特需）
     */
    @Size(max = 32, message = "床位类型过长")
    private String bedType;

    /**
     * 床位状态（0-维修 1-空闲 2-占用 3-锁定）
     */
    @AllowedValues(values = {"0", "1", "2", "3"}, message = "床位状态取值不合法")
    private Integer bedStatus;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注过长")
    private String remark;
}
