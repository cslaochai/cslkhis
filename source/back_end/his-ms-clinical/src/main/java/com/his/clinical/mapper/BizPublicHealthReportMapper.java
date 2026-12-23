package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.clinical.entity.BizPublicHealthReport;
import com.his.clinical.vo.PublicHealthCandidateVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 公卫上报Mapper
 */
@Mapper
public interface BizPublicHealthReportMapper extends BaseMapper<BizPublicHealthReport> {

    /**
     * 慢病应报候选：门诊病历里诊断编码命中慢病口径、且还没建过上报行的那一条。
     * <p>
     * 已报判据与传染病「应报未报」同口径——按 record_id 关联上报行；软删的上报行不算已报，
     * 否则清掉一条上报就再也发现不了这个患者。
     * 只取已提交/已归档病历（1 草稿、4 作废的诊断不作数）。
     */
    @Select("""
            SELECT r.id AS recordId, r.record_no AS recordNo, r.patient_id AS patientId,
                   r.patient_no AS patientNo, r.patient_name AS patientName, r.gender AS gender,
                   r.age AS age, r.visit_date AS visitDate, r.dept_id AS deptId, r.dept_name AS deptName,
                   r.doctor_name AS doctorName, r.diagnosis AS diagnosis, r.diagnosis_code AS diagnosisCode
              FROM biz_medical_record r
             WHERE r.del_flag = 0
               AND r.record_status IN (2, 3)
               AND r.diagnosis_code REGEXP #{regex}
               AND NOT EXISTS (SELECT 1 FROM biz_public_health_report ph
                                WHERE ph.record_id = r.id AND ph.del_flag = 0)
               AND (#{keyword} IS NULL OR #{keyword} = ''
                    OR r.patient_name LIKE CONCAT('%', #{keyword}, '%')
                    OR r.patient_no LIKE CONCAT('%', #{keyword}, '%')
                    OR r.diagnosis LIKE CONCAT('%', #{keyword}, '%'))
             ORDER BY r.visit_date DESC, r.id DESC
            """)
    IPage<PublicHealthCandidateVO> selectCandidatePage(IPage<PublicHealthCandidateVO> page,
                                                       @Param("regex") String regex,
                                                       @Param("keyword") String keyword);
}
