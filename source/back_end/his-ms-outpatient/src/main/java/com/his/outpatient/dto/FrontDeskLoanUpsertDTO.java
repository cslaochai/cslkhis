package com.his.outpatient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 导诊台便民物品借出登记 */
@Data
public class FrontDeskLoanUpsertDTO implements Serializable {

    /** 物品类别（1-轮椅 2-平车 3-拐杖 4-雨伞 5-充电宝 6-小件寄存 9-其他） */
    @NotNull(message = "物品类别不能为空")
    private Integer itemType;

    /** 物品名称/编号（如：3 号轮椅） */
    private String itemName;

    /** 借用人姓名 */
    @NotBlank(message = "借用人不能为空")
    private String borrowerName;

    /** 借用人手机号 */
    private String borrowerPhone;

    /** 借用人证件号 */
    private String borrowerCertNo;

    /** 押金金额（元） */
    private BigDecimal depositAmount;

    /** 应归还时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;

    /** 备注 */
    private String remark;
}
