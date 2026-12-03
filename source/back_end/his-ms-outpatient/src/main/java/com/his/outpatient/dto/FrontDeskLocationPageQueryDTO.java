package com.his.outpatient.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/** 院内位置指引分页查询 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FrontDeskLocationPageQueryDTO extends PageParam implements Serializable {

    /** 位置类别（1-临床科室 2-检查/检验 3-收费/服务窗口 4-药房 5-病区 6-其他） */
    private Integer locationType;

    /** 状态（1-启用 0-停用） */
    private Integer status;

    /** 关键字：地点名称/别名/楼栋楼层房间/路线 */
    private String keyword;
}
