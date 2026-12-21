package com.his.clinical.vo;

import lombok.Data;

/**
 * 电子签名看板的聚合计数（一次扫表出全部档位，避免把全表签名行捞进内存）。
 */
@Data
public class SignatureSummaryCountVO {

    private Long total;

    private Long valid;

    private Long invalid;

    private Long unchecked;

    private Long failed;

    private Long bizTypeCount;
}
