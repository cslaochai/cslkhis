package com.his.inpatient.vo;

import lombok.Data;

/**
 * 某条长期医嘱已有执行行条数（补当天计划行算 exec_seq 用，仅服务端内部使用）。
 */
@Data
public class OrderExecCountVO {

    private Long orderId;

    private Long cnt;
}
