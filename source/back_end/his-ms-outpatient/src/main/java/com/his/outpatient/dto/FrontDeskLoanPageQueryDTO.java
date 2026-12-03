package com.his.outpatient.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/** 导诊台便民借还分页查询 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FrontDeskLoanPageQueryDTO extends PageParam implements Serializable {

    /** 物品类别（1-轮椅 2-平车 3-拐杖 4-雨伞 5-充电宝 6-小件寄存 9-其他） */
    private Integer itemType;

    /** 状态（1-借出中 2-已归还） */
    private Integer status;

    /** 只看未归还/超期 */
    private Boolean outstandingOnly;

    /** 关键词：借用人姓名、手机号、物品名称 */
    private String keyword;
}
