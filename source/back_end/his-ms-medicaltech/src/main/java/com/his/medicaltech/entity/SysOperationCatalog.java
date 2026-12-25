package com.his.medicaltech.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 手术分级管理目录（术式级主数据）。
 *
 * <p>依据《医疗机构手术分级管理办法》（国卫医政发〔2022〕18 号）第十三、二十条：
 * 本院手术分级管理目录，一、二级由本机构制定，三、四级须报卫健备案并公示，并按季度动态调整。
 *
 * <p>这张表是「逐项授权」的授予对象来源：技术授权台账的 item_scope 只能填本表里的编码，
 * 手术申请单的级别也以本表为准，两条链路都指向同一份目录，才不会出现
 * 「申请单写二级、目录是四级」这种降级开单。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_operation_catalog")
public class SysOperationCatalog extends BaseEntity {

    /**
     * 术式编码（ICD-9-CM-3 或院内码，全院唯一）
     */
    private String itemCode;

    /**
     * 术式名称
     */
    private String itemName;

    /**
     * 手术级别（1-一级 2-二级 3-三级 4-四级）
     */
    private Integer operationLevel;

    /**
     * 主责科室ID（目录归属，用于统计与展示；空=全院通用术式）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 主责科室名称（快照）
     */
    private String deptName;

    /**
     * 可开展科室ID列表（逗号分隔；空=全院通用）。开单科室不在此列即视为未备案该术式
     */
    private String deptScope;

    /**
     * 是否限制类技术（1-是；一律按四级管理并须逐例备案）
     */
    private Integer isLimitedTech;

    /**
     * 卫健备案状态（0-未备案 1-已备案）
     */
    private Integer filingStatus;

    /**
     * 院内公示状态（0-未公示 1-已公示）
     */
    private Integer publishStatus;

    /**
     * 目录调整批次（如 2026Q4）
     */
    private String adjustRound;

    /**
     * 状态（1-启用 0-停用；停用后不许开单、不再纳入新授权）
     */
    private Integer status;

    /**
     * 默认器械包编码（逗号分隔，对 CSSD 包模板 template_code；空=该术式不改用固定包）
     *
     * <p>排台定版时按本字段带出器械包需求单，常规手术不设审批，靠这一处配置运转。
     * 配错的后果是台上缺器械，所以维护入口只在医务科目录页，供应室与手术室只读。
     */
    private String packTemplateIds;

    /**
     * 逻辑删除标志（0-正常 1-删除）
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
