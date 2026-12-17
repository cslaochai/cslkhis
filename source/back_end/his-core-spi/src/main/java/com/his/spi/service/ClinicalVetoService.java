package com.his.spi.service;

import com.his.spi.dto.ClinicalFactCheckDTO;
import com.his.spi.vo.ClinicalRuleHitVO;

import java.util.List;

/**
 * 临床规则否决端口：别的模块在自己节点上"要拦人之前"问一句。
 *
 * <p>两个入口的区别是数据在哪：
 * <ul>
 *   <li>{@link #inspectInpatientRecord} —— 数据就是一整份文书，交给病历质控引擎跑全量规则（C/F/L）；</li>
 *   <li>{@link #checkClinicalFacts} —— 数据散在调用方模块（出院单、手术申请单），调用方取好按 DTO 传进来，
 *       只跑与"人—诊断—用药"有关的逻辑性规则。</li>
 * </ul>
 *
 * <p>返回空列表 = 没有否决项，可以继续。实现方只返回已达到硬拦级别的条目；
 * 提示项不在这里返回（提示走质控单，不该挡人）。
 */
public interface ClinicalVetoService {

    /**
     * 住院文书提交/归档前的否决项检查。
     *
     * @param recordId 住院文书ID
     * @return 否决项清单；文书不存在或规则不适用时返回空列表
     */
    List<ClinicalRuleHitVO> inspectInpatientRecord(Long recordId);

    /**
     * 按调用方给出的临床要素跑逻辑性规则。
     *
     * @param facts 待校验事实（性别、年龄、诊断、过敏史、用药等）
     * @return 否决项清单
     */
    List<ClinicalRuleHitVO> checkClinicalFacts(ClinicalFactCheckDTO facts);

    /**
     * 只判「检查/检验项目—患者性别」这一条（住院医嘱开立的**事前**闸）。
     *
     * <p>开立医嘱的那一刻手上只有项目名与患者性别，诊断/过敏史/既往史都还没成形，
     * 跑全量判定只会让其余维度一律"无法判定"，白查一轮；所以单开一个窄入口。
     *
     * @param facts 至少要有 gender，items 为本次开立的检查/检验项目名
     * @return 命中的矛盾项；没有项目或性别未知时返回空列表
     */
    List<ClinicalRuleHitVO> checkExamItemGender(ClinicalFactCheckDTO facts);
}
