package com.his.outpatient.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/** 导诊台综合服务登记分页查询 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FrontDeskServicePageQueryDTO extends PageParam implements Serializable {

    /** 服务类型（1-失物招领 2-证明盖章 3-报告补打/邮寄 4-陪诊/志愿者） */
    private Integer serviceType;

    /** 状态（1-待办 2-已办结 3-已作废） */
    private Integer status;

    /** 关键词：事项内容、联系人、报告号、快递单号 */
    private String keyword;
}
