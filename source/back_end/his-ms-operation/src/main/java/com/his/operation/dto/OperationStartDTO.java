package com.his.operation.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 手术开始入参：记「实际开始时间」这一刻（切皮/入室）。
 *
 * <p>以前只有「完成」一个动作，开始和结束时间是一起写进去的，公告屏就永远看不到「进行中」：
 * 状态从「术前核对完成」直接跳到「已完成」，中间那段术中时间是空的。
 */
@Data
public class OperationStartDTO implements Serializable {

    /**
     * 手术申请单ID（必填）
     */
    @NotNull(message = "手术申请单ID不能为空")
    private Long applyId;

    /**
     * 实际开始时间（可空 = 服务端当前时刻；补记时传当时时间）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operationStartTime;

    /**
     * 备注
     */
    private String remark;
}
