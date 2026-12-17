package com.his.inpatient.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 换床入参
 */
@Data
public class InpatientTransferDTO {

    /**
     * 入院ID（必填）
     */
    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    /**
     * 目标床位ID（必填，必须空闲且与原床位同科室）
     */
    @NotNull(message = "目标床位不能为空")
    private Long newBedId;

    /**
     * 换床原因（跨医疗组换床必填：这次动作会同步变更主管医师与责任护士，要留得住为什么换）
     */
    private String reason;

    /**
     * 跨医疗组换床的二次确认标记。
     * <p>目标床位属于另一个医疗组时，第一次请求返回业务码 409 + 包床差异说明，
     * 前端把「会同步转组」讲给操作员听并拿到同意后，带 {@code changeTeam=true} 重发同一体。
     * 不传/传 false 时服务端只做拦截，不偷偷改归属。
     */
    private Boolean changeTeam;
}
