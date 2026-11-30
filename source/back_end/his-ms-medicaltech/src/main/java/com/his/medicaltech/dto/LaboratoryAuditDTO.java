package com.his.medicaltech.dto;

import lombok.Data;

/**
 * 审核检验报告入参
 *
 * <p>审核人不在这里收：审核人身份取登录态（员工ID + 实名），客户端传名字等于可伪造签名。
 */
@Data
public class LaboratoryAuditDTO {
    /**
     * 检查/检验记录ID
     */
    private Long recordId;

    /**
     * 签名 PIN（软签二次确认）：签名人本人输入，明文不入库
     */
    private String pin;
}
