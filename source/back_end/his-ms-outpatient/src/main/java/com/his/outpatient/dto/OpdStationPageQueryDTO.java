package com.his.outpatient.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 门诊公共工位字典分页查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OpdStationPageQueryDTO extends PageParam {

    /** 工位类别（1总导诊 2分诊台 3输液室 4注射室 5采血室 6发药窗口 7治疗室 9其他） */
    private Integer stationKind;

    /** 归属科室ID（空=不限；传 0 只查跨科公共工位） */
    private Long deptId;

    /** 状态（0-停用 1-启用） */
    private Integer status;

    /** 关键词（编码/名称模糊） */
    private String keyword;
}
