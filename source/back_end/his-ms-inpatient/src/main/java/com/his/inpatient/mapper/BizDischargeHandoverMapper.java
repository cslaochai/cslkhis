package com.his.inpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.inpatient.dto.DischargeHandoverPageQueryDTO;
import com.his.inpatient.entity.BizDischargeHandover;
import com.his.inpatient.vo.DischargeDocSnapshotVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 出院交接单 Mapper。
 */
@Mapper
public interface BizDischargeHandoverMapper extends BaseMapper<BizDischargeHandover> {

    /**
     * 开证/交接共用的住院快照（列名已对 information_schema 核对）
     */
    @Select("""
            SELECT a.admission_id AS admissionId, a.admission_no AS admissionNo,
                   a.patient_id AS patientId, p.patient_no AS patientNo, p.patient_name AS patientName,
                   p.gender AS gender, p.age AS age,
                   a.admit_diagnosis_code AS diagnosisCode, a.admit_diagnosis_name AS diagnosisName,
                   a.dept_id AS deptId, d.dept_name AS deptName,
                   b.bed_no AS bedNo, w.ward_name AS wardName,
                   dc.discharge_time AS dischargeTime
            FROM biz_admission a
            LEFT JOIN biz_patient p ON p.id = a.patient_id AND p.del_flag = 0
            LEFT JOIN sys_department d ON d.id = a.dept_id
            LEFT JOIN sys_bed b ON b.bed_id = a.bed_id
            LEFT JOIN sys_ward w ON w.ward_id = b.ward_id
            LEFT JOIN biz_discharge dc ON dc.admission_id = a.admission_id AND dc.del_flag = 0
            WHERE a.admission_id = #{admissionId} AND a.del_flag = 0
            """)
    DischargeDocSnapshotVO selectAdmissionSnapshot(@Param("admissionId") Long admissionId);

    /**
     * 入院归属科室ID（数据权限判权用）
     */
    @Select("SELECT dept_id FROM biz_admission WHERE admission_id = #{admissionId} AND del_flag = 0")
    Long selectAdmissionDeptId(@Param("admissionId") Long admissionId);

    /**
     * 分页（按入院/患者/交接状态筛；科室数据权限经 biz_admission.dept_id 收口）
     */
    @Select("""
            <script>
            SELECT h.* FROM biz_discharge_handover h
                     LEFT JOIN biz_admission a ON a.admission_id = h.admission_id AND a.del_flag = 0
            WHERE h.del_flag = 0
              <if test="q.admissionId != null"> AND h.admission_id = #{q.admissionId}</if>
              <if test="q.patientId != null"> AND h.patient_id = #{q.patientId}</if>
              <if test="q.handoverStatus != null"> AND h.handover_status = #{q.handoverStatus}</if>
              <if test="q.keyword != null and q.keyword != ''">
                AND (h.handover_no LIKE CONCAT('%', #{q.keyword}, '%')
                     OR h.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))
              </if>
              <if test="deptIds != null and deptIds.size() > 0">
                AND a.dept_id IN <foreach collection="deptIds" item="dd" open="(" separator="," close=")">#{dd}</foreach>
              </if>
            ORDER BY h.handover_time DESC, h.id DESC
            </script>
            """)
    IPage<BizDischargeHandover> selectScopedPage(IPage<BizDischargeHandover> page,
                                                 @Param("q") DischargeHandoverPageQueryDTO query,
                                                 @Param("deptIds") List<Long> deptIds);
}