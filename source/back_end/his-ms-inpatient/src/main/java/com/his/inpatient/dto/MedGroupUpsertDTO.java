package com.his.inpatient.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 医疗组新增/修改入参（同一次提交带上包干床位，服务端整体替换）
 */
@Data
public class MedGroupUpsertDTO implements Serializable {

    /**
     * 主键ID（空=新增）
     */
    private Long id;

    /**
     * 医疗组编码
     */
    @NotBlank(message = "医疗组编码不能为空")
    private String groupCode;

    /**
     * 医疗组名称
     */
    @NotBlank(message = "医疗组名称不能为空")
    private String groupName;

    /**
     * 科室ID
     */
    @NotNull(message = "科室不能为空")
    private Long deptId;

    /**
     * 病区ID（0 或空=跨病区收治）
     */
    private Long wardId;

    /**
     * 主诊医师ID
     */
    @NotNull(message = "主诊医师不能为空")
    private Long chiefDoctorId;

    /**
     * 状态（1-启用 0-停用）
     */
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;

    /**
     * 包干床位ID列表。
     * null = 不动包床（仅改组信息）；空列表 = 显式清空包床。两者不能混为一谈。
     */
    private List<Long> bedIds;

    /**
     * 备注
     */
    private String remark;
}