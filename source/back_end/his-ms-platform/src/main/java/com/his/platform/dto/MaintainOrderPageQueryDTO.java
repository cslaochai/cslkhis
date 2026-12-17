package com.his.platform.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 派工单分页查询。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MaintainOrderPageQueryDTO extends PageParam implements Serializable {

    /** 工单状态（1-待派工 2-已派工 3-已完成 4-已作废） */
    private Integer status;
    /** 计划年度 */
    private Integer planYear;
    /** 责任方（1-原厂保修 2-第三方维保 3-自修） */
    private Integer responsible;
    /** 使用科室ID */
    private Long deptId;
    /** 设备名称/编码/工单号模糊 */
    private String keyword;
}
