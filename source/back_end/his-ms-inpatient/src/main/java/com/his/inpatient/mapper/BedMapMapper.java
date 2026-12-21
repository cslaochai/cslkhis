package com.his.inpatient.mapper;

import com.his.inpatient.vo.BedMapVO;
import com.his.inpatient.vo.BedScopeCountVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 病区床位图聚合 Mapper（列名已按 information_schema 逐表核对）。
 *
 * <p>卡片查询里的四类「按入院取值」原先是相关子查询：一张占床卡各触发 1 次（实测 1000+ 张占床 =
 * 1000 多次单行查询）；现在改成按入院先聚合/取首行的派生表，一次扫表后整体 LEFT JOIN，
 * 取值口径与原子查询逐条对齐（护理等级取最新非空、主手术取主优先/日期最新、术后天数取最新主手术、
 * 危重取首页第一条、在途医嘱按入院计数）。
 */
@Mapper
public interface BedMapMapper {

    /**
     * 床位占用者：优先患者ID与床位一致的那条在院记录，其次最近入院的一条
     */
    String OCCUPANT_JOIN = "LEFT JOIN biz_admission a ON a.admission_id = ("
            + "SELECT a2.admission_id FROM biz_admission a2 "
            + "WHERE a2.bed_id = b.bed_id AND a2.del_flag = 0 AND a2.admit_status = 1 "
            + "ORDER BY (a2.patient_id = b.patient_id) DESC, a2.admit_time DESC, a2.admission_id DESC LIMIT 1) ";

    /**
     * 在途预留派生表：<b>一床最多一行</b>。
     *
     * <p>为什么先 GROUP BY bed_id 取 MAX(id) 再回表：一张床历史上可能有多条调配单
     * （预留→释放→再预留），直接 LEFT JOIN 床位调配台账会让一张床渲染出多张卡，
     * 与「一床一行」的前提冲突。取最新那条在途预留（alloc_status=1）即可，
     * 已释放/已转入院/已作废的都不算在途。
     */
    String RESERVE_JOIN = "LEFT JOIN ("
            + "SELECT al.* FROM biz_bed_allocate al "
            + "JOIN (SELECT bed_id, MAX(id) AS mid FROM biz_bed_allocate "
            + "      WHERE del_flag = 0 AND alloc_status = 1 GROUP BY bed_id) m ON m.mid = al.id"
            + ") r ON r.bed_id = b.bed_id AND r.del_flag = 0 ";

    /**
     * 护理等级：每个入院取最新一条非空护理文书（护士实测值），缺则回落 {@code biz_admission.nursing_level}。
     */
    String NURSING_LEVEL_JOIN = "LEFT JOIN (SELECT admission_id, nursing_level FROM ("
            + "SELECT admission_id, nursing_level, ROW_NUMBER() OVER (PARTITION BY admission_id "
            + "ORDER BY measure_time DESC, id DESC) rn FROM biz_nursing_record "
            + "WHERE del_flag = 0 AND nursing_level IS NOT NULL) nr1 WHERE rn = 1) nr "
            + "ON nr.admission_id = a.admission_id ";

    /**
     * 主手术名：每个入院取「主手术优先、手术日期最新」的那条手术记录。
     */
    String MAIN_OPERATION_JOIN = "LEFT JOIN (SELECT admission_id, operation_name FROM ("
            + "SELECT admission_id, operation_name, ROW_NUMBER() OVER (PARTITION BY admission_id "
            + "ORDER BY (is_main = 1) DESC, operation_date DESC) rn FROM biz_inpatient_operation "
            + "WHERE del_flag = 0) opn1 WHERE rn = 1) opn ON opn.admission_id = a.admission_id ";

