package com.his.operation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.operation.dto.OperationApplyPageQueryDTO;
import com.his.operation.entity.BizOperationApply;
import com.his.operation.vo.OperationApplyVO;
import com.his.operation.vo.OperationMyCaseVO;
import com.his.operation.vo.RoomUtilizationStatVO;
import com.his.spi.vo.EmployeeBriefVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 住院手术申请单 Mapper。
 */
@Mapper
public interface BizOperationApplyMapper extends BaseMapper<BizOperationApply> {

    /**
     * 列表/详情公共投影。
     *
     * <p>只 JOIN 主表**没有快照**的三样：患者号、入院在院状态、回写病历号。
     * 刻意不 JOIN 患者姓名/床号 —— 那些主表已经有快照列，两个同名列同时出现在
     * ResultSet 里，取到哪一个取决于驱动，属于会静默出错的那类写法。
     */
    String PROJECTION = """
            SELECT c.*,
                   p.patient_no,
                   a.admit_status,
                   r.record_no
            FROM biz_operation_apply c
                     LEFT JOIN biz_patient p ON p.id = c.patient_id AND p.del_flag = 0
                     LEFT JOIN biz_admission a ON a.admission_id = c.admission_id AND a.del_flag = 0
                     LEFT JOIN biz_inpatient_record r ON r.id = c.record_id AND r.del_flag = 0
            """;

    /**
     * 手术申请分页（手术室排台工作台 / 病区申请方工作台共用）
     */
    @Select("<script>\n" + PROJECTION + """
            WHERE c.del_flag = 0
              AND (#{q.admissionId} IS NULL OR c.admission_id = #{q.admissionId})
              AND (#{q.patientId} IS NULL OR c.patient_id = #{q.patientId})
              AND (#{q.applyDeptId} IS NULL OR c.apply_dept_id = #{q.applyDeptId})
              AND (#{q.surgeonId} IS NULL OR c.surgeon_id = #{q.surgeonId})
              AND (#{q.anesthetistId} IS NULL OR c.anesthetist_id = #{q.anesthetistId})
              AND (#{q.operationStatus} IS NULL OR c.operation_status = #{q.operationStatus})
              AND (#{q.unfinishedOnly} IS NULL OR #{q.unfinishedOnly} = 0
                   OR c.operation_status IN (0, 1, 2))
              AND (#{q.operationRoom} IS NULL OR #{q.operationRoom} = ''
                   OR c.operation_room = #{q.operationRoom})
              AND (#{q.plannedDateFrom} IS NULL OR c.planned_start_time >= #{q.plannedDateFrom})
              AND (#{q.plannedDateTo} IS NULL OR c.planned_start_time &lt; #{q.plannedDateTo})
              AND (#{q.keyword} IS NULL OR #{q.keyword} = ''
                   OR c.apply_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR c.admission_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR c.patient_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR p.patient_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR c.planned_operation_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR c.actual_operation_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR c.surgeon_name LIKE CONCAT('%', #{q.keyword}, '%'))
              <if test="deptIds != null">
                AND c.apply_dept_id IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
              </if>
              <!-- 手术室护士：只看指派给自己（巡回或洗手）的台，不看全院排期 -->
              <if test="nurseEmployeeId != null">
                AND (c.circulating_nurse_id = #{nurseEmployeeId} OR c.scrub_nurse_id = #{nurseEmployeeId})
              </if>
            ORDER BY FIELD(c.operation_status, 0, 1, 2, 3, 4),
                     c.planned_start_time IS NULL, c.planned_start_time ASC, c.id DESC
            </script>
            """)
    IPage<OperationApplyVO> selectApplyPage(IPage<OperationApplyVO> page,
                                            @Param("q") OperationApplyPageQueryDTO query,
                                            @Param("deptIds") List<Long> deptIds,
                                            @Param("nurseEmployeeId") Long nurseEmployeeId);

    /**
     * 手术申请详情
     */
    @Select(PROJECTION + " WHERE c.del_flag = 0 AND c.id = #{applyId}")
    OperationApplyVO selectApplyById(@Param("applyId") Long applyId);

    /**
     * 某次住院的全部手术申请（病案首页/病程里回看这条链用）
     */
    @Select(PROJECTION + """
             WHERE c.del_flag = 0 AND c.admission_id = #{admissionId}
             ORDER BY c.apply_time ASC, c.id ASC
            """)
    List<OperationApplyVO> selectByAdmission(@Param("admissionId") Long admissionId);


