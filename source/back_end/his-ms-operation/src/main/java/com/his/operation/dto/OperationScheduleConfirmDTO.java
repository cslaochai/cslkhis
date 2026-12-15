package com.his.operation.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 排台定版入参（手术室护士长/调度）。
 */
@Data
public class OperationScheduleConfirmDTO implements Serializable {

    /** 手术申请ID */
    @NotNull(message = "手术申请ID不能为空")
    private Long applyId;
}