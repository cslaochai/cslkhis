package com.his.app.service.impl;

import com.his.app.dto.MiniConsultAskDTO;
import com.his.app.service.MiniConsultService;
import com.his.app.vo.MiniConsultAnswerVO;
import com.his.common.util.TextUtil;
import com.his.spi.dto.FlowConsultResultDTO;
import com.his.spi.dto.FlowDispatchRequestDTO;
import com.his.spi.service.FlowFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 患者端智能问答实现。
 * <p>流程编码由后端固定（不信客户端传值）：患者只能走咨询流程，不能启停病历质控这类内部流程。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiniConsultServiceImpl implements MiniConsultService {

    /**
     * 患者咨询分流流程（sys_flow_definition.flow_code）。
     * 节点：意图识别 → 报告解读 / 挂号指引 / 通用回答，模板在 sys_ai_prompt_template。
     */
    private static final String CONSULT_FLOW = "PATIENT_CONSULT";

    /**
     * AI 不可用时的兜底：宁可让患者去留言或打电话，也不给空回答。
     */
    private static final String FALLBACK_ANSWER =
            "这个问题我暂时答不上来。可以在本页底部留言，或直接拨打医院电话，由工作人员为您解答。";

    private final FlowFacadeService flowFacadeService;

    @Override
    public MiniConsultAnswerVO ask(MiniConsultAskDTO dto) {
        FlowDispatchRequestDTO request = new FlowDispatchRequestDTO();
        request.setFlowCode(CONSULT_FLOW);
        request.setText(dto.getText().trim());
        request.setChannel("MINIAPP");
        request.setBizType(CONSULT_FLOW);
        request.setBusinessId(TextUtil.hasText(dto.getPatientId()) ? dto.getPatientId().trim() : null);

        FlowConsultResultDTO result = flowFacadeService.dispatch(request);
        MiniConsultAnswerVO vo = new MiniConsultAnswerVO();
        vo.setInstanceId(result.getInstanceId());
        vo.setAnswer(TextUtil.hasText(result.getAnswer()) ? result.getAnswer().trim() : FALLBACK_ANSWER);
        return vo;
    }
}