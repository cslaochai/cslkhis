package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * ICD 医保贯标对照（临床码 ↔ 医保版贯标码）
 *
 * <p>与 {@code sys_icd10}/{@code sys_icd9cm3} 的关系：那两张表回答「有哪些码」，
 * 本表回答「这条临床码上传医保时该换成哪条码」。码表里两套口径混装且存在同义多码，
 * 顺序不能颠倒 —— 先有对照，才谈得上自动换码。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_icd_mapping")
public class SysIcdMapping extends BaseEntity {

    /**
     * 码类别（1-诊断 2-手术操作）
     */
    private Integer srcKind;
    /**
     * 临床码/院内码（医生在病历、首页、手术申请单上选的那一条）
     */
    private String srcCode;
    /**
     * 临床码名称（快照，码表改名后用于识别原义）
     */
    private String srcName;
    /**
     * 医保版贯标码（报盘上传用）
     */
    private String ybCode;
    /**
     * 医保码名称（快照）
     */
    private String ybName;
    /**
     * 对照关系（1-一对一 2-一对多 3-无对应码）
     */
    private Integer relation;
    /**
     * 确认标志（0-候选待核 1-已核对）
     */
    private Integer verified;
    /**
     * 核对人
     */
    private String verifier;
    /**
     * 核对时间
     */
    private java.time.LocalDateTime verifyTime;
    /**
     * 备注
     */
    private String remark;

    /**
     * 逻辑删除标志（0 未删除 1 已删除）
     */
    @TableLogic
    private Integer delFlag;
}
