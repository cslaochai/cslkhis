package com.his.workflow.spi;

import com.his.spi.dto.FlowConsultResultDTO;
import com.his.spi.dto.FlowDispatchRequestDTO;
import com.his.spi.dto.FlowStartRequestDTO;
import com.his.spi.service.FlowFacadeService;
import com.his.workflow.dto.FlowDispatchDTO;
import com.his.workflow.dto.FlowStartDTO;
import com.his.workflow.service.FlowRuntimeService;
import com.his.workflow.vo.FlowDispatchResultVO;
import com.his.workflow.vo.FlowInstanceVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 业务模块 → 工作流的端口实现。
 * <p>这里注入了 {@link FlowRuntimeService}（本模块运行时编排），是对「端口实现必须是叶子」的一次例外：
 * 启动流程要跑定义校验、节点推进、待办生成，重写一遍等于复制引擎。已确认不构成 Bean 环
 * （workflow 不依赖任何业务模块，业务模块只依赖 his-core-spi 的接口）。
 */
@Service
@RequiredArgsConstructor
public class FlowFacadeServiceImpl implements FlowFacadeService {

    private static final String RESTART_REASON = "业务单据重新提交，上一轮审批终止";

    private final FlowRuntimeService flowRuntimeService;

    @Override
    public Long startForBusiness(FlowStartRequestDTO request) {
        // 同一单据只留一条在跑实例：先终止旧轮次，再启动新的
        flowRuntimeService.cancelRunningByBusiness(request.getFlowCode(), request.getBusinessId(), RESTART_REASON);

        FlowStartDTO dto = new FlowStartDTO();
        dto.setFlowCode(request.getFlowCode());
        dto.setBizType(request.getBizType());
        dto.setBusinessId(request.getBusinessId());
        dto.setVariableJson(request.getVariableJson());
        dto.setStartedByUserId(request.getStartedByUserId());
        dto.setStartedByName(request.getStartedByName());
        FlowInstanceVO instance = flowRuntimeService.start(dto);
        return instance.getId();
    }

    @Override
    public void cancelRunning(String flowCode, String businessId, String reason) {
        flowRuntimeService.cancelRunningByBusiness(flowCode, businessId, reason);
    }

    @Override
    public FlowConsultResultDTO dispatch(FlowDispatchRequestDTO request) {
        FlowDispatchDTO dto = new FlowDispatchDTO();
        dto.setText(request.getText());
        // 显式给 flowCode：跳过全库意图识别，避免患者一句话被路由到病历质控这类内部流程
        dto.setFlowCode(request.getFlowCode());
        dto.setChannel(request.getChannel());
        dto.setBizType(request.getBizType());
        dto.setBusinessId(request.getBusinessId());
        dto.setStartedByUserId(request.getStartedByUserId());
        dto.setStartedByName(request.getStartedByName());
        FlowDispatchResultVO result = flowRuntimeService.dispatch(dto);

        FlowConsultResultDTO vo = new FlowConsultResultDTO();
        vo.setInstanceId(result.getInstanceId());
        vo.setFlowCode(result.getFlowCode());
        vo.setFlowName(result.getFlowName());
        vo.setAnswer(result.getAnswer());
        vo.setStatusLabel(result.getStatusLabel());
        return vo;
    }
}