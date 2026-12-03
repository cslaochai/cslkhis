package com.his.outpatient.vo;

import lombok.Data;

/**
 * 今日出诊公告（只读，给导诊回答「某医生今天还出诊吗、换到哪个诊室」）。
 *
 * <p>停诊行只填当前信息；换诊行填 from/to 两组，前端渲染成「原 → 现」。
 * 只改号源/费用的调整不进公告——患者不关心号源池，公告多了反而盖住真停诊。</p>
 */
@Data
public class ClinicStopNoticeVO {

    /** 公告类型（1-停诊 2-换诊） */
    private Integer noticeType;

    /** 公告类型文案 */
    private String noticeTypeText;

    private String deptName;

    /** 当前出诊医生（停诊行为被停的医生） */
    private String doctorName;

    /** 当前诊室 */
    private String roomName;

    /** 当前开始时间 */
    private String startTime;

    /** 当前结束时间 */
    private String endTime;

    /** 原出诊医生（换诊） */
    private String fromDoctorName;

    /** 现出诊医生（换诊） */
    private String toDoctorName;

    /** 原诊室（换诊） */
    private String fromRoomName;

    /** 现诊室（换诊） */
    private String toRoomName;

    /** 原时段（换诊） */
    private String fromStartTime;

    private String fromEndTime;

    /** 现时段（换诊） */
    private String toStartTime;

    private String toEndTime;

    private String statusText;

    private String remark;
}
