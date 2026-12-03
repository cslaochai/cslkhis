package com.his.outpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 导诊台便民借还列表行 */
@Data
public class FrontDeskLoanVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 物品类别码值 */
    private Integer itemType;

    /** 物品类别文案 */
    private String itemTypeText;

    /** 物品名称/编号 */
    private String itemName;

    /** 借用人姓名 */
    private String borrowerName;

    /** 借用人手机号（脱敏） */
    private String borrowerPhoneMasked;

    /** 借用人证件号（脱敏） */
    private String borrowerCertNoMasked;

    /** 押金金额 */
    private BigDecimal depositAmount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime borrowTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime returnTime;

    /** 消毒人 */
    private String disinfectBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime disinfectTime;

    /** 状态码值（1-借出中 2-已归还） */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    /** 是否超期（借出中且已过应还时间，现算） */
    private Boolean overdue;

    /** 经办人 */
    private String operatorName;

    /** 备注 */
    private String remark;
}
