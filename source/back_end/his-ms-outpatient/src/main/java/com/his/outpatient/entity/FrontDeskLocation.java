package com.his.outpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 院内位置指引（导诊台问路速查）：科室/检查室/收费窗口/药房/病区在哪个楼、几层、几号房间、怎么走。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_frontdesk_location")
public class FrontDeskLocation extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 地点名称（如：放射科 CT 室） */
    private String locationName;

    /** 速查别名/关键字（逗号分隔，如：CT,放射,影像） */
    private String locationAlias;

    /** 位置类别（1-临床科室 2-检查/检验 3-收费/服务窗口 4-药房 5-病区 6-其他） */
    private Integer locationType;

    /** 楼栋（如：门诊楼、医技楼） */
    private String building;

    /** 楼层（如：3F） */
    private String floor;

    /** 房间号/窗口号（如：305、3 号窗口） */
    private String roomNo;

    /** 路线指引（从门诊大厅怎么走） */
    private String routeTip;

    /** 上午开始时间（HH:mm，如 08:00） */
    private String amStart;

    /** 上午结束时间（HH:mm，如 12:00） */
    private String amEnd;

    /** 下午开始时间（HH:mm，如 14:30） */
    private String pmStart;

    /** 下午结束时间（HH:mm，如 17:30） */
    private String pmEnd;

    /** 状态（1-启用 0-停用） */
    private Integer status;

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 备注 */
    private String remark;
}
