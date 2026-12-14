package com.his.spi.service;

import com.his.spi.dto.FlowConsultResultDTO;
import com.his.spi.dto.FlowDispatchRequestDTO;
import com.his.spi.dto.FlowStartRequestDTO;

/**
 * 业务单据 → 工作流的端口：启动与终止审批流程。
 * <p>实现方在 his-ms-workflow。业务模块只依赖本接口，不反向依赖工作流模块。
 * <p>同一张单据同一流程只允许一条在跑的实例：{@link #startForBusiness} 会先终止旧实例再启动新的，
 * 所以「改单重新提交」直接调它即可，不用业务侧自己判断有没有旧实例。
 */
public interface FlowFacadeService {

    /**
     * 为业务单据启动（或重启）审批流程。
     *
     * @return 新实例ID
     */
    Long startForBusiness(FlowStartRequestDTO request);

    /**
     * 终止业务单据在跑的同编码实例（单据删除、作废时用）。没有在跑实例时静默返回。
     */
    void cancelRunning(String flowCode, String businessId, String reason);

    /**
     * 一句话文本进流程（患者端咨询：文本喂 AI 节点，返回回答）。
     * <p>流程编码由调用方固定，患者端不掌握 flowCode——否则任意患者都能启停别的流程。
     */
    FlowConsultResultDTO dispatch(FlowDispatchRequestDTO request);
}