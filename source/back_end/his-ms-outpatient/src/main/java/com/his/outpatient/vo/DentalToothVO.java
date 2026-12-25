package com.his.outpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 牙位明细出参：牙位图渲染一格。
 */
@Data
public class DentalToothVO implements Serializable {

    private String toothCode;

    private Integer status;

    /**
     * 状态文案（由 DentalToothStatusEnum 给，前端不自己映射）
     */
    private String statusLabel;

    private String note;
}
