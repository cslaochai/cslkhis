package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 设备维保计划 VO。
 */
@Data
public class MaintainPlanVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Integer planYear;
    private Integer planMonth;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    private String deptName;

    private Integer maintainType;
    private String maintainTypeText;
    private Integer cycleDays;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;

    private Integer responsible;
    private String responsibleText;

    private BigDecimal budget;

    private Integer status;
    private String statusText;

    /** null = 未派工 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 逾期天数：计划日期已过且未完成，现算；未逾期为 0 */
    private Integer overdueDays;

    /** 设备保修状态（1-在保 0-已脱保），影响责任方与费用承担 */
    private Integer inWarranty;

    private String remark;
}