    /**
     * 未完成手术数（待排期 + 已排期 + 术前核对完成）：工作台角标用
     */
    @Select("""
            <script>
            SELECT COUNT(*) FROM biz_operation_apply
            WHERE del_flag = 0 AND operation_status IN (0, 1, 2)
              AND (#{admissionId} IS NULL OR admission_id = #{admissionId})
              <if test="deptIds != null">
                AND apply_dept_id IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
              </if>
            </script>
            """)
    long countUnfinished(@Param("admissionId") Long admissionId,
                         @Param("deptIds") List<Long> deptIds);

    /**
     * 取那条挡路"在途"同名申请：异常提示里要带单号和状态，调用方才知道是该去排台还是取消，
     * 而不是只收到一句"已有未完成申请"、回头还得自己去列表里翻。
     *
     * <p>口径是"同一住院 + 同一拟施术式，未完成（0 待排期 / 1 已排期 / 2 术前核对完成）只能有一条"，
     * 与"同住院+同会诊科室不允许并存两条未完成会诊"一致：同一台手术申请两次，四核对里就是"重复"。
     *
     * <p><b>excludeId 必传本条自己的 id（新建传 null）</b>：修改申请时若不排除自己，
     * 改备注/改麻醉方式这类不动术式的编辑会命中自己那条，被误判成"重复发起"——
     * 这和"只有待排期能改"的语义是矛盾的。
     */
    @Select("""
            SELECT * FROM biz_operation_apply
            WHERE del_flag = 0
              AND admission_id = #{admissionId}
              AND operation_status IN (0, 1, 2)
              AND planned_operation_name = #{operationName}
              AND (#{excludeId} IS NULL OR id <> #{excludeId})
            ORDER BY id ASC
            LIMIT 1
            """)
    BizOperationApply findUnfinishedSameName(@Param("admissionId") Long admissionId,
                                             @Param("operationName") String operationName,
                                             @Param("excludeId") Long excludeId);

    /**
     * 同一次住院是否已有"主要手术"申请（未取消的都算）。
     *
     * <p>首页主要手术只能 1 条，与"主要诊断必须且只能 1 条"同口径。
     *
     * @param excludeId 要排除的申请ID（修改/排台时排除自己），可传 null
     */
    @Select("""
            SELECT COUNT(*) FROM biz_operation_apply
            WHERE del_flag = 0
              AND admission_id = #{admissionId}
              AND is_main = 1
              AND operation_status <> 4
              AND (#{excludeId} IS NULL OR id <> #{excludeId})
            """)
    long countMainOperation(@Param("admissionId") Long admissionId,
                            @Param("excludeId") Long excludeId);

    /**
     * 排台冲突数：同一手术间、时间区间重叠、且处于在途/已完成状态的手术。
     *
     * <p>区间重叠的判定是新.start < 旧.end AND 新.end > 旧.start，
     * 端点相接（上一台 10:00 结束、下一台 10:00 开始）不算冲突 —— 这是事实上的正确口径。
     */
    @Select("""
            SELECT COUNT(*) FROM biz_operation_apply
            WHERE del_flag = 0
              AND operation_room = #{room}
              AND operation_status IN (1, 2, 3)
              AND planned_start_time IS NOT NULL
              AND planned_end_time IS NOT NULL
              AND planned_start_time < #{endTime}
              AND planned_end_time > #{startTime}
              AND (#{excludeId} IS NULL OR id <> #{excludeId})
            """)
    long countRoomConflict(@Param("room") String room,
                           @Param("startTime") LocalDateTime startTime,
                           @Param("endTime") LocalDateTime endTime,
                           @Param("excludeId") Long excludeId);

    /**
     * 与目标时段冲突的在途手术（仅用于把冲突讲清楚：拒绝时必须点出"和哪一台撞了"）。
     *
     * <p>只回必要几列，按计划开始时间升序 —— 让提示语能写成
     * "1号手术间 09:00~11:00 已有 SS202609190001（患者丙腹腔镜胆囊切除术）在此排台"。
     */
    @Select("""
            SELECT id, apply_no, patient_name, planned_operation_name,
                   planned_start_time, planned_end_time, operation_status
            FROM biz_operation_apply
            WHERE del_flag = 0
              AND operation_room = #{room}
              AND operation_status IN (1, 2, 3)
              AND planned_start_time IS NOT NULL
              AND planned_end_time IS NOT NULL
              AND planned_start_time < #{endTime}
              AND planned_end_time > #{startTime}
              AND (#{excludeId} IS NULL OR id <> #{excludeId})
            ORDER BY planned_start_time ASC
            """)
    List<BizOperationApply> selectRoomConflicts(@Param("room") String room,
                                                @Param("startTime") LocalDateTime startTime,
                                                @Param("endTime") LocalDateTime endTime,
                                                @Param("excludeId") Long excludeId);

