package com.his.spi.service;

import com.his.spi.vo.DischargeCriteriaBriefVO;

import java.util.List;

/**
 * 出院标准只读取数窄端口：宿主为住院域（biz_discharge_criteria / biz_discharge_assessment）。
 * <p>
 * 临床路径侧需要「这个病种出院标准是什么」与「这个患者还差哪几项」，但标准项的
 * 判定口径只在出院评估实现一处，路径页不得自算，故只开只读端口。
 */
public interface DischargeCriteriaFacadeService {

    /**
     * 按 ICD-10 编码（或逗号分隔的前缀串）取病种出院标准项，按 sort_no 升序。
     * <p>多个前缀同时命中时取最长前缀那组（J18.9 优先于 J18），与出院评估同一口径。
     *
     * @param icdCode ICD-10 编码或路径的 icd10_prefix（可逗号分隔）
     * @return 未匹配返回空列表，不返回 null
     */
    List<DischargeCriteriaBriefVO> listByIcd(String icdCode);

    /**
     * 按住院取该患者的出院标准项，并回填最近一张出院评估单的逐项结果。
     * <p>诊断优先取入院诊断码，缺失时退到诊断明细的主要诊断；仍未匹配返回空列表。
     * 未做过评估时 met 全为 null（页面显示「未评估」），不猜达标。
     *
     * @param admissionId 住院ID（可空，为空返回空列表）
     */
    List<DischargeCriteriaBriefVO> listByAdmission(Long admissionId);
}