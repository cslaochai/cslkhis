package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;
import com.baomidou.mybatisplus.annotation.TableLogic;


/**
 * 科室
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_department")
public class SysDepartment extends BaseEntity {
    /** 备注 */
    private String remark;


    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;



    /**
     * 科室编码（唯一）
     */
    private String deptCode;
    /**
     * 科室名称
     */
    private String deptName;
    /**
     * 对外显示名（挂号/导诊等对外口径，门诊科室带「门诊」后缀；为空时回退 deptName）
     */
    private String displayName;
    /**
     * 诊疗科目编码（《医疗机构诊疗科目名录》，如 0304-心血管内科）
     */
    private String subjectCode;
    /**
     * 归属科室ID（附属单元挂到主科室，如血液净化中心归肾内科、发热门诊归感染性疾病科）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long belongDeptId;
    /**
     * 科室类型（1-门诊科室 2-医技科室 3-药房 4-住院科室 5-其他），多个类型逗号分隔
     */
    private String deptType;

    /**
     * 已开通专科模块编码（逗号分隔，空-未开通任何专科工作台）</br>
     * 与 sys_menu.module_code 取交集决定专科菜单与权限码可见性，见 SysMenuMapper.DEPT_MODULE_COND
     */
    private String moduleScope;

    /**
     * 节点类型（1-管理片区 2-临床科室 3-医技科室 4-药剂科室 5-行政后勤 6-医疗辅助 7-其他）
     * <p>与 deptType（服务范围）正交：片区只做组织归集与审核权落点，不能当排班单元或收治科室。
     */
    private String nodeType;

    /**
     * 父科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /**
     * 排序号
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
     * 科室位置
     */
    private String location;

    /**
     * 科室负责人（sys_employee.id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptLeaderId;

    /**
     * 门诊排班审核人（sys_employee.id），审本科室门诊排班；与行政负责人解耦
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long outpatientAuditorId;

    /**
     * 护理排班审核人（sys_employee.id），审本科室护理排班；与行政负责人解耦
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nursingAuditorId;

    /**
     * 全院岗位排班审核人（sys_employee.id），审本科室全院岗位排班；与行政负责人解耦
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long scheduleAuditorId;

    /**
     * 是否开诊（0-否 1-是）
     */
    private Integer isOpen;

    /**
     * 状态（0-停用 1-启用）
     */
    private Integer status;

    @TableField(exist = false)
    private List<SysDepartment> children;
}
