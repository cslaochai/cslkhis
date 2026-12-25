package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.clinical.dto.MyVisitQueryDTO;
import com.his.clinical.vo.MyVisitListVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 「我的就诊」查询：队列（当天本人）+ 病历 + 更正单 + 整改流转单四表拼一行。
 * 只读，不写任何表。
 */
@Mapper
public interface MyVisitMapper {

    /**
     * 当天本人接诊列表分页。
     * 病历/更正/整改各取最新一条，用相关子查询而不是再 JOIN 一层——一张挂号可能有多张病历（作废重开），
     * 直接 JOIN 会把同一患者排成多行。
     */
    @Select("""
            <script>
            SELECT q.id AS queueId, q.queue_no AS queueNo, q.queue_status AS queueStatus,
                   q.sequence_no AS sequenceNo,
                   q.patient_id AS patientId, q.patient_no AS patientNo, q.patient_name AS patientName,
                   q.regist_id AS registId, q.visit_date AS visitDate,
                   q.dept_name AS deptName, q.regist_type AS registType,
                   q.start_time AS startTime, q.end_time AS endTime,
                   r.id AS recordId, r.record_no AS recordNo, r.record_status AS recordStatus,
                   r.sign_status AS signStatus, r.gender AS gender, r.age AS age,
                   r.diagnosis_name AS diagnosisName,
                   (SELECT COUNT(*) FROM biz_treatment_apply t
                     WHERE t.regist_id = q.regist_id AND t.apply_status != 2) AS treatmentCount,
                   (SELECT COUNT(*) FROM biz_prescription p
                     WHERE p.record_id = r.id AND p.del_flag = 0 AND p.prescription_status != 5) AS prescriptionCount,
                   c.id AS correctionId, c.status AS correctionStatus,
                   f.return_deadline AS reworkDeadline, f.return_requirement AS reworkRequirement
            FROM biz_queue q
            LEFT JOIN biz_medical_record r ON r.id = (
                SELECT r2.id FROM biz_medical_record r2
                WHERE r2.regist_id = q.regist_id AND r2.del_flag = 0
                ORDER BY r2.id DESC LIMIT 1)
            LEFT JOIN biz_emr_correction_request c ON c.id = (
                SELECT c2.id FROM biz_emr_correction_request c2
                WHERE c2.record_id = r.id AND c2.del_flag = 0 AND c2.status IN (1, 2, 3)
                ORDER BY c2.id DESC LIMIT 1)
            LEFT JOIN biz_record_qc_flow f ON f.id = (
                SELECT f2.id FROM biz_record_qc_flow f2
                WHERE f2.record_id = r.id AND f2.del_flag = 0 AND f2.flow_status = 5
                ORDER BY f2.id DESC LIMIT 1)
            WHERE q.del_flag = 0
              AND q.doctor_id = #{query.doctorId}
              AND q.visit_date = #{query.visitDate}
              /* 退号(5)/失效(7) 不是接诊，默认不进「今日我接诊的病人」；需要看时用 queueStatus 显式筛 */
              AND (q.queue_status NOT IN (5, 7) OR q.queue_status = #{query.queueStatus})
              <if test="query.queueStatus != null">
                AND q.queue_status = #{query.queueStatus}
              </if>
              <if test="query.recordStatus != null">
                AND r.record_status = #{query.recordStatus}
              </if>
              <if test="query.onlyRework != null and query.onlyRework">
                AND r.record_status = 5
              </if>
              <if test="query.keyword != null and query.keyword != ''">
                AND (q.patient_name LIKE CONCAT('%', #{query.keyword}, '%')
                     OR q.patient_no LIKE CONCAT('%', #{query.keyword}, '%')
                     OR r.record_no LIKE CONCAT('%', #{query.keyword}, '%'))
              </if>
            ORDER BY q.sequence_no ASC, q.id ASC
            </script>
            """)
    IPage<MyVisitListVO> selectMyVisitPage(IPage<MyVisitListVO> page, @Param("query") MyVisitQueryDTO query);
}
