package com.his.outpatient.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 单个牙位的处置：牙位图点一颗牙改一次，随整张检查单一起提交。
 */
@Data
public class DentalToothDTO implements Serializable {

    /**
     * 牙位编码（FDI 二位编码，如 16/31/55）
     */
    @NotBlank(message = "牙位编码不能为空")
    private String toothCode;

    /**
     * 牙位状态（1-正常 2-龋齿 3-充填体 4-缺失 5-冠修复 6-根管治疗后 7-种植体 8-阻生 9-待拔除）
     */
    @NotNull(message = "牙位状态不能为空")
    @AllowedValues(values = {"1", "2", "3", "4", "5", "6", "7", "8", "9"}, message = "牙位状态取值不合法")
    private Integer status;

    /**
     * 备注（牙面、探诊深度等自由书写）
     */
    private String note;
}
