package com.his.pharmacy.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 临床科室发起器械包回收申请（护士站 → 供应室）。
 *
 * <p>一次申请 = 一次真实送交：某台手术或某次处置用过的多只包，可以一次报上来，
 * 生成 applyGroupNo 相同的多只包（各自 0-待回收），供应室逐只回收确认核销。
 * 与 {@code CssdDTO.Receive} 的区别：Receive 是供应室坐台直收（直接落 1-已回收，
 * source_type=0，用于备用包周转/临时加包/外来器械等没有临床申请的场景）。
 */
@Data
public class CssdPackApplyDTO implements Serializable {

    /** 本次送交的器械包（至少一只） */
    @NotEmpty(message = "至少选一只器械包")
    @Valid
    private List<CssdApplyPackItemDTO> packs;

    /** 来源单据类型（1-手术申请；空=常规回收，不挂来源单据） */
    @AllowedValues(values = {"1"}, message = "来源单据类型取值不合法")
    private Integer sourceType;

    /** 来源单据ID（手术申请单ID） */
    private Long sourceId;

    /** 来源单据号快照（手术申请单号） */
    private String sourceNo;

    /** 来源摘要快照（患者姓名 + 手术名称） */
    private String sourceDesc;

    /** 送交科室ID（不填取当前岗位科室） */
    private Long deptId;

    /** 科室名称快照 */
    private String deptName;

    /** 交接备注（器械数量、污染情况、缺损等） */
    private String remark;
}
