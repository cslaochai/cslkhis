package com.his.outpatient.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 门诊诊查费档位价（政策 OPD_CONSULT × 档位），供排班页展示用。
 *
 * <p>金额唯一来源是价表 {@code sys_charge_policy_price}（价格管理页「政策价」可调），
 * 排班页不再持有任何写死的档位金额；这里只是把价表读出来给前端显示。
 */
@Data
public class DiagnosisTierPriceVO {

    /**
     * 档位码（1-普通 2-副主任医师 3-主任医师 4-知名专家），对齐 ClinicDiagnosisTierEnum
     */
    private Integer tier;

    /**
     * 档位名称
     */
    private String label;

    /**
     * 全额（元）；价表缺行/停用为 null
     */
    private BigDecimal amount;

    /**
     * 加收额（元）；普通档或未拆加收结构为 null
     */
    private BigDecimal surcharge;
}