    /**
     * 术后天数：每个入院取最新的「主手术且有手术日期」那条，DATEDIFF 到当天。
     */
    String POST_OP_DAYS_JOIN = "LEFT JOIN (SELECT admission_id, "
            + "DATEDIFF(CURDATE(), DATE(operation_date)) AS postOpDays FROM ("
            + "SELECT admission_id, operation_date, ROW_NUMBER() OVER (PARTITION BY admission_id "
            + "ORDER BY operation_date DESC) rn FROM biz_inpatient_operation "
            + "WHERE del_flag = 0 AND is_main = 1 AND operation_date IS NOT NULL) opp1 WHERE rn = 1) opp "
            + "ON opp.admission_id = a.admission_id ";

    /**
     * 危重标识：每个入院按 id 第一条病案首页的 is_critical（与原子查询 ORDER BY id LIMIT 1 同口径）。
     */
    String SUMMARY_CRITICAL_JOIN = "LEFT JOIN (SELECT admission_id, "
            + "CASE WHEN is_critical = 1 THEN 1 ELSE 0 END AS critical FROM ("
            + "SELECT admission_id, is_critical, ROW_NUMBER() OVER (PARTITION BY admission_id ORDER BY id) rn "
            + "FROM biz_inpatient_summary WHERE del_flag = 0) cs1 WHERE rn = 1) cs "
            + "ON cs.admission_id = a.admission_id ";

    /**
     * 在途医嘱条数（2-已校对 3-执行中）：按入院一次聚合，替代每床一次 COUNT。
     */
    String ACTIVE_ORDER_JOIN = "LEFT JOIN (SELECT admission_id, COUNT(*) AS activeOrderCount "
            + "FROM biz_inpatient_order WHERE del_flag = 0 AND order_status IN (2, 3) "
            + "GROUP BY admission_id) oc ON oc.admission_id = a.admission_id ";

    /**
     * 床位图卡片。
     *
     * <p>护理等级取两级事实：护理文书最新一条非空 nursing_level 优先（护士实测值），
     * 其次回落 {@code biz_admission.nursing_level}（入院登记时的兜底等级）。
     * 只读文书会让「有住院等级、没写文书」的床位全部渲染成「未评估」——
     * 2026-12 实测 335 张占床卡 100% 未评估，其中 214 条入院记录本来就有等级。
     */
    @Select("""
            <script>
            SELECT b.bed_id     AS bedId,
                   b.bed_no     AS bedNo,
                   b.bed_type   AS bedType,
                   b.bed_status AS bedStatus,
                   b.ward_id    AS wardId,
                   IFNULL(w.ward_name, '') AS wardName,
                   b.dept_id    AS deptId,
                   IFNULL(d.dept_name, '') AS deptName,
                   b.remark     AS remark,
                   r.wait_id      AS reservedWaitId,
                   IFNULL(bw.wait_no, '') AS reservedWaitNo,
                   r.patient_id   AS reservedPatientId,
                   IFNULL(r.patient_name, '') AS reservedPatientName,
                   bw.priority    AS reservedPriority,
                   r.allocate_no  AS allocateNo,
                   r.alloc_type   AS allocType,
                   CASE WHEN r.use_dept_id IS NOT NULL AND r.own_dept_id IS NOT NULL
                             AND r.use_dept_id &lt;&gt; r.own_dept_id THEN 1 ELSE 0 END AS crossDept,
                   DATE_FORMAT(r.operate_time, '%Y-%m-%d %H:%i') AS reserveTime,
                   a.admission_id AS admissionId,
                   a.patient_id   AS patientId,
                   IFNULL(p.patient_name, '') AS patientName,
                   p.gender     AS gender,
                   p.age        AS age,
                   a.admit_doctor_id AS doctorId,
                   IFNULL(e.emp_name, '') AS doctorName,
                   DATE_FORMAT(a.admit_time, '%Y-%m-%d %H:%i') AS admitTime,
                   CASE WHEN a.admit_time IS NULL THEN NULL
                        ELSE GREATEST(TIMESTAMPDIFF(DAY, DATE(a.admit_time), CURDATE()), 0) END AS admitDays,
                   CASE WHEN a.admit_time IS NOT NULL AND DATE(a.admit_time) = CURDATE() THEN 1 ELSE 0 END AS newToday,
                   COALESCE(nr.nursing_level, a.nursing_level) AS nursingLevel,
                   opn.operation_name AS mainOperationName,
                   opp.postOpDays     AS postOpDays,
                   cs.critical        AS critical,
                   IFNULL(p.allergy_history, '') AS allergyHistory,
                   IFNULL(oc.activeOrderCount, 0) AS activeOrderCount
            FROM sys_bed b
                     LEFT JOIN sys_ward w ON w.ward_id = b.ward_id
                     LEFT JOIN sys_department d ON d.id = b.dept_id AND d.del_flag = 0
            """ + OCCUPANT_JOIN + """
                     LEFT JOIN biz_patient p ON p.id = a.patient_id AND p.del_flag = 0
                     LEFT JOIN sys_employee e ON e.id = a.admit_doctor_id AND e.del_flag = 0
            """ + RESERVE_JOIN + """
                     LEFT JOIN biz_bed_wait bw ON bw.id = r.wait_id AND bw.del_flag = 0
            """ + NURSING_LEVEL_JOIN + MAIN_OPERATION_JOIN + POST_OP_DAYS_JOIN
            + SUMMARY_CRITICAL_JOIN + ACTIVE_ORDER_JOIN + """
            WHERE b.del_flag = 0
              <if test="deptIds != null and deptIds.size() > 0">
                AND b.dept_id IN
                <foreach collection="deptIds" item="did" open="(" separator="," close=")">#{did}</foreach>
              </if>
              AND (#{wardId} IS NULL OR b.ward_id = #{wardId})
            ORDER BY b.ward_id, LENGTH(b.bed_no), b.bed_no
            </script>
            """)
    List<BedMapVO.BedCard> selectBedCards(@Param("deptIds") Collection<Long> deptIds, @Param("wardId") Long wardId);