    /**
     * 跨手术间人力冲突：同一人（主刀/麻醉/巡回/洗手护士/助手）在同一时段已排在其他手术间。
     *
     * <p>同一人同一时段分身两台，比同间冲突更隐蔽——不同手术间各自不撞，
     * 排台却同时占用了同一个人。主刀/麻醉/巡回/洗手四列直查；
     * 助手是逗号分隔的员工ID串，用「首尾补逗号 + LIKE %,id,%」精确比。
     * 不用 {@code FIND_IN_SET}：它把 CAST 出来的字符串与列比较会撞 collation
     * （utf8mb4_0900_ai_ci vs utf8mb4_unicode_ci，报 Illegal mix of collations）；
     * 也不能直接 LIKE '%id%'，89700111 会命中 897001113。
     *
     * <p>时间窗由调用方按「接台间隔」外扩后传入，本查询只负责把落在窗内的台次捞出来，
     * 重叠还是仅仅间隔不足由 service 侧分流，错误文案各自不同。
     */
    @Select("""
            SELECT id, apply_no, operation_room, patient_name, planned_operation_name,
                   planned_start_time, planned_end_time, operation_status,
                   surgeon_id, anesthetist_id, circulating_nurse_id, scrub_nurse_id, assistant_ids
            FROM biz_operation_apply
            WHERE del_flag = 0
              AND operation_status IN (1, 2, 3)
              AND planned_start_time IS NOT NULL
              AND planned_end_time IS NOT NULL
              AND planned_start_time < #{endTime}
              AND planned_end_time > #{startTime}
              AND (#{excludeId} IS NULL OR id <> #{excludeId})
              AND (surgeon_id = #{employeeId} OR anesthetist_id = #{employeeId}
                   OR circulating_nurse_id = #{employeeId} OR scrub_nurse_id = #{employeeId}
                   OR CONCAT(',', assistant_ids, ',') LIKE CONCAT('%,', #{employeeId}, ',%'))
            ORDER BY planned_start_time ASC
            """)
    List<BizOperationApply> selectPersonConflicts(@Param("employeeId") Long employeeId,
                                                  @Param("startTime") LocalDateTime startTime,
                                                  @Param("endTime") LocalDateTime endTime,
                                                  @Param("excludeId") Long excludeId);

    /**
     * 排台总表：某时段内已排台/核对完成/已完成的手术（矩阵列内的卡片）。
     *
     * <p>按计划开始时间升序 —— 总表就是手术室一天的日程，顺序即时间轴。
     */
    @Select("<script>\n" + PROJECTION + """
             WHERE c.del_flag = 0 AND c.operation_status IN (1, 2, 3)
               AND c.planned_start_time >= #{from} AND c.planned_start_time &lt; #{to}
               <if test="deptIds != null">
                 AND c.apply_dept_id IN
                 <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
               </if>
             ORDER BY c.planned_start_time ASC, c.id ASC
            </script>
            """)
    List<OperationApplyVO> selectScheduledBetween(@Param("from") LocalDateTime from,
                                                  @Param("to") LocalDateTime to,
                                                  @Param("deptIds") List<Long> deptIds);

    /**
     * 排台总表：待排期申请（矩阵底部「待排期」暂存区，拖进手术间列才算排台）
     *
     * <p>限制条数是接口自保：池子积压（造数遗留、科室连着几天不排台）时，
     * 全量塞进响应会让总表一次背几百条 VO，前端渲染直接卡住。
     * 排序固定「急诊在前、申请早的在前」，截断后留下的正是最该先排的那批；全量条数另由 countUnscheduled 给。
     */
    @Select("<script>\n" + PROJECTION + """
             WHERE c.del_flag = 0 AND c.operation_status = 0
               <if test="deptIds != null">
                 AND c.apply_dept_id IN
                 <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
               </if>
             ORDER BY c.is_emergency DESC, c.apply_time ASC, c.id ASC
             LIMIT #{limit}
            </script>
            """)
    List<OperationApplyVO> selectUnscheduled(@Param("deptIds") List<Long> deptIds,
                                             @Param("limit") int limit);

    /**
     * 待排期总条数（矩阵底部标题用，与 selectUnscheduled 同条件、不含 limit）
     */
    @Select("<script>\n" + """
             SELECT COUNT(*) FROM biz_operation_apply c
             WHERE c.del_flag = 0 AND c.operation_status = 0
               <if test="deptIds != null">
                 AND c.apply_dept_id IN
                 <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
               </if>
            </script>
            """)
    int countUnscheduled(@Param("deptIds") List<Long> deptIds);

