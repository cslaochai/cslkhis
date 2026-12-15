package com.his.charge.vo;

import com.his.charge.entity.BizPriceFiling;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 市场调节价备案件展示对象。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PriceFilingVO extends BizPriceFiling {

    /**
     * 状态名称
     */
    private String statusDesc;

    /**
     * 价格属性名称
     */
    private String priceTypeDesc;

    /**
     * 标的类型名称
     */
    private String subjectTypeDesc;

    /**
     * 毛利率（备案价与成本测算的差额比例，公示材料自查用）
     */
    private String marginRate;
}