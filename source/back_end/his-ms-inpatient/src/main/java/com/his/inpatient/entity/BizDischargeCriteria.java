package com.his.inpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 出院标准项字典：按病种/临床路径配置「达到什么条件可以出院」。
 * <p>
 * 判定口径在 HIS：规则引擎按 item_type + threshold_json 取数计算，医生在评估单上确认并签名。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_discharge_criteria")
public class BizDischargeCriteria extends BaseEntity {

    /** 标准项编码（病种内唯一，如 PNEU_TEMP_3D） */
    private String criteriaCode;

    /** 标准项名称 */
    private String criteriaName;

    /** 病种编码（对应 sys_single_disease.disease_code） */
    private String diseaseCode;

    /** 纳入 ICD-10 前缀，逗号分隔 */
    private String icd10Prefix;

    /** 关联临床路径编码，空=按病种生效 */
    private String pathwayCode;

    /** 类型：1-体温 2-疗程 3-给药途径 4-管路 5-检验影像 6-评分 7-人工勾选 */
    private Integer itemType;

    /** 阈值与数据源 JSON */
    private String thresholdJson;

    /** 是否必需项（0-否 1-是） */
    private Integer isRequired;

    /** 适用科室ID，逗号分隔，空=全院 */
    private String deptScope;

    /** 标准版本 */
    private String version;

    /** 状态（0-停用 1-启用） */
    private Integer status;

    /** 同一病种内顺序 */
    private Integer sortNo;

    @TableLogic
    private Integer delFlag;

    private String remark;
}
