package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 病室下的床位行
 */
@Data
public class WardBedVO {

    /**
     * 床位ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bedId;

    /**
     * 病室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;

    /**
     * 床位号
     */
    private String bedNo;

    /**
     * 床位类型（normal-普通 ICU-重症 VIP-特需）
     */
    private String bedType;

    /**
     * 床位状态（0-维修 1-空闲 2-占用 3-锁定）
     */
    private Integer bedStatus;

    /**
     * 床位状态文案
     */
    private String bedStatusText;

    /**
     * 当前占用患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 当前占用患者姓名
     */
    private String patientName;

    /**
     * 备注
     */
    private String remark;
}
