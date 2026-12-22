package com.his.outpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 班次交接的对账行：某天某一班「该有的一张班次交班单」到底交了没有。
 *
 * <p>它是「昨天为什么没交」这个问题的机器答案——台账只在有人点交班时才多一行，
 * 缺班本身不会留下任何记录，必须靠排班反推：这一班排了谁、到点该交、实际有没有交。
 */
@Data
public class EmergencyHandoverMissedVO {

    /**
     * 科室（急诊医学科/急诊外科/急诊儿科各算各的班次，缺班行必须带科室才认得出是哪一科）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名
     */
    private String deptName;

    /**
     * 排班日期（跨零点班归起班日）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate scheduleDate;

    /**
     * 班次ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long shiftId;

    /**
     * 班次名
     */
    private String shiftName;

    /**
     * 班次开始 HH:mm
     */
    private String startTime;

    /**
     * 班次结束 HH:mm（早于开始属次日）
     */
    private String endTime;

    /**
     * 该班在岗医生人数（= 应交这张单的依据，0 人的班次不算缺班）
     */
    private Integer onDutyCount;

    /**
     * 是否已生成班次交班单
     */
    private Boolean submitted;

    /**
     * 已生成时的交班单号
     */
    private String handoverNo;

    /**
     * 已生成时的交出人
     */
    private String fromEmpName;

    /**
     * 已生成时的提交时刻
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime periodEnd;
}