package com.his.outpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 口腔牙位检查单详情出参：列表字段 + 牙位明细 + 关联 ID。
 *
 * <p>不复用 {@code Map<String,Object>} 装牙位：牙位格子有固定形状（toothCode/status/note），
 * 用 VO 才能让前端少一次猜键名的机会。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DentalExamDetailVO extends DentalExamListVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long visitId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    /**
     * 牙位明细（按 FDI 编码升序）
     */
    private List<DentalToothVO> teeth;
}
