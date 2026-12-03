package com.his.outpatient.vo;

import lombok.Data;

/** 今日停诊公告（只读，给导诊回答“某医生今天还出诊吗”） */
@Data
public class ClinicStopNoticeVO {

    private String deptName;
    private String doctorName;
    private String roomName;
    private String startTime;
    private String endTime;
    private String statusText;
    private String remark;
}
