package com.his.clinical.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 慢病档案复审入参。
 *
 * <p>复审不是「一键续期」：评估四项必填 + 必须落一个结论。
 * 结论 2/3 分别联动「终止长处方」「作废档案」，与续期在同一事务里完成 ——
 * 复审时发现不符合条件，不必退出去另点两个按钮。
 */
@Data
public class ChronicReviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 档案ID
     */
    @NotNull(message = "档案ID不能为空")
    private Long recordId;

    /**
     * 复审后有效期截止日；不传按复审日 +12 个月（仅结论=续期时生效）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validTo;

    /**
     * 用药依从性（1-良好 2-一般 3-差）
     */
    @NotNull(message = "请选择用药依从性")
    @AllowedValues(values = {"1", "2", "3"}, message = "用药依从性取值不合法")
    private Integer compliance;

    /**
     * 病情控制（1-达标 2-未达标）
     */
    @NotNull(message = "请选择病情控制情况")
    @AllowedValues(values = {"1", "2"}, message = "病情控制取值不合法")
    private Integer controlStatus;

    /**
     * 有无不良反应（0-无 1-有）
     */
    @AllowedValues(values = {"0", "1"}, message = "有无不良反应取值不合法")
    private Integer adverseFlag;

    /**
     * 用药方案是否调整（0-未调整 1-已调整）
     */
    @AllowedValues(values = {"0", "1"}, message = "方案是否调整取值不合法")
    private Integer planAdjusted;

    /**
     * 复审结论（1-续期 2-终止长处方 3-作废档案）
     */
    @NotNull(message = "请选择复审结论")
    @AllowedValues(values = {"1", "2", "3"}, message = "复审结论取值不合法")
    private Integer conclusion;

    /**
     * 复审意见（结论为终止/作废时作为终止原因、作废原因落库）
     *
     * <p>长度不在这里卡 @Size：入参校验会抢在服务端截断之前把「粘贴长说明」变成请求失败，
     * 落库前按列宽（varchar(500)）截断，见 ChronicRecordServiceImpl。
     */
    private String remark;
}
