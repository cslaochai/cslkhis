package com.his.pharmacy.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 配包入参：供应室把这只包装好、灭菌完成，准备发往手术间。
 *
 * <p>灭菌方式留空时取器械包模板的默认值 —— 护士不选灭菌，这一项从来归供应室。
 */
@Data
public class CssdDemandPrepDTO implements Serializable {

    /** 需求单ID */
    @NotNull(message = "需求单不能为空")
    private Long id;

    /** 灭菌方式（1-高压蒸汽 2-环氧乙烷 3-低温等离子；空=取模板默认） */
    private Integer sterilizeMethod;

    /** 灭菌批次号（可空） */
    private String batchNo;

    /** 备注 */
    private String remark;
}
