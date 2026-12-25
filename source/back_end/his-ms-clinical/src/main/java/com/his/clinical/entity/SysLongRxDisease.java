package com.his.clinical.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 长期处方适用慢性病病种目录（湘卫医发〔2024〕1 号附件，98 种）。
 *
 * <p>与字典 {@code his_chronic_disease}（国家基本公卫监测病种 17 条）是两套口径：
 * 前者是「能不能开长期处方」的政策范围，后者是「公卫要不要上报随访」的管理范围，
 * 一个病种可能只在其中一套里。长处方开方校验只认本表。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_long_rx_disease")
public class SysLongRxDisease extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 序号（省目录 1-98） */
    private Integer seqNo;

    /** 系统分类（呼吸系统/循环系统/…/其他） */
    private String systemName;

    /** 病种名称 */
    private String diseaseName;

    /**
     * ICD-10 对照码（逗号分隔，元素为单码 I10 或同字母区间 I20-I25）。
     * 空值表示该病种暂无可靠对照，只按病种名匹配。
     */
    private String icdCodes;

    /** 状态（1-启用 0-停用） */
    private Integer enabled;

    /** 备注 */
    private String remark;
}
