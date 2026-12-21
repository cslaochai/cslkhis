package com.his.inpatient.mapper;

import com.his.inpatient.vo.DeptCountRowVO;
import com.his.inpatient.vo.VteEventCountVO;
import com.his.inpatient.vo.VteInHospitalStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * VTE 防控指标复算（全部裸 SQL）。
 */
@Mapper
public interface VteStatMapper {

    /**
     * 同期出院患者数（所有比率的分母）
     */
    @Select("""
            SELECT COUNT(*) FROM biz_admission a
             WHERE a.del_flag = 0
               AND a.discharge_time BETWEEN #{from} AND #{to}
               AND (#{deptId} IS NULL OR a.dept_id = #{deptId})
            """)
    long countDischarge(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("deptId") Long deptId);

    /**
     * 出院患者中做过 Caprini 评估（assess_type=4）的人数
     */
    @Select("""
            SELECT COUNT(*) FROM biz_admission a
             WHERE a.del_flag = 0
               AND a.discharge_time BETWEEN #{from} AND #{to}
               AND (#{deptId} IS NULL OR a.dept_id = #{deptId})
               AND EXISTS (SELECT 1 FROM biz_nursing_assessment x
                            WHERE x.del_flag = 0 AND x.assess_type = 4 AND x.admission_id = a.admission_id)
            """)
    long countAssessed(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("deptId") Long deptId);

    /**
     * 出院患者中最新一条 Caprini 评估为中高危（risk_level >= 2）的人数。
     */
    @Select("""
            SELECT COUNT(*) FROM biz_admission a
             WHERE a.del_flag = 0
               AND a.discharge_time BETWEEN #{from} AND #{to}
               AND (#{deptId} IS NULL OR a.dept_id = #{deptId})
               AND EXISTS (SELECT 1 FROM (
                        SELECT t.* FROM (
                          SELECT x.*, ROW_NUMBER() OVER (PARTITION BY x.admission_id
                                 ORDER BY x.assess_time DESC, x.id DESC) rn
                            FROM biz_nursing_assessment x
                           WHERE x.del_flag = 0 AND x.assess_type = 4
                        ) t WHERE t.rn = 1
                     ) la WHERE la.admission_id = a.admission_id AND la.risk_level >= 2)
            """)
    long countHighRisk(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("deptId") Long deptId);

    /**
     * 中高危患者中至少落实一条措施（execute_status=1）的人数 —— 落实率分子
     */
    @Select("""
            SELECT COUNT(*) FROM biz_admission a
             WHERE a.del_flag = 0
               AND a.discharge_time BETWEEN #{from} AND #{to}
               AND (#{deptId} IS NULL OR a.dept_id = #{deptId})
               AND EXISTS (SELECT 1 FROM (
                        SELECT t.* FROM (
                          SELECT x.*, ROW_NUMBER() OVER (PARTITION BY x.admission_id
                                 ORDER BY x.assess_time DESC, x.id DESC) rn
                            FROM biz_nursing_assessment x
                           WHERE x.del_flag = 0 AND x.assess_type = 4
                        ) t WHERE t.rn = 1
                     ) la WHERE la.admission_id = a.admission_id AND la.risk_level >= 2)
               AND EXISTS (SELECT 1 FROM biz_vte_prevent v
                            WHERE v.del_flag = 0 AND v.admission_id = a.admission_id AND v.execute_status = 1)
            """)
    long countPreventDone(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("deptId") Long deptId);

    /**
     * 院内新发 VTE 患者数（按人算，不是按例次：一人两次 DVT 只算一例）。
     * 只数 event_type IN (1,2) 且 onset_type=1 —— 入院带入(2) 与预防相关出血(3) 都不算。
     */
    @Select("""
            SELECT COUNT(*) FROM biz_admission a
             WHERE a.del_flag = 0
               AND a.discharge_time BETWEEN #{from} AND #{to}
               AND (#{deptId} IS NULL OR a.dept_id = #{deptId})
               AND EXISTS (SELECT 1 FROM biz_vte_event e
                            WHERE e.del_flag = 0 AND e.admission_id = a.admission_id
                              AND e.event_type IN (1, 2) AND e.onset_type = 1)
            """)
    long countVteEvent(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("deptId") Long deptId);

