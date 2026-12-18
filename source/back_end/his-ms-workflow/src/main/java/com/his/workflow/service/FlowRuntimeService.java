package com.his.workflow.service;

import com.his.common.base.PageResult;
import com.his.workflow.dto.FlowDispatchDTO;
import com.his.workflow.dto.FlowStartDTO;
import com.his.workflow.dto.FlowTaskPageQueryDTO;
import com.his.workflow.dto.FlowTaskHandleDTO;
import com.his.workflow.vo.FlowDispatchResultVO;
import com.his.workflow.vo.FlowHistoryVO;
import com.his.workflow.vo.FlowInstanceVO;
import com.his.workflow.vo.FlowTaskVO;

import java.util.List;

/**
 * 流程运行时：启动、推进、审批、撤回、查询。
 */
public interface FlowRuntimeService {

    /**
     * 按流程编码启动。
     */
    FlowInstanceVO start(FlowStartDTO dto);

    /**
     * 统一入口：一段文本先过 AI 意图识别，再启动对应流程。
     */
    FlowDispatchResultVO dispatch(FlowDispatchDTO dto);

    PageResult<FlowTaskVO> listMyTasks(FlowTaskPageQueryDTO query);

    /**
     * 我已处理的流程（通过/驳回），供统一待办「已办」页签回看。
     */
    PageResult<FlowTaskVO> listMyHandled(FlowTaskPageQueryDTO query);

    void approve(FlowTaskHandleDTO dto);

    void reject(FlowTaskHandleDTO dto);

    /**
     * 撤回：仅发起人本人、仅运行中实例。
     */
    void withdraw(Long instanceId);

    /**
     * 终止业务单据在跑的同编码流程实例（业务侧改单重提、单据删除时用）。
     * <p>与 {@link #withdraw} 的区别：这是内部调用，不做发起人校验；没有在跑实例时静默返回。
     */
    void cancelRunningByBusiness(String flowCode, String businessId, String reason);

    FlowInstanceVO getInstance(Long id);

    List<FlowHistoryVO> listHistory(Long instanceId);

    /**
     * 按业务单据查实例（业务模块回查自己单据的流程进度）。
     */
    List<FlowInstanceVO> listByBusinessId(String businessId);
}