    /**
     * 手术间利用率聚合：区间内按手术间 group by 的台数/急诊数/占用分钟。
     *
     * <p>占用分钟 = Σ(计划结束-计划开始)，跨天台不做截断（务实口径）；
     * 手术间名与主数据对不上的（手工输入值）进不了启用列，由 service 归入汇总差额，不丢。
     */
    @Select("""
            SELECT operation_room AS roomName,
                   COUNT(*) AS scheduledCount,
                   COALESCE(SUM(is_emergency = 1), 0) AS emergencyCount,
                   COALESCE(SUM(TIMESTAMPDIFF(MINUTE, planned_start_time, planned_end_time)), 0) AS occupiedMinutes
            FROM biz_operation_apply
            WHERE del_flag = 0
              AND operation_status IN (1, 2, 3)
              AND planned_start_time IS NOT NULL AND planned_end_time IS NOT NULL
              AND planned_start_time >= #{from} AND planned_start_time < #{to}
            GROUP BY operation_room
            """)
    List<RoomUtilizationStatVO> selectRoomUtilization(@Param("from") LocalDateTime from,
                                                      @Param("to") LocalDateTime to);

    /**
     * 已用过的手术间（下拉候选；取不到就返回空列表，由前端允许自由输入）
     */
    @Select("""
            SELECT DISTINCT operation_room FROM biz_operation_apply
            WHERE del_flag = 0 AND operation_room IS NOT NULL AND operation_room <> ''
            ORDER BY operation_room
            """)
    List<String> selectRoomList();

    /**
     * 某员工某天的全部台次：五类身份命中任一即算我的台。
     *
     * <p>助手是逗号分隔的多值列，用 FIND_IN_SET 精确匹配（不做 LIKE，避免 12 命中 123）。
     * 已取消（4）的单不是「要上的台」，不进我的台次。
     */
    @Select("""
            SELECT c.*
            FROM biz_operation_apply c
            WHERE c.del_flag = 0
              AND c.operation_status <> 4
              AND c.planned_start_time >= #{dayStart} AND c.planned_start_time < #{dayEnd}
              AND (c.surgeon_id = #{employeeId}
                   OR c.anesthetist_id = #{employeeId}
                   OR c.circulating_nurse_id = #{employeeId}
                   OR c.scrub_nurse_id = #{employeeId}
                   OR FIND_IN_SET(#{employeeId}, c.assistant_ids))
            ORDER BY c.planned_start_time ASC, c.id ASC
            """)
    List<OperationMyCaseVO> selectMyCases(@Param("employeeId") Long employeeId,
                                          @Param("dayStart") LocalDateTime dayStart,
                                          @Param("dayEnd") LocalDateTime dayEnd);

    /**
     * 某天全部已排台次（接台提示用）：service 按手术间分组后取相邻台，算「上一台谁交给我、我交给谁」。
     *
     * <p>一天一间 5~8 台，全量取回在内存里排，不做窗口函数（MySQL 5.7 兼容 + 可解释）。
     */
    @Select("""
            SELECT c.id, c.operation_room, c.planned_start_time, c.planned_end_time,
                   c.patient_name, c.apply_no, c.surgeon_name,
                   c.circulating_nurse_name, c.scrub_nurse_name, c.operation_status,
                   c.surgeon_id, c.anesthetist_id, c.circulating_nurse_id, c.scrub_nurse_id
            FROM biz_operation_apply c
            WHERE c.del_flag = 0
              AND c.operation_status <> 4
              AND c.planned_start_time >= #{dayStart} AND c.planned_start_time < #{dayEnd}
              AND c.operation_room IS NOT NULL AND c.operation_room <> ''
            ORDER BY c.operation_room ASC, c.planned_start_time ASC, c.id ASC
            """)
    List<OperationMyCaseVO> selectRoomDayCases(@Param("dayStart") LocalDateTime dayStart,
                                               @Param("dayEnd") LocalDateTime dayEnd);

    /**
     * 科室名（取不到返回 null，由调用方渲染「未知科室(ID=x)」，绝不编一个名字）
     */
    @Select("SELECT dept_name FROM sys_department WHERE id = #{deptId} AND del_flag = 0")
    String selectDeptName(@Param("deptId") Long deptId);

    /**
     * 员工姓名（主刀/麻醉/助手/核对人一律服务端查名，不信任前端传来的姓名）
     */
    @Select("SELECT emp_name FROM sys_employee WHERE id = #{empId} AND del_flag = 0")
    String selectEmployeeName(@Param("empId") Long empId);

    /**
     * 批量员工姓名：历史台次的 name 快照与 id 可能对不上（造数直插遗留），
     * 我的台次展示以 id 查回的实时姓名为准，查不到才回落快照。
     */
    @Select("""
            <script>
            SELECT id, emp_name FROM sys_employee
            WHERE del_flag = 0 AND id IN
            <foreach collection="ids" item="i" open="(" separator="," close=")">#{i}</foreach>
            </script>
            """)
    List<EmployeeBriefVO> selectEmployeeNames(@Param("ids") List<Long> ids);
}