    /**
     * 预防相关出血患者数（提示性指标，不计入 VTE 发生率）
     */
    @Select("""
            SELECT COUNT(*) FROM biz_admission a
             WHERE a.del_flag = 0
               AND a.discharge_time BETWEEN #{from} AND #{to}
               AND (#{deptId} IS NULL OR a.dept_id = #{deptId})
               AND EXISTS (SELECT 1 FROM biz_vte_event e
                            WHERE e.del_flag = 0 AND e.admission_id = a.admission_id AND e.event_type = 3)
            """)
    long countBleed(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to, @Param("deptId") Long deptId);

    /**
     * 按科室生成快照时枚举有出院患者的科室
     */
    @Select("""
            SELECT a.dept_id AS dept_id, MAX(d.dept_name) AS dept_name, COUNT(*) AS patient_count
              FROM biz_admission a
              LEFT JOIN sys_department d ON d.id = a.dept_id
             WHERE a.del_flag = 0 AND a.discharge_time BETWEEN #{from} AND #{to}
               AND a.dept_id IS NOT NULL
             GROUP BY a.dept_id
             ORDER BY COUNT(*) DESC, a.dept_id
            """)
    List<DeptCountRowVO> selectDischargeDepts(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * 科室名（快照用；科室是 his-system 的表，裸 SQL 取，不建反向依赖）
     */
    @Select("SELECT dept_name FROM sys_department WHERE id = #{deptId} AND del_flag = 0")
    String selectDeptName(@Param("deptId") Long deptId);

    // 看板（在院视角："今天该干什么"；deptIds=科室数据权限收口集合，null 不限）

    /**
     * 在院视角四个数一次取回：在院人数 / 已评估 / 中高危 / 中高危未落实。
     *
     * <p>原来这四条各打一次 {@code biz_admission} 全表 + EXISTS 追护理评估表，
     * 合并后一次扫表、四个 CASE 分别计数；「最近一次评估」只算一次
     * （{@code ROW_NUMBER() OVER (PARTITION BY admission_id ORDER BY assess_time DESC, id DESC)}），
     * 中高危与未落实共用同一份 newest 派生表，不再各跑一遍窗口函数。
     */
    @Select("""
            <script>
            SELECT COUNT(*) AS inHospital,
                   COUNT(CASE WHEN EXISTS (SELECT 1 FROM biz_nursing_assessment x
                                            WHERE x.del_flag = 0 AND x.assess_type = 4
                                              AND x.admission_id = a.admission_id) THEN 1 END) AS assessed,
                   COUNT(CASE WHEN newest.risk_level &gt;= 2 THEN 1 END) AS highRisk,
                   COUNT(CASE WHEN newest.risk_level &gt;= 2
                                AND NOT EXISTS (SELECT 1 FROM biz_vte_prevent v
                                                 WHERE v.del_flag = 0 AND v.admission_id = a.admission_id
                                                   AND v.execute_status = 1) THEN 1 END) AS pending
              FROM biz_admission a
              LEFT JOIN (SELECT t.admission_id, t.risk_level FROM (
                            SELECT x.admission_id, x.risk_level,
                                   ROW_NUMBER() OVER (PARTITION BY x.admission_id
                                        ORDER BY x.assess_time DESC, x.id DESC) rn
                              FROM biz_nursing_assessment x
                             WHERE x.del_flag = 0 AND x.assess_type = 4
                         ) t WHERE t.rn = 1) newest
                     ON newest.admission_id = a.admission_id
             WHERE a.del_flag = 0 AND a.admit_status = 1
              <if test="deptIds != null"> AND a.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach></if>
            </script>
            """)
    VteInHospitalStatVO selectInHospitalCounts(@Param("deptIds") List<Long> deptIds);

    /**
     * 本月事件两个数一次取回：院内新发 VTE 人数 / 出血人数（按确诊日期归月，按患者去重）。
     */
    @Select("""
            <script>
            SELECT COUNT(DISTINCT CASE WHEN e.event_type IN (1, 2) AND e.onset_type = 1
                                  THEN e.admission_id END) AS vteCount,
                   COUNT(DISTINCT CASE WHEN e.event_type = 3
                                  THEN e.admission_id END) AS bleedCount
              FROM biz_vte_event e
             WHERE e.del_flag = 0 AND e.diagnose_date BETWEEN #{from} AND #{to}
              <if test="deptIds != null"> AND e.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach></if>
            </script>
            """)
    VteEventCountVO selectEventCounts(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                      @Param("deptIds") List<Long> deptIds);
}
