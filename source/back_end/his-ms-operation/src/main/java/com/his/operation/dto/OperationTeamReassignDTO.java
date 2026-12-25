package com.his.operation.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 手术人员改派入参（手术室调度 / 科护士长 / 科主任）。
 *
 * <p>只换人，不动手术间与时段：人员来不了（临时急诊手术、身体原因、学术会议）只需重新派人，
 * 重新排时段走「停台重排」，两者不混在一个动作里。
 */
@Data
public class OperationTeamReassignDTO implements Serializable {

    /** 手术申请ID */
    @NotNull(message = "手术申请ID不能为空")
    private Long applyId;

    /** 变更角色（1-主刀 2-助手 3-麻醉医师 4-巡回护士 5-洗手（器械）护士） */
    @NotNull(message = "变更角色不能为空")
    @AllowedValues(values = {"1", "2", "3", "4", "5"}, message = "变更角色取值不合法")
    private Integer roleType;

    /** 新担任人（员工ID） */
    @NotNull(message = "新担任人不能为空")
    private Long newEmployeeId;

    /**
     * 变更原因（必填）：登记的就是「谁因为什么不能上台」，不填等于没交代。
     * 长度不在 DTO 卡（超长粘贴不该变成 400），服务端按列宽截断。
     */
    @NotBlank(message = "变更原因不能为空")
    private String reason;

    /** 原担任人（助手改派时用于定位被替换的那一位；不传则按角色整体替换） */
    private Long oldEmployeeId;
}
