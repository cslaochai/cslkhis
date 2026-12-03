package com.his.outpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/** 导诊台综合服务登记列表行 */
@Data
public class FrontDeskServiceRecordVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 服务类型码值 */
    private Integer serviceType;

    /** 服务类型文案 */
    private String serviceTypeText;

    /** 事项内容 */
    private String itemDesc;

    /** 联系人 */
    private String contactName;

    /** 联系人手机号（脱敏） */
    private String contactPhoneMasked;

    /** 证明类型 */
    private String certType;

    /** 份数 */
    private Integer copies;

    /** 报告号 */
    private String reportNo;

    /** 快递公司 */
    private String expressCompany;

    /** 快递单号 */
    private String expressNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime occurTime;

    /** 领用人/认领人 */
    private String receiverName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closeTime;

    /** 办结人 */
    private String closeBy;

    /** 办结说明 */
    private String closeRemark;

    /** 状态码值（1-待办 2-已办结 3-已作废） */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    /** 备注 */
    private String remark;
}
