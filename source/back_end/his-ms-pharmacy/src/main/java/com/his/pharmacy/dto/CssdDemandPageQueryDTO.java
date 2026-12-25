package com.his.pharmacy.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 器械包需求单分页查询入参。
 *
 * <p>供应室看「待配包/已发放」，手术间看「待我签收」，共用一套筛选：状态、日期、手术间、关键字。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CssdDemandPageQueryDTO extends PageParam implements Serializable {

    /** 需求状态（0-待配包 1-已配包 2-已发放 3-已签收 4-已回收 5-已取消；空=不限） */
    private Integer status;

    /** 计划开始日期起（yyyy-MM-dd） */
    private String fromDate;

    /** 计划开始日期止（yyyy-MM-dd） */
    private String toDate;

    /** 手术间 */
    private String operationRoom;

    /** 关键字（手术单号/患者姓名/器械包名） */
    private String keyword;

    /** 只看本人相关（手术间护士看「待我签收」用） */
    private Boolean mineOnly;

    /** 手术申请单ID（手术申请详情页签用） */
    private Long applyId;
}
