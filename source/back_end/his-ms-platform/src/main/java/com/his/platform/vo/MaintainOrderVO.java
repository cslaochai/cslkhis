package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 设备维保派工单 VO。
 */
@Data
public class MaintainOrderVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String orderNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    private String deptName;

    private Integer maintainType;
    private String maintainTypeText;

    private Integer responsible;
    private String responsibleText;

    private String assignerName;
    private String handlerName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate planDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate finishDate;

    private Integer status;
    private String statusText;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintainId;

    private BigDecimal cost;

    private Integer maintainResult;
    private String maintainResultText;

    private Integer overdueDays;
}
