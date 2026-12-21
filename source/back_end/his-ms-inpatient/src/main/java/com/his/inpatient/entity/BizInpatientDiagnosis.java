package com.his.inpatient.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.baomidou.mybatisplus.annotation.TableLogic;


/**
 * 住院诊断明细（病案首页诊断明细）—— 病案首页的诊断侧
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_inpatient_diagnosis")
public class BizInpatientDiagnosis extends BaseEntity {
    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;



    /**
     * 入院ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /**
     * 序号（主要诊断固定为 1）
     */
    private Integer seqNo;

    /**
     * 诊断类型（1-主要诊断 2-其他诊断）
     */
    private Integer diagType;

    /**
     * ICD-10 编码
     */
    private String icdCode;

    /**
     * 医保版贯标编码（上传医保用；为空表示尚未解析出对照，不得回退成 icdCode 上传）
     */
    private String ybCode;

    /**
     * 诊断名称（必须与病历书写一致）
     */
    private String icdName;

    /**
     * 入院病情（1-有 2-临床未确定 3-情况不明 4-无）
     */
    private Integer admitCondition;

    /**
     * 并发症合并症级别：NONE / CC / MCC
     */
    private String ccLevel;

    /**
     * 诊断依据（病历中的支持性描述）
     */
    private String diagnosisBasis;
}
