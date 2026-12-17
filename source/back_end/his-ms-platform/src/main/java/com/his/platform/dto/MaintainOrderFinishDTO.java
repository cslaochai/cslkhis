package com.his.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 派工单完工：登记这次保养/维修做了什么，同时生成维保记录并回写设备档案。
 */
@Data
public class MaintainOrderFinishDTO implements Serializable {

    @NotNull(message = "派工单ID不能为空")
    private Long orderId;

    /** 完工日期（默认今天由服务端补） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate finishDate;

    /** 实际费用（元）；原厂保修内一般为 0 或只算耗材 */
    private BigDecimal cost;

    /**
     * 维保结果（0-异常 1-正常）；不传按正常
     */
    @AllowedValues(values = {"0", "1"}, message = "维保结果取值不合法")
    private Integer maintainResult;

    /** 处理结果描述（做了哪些项目、发现什么问题） */
    private String handleResult;

    /** 执行人（不传沿用派工时填的） */
    private String handlerName;
}
