package com.his.clinical.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 处方审核入参。
 */
@Data
public class PrescriptionAuditDTO {

    /**
     * 处方ID
     */
    @NotNull(message = "处方不能为空")
    private Long prescriptionId;

    /**
     * 审核结论（1通过 / 2退回）—— L7 审方退回重开闭环。
     *
     * <p>退回：不产生药师签名（签名=签发，拒绝签发不留签名），处方置 7-审方退回，
     * 退回原因必填；通过：走原审方签名链，处方置 3-已审方。
     */
    @NotNull(message = "审核结论不能为空（1通过/2退回）")
    @AllowedValues(values = {"1", "2"}, message = "审核结论取值不合法")
    private Integer auditResult;

    /**
     * 审方意见（通过时可为空；**退回时必填**，作为退回原因记入处方与站内信）
     */
    private String auditOpinion;

    /**
     * 签名 PIN（软签二次确认）：签名人本人输入，明文不入库
     */
    private String pin;

    /**
     * 长处方专项核对确认（仅 >30 天长处方通过时必填 true）。
     * 药师勾选即声明「首诊评估记录与 3 个月内复诊/随访记录已核对」，是长处方唯一的责任节点。
     */
    private Boolean longRxEvalConfirmed;
}
