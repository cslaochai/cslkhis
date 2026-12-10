package com.his.outpatient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/** 院内位置指引新增/修改（id 为空走新增） */
@Data
public class FrontDeskLocationUpsertDTO implements Serializable {

    /** 主键，新增时不传 */
    private Long id;

    /** 地点名称 */
    @NotBlank(message = "地点名称不能为空")
    private String locationName;

    /** 速查别名/关键字（逗号分隔） */
    private String locationAlias;

    /** 位置类别 */
    @NotNull(message = "位置类别不能为空")
    private Integer locationType;

    /** 楼栋 */
    private String building;

    /** 楼层 */
    private String floor;

    /** 房间号/窗口号 */
    private String roomNo;

    /** 路线指引 */
    private String routeTip;

    /** 上午开诊（HH:mm） */
    private String amStart;

    /** 上午结束（HH:mm） */
    private String amEnd;

    /** 下午开诊（HH:mm） */
    private String pmStart;

    /** 下午结束（HH:mm） */
    private String pmEnd;

    /** 状态（1-启用 0-停用） */
    private Integer status;

    /** 排序号 */
    private Integer sortNo;

    /** 备注 */
    private String remark;
}
