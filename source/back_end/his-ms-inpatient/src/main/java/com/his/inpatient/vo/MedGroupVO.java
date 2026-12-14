package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 医疗组（列表与编辑回显共用；列表只填窄字段，编辑回显另走详情方法带 bedIds）
 */
@Data
public class MedGroupVO implements Serializable {

    /**
     * 主键ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 医疗组编码
     */
    private String groupCode;

    /**
     * 医疗组名称
     */
    private String groupName;

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 病区ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long wardId;

    /**
     * 病区名称
     */
    private String wardName;

    /**
     * 主诊医师ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long chiefDoctorId;

    /**
     * 主诊医师姓名
     */
    private String chiefDoctorName;

    /**
     * 状态（1-启用 0-停用）
     */
    private Integer status;

    /**
     * 状态文案
     */
    private String statusText;

    /**
     * 包干床数（列表）
     */
    private Integer bedCount;

    /**
     * 包干床位ID（仅编辑回显填充）。
     * 元素必须字符串化：雪花 ID 超过 2^53，裸 Long 到前端会末位归零，
     * 相邻两张床变成同一个值，编辑回显整片勾不上。
     */
    @JsonSerialize(contentUsing = ToStringSerializer.class)
    private List<Long> bedIds;

    /**
     * 备注
     */
    private String remark;
}