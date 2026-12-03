package com.his.inpatient.service;

import com.his.inpatient.dto.DischargeAssessmentSaveDTO;
import com.his.inpatient.entity.BizDischargeAssessment;
import com.his.inpatient.vo.DischargeCriteriaItemVO;
import com.his.inpatient.vo.DischargeDraftVO;

import java.util.List;

/**
 * 出院评估：标准项模板、草稿预判、签名保存、上级复签。
 */
public interface DischargeAssessmentService {

    /** 按主要诊断取标准项模板（未填数，met 为空） */
    List<DischargeCriteriaItemVO> criteria(Long admissionId);

    /** 按当前数据算达标项，产出草稿（不落库） */
    DischargeDraftVO draft(Long admissionId);

    /** 保存并签名，返回评估单ID */
    Long save(DischargeAssessmentSaveDTO dto);

    /** 最近一张评估单（含草稿） */
    BizDischargeAssessment latest(Long admissionId);

    /** 最近一张已签且未作废的评估单，供出院门闩使用 */
    BizDischargeAssessment latestSigned(Long admissionId);

    /** 上级医师复签：结论 3 转 1 或 2（复签人取当前登录用户） */
    void seniorReview(Long id, Integer conclusion);
}
