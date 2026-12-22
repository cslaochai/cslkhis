package com.his.outpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 交班弹框的「本次口径」：这一次提交会被记成班次交班还是班内过户、
 * 依据的是哪一班、接班人只能从哪些人里选、以及为什么被降级。
 *
 * <p>交给前端只为「提前说清」，<b>不作为校验依据</b>：提交时服务端按同一套判据重算，
 * 前端传什么都不改变结论（前端能自己改的东西不能当规则）。
 */
@Data
public class EmergencyHandoverContextVO {

    /**
     * 交班科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 交班科室名称
     */
    private String deptName;

    /**
     * 本次口径（0-班次交班 1-班内过户），见 EmergencyHandoverTypeEnum
     */
    private Integer handoverType;

    /**
     * 本次口径文案
     */
    private String handoverTypeText;

    /**
     * 待交班清单是否按「全科」出（班次交班=true，班内过户=false 只出本人与无主）
     */
    private Boolean deptWide;

    /**
     * 班次ID（此刻不在岗时为空）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long shiftId;

    /**
     * 班次名
     */
    private String shiftName;

    /**
     * 班次所属排班日期（跨零点班归起班日）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate scheduleDate;

    /**
     * 本班开始
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime shiftBegin;

    /**
     * 本班结束（跨零点班为次日）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime shiftEnd;

    /**
     * 班次交班开放时刻（班次结束前 60 分钟）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime windowBegin;

    /**
     * 班次交班截止时刻（班次结束后 30 分钟）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime windowEnd;

    /**
     * 一句话口径说明（含降级原因：本班已交 / 下一班无人 / 不在收尾窗口）
     */
    private String hint;

    /**
     * 接班人候选：班次交班只给下一班在岗，班内过户只给此刻在岗
     */
    private List<EmergencyTakeCandidateVO> takerCandidates;
}