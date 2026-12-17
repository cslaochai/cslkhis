package com.his.clinical.service;

import com.his.common.base.PageResult;
import com.his.clinical.dto.*;
import com.his.clinical.vo.RecordQcFlowActionVO;
import com.his.clinical.vo.RecordQcFlowVO;

import java.util.List;

/**
 * 病历三级质控流转服务
 */
public interface RecordQcFlowService {

    /**
     * 发起流转（同一病历同时只允许一条在途）
     */
    RecordQcFlowVO start(RecordQcFlowStartDTO dto);

    /**
     * 当前级审核通过 → 送下一级（医务处通过请走 finalApprove，这里直接拦截）
     */
    void approve(RecordQcFlowOpinionDTO dto);

    /**
     * 当前级退回整改（缺陷明细 + 整改要求必填）
     */
    void returnForRework(RecordQcFlowReturnDTO dto);

    /**
     * 科室整改提交 → 回到退回发生级待审
     */
    void resubmit(RecordQcFlowOpinionDTO dto);

    /**
     * 医务处终审（定级必填，通过后流转终态）
     */
    void finalApprove(RecordQcFlowFinalDTO dto);

    /**
     * 分页
     */
    PageResult<RecordQcFlowVO> page(RecordQcFlowPageQueryDTO q);

    /**
     * 详情（不含时间线）
     */
    RecordQcFlowVO getDetailById(Long id);

    /**
     * 流转时间线（action_time 升序）
     */
    List<RecordQcFlowActionVO> listActions(Long flowId);

    /**
     * 当前级人工补录一条缺陷（机器规则查不出来的问题，人审补进来）
     */
    void addManualIssue(RecordQcFlowIssueDTO dto);

    /**
     * 机器质控不通过 + 病案已归档 + 无在途流转 → 自动发起科级待审，返回本轮发起条数
     */
    int autoStartFromFailedQc(int limit);
}
