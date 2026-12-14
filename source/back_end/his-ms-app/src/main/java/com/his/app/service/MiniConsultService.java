package com.his.app.service;

import com.his.app.dto.MiniConsultAskDTO;
import com.his.app.vo.MiniConsultAnswerVO;

/**
 * 患者端智能问答：一句话进工作流（PATIENT_CONSULT），拿回 AI 回答。
 */
public interface MiniConsultService {

    /** 提问并返回回答；AI 不可用时返回兜底文案 + 建议转人工 */
    MiniConsultAnswerVO ask(MiniConsultAskDTO dto);
}