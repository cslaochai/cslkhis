package com.his.outpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 门诊公共工位字典（诊室 / 窗口）
 *
 * <p>工位是<b>科室下属的位置</b>：一个科室可有多间诊室/多个窗口（dept_id 指向归属科室）；
 * 只有总导诊、分诊台、采血室这类由门诊部/护理部跨科统一派人的位置 dept_id 为空，
 * 表示跨科公共。派岗只是把人写进位里，见 {@link BizOpdStationAssignment}。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_opd_station")
public class BizOpdStation extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;

    /** 工位编码（全局唯一） */
    private String stationCode;

    /** 工位名称（如：门诊总导诊台） */
    private String stationName;

    /** 工位类别（1-总导诊 2-门诊分诊台 3-输液室 4-注射室 5-采血室 6-发药窗口 7-治疗室 9-其他） */
    private Integer stationKind;

    /** 归属科室ID（空=跨科公共工位，如总导诊台/分诊台/采血室） */
    private Long deptId;

    /** 应到岗位类别（1-医生 2-护理 3-医技 4-药学 5-收费 6-行政其他 7-护工，默认2护理） */
    private Integer requiredStaffType;

    /** 建议同时在岗人数 */
    private Integer capacity;

    /** 工位电话 */
    private String phone;

    /** 排序号（小的在前） */
    private Integer sortNo;

    /** 状态（0-停用 1-启用） */
    private Integer status;
}
