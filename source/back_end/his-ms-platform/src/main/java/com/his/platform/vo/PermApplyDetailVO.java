package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 权限申请详情（审批前的完整凭证）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PermApplyDetailVO extends PermApplyListVO {

    /**
     * 申请理由
     */
    private String reason;

    private String approverName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime approveTime;

    private String approveRemark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime recycleTime;
}