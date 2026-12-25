package com.his.clinical.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 「我的就诊」分页查询入参。就诊医生由服务端按登录人强制收口，入参不含医生ID。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MyVisitQueryDTO extends PageParam {

    /**
     * 就诊日期（默认今天）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate visitDate;

    /**
     * 患者关键词（姓名 / 患者号 / 挂号单号）
     */
    private String keyword;

    /**
     * 排队状态（2-候诊中 3-就诊中 4-已就诊）
     */
    private Integer queueStatus;

    /**
     * 病历状态（1-草稿 2-已提交 3-已归档 5-待整改）
     */
    private Integer recordStatus;

    /**
     * 只看待整改（质控退回未处理）
     */
    private Boolean onlyRework;

    /**
     * 就诊医生ID：服务端按登录人强制回填，前端传入无效。
     */
    @JsonIgnore
    private Long doctorId;
}
