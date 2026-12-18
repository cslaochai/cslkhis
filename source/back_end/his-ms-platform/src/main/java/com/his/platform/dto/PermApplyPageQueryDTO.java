package com.his.platform.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 权限申请分页查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PermApplyPageQueryDTO extends PageParam {

    /**
     * 查询范围：ALL-全部 / PENDING-待我审批 / MINE-我发起的 / EXPIRING-30 天内到期
     * （空按 ALL）
     */
    private String scope;

    /**
     * 被授权员工姓名，模糊匹配
     */
    private String employeeName;

    /**
     * 角色名称，模糊匹配
     */
    private String roleName;

    /**
     * 状态（1-待审批 2-已生效 3-已驳回 4-已撤销 5-已到期回收 6-已提前回收）
     */
    private Integer status;

    /**
     * 生效日期下界（含）
     */
    private LocalDate validFromStart;

    /**
     * 生效日期上界（含）
     */
    private LocalDate validFromEnd;
}