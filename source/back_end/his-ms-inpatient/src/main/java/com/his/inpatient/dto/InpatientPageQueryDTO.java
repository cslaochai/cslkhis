package com.his.inpatient.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 住院列表查询入参
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class InpatientPageQueryDTO extends PageParam {

    /**
     * 患者姓名 / 住院号模糊查询
     */
    private String patientName;

    /**
     * 开立科室ID
     */
    private Long deptId;

    /**
     * 病区ID
     */
    private Long wardId;

    /**
     * 状态：1-在院 0-已出院，null-全部
     */
    private Integer admitStatus;

    /**
     * 科室数据权限收敛集合（M6）—— <b>只由服务端</b>按 {@code DeptScopeProvider} 填充，
     * 前端传什么都必须忽略（listPage 入口先置 null 再收口）。受限且未传 deptId 时非空。
     */
    private List<Long> scopeDeptIds;

    /**
     * 科室子树集合（父科室按子病区/子科室聚合时由服务端填充）。
     */
    private List<Long> deptIds;

    /**
     * 是否按当前医师的主管/医疗组归属过滤。
     */
    private Boolean careOnly;

    /**
     * 归属过滤的入院医生ID（admit_doctor_id 快照兜底）。
     */
    private Long careDoctorId;

    /**
     * 归属过滤的住院ID集合（管床团队关系）。
     */
    private List<Long> careAdmissionIds;

    /**
     * 患者范围（仅科主任这类按科室子树看全科的患者列表页使用）：
     * MINE-我主管（含本医疗组），DEPT-本科室全部在院。null 按现有口径（本科室）。
     * 只影响"看谁"，科室数据权限仍由服务端 separately 收口。
     */
    @AllowedValues(values = {"MINE", "DEPT"}, message = "患者范围取值不合法")
    private String scope;
}
