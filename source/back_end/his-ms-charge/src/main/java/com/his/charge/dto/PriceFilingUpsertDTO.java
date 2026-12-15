package com.his.charge.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 市场调节价备案登记入参。
 *
 * <p>备案是「登记机关回执」的动作，不是「我想备案」：备案机关、备案编号、备案日期都以对方给的为准，
 * 所以这里备案号与日期是必填，前端不许留空蒙过去。
 */
@Data
public class PriceFilingUpsertDTO {

    /**
     * 标的类型：1-诊疗项目 2-体检套餐
     */
    @NotNull(message = "标的类型不能为空")
    private Integer subjectType;

    /**
     * 标的主键
     */
    @NotNull(message = "标的不能为空")
    private Long subjectId;

    /**
     * 标的编码
     */
    private String subjectCode;

    /**
     * 标的名称
     */
    private String subjectName;

    /**
     * 价格属性：2-市场调节价 3-试行价
     */
    @NotNull(message = "价格属性不能为空")
    private Integer priceType;

    /**
     * 备案价格
     */
    @NotNull(message = "备案价格不能为空")
    @DecimalMin(value = "0.00", message = "备案价格不能为负")
    private BigDecimal price;

    /**
     * 成本测算金额
     */
    private BigDecimal costAmount;

    /**
     * 备案机关
     */
    @NotBlank(message = "备案机关不能为空")
    private String filingAuthority;

    /**
     * 备案机关编号
     */
    private String extFilingNo;

    /**
     * 备案日期
     */
    @NotNull(message = "备案日期不能为空")
    private LocalDate filingDate;

    /**
     * 公示渠道
     */
    private String publishChannel;

    /**
     * 公示材料地址（快照 PDF/截图）
     */
    private String attachmentUrl;

    /**
     * 备注
     */
    private String remark;
}