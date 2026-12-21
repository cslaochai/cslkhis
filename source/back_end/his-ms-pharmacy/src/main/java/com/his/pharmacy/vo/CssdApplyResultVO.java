package com.his.pharmacy.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.List;

/**
 * 回收申请提交结果：本次生成了多少只包、批次号是什么、通知有没有发出去。
 */
@Data
public class CssdApplyResultVO {

    /** 回收申请批次号（纯数字，同批多只包共用；也是供应室待办的业务键） */
    private String applyGroupNo;

    /** 本次申请包数 */
    private Integer packCount;

    /** 生成本次的器械包条码 */
    private List<String> packNos;

    /** 来源单据类型（0-供应室直收 1-手术申请） */
    private Integer sourceType;

    /** 来源单据ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 来源单据号 */
    private String sourceNo;

    /** 来源摘要 */
    private String sourceDesc;

    /** 供应室待办是否已投递（false 时前端提示「已提交，供应室待办未送达」） */
    private Boolean todoSent;
}
