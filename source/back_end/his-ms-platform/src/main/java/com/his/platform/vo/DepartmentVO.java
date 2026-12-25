package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 科室信息出参
 */
@Data
public class DepartmentVO {

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标记：0-未删除 1-已删除
     */
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;

    /**
     * 科室编码（唯一）
     */
    private String deptCode;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 对外显示名（门诊科室带「门诊」后缀；为空表示与 deptName 一致）
     */
    private String displayName;

    /**
     * 诊疗科目编码（《医疗机构诊疗科目名录》）
     */
    private String subjectCode;

    /**
     * 归属科室ID（附属单元挂到主科室）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long belongDeptId;

    /**
     * 科室类型（1-门诊科室 2-医技科室 3-药房 4-住院科室 5-其他），多个类型逗号分隔
     */
    private String deptType;

    /**
     * 已开通专科模块编码（逗号分隔，空-未开通）
     */
    private String moduleScope;

    /**
     * 节点类型（1-管理片区 2-临床科室 3-医技科室 4-药剂科室 5-行政后勤 6-医疗辅助 7-其他）
     */
    private String nodeType;

    /**
     * 节点类型文案（枚举 DeptNodeTypeEnum 翻译，前端只做展示、不做码值映射）
     */
    private String nodeTypeText;

    /**
     * 上级科室ID，顶级科室为0
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /**
     * 排序号，越小越靠前
     */
    private Integer sortOrder;

    /**
     * 科室图标
     */
    private String deptIcon;

    /**
     * 科室描述
     */
    private String deptDesc;

    /**
     * 联系电话
     */
    private String contactPhone;

    /**
     * 地理位置/地址
     */
    private String location;

    /**
     * 科室负责人ID（sys_employee.id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptLeaderId;

    /**
     * 科室负责人姓名（冗余，方便前端直接展示）
     */
    private String deptLeaderName;

    /**
     * 门诊排班审核人ID（sys_employee.id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long outpatientAuditorId;

    /**
     * 门诊排班审核人姓名（冗余）
     */
    private String outpatientAuditorName;

    /**
     * 护理排班审核人ID（sys_employee.id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nursingAuditorId;

    /**
     * 护理排班审核人姓名（冗余）
     */
    private String nursingAuditorName;

    /**
     * 全院岗位排班审核人ID（sys_employee.id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long scheduleAuditorId;

    /**
     * 全院岗位排班审核人姓名（冗余）
     */
    private String scheduleAuditorName;

    /**
     * 是否开放：0-否 1-是
     */
    private Integer isOpen;

    /**
     * 状态：0-停用 1-启用
     */
    private Integer status;

    /**
     * 子科室列表
     */
    private List<DepartmentVO> children;
}
