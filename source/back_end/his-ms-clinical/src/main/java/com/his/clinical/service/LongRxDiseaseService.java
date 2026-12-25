package com.his.clinical.service;

import com.his.clinical.entity.SysLongRxDisease;
import com.his.clinical.vo.LongRxDiseaseVO;

import java.util.List;

/**
 * 长期处方适用病种目录（湘卫医发〔2024〕1 号附件 98 种）。
 *
 * <p>目录是政策附件，医院侧只做「启用/停用」和 ICD 对照复核，不自行增删病种；
 * 因此没有新增/删除接口，只有查询与匹配。
 */
public interface LongRxDiseaseService {

    /**
     * 启用的病种（建档下拉用，按序号升序）。
     */
    List<LongRxDiseaseVO> selectList();

    /**
     * 全量目录（含停用，目录查阅抽屉用）。
     */
    List<LongRxDiseaseVO> catalog();

    /**
     * 档案病种 → 目录行：先按 ICD 对照命中，再按病种名互含兜底。
     * 命不中说明该病种不在省目录内（或已停用），调用方据此拒开长处方。
     */
    SysLongRxDisease matchRecord(String diseaseCode, String diseaseName);

    /**
     * 诊断 → 目录行：用于判断「本次诊断是否属于我省长期处方适用病种」。
     */
    SysLongRxDisease matchDiagnosis(String icdCode, String diagnosisText);

    /**
     * 目录行的主码：icd_codes 首码（区间取起点）；无对照给内部码 LRXnn。
     * 建档与处方快照统一存这个值，保证「档案病种 → 目录行」能反向命中。
     */
    String primaryCodeOf(SysLongRxDisease row);
}
