package com.his.spi.service;

import com.his.spi.dto.FlowFinishedDTO;

/**
 * 流程结束的业务回调端口：由业务模块实现，工作流在实例进入终态时按 bizType 分发。
 * <p>方向是「工作流 → 业务」，所以不能做成普通 Service 调用（会反向依赖业务模块），
 * 用多实现收集（与 WorkbenchMetricService 同一形态）。
 * <p>实现类必须放在 {@code com.his.<模块>.spi} 且只依赖本模块 mapper —— 回调是叶子，不牵业务编排。
 */
public interface FlowResultHandler {

    /**
     * 本处理器负责的业务类型，与启动流程时写入的 bizType 逐字一致。
     */
    String bizType();

    /**
     * 流程进入 APPROVED / REJECTED 时回调。实现必须幂等：
     * 引擎重试、人工重放都不能把业务状态改乱。
     */
    void onFinished(FlowFinishedDTO result);
}