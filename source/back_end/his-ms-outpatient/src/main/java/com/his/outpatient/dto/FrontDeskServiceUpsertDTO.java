package com.his.outpatient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 导诊台综合服务登记（失物/盖章/报告/陪诊） */
@Data
public class FrontDeskServiceUpsertDTO implements Serializable {

    /** 服务类型（1-失物招领 2-证明盖章 3-报告补打/邮寄 4-陪诊/志愿者） */
    @NotNull(message = "服务类型不能为空")
    private Integer serviceType;

    /** 事项内容（失物描述/证明名称/报告名称/陪诊事由） */
    @NotBlank(message = "事项内容不能为空")
    private String itemDesc;

    /** 联系人姓名 */
    private String contactName;

    /** 联系人手机号 */
    private String contactPhone;

    /** 证明类型（诊断证明/病假条/病历复印） */
    private String certType;

    /** 份数 */
    private Integer copies;

    /** 报告号/检查号 */
    private String reportNo;

    /** 快递公司 */
    private String expressCompany;

    /** 快递单号 */
    private String expressNo;

    /** 发生时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime occurTime;

    /** 备注 */
    private String remark;
}
