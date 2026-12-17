package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.clinical.entity.BizPathwayNoEnroll;
import com.his.clinical.vo.PathwayNoEnrollVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 临床路径不入径登记 Mapper。
 */
@Mapper
public interface BizPathwayNoEnrollMapper extends BaseMapper<BizPathwayNoEnroll> {

    @Select("""
            <script>
            SELECT n.id, n.admission_id AS admissionId, a.admission_no AS admissionNo,
                   n.patient_id AS patientId, n.patient_no AS patientNo, n.patient_name AS patientName,
                   n.dept_id AS deptId, n.dept_name AS deptName, n.diagnosis,
                   n.reason_type AS reasonType, n.reason,
                   n.recorder_name AS recorderName, n.record_time AS recordTime
              FROM biz_pathway_noenroll n
              LEFT JOIN biz_admission a ON a.admission_id = n.admission_id
             WHERE n.del_flag = 0
               <if test="deptId != null"> AND n.dept_id = #{deptId}</if>
               <if test="reasonType != null"> AND n.reason_type = #{reasonType}</if>
               <if test="keyword != null and keyword != ''">
                 AND (n.patient_name LIKE CONCAT('%', #{keyword}, '%')
                   OR n.patient_no LIKE CONCAT('%', #{keyword}, '%')
                   OR a.admission_no LIKE CONCAT('%', #{keyword}, '%'))
               </if>
             ORDER BY n.record_time DESC, n.id DESC
            </script>
            """)
    List<PathwayNoEnrollVO> selectNoEnrollPage(IPage<PathwayNoEnrollVO> page,
                                               @Param("deptId") Long deptId,
                                               @Param("reasonType") Integer reasonType,
                                               @Param("keyword") String keyword);

    /**
     * 该次住院的最新一条不入径登记（同一住院重复登记会更新原记录，正常至多一条）
     */
    @Select("SELECT * FROM biz_pathway_noenroll WHERE del_flag = 0 AND admission_id = #{admissionId} ORDER BY id DESC LIMIT 1")
    BizPathwayNoEnroll selectByAdmission(@Param("admissionId") Long admissionId);

    /**
     * 不入径登记总数（分析卡片用）
     */
    @Select("SELECT COUNT(*) FROM biz_pathway_noenroll WHERE del_flag = 0")
    long countAll();
}