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
    private String serviceTime;
    private Integer status;
    private String statusText;
    private Integer sortNo;
    private String remark;
}