    /**
     * 科室 / 病区下拉的唯一数据源：一次分组扫 sys_bed，按「科室 × 病区」出床位数。
     *
     * <p>原来科室下拉与病区下拉各打一条全表聚合（两条 SQL 扫同一张 sys_bed），
     * 现在一条出全部组合，两个下发选项由服务层折叠（科室合计 = 本科室各病区之和）。
     * 顺序按 dept_name、ward_name 给出，折叠时保持首次出现顺序即与两条独立查询的排序一致。
     */
    @Select("""
            SELECT b.dept_id AS deptId,
                   IFNULL(d.dept_name, CONCAT('科室#', b.dept_id)) AS deptName,
                   b.ward_id AS wardId,
                   IFNULL(w.ward_name, CONCAT('病区#', b.ward_id)) AS wardName,
                   COUNT(b.bed_id) AS total,
                   IFNULL(SUM(CASE WHEN b.bed_status = 2 THEN 1 ELSE 0 END), 0) AS occupied,
                   IFNULL(SUM(CASE WHEN b.bed_status = 3 THEN 1 ELSE 0 END), 0) AS reserved
            FROM sys_bed b
                     LEFT JOIN sys_department d ON d.id = b.dept_id AND d.del_flag = 0
                     LEFT JOIN sys_ward w ON w.ward_id = b.ward_id
            WHERE b.del_flag = 0
            GROUP BY b.dept_id, d.dept_name, b.ward_id, w.ward_name
            ORDER BY deptName, wardName
            """)
    List<BedScopeCountVO> selectBedScopeCounts();

    /**
     * 病区归属（校验传入 wardId 是否落在已收口的科室内，防止跨科窥探）
     */
    @Select("SELECT ward_id AS wardId, ward_name AS wardName, dept_id AS deptId "
            + "FROM sys_ward WHERE ward_id = #{wardId}")
    BedMapVO.WardOption selectWardOwner(@Param("wardId") Long wardId);
}
