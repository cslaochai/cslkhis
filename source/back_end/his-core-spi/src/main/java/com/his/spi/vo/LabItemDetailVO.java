package com.his.spi.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 检验组合的单项明细（跨模块只读）：体检报告按「组合 + 单项」展开时用。
 *
 * <p>只带报告展示需要的四件事：单项编码、名称、单位、参考范围。</p>
 */
@Data
public class LabItemDetailVO implements Serializable {

    /**
     * 所属检验组合ID（sys_laboratory_item.id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long laboratoryItemId;

    /**
     * 单项编码（WBC、ALT…）
     */
    private String itemCode;

    /**
     * 单项名称（白细胞计数、丙氨酸氨基转移酶…）
     */
    private String itemName;

    /**
     * 计量单位
     */
    private String unit;

    /**
     * 参考范围
     */
    private String referenceRange;

    /**
     * 组合内排序
     */
    private Integer sortOrder;
}