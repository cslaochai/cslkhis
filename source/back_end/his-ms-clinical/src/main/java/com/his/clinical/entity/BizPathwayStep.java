package com.his.clinical.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import com.baomidou.mybatisplus.annotation.TableLogic;


/**
 * 临床路径步骤。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_pathway_step")
public class BizPathwayStep extends BaseEntity implements Serializable {
    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;



    /**
     * 模板ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long pathwayId;

    /**
     * 路径日（入院当天=1，封顶 total_days）
     */
    private Integer dayNo;

    /**
     * 项目类型:1-诊疗 2-用药 3-手术操作 4-护理 5-病情评估 6-宣教（字典 his_pathway_item_type）
     */
    private Integer itemType;

    /**
     * 项目名称
     */
    private String itemName;

    /**
     * 字典项目编码（治疗项目/药品，供医嘱变异比对；自由文本步骤为 NULL）
     */
    private String itemCode;

    /**
     * 路径要求/具体内容
     */
    private String content;

    /**
     * 同日内的顺序
     */
    private Integer sortNo;

    /**
     * 出院标准病种码（仅出院评估节点使用，指向 biz_discharge_criteria.disease_code；
     * 编辑页不提交该字段，保存时按「路径日|节点名」沿用旧值）
     */
    private String criteriaCode;
}
