package com.his.outpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/** 院内位置指引出参 */
@Data
public class FrontDeskLocationVO {

    /** 主键（Long 防 JS 丢精度转字符串） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String locationName;
    private String locationAlias;
    private Integer locationType;
    private String locationTypeText;
    private String building;
    private String floor;
    private String roomNo;
    private String routeTip;

    /** 上午开诊（HH:mm） */
    private String amStart;

    /** 上午结束（HH:mm） */
    private String amEnd;

    /** 下午开诊（HH:mm） */
    private String pmStart;

    /** 下午结束（HH:mm） */
    private String pmEnd;

    /** 服务时间文案（「上午 08:00-12:00 · 下午 14:30-17:30」，只填一段就只出那一段） */
    private String serviceTimeText;
    private Integer status;
    private String statusText;
    private Integer sortNo;
    private String remark;
}
