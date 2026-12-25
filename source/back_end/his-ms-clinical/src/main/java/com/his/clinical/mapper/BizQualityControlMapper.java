package com.his.clinical.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.clinical.dto.QcCandidatePageQueryDTO;
import com.his.clinical.dto.QcOverdueDraftPageQueryDTO;
import com.his.clinical.dto.QcPageQueryDTO;
import com.his.clinical.entity.BizQualityControl;
import com.his.clinical.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 质控检查记录Mapper
 */
@Mapper
public interface BizQualityControlMapper extends BaseMapper<BizQualityControl> {

    /**
     * 质控候选查询：住院侧「不通过 + 未处理」质控单的病历，且该病历还没有任何三级流转单。
     * <p>
     * 「没有流转单」必须在 SQL 里排除，不能查出来再在内存里过滤：先 LIMIT 再过滤会永远只扫最新那批，
     * 老候选一辈子轮不到（实测卡在 996 张不再增长）。
     *
     * @param limit 单轮最多取多少份病案
     */
    @Select("""
            SELECT DISTINCT q.record_id
            FROM biz_quality_control q
            WHERE q.del_flag = 0
              AND q.record_source = 'INPATIENT'
              AND q.qc_result = 0
              AND q.qc_status = 1
              AND NOT EXISTS (SELECT 1 FROM biz_record_qc_flow f
                              WHERE f.record_id = q.record_id AND f.del_flag = 0)
            ORDER BY q.record_id DESC
            LIMIT #{limit}
            """)
    List<Long> selectAutoFlowRecordIds(@Param("limit") int limit);

    /**
     * 质控单查询的公共列。
     *
     * <p><b>为什么要提成常量</b>：分页查询与"按 ID 读单"必须给出**完全同形**的结果 ——
     * 否则「刚执行完质控弹出的详情」与「在列表里点开的同一张单」字段不一样，
     * 界面上会出现"执行完看不到患者姓名，刷新一下才有"这种最难查的缺陷。
     * 文本块与 String 常量拼接在注解里是编译期常量，可以这么写。
     */
    String QC_VO_COLUMNS = """
            q.id, q.qc_no, q.record_id, q.record_source, q.patient_id, q.qc_type, q.trigger_source, q.qc_content,
            q.qc_result, q.error_count, q.error_detail, q.score, q.severity_max,
            q.qc_status, q.qc_by, q.qc_time, q.create_by, q.create_time,
            q.update_by, q.update_time, q.del_flag, q.remark,
            COALESCE(m.record_no, r.record_no, a.admission_no) AS record_no,
            COALESCE(m.patient_no, r.patient_no)       AS patient_no,
            COALESCE(m.patient_name, r.patient_name, s.patient_name) AS patient_name,
            COALESCE(m.dept_name, r.dept_name, s.dept_name)     AS dept_name,
            COALESCE(m.doctor_name, r.doctor_name)     AS doctor_name,
            -- 病案首页档没有文书类型列，这类单存在的唯一理由就是缺出院记录，固定标 7
            CASE WHEN q.record_source = 'INPAT_SUMMARY' THEN 7 ELSE r.record_type END AS record_type,
            COALESCE(m.record_status, r.record_status) AS record_status
            """;

    /**
     * 按记录来源决定 JOIN 哪张病历表 ——
     * 这正是新增 record_source 要解决的问题：以前 record_id 是个不知道 JOIN 谁的裸 ID。
     *
     * <p>三个 LEFT JOIN 都带 {@code del_flag = 0}：病历被删了不该让质控单从列表里消失，
     * 只是它的病历号显示为空。
     *
     * <p>INPAT_SUMMARY 是「整份文书缺失」这类病案级缺陷（出院记录一份都没建，无文书主键可挂），
     * 对象是病案首页：住院号从 biz_admission 取，姓名/科室直接读首页快照。
     */
    String QC_VO_JOINS = """
            FROM biz_quality_control q
            LEFT JOIN biz_medical_record   m ON q.record_source = 'OUTPATIENT' AND m.id = q.record_id AND m.del_flag = 0
            LEFT JOIN biz_inpatient_record r ON q.record_source = 'INPATIENT'  AND r.id = q.record_id AND r.del_flag = 0
            LEFT JOIN biz_inpatient_summary s ON q.record_source = 'INPAT_SUMMARY' AND s.id = q.record_id AND s.del_flag = 0
            LEFT JOIN biz_admission        a ON q.record_source = 'INPAT_SUMMARY' AND a.admission_id = s.admission_id
            """;

    /**
     * 科室数据权限收口的「半连接」：先把受限科室的病历号物化成小结果集，再按 id 哈希连接。
     *
     * <p><b>为什么不用 EXISTS</b>：同一个过滤条件写成
     * {@code EXISTS(门诊…) OR EXISTS(住院…)} 时优化器逐行回表，9000 行质控单 × 2 次随机读
     * 实测 800ms（这块库随机读一行 60µs、顺序扫一行 3µs）；改写成物化子查询 + 哈希连接后
     * 实测 10ms，结果集逐行一致。别改回 EXISTS。
     *
     * <p>{@code sc.src} 必须参与连接条件：门诊/住院两表 id 各自唯一，但丢了来源就可能
     * 把门诊质控单挂到同号的住院文书上，还会因两侧都命中而重复计数。
     * 使用前提：被过滤的表别名是 {@code q}，且已有 {@code q.record_source / q.record_id}。
     */
    String DEPT_SCOPE_JOIN = """
            JOIN (SELECT 'OUTPATIENT' AS src, m.id AS rid FROM biz_medical_record m
                   WHERE m.del_flag = 0 AND m.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
                  UNION ALL
                  SELECT 'INPATIENT' AS src, r.id AS rid FROM biz_inpatient_record r
                   WHERE r.del_flag = 0 AND r.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
                  UNION ALL
                  SELECT 'INPAT_SUMMARY' AS src, s.id AS rid FROM biz_inpatient_summary s
                   WHERE s.del_flag = 0 AND s.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>) sc
              ON sc.rid = q.record_id AND sc.src = q.record_source
            """;

    /**
     * 质控单分页的公共 FROM（deptIds 为 {@code DeptScopeProvider} 收口后的科室集合，null = 不限科室）。
     */
    String QC_PAGE_FROM = "FROM biz_quality_control q"
            + "<if test=\"deptIds != null\">" + DEPT_SCOPE_JOIN + "</if>";

    /**
     * 质控单分页的公共 WHERE —— 取当前页 id、总数两条查询共用一份，条件不会漂。
     *
     * <p>关键字命中患者姓名 / 病历号写成「按来源分支 + 非相关 {@code IN} 子查询」，
     * 不用相关 EXISTS：这两条查询都不 join 病历表，相关 EXISTS 会对 9 千行逐行回表
     * （实测 count 1024ms / 取页 960ms）；非相关 IN 只物化一次病历表（52ms / 44ms）。
     * 分支里的 {@code q.record_source = …} 只是让两张表的 id 不互相串号，不参与逐行求值。
     */
    String QC_PAGE_WHERE = """
            WHERE q.del_flag = 0
              AND (#{q.patientId} IS NULL OR q.patient_id = #{q.patientId})
              AND (#{q.recordSource} IS NULL OR q.record_source = #{q.recordSource})
              AND (#{q.qcType} IS NULL OR q.qc_type = #{q.qcType})
              AND (#{q.triggerSource} IS NULL OR q.trigger_source = #{q.triggerSource})
              AND (#{q.qcStatus} IS NULL OR q.qc_status = #{q.qcStatus})
              AND (#{q.qcResult} IS NULL OR q.qc_result = #{q.qcResult})
              AND (#{q.keyword} IS NULL OR #{q.keyword} = ''
                   OR q.qc_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR (q.record_source = 'OUTPATIENT' AND q.record_id IN (
                        SELECT m.id FROM biz_medical_record m
                        WHERE m.del_flag = 0
                          AND (m.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                               OR m.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))))
                   OR (q.record_source = 'INPATIENT' AND q.record_id IN (
                        SELECT r.id FROM biz_inpatient_record r
                        WHERE r.del_flag = 0
                          AND (r.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                               OR r.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))))
                   OR (q.record_source = 'INPAT_SUMMARY' AND q.record_id IN (
                        SELECT s.id FROM biz_inpatient_summary s
                        WHERE s.del_flag = 0
                          AND s.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))))
            """;

    /**
     * 质控单分页第一段：只取当前页的主键。
     *
     * <p><b>为什么分两段</b>：整行要 LEFT JOIN 门诊/住院文书取病历号与患者姓名，而连接发生在
     * ORDER BY / LIMIT 之前 —— 等于把 9 千张单逐行回表两遍（实测 1.6~2.0s）。先只在 q 表排好序
     * 取 10 个 id（几十毫秒），再按 id 回表取展示列（6ms），总耗时降到原来的二十分之一。
     *
     * <p>{@code NO_INDEX(q)}：受限科室时，q 若走 idx_record_id 逐行探测 8 千行物化结果，
     * 每行一次随机读 ≈ 630~700ms；让优化器改走哈希连接后 63ms。别删这个提示。
     *
     * <p>deptIds 是 DeptScopeProvider 收口后的科室集合（见 QualityControlServiceImpl#scopedDeptIds）：
     * null = 当前角色不限科室（全院）；非 null = 只能看集合内科室（按病历归属科室收口，
     * 质控单本身无科室列，取门诊/住院文书两表的 COALESCE）。
     */
    @Select("<script>SELECT /*+ NO_INDEX(q) */ q.id " + QC_PAGE_FROM + QC_PAGE_WHERE + """
            ORDER BY q.qc_time DESC, q.id DESC
            </script>
            """)
    IPage<Long> selectQcIdPage(IPage<Long> page, @Param("q") QcPageQueryDTO query,
                               @Param("deptIds") List<Long> deptIds);

    /**
     * 质控单分页第二段：按主键集取展示列（与 {@link #selectQcById} 同形，见 QC_VO_COLUMNS 注释）。
     * 调用方按第一段的 id 顺序重排，别把顺序交给数据库。
     */
    @Select("<script>SELECT " + QC_VO_COLUMNS + QC_VO_JOINS + """
            WHERE q.id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<BizQualityControlVO> selectQcVoByIds(@Param("ids") List<Long> ids);

    /**
     * 质控单分页的总条数（配合 {@code page.setSearchCount(false)} 手动调用）。
     *
     * <p><b>为什么不交给 MyBatis-Plus 自动 count</b>：分页整行 SQL 要看病历号 / 患者姓名、带两个
     * LEFT JOIN，自动生成的 count 只能把两个连接一起数 —— 9000 行质控单每行两次随机回表
     * 实测 1.3~2.9s（这块库随机读一行 60µs）。计数只需要 q 侧的行，与取页 id 共用
     * {@link #QC_PAGE_FROM} / {@link #QC_PAGE_WHERE}，条件不会漂。
     *
     * <p>{@code NO_INDEX(q)} 同 selectQcIdPage：受限科室时 698ms → 63ms。
     */
    @Select("<script>SELECT /*+ NO_INDEX(q) */ COUNT(*) " + QC_PAGE_FROM + QC_PAGE_WHERE + "</script>")
    Long countQcPage(@Param("q") QcPageQueryDTO query, @Param("deptIds") List<Long> deptIds);

    /**
     * 按 ID 读单张质控单（与分页第二段同形）。执行质控与查看详情都必须走它，
     * 不能拿刚落库的实体直接搬字段 —— 实体里没有跨表快照。
     */
    @Select("SELECT " + QC_VO_COLUMNS + QC_VO_JOINS + """
            WHERE q.del_flag = 0 AND q.id = #{qcId}
            """)
    BizQualityControlVO selectQcById(@Param("qcId") Long qcId);

    /**
     * 门诊病历候选（待质控工作台）；deptIds 为科室数据权限收口集合（null = 全院）
     *
     * <p><b>「只看未质控」分支不走 LEFT JOIN</b>：该分支下 {@code last_*} 六列必然全为 NULL
     * （没有质控单才符合条件），却仍要按「最近一次质控」的子查询对 8 千行逐行求值，
     * 实测 2.9s；改为反连接判定 + 常量 NULL 列后 300ms 级。分页总数侧同理，见
     * {@link #countOutpatientCandidate}。
     */
    @Select("""
            <script>
            SELECT 'OUTPATIENT' AS record_source, m.id AS record_id, m.record_no, m.patient_id, m.patient_no,
                   m.patient_name, m.gender, m.age, m.dept_name, m.doctor_name,
                   CAST(NULL AS SIGNED) AS record_type, m.record_status,
                   CAST(m.visit_date AS DATETIME) AS record_time,
            <choose>
              <when test="q.onlyUnQced != null and q.onlyUnQced == true">
                   CAST(NULL AS SIGNED) AS last_qc_id, CAST(NULL AS CHAR) AS last_qc_no,
                   CAST(NULL AS DATETIME) AS last_qc_time, CAST(NULL AS SIGNED) AS last_score,
                   CAST(NULL AS SIGNED) AS last_severity_max, CAST(NULL AS SIGNED) AS last_result
              </when>
              <otherwise>
                   q.id AS last_qc_id, q.qc_no AS last_qc_no, q.qc_time AS last_qc_time,
                   q.score AS last_score, q.severity_max AS last_severity_max, q.qc_result AS last_result
              </otherwise>
            </choose>
            FROM biz_medical_record m
            <choose>
              <when test="q.onlyUnQced != null and q.onlyUnQced == true">
            LEFT JOIN (SELECT DISTINCT record_id FROM biz_quality_control
                       WHERE del_flag = 0 AND record_source = 'OUTPATIENT' AND record_id IS NOT NULL) qx
                   ON qx.record_id = m.id
              </when>
              <otherwise>
            LEFT JOIN biz_quality_control q ON q.id = (
                SELECT q2.id FROM biz_quality_control q2
                WHERE q2.del_flag = 0 AND q2.record_source = 'OUTPATIENT' AND q2.record_id = m.id
                ORDER BY q2.qc_time DESC, q2.id DESC LIMIT 1)
              </otherwise>
            </choose>
            WHERE m.del_flag = 0
              AND (#{q.recordStatus} IS NULL OR m.record_status = #{q.recordStatus})
              <if test="q.onlyUnQced != null and q.onlyUnQced == true"> AND qx.record_id IS NULL</if>
              AND (#{q.keyword} IS NULL OR #{q.keyword} = ''
                   OR m.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))
              <if test="deptIds != null"> AND m.dept_id IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach></if>
            ORDER BY m.visit_date DESC, m.id DESC
            </script>
            """)
    IPage<QcCandidateVO> selectOutpatientCandidatePage(IPage<QcCandidateVO> page,
                                                       @Param("q") QcCandidatePageQueryDTO query,
                                                       @Param("deptIds") List<Long> deptIds);

    /**
     * 住院文书候选（待质控工作台）；deptIds 为科室数据权限收口集合（null = 全院）
     *
     * <p>「只看未质控」分支的处理同 {@link #selectOutpatientCandidatePage}：反连接代替
     * LEFT JOIN 相关子查询，{@code last_*} 六列给常量 NULL。
     */
    @Select("""
            <script>
            SELECT 'INPATIENT' AS record_source, r.id AS record_id, r.record_no, r.patient_id, r.patient_no,
                   r.patient_name, r.gender, r.age, r.dept_name, r.doctor_name,
                   r.record_type, r.record_status, r.record_time,
            <choose>
              <when test="q.onlyUnQced != null and q.onlyUnQced == true">
                   CAST(NULL AS SIGNED) AS last_qc_id, CAST(NULL AS CHAR) AS last_qc_no,
                   CAST(NULL AS DATETIME) AS last_qc_time, CAST(NULL AS SIGNED) AS last_score,
                   CAST(NULL AS SIGNED) AS last_severity_max, CAST(NULL AS SIGNED) AS last_result
              </when>
              <otherwise>
                   q.id AS last_qc_id, q.qc_no AS last_qc_no, q.qc_time AS last_qc_time,
                   q.score AS last_score, q.severity_max AS last_severity_max, q.qc_result AS last_result
              </otherwise>
            </choose>
            FROM biz_inpatient_record r
            <choose>
              <when test="q.onlyUnQced != null and q.onlyUnQced == true">
            LEFT JOIN (SELECT DISTINCT record_id FROM biz_quality_control
                       WHERE del_flag = 0 AND record_source = 'INPATIENT' AND record_id IS NOT NULL) qx
                   ON qx.record_id = r.id
              </when>
              <otherwise>
            LEFT JOIN biz_quality_control q ON q.id = (
                SELECT q2.id FROM biz_quality_control q2
                WHERE q2.del_flag = 0 AND q2.record_source = 'INPATIENT' AND q2.record_id = r.id
                ORDER BY q2.qc_time DESC, q2.id DESC LIMIT 1)
              </otherwise>
            </choose>
            WHERE r.del_flag = 0
              AND (#{q.recordStatus} IS NULL OR r.record_status = #{q.recordStatus})
              AND (#{q.recordType} IS NULL OR r.record_type = #{q.recordType})
              <if test="q.onlyUnQced != null and q.onlyUnQced == true"> AND qx.record_id IS NULL</if>
              AND (#{q.keyword} IS NULL OR #{q.keyword} = ''
                   OR r.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR r.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))
              <if test="deptIds != null"> AND r.dept_id IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach></if>
            ORDER BY r.record_time DESC, r.id DESC
            </script>
            """)
    IPage<QcCandidateVO> selectInpatientCandidatePage(IPage<QcCandidateVO> page,
                                                      @Param("q") QcCandidatePageQueryDTO query,
                                                      @Param("deptIds") List<Long> deptIds);

    /**
     * 门诊候选的总条数（与 {@link #selectOutpatientCandidatePage} 共用同一套 WHERE）。
     *
     * <p><b>为什么不交给 MyBatis-Plus 自动 count</b>：列表 SQL 里的 {@code LEFT JOIN biz_quality_control}
     * 只为取「最近一次质控」的展示列，连接条件是一行一次相关子查询。自动 count 会把整个连接一起数，
     * 实测对 8 千行门诊病历逐行探测质控单 <b>6228ms</b>；只数病历主表 <b>44ms</b>。
     *
     * <p>「只看未质控」分支改写成先物化去重 record_id、再做反连接（一次全扫 + 一次哈希探测），
     * 比逐行 NOT EXISTS 快 3~5 倍（住院 1326ms → 207ms、门诊 4738ms → 289ms）。
     * 现 LEFT JOIN / NOT EXISTS / 反连接三条写法结果逐字一致（门诊 12、住院 1372），已实测。
     * 物化子查询带 {@code record_id IS NOT NULL}，否则 NULL 会当值参与匹配。
     */
    @Select("""
            <script>
            SELECT COUNT(*) FROM biz_medical_record m
            <if test="q.onlyUnQced != null and q.onlyUnQced == true">
            LEFT JOIN (SELECT DISTINCT record_id FROM biz_quality_control
                       WHERE del_flag = 0 AND record_source = 'OUTPATIENT' AND record_id IS NOT NULL) qx
                   ON qx.record_id = m.id
            </if>
            WHERE m.del_flag = 0
              AND (#{q.recordStatus} IS NULL OR m.record_status = #{q.recordStatus})
              AND (#{q.keyword} IS NULL OR #{q.keyword} = ''
                   OR m.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))
              <if test="q.onlyUnQced != null and q.onlyUnQced == true"> AND qx.record_id IS NULL</if>
              <if test="deptIds != null"> AND m.dept_id IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach></if>
            </script>
            """)
    Long countOutpatientCandidate(@Param("q") QcCandidatePageQueryDTO query,
                                  @Param("deptIds") List<Long> deptIds);

    /**
     * 住院候选的总条数（与 {@link #selectInpatientCandidatePage} 共用同一套 WHERE）。
     * 口径与实现理由同 {@link #countOutpatientCandidate}：只数主表，不走那条取「最近一次质控」的连接。
     */
    @Select("""
            <script>
            SELECT COUNT(*) FROM biz_inpatient_record r
            <if test="q.onlyUnQced != null and q.onlyUnQced == true">
            LEFT JOIN (SELECT DISTINCT record_id FROM biz_quality_control
                       WHERE del_flag = 0 AND record_source = 'INPATIENT' AND record_id IS NOT NULL) qx
                   ON qx.record_id = r.id
            </if>
            WHERE r.del_flag = 0
              AND (#{q.recordStatus} IS NULL OR r.record_status = #{q.recordStatus})
              AND (#{q.recordType} IS NULL OR r.record_type = #{q.recordType})
              AND (#{q.keyword} IS NULL OR #{q.keyword} = ''
                   OR r.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR r.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))
              <if test="q.onlyUnQced != null and q.onlyUnQced == true"> AND qx.record_id IS NULL</if>
              <if test="deptIds != null"> AND r.dept_id IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach></if>
            </script>
            """)
    Long countInpatientCandidate(@Param("q") QcCandidatePageQueryDTO query,
                                 @Param("deptIds") List<Long> deptIds);

    /**
     * 质控单概览。全部在一次查询里取，避免"总数"与"分项"来自两个时刻的两次查询。
     *
     * <p><b>质量指标（平均分 / 甲级率）只统计综合质控（{@code qc_type = 0}）</b>：
     * 完整性 / 规范性 / 逻辑性单独出单时，那个分数只代表**那一个维度**——
     * 实测这些单集中在 95~100 分（因为缺主诉这类否决项属完整性，单独跑逻辑性就看不到），
     * 把它们混进甲级率会把指标系统性抬高（库内实测 65.4% vs 64.2%，样本越大差得越多）。
     * 「单量类」指标（总数 / 待处理 / 通过 / 不通过 / 否决）仍然统计全部质控单 ——
     * 它们回答的是"有多少张单要处理"，跟分数口径无关。
     *
     * <p>{@code unscored_count} 反过来统计**全部**没得分的单：它要回答的是
     * "为什么有些行显示 —"，答案包括旧版质控与 AI 内涵质控，不限于综合质控。
     *
     * <p>deptIds 为科室数据权限收口集合（null = 全院）：概览与质控单列表同口径，
     * 按病历归属科室 EXISTS 过滤（质控单本身无科室列）。注意 script 块内 XML 转义，
     * 比较符写成 {@code 3 > severity_max} 而不是 {@code severity_max < 3}。
     */
    @Select("""
            <script>
            SELECT COUNT(*)                                                  AS total,
                   COALESCE(SUM(qc_status = 1), 0)                           AS pending_count,
                   COALESCE(SUM(qc_result = 0), 0)                           AS failed_count,
                   COALESCE(SUM(qc_result = 1), 0)                           AS passed_count,
                   COALESCE(SUM(severity_max = 3), 0)                        AS veto_count,
                   COALESCE(SUM(qc_type = 0 AND score IS NOT NULL), 0)       AS scored_count,
                   COALESCE(SUM(score IS NULL), 0)                           AS unscored_count,
                   ROUND(AVG(CASE WHEN qc_type = 0 THEN score END), 1)       AS avg_score,
                   COALESCE(SUM(qc_type = 0 AND score IS NOT NULL AND 3 > severity_max AND score >= 90), 0)                AS grade_a_count,
                   COALESCE(SUM(qc_type = 0 AND score IS NOT NULL AND 3 > severity_max AND score >= 75 AND 90 > score), 0) AS grade_b_count,
                   COALESCE(SUM(qc_type = 0 AND score IS NOT NULL AND (severity_max = 3 OR 75 > score)), 0)                AS grade_c_count,
                   MAX(qc_time)                                              AS last_qc_time
            FROM biz_quality_control q
            <if test="deptIds != null">
            """ + DEPT_SCOPE_JOIN + """
            </if>
            WHERE q.del_flag = 0
            </script>
            """)
    QcOverviewVO selectOverview(@Param("deptIds") List<Long> deptIds);

    /**
     * 问题明细总条数与涉及病历数；deptIds 为科室数据权限收口集合（null = 全院），
     * 与质控单概览同口径（问题明细经 record_source + record_id 关联病历归属科室）
     */
    @Select("""
            <script>
            SELECT COUNT(*)                  AS issue_count,
                   COUNT(DISTINCT record_id) AS issue_record_count
            FROM biz_quality_control_issue q
            <if test="deptIds != null">
            """ + DEPT_SCOPE_JOIN + """
            </if>
            WHERE 1 = 1
            </script>
            """)
    QcOverviewVO selectIssueTotals(@Param("deptIds") List<Long> deptIds);

    /**
     * 维度分布（问题条数 / 累计扣分）。维度中文由服务层用枚举补，不在这里 CASE WHEN ——
     * 中文只允许有一处定义。deptIds 为科室数据权限收口集合（null = 全院），与概览同口径
     */
    @Select("""
            <script>
            SELECT dimension                AS dimension,
                   COUNT(*)                 AS hit_count,
                   COALESCE(SUM(deduct), 0) AS deduct_total
            FROM biz_quality_control_issue q
            <if test="deptIds != null">
            """ + DEPT_SCOPE_JOIN + """
            </if>
            WHERE 1 = 1
            GROUP BY dimension
            </script>
            """)
    List<QcRuleMetricVO> selectDimensionStat(@Param("deptIds") List<Long> deptIds);

    /**
     * 规则命中统计。只有命中过的规则会出现在这里，未命中的由服务层用规则枚举补全 ——
     * 「0 命中」在界面上必须是观测值，不能因为 GROUP BY 而整条规则消失。
     */
    @Select("""
            SELECT rule_code                AS rule_code,
                   COUNT(*)                 AS hit_count,
                   COUNT(DISTINCT qc_id)    AS qc_count,
                   COALESCE(SUM(deduct), 0) AS deduct_total
            FROM biz_quality_control_issue
            GROUP BY rule_code
            """)
    List<QcRuleMetricVO> selectRuleStat();

    /**
     * 某质控单的问题明细。按严重度倒序、同级按规则编码 ——
     * 与引擎的排序口径一致，页面看到的第一条就是最该先改的那条。
     */
    @Select("""
            SELECT id, qc_id, qc_no, record_source, record_id, patient_id,
                   rule_code, rule_name, dimension, severity, deduct,
                   field_name, error_detail, suggestion, evidence, create_time
            FROM biz_quality_control_issue
            WHERE qc_id = #{qcId}
            ORDER BY severity DESC, rule_code ASC, id ASC
            """)
    List<QcIssueVO> listIssueByQc(@Param("qcId") Long qcId);

    /**
     * 自动质控漏单候选（定时补扫用）：窗口期内已结诊、却没有自动质控单的门诊病历。
     *
     * <p>「有没有做过」只看自动触发来源，不看人工单 —— 质控台上人工跑过一份，
     * 不代表医生结诊时那次引擎跑过了（线程池拒绝、进程重启都会把收尾整批丢掉）。
     * 按 submit_time 开窗：结诊那一刻才是这件事该发生的时点。
     */
    @Select("""
            <script>
            SELECT m.id
            FROM biz_medical_record m
            WHERE m.del_flag = 0
              AND m.record_status IN <foreach collection="recordStatuses" item="s" open="(" separator="," close=")">#{s}</foreach>
              AND m.submit_time >= #{sinceTime}
              AND NOT EXISTS (SELECT 1 FROM biz_quality_control q
                              WHERE q.del_flag = 0
                                AND q.record_source = #{recordSource}
                                AND q.record_id = m.id
                                AND q.trigger_source IN <foreach collection="triggerSources" item="t" open="(" separator="," close=")">#{t}</foreach>)
            ORDER BY m.submit_time ASC, m.id ASC
            LIMIT #{limit}
            </script>
            """)
    List<Long> selectRecordsWithoutAutoQc(@Param("recordSource") String recordSource,
                                          @Param("triggerSources") List<Integer> triggerSources,
                                          @Param("recordStatuses") List<Integer> recordStatuses,
                                          @Param("sinceTime") LocalDateTime sinceTime,
                                          @Param("limit") int limit);

    /**
     * 住院侧自动质控漏单候选：窗口期内已提交/已归档、却没有自动质控单的住院文书。
     *
     * <p>与门诊侧分开取数：住院文书挂在 biz_inpatient_record，且它的「该发生时点」
     * 是文书提交（submit_time），不是结诊。
     */
    @Select("""
            <script>
            SELECT r.id
            FROM biz_inpatient_record r
            WHERE r.del_flag = 0
              AND r.record_status IN <foreach collection="recordStatuses" item="s" open="(" separator="," close=")">#{s}</foreach>
              AND r.submit_time &gt;= #{sinceTime}
              AND NOT EXISTS (SELECT 1 FROM biz_quality_control q
                              WHERE q.del_flag = 0
                                AND q.record_source = 'INPATIENT'
                                AND q.record_id = r.id
                                AND q.trigger_source IN <foreach collection="triggerSources" item="t" open="(" separator="," close=")">#{t}</foreach>)
            ORDER BY r.submit_time ASC, r.id ASC
            LIMIT #{limit}
            </script>
            """)
    List<Long> selectInpatientRecordsWithoutAutoQc(@Param("triggerSources") List<Integer> triggerSources,
                                                   @Param("recordStatuses") List<Integer> recordStatuses,
                                                   @Param("sinceTime") LocalDateTime sinceTime,
                                                   @Param("limit") int limit);

    /**
     * 质控单汇总：窗口期内的总数、通过数、否决数、甲乙级数、平均分，外加跑过质控的住院文书数。
     *
     * <p>通过/等级口径与 {@code QcRuleEngine#check} 同一条：<b>有否决项（严重度 3）或分数低于 75
     * 才是不通过/丙级；甲级、乙级都算通过</b>。曾经这里是「严重度 &lt; 2 才算通过」，与等级用的
     * 「否决项 + 分数线」各算一套，于是 95 分的甲级病历在列表里写成「不通过」。
     *
     * <p>时限达标率（{@code inpatient_qc}）原本是第二条独立查询扫同一批行，这里并进同一次聚合：
     * create_time 窗口命中率极高（近 30 天常常占九成以上），两次全表扫描纯粹是白跑。
     */
    @Select("""
            SELECT COUNT(*) AS totalQc,
                   SUM(CASE WHEN COALESCE(severity_max, 0) < 3 AND COALESCE(score, 0) >= 75 THEN 1 ELSE 0 END) AS passQc,
                   SUM(CASE WHEN COALESCE(severity_max, 0) >= 3 THEN 1 ELSE 0 END) AS vetoQc,
                   SUM(CASE WHEN COALESCE(severity_max, 0) < 3 AND COALESCE(score, 0) >= 90 THEN 1 ELSE 0 END) AS gradeAQc,
                   SUM(CASE WHEN COALESCE(severity_max, 0) < 3 AND COALESCE(score, 0) >= 75 AND COALESCE(score, 0) < 90 THEN 1 ELSE 0 END) AS gradeBQc,
                   COUNT(DISTINCT CASE WHEN record_source = 'INPATIENT' THEN record_id END) AS inpatientQc,
                   ROUND(AVG(score), 1) AS avgScore
            FROM biz_quality_control
            WHERE del_flag = 0
              AND create_time >= #{since}
            """)
    QcIndicatorVO selectQcIndicator(@Param("since") LocalDateTime since);

    /**
     * 命中时限规则（F06 入院记录 24h / F07 首次病程 8h / F08 出院记录 24h）的住院文书数。
     *
     * <p>{@code NO_INDEX} 是给优化器指路，不是调参：默认计划按质控单逐行回表查问题明细，
     * 这块库的随机回表一次要 60 多微秒，9000 行质控单就是 800ms+；问题明细只有 5000 行、
     * 命中规则的更是 970 行，两张小表做哈希连接实测 20ms。别删这两个提示。
     */
    @Select("""
            SELECT /*+ NO_INDEX(q) NO_INDEX(i) */ COUNT(DISTINCT q.record_id) AS deadlineViolation
            FROM biz_quality_control_issue i
            JOIN biz_quality_control q ON q.id = i.qc_id
            WHERE i.rule_code IN ('F06', 'F07', 'F08')
              AND q.del_flag = 0
              AND q.record_source = 'INPATIENT'
              AND q.create_time >= #{since}
            """)
    QcIndicatorVO countDeadlineViolation(@Param("since") LocalDateTime since);

    /**
     * 病案首页完整度：主诊断、主诊断编码、入院途径三项齐全的首页数。
     */
    @Select("""
            SELECT COUNT(*) AS summaryTotal,
                   SUM(CASE WHEN main_diagnosis_name IS NOT NULL AND main_diagnosis_name <> ''
                             AND main_diagnosis_code IS NOT NULL AND main_diagnosis_code <> ''
                             AND admit_way IS NOT NULL THEN 1 ELSE 0 END) AS summaryComplete
            FROM biz_inpatient_summary
            WHERE del_flag = 0
            """)
    QcIndicatorVO selectSummaryIndicator();

    /**
     * 科室排名：按质控单数降序，科室名取文书上的科室快照（质控单本身不存科室）。
     *
     * <p>两个 LEFT JOIN 都带 {@code NO_INDEX}：默认计划逐行按主键回文书表取科室名，
     * 9000 行 × 2 次随机回表 ≈ 1s（这块库随机单行读一次 60µs，顺序全表扫一行 3µs）；
     * 改成把两张小表（2600 / 6300 行）整体读进哈希表再做连接，实测 300ms。
     * 结果集完全一致，只是换了连接物理算子。别删这两个提示。
     */
    @Select("""
            SELECT /*+ NO_INDEX(r) NO_INDEX(m) */
                   COALESCE(r.dept_name, m.dept_name, '未知科室') AS deptName,
                   COUNT(*) AS totalQc,
                   SUM(CASE WHEN COALESCE(q.severity_max, 0) < 3 AND COALESCE(q.score, 0) >= 75 THEN 1 ELSE 0 END) AS passQc,
                   ROUND(AVG(q.score), 1) AS avgScore
            FROM biz_quality_control q
            LEFT JOIN biz_inpatient_record r
                   ON q.record_source = 'INPATIENT' AND r.id = q.record_id AND r.del_flag = 0
            LEFT JOIN biz_medical_record m
                   ON q.record_source = 'OUTPATIENT' AND m.id = q.record_id AND m.del_flag = 0
            WHERE q.del_flag = 0
              AND q.create_time >= #{since}
            GROUP BY COALESCE(r.dept_name, m.dept_name, '未知科室')
            ORDER BY totalQc DESC, deptName ASC
            LIMIT 20
            """)
    List<QcDeptIndicatorVO> selectDeptIndicator(@Param("since") LocalDateTime since);

    /**
     * 7 日归档率：分母是**已出院且有住院文书的病案**（按住院登记 admission_id 去重），
     * 分子是出院后 7 日内完成归档的。未归档的一律计入未达标，不从这里剔除，
     * 否则拖两个月的病历反而抬高比率。
     *
     * <p>分母为什么要 `r.id IS NOT NULL`：归档动作的载体就是住院文书，没有文书的出院记录
     * 在系统里根本没有可归档对象（那属于文书缺失，不是归档超时）。把它们算进分母，
     * 归档率会永久钉在数据缺口上（实测 507 份出院记录里 258 份没有文书，比率天花板 49%）。
     *
     * <p>以首页（出院时间）为驱动表 + {@code NO_INDEX} 哈希连接：反过来按住院文书逐行回查首页
     * 每行要一次随机读，2600 行 ≈ 630ms；首页本身才 2400 行，全表读一遍十几毫秒。
     */
    @Select("""
            SELECT /*+ NO_INDEX(r) */
                   COUNT(DISTINCT s.admission_id) AS archiveTotal,
                   COUNT(DISTINCT CASE WHEN r.archive_time IS NOT NULL
                        AND TIMESTAMPDIFF(DAY, s.discharge_time, r.archive_time) <= 7
                        THEN s.admission_id END) AS archiveOnTime
            FROM biz_inpatient_summary s
            LEFT JOIN biz_inpatient_record r
                   ON r.admission_id = s.admission_id AND r.del_flag = 0
            WHERE s.del_flag = 0
              AND s.discharge_time IS NOT NULL
              AND r.id IS NOT NULL
            """)
    QcIndicatorVO selectArchiveIndicator();

    /**
     * 签名完整率：已提交/已归档的住院文书里，完成电子签名的比例。
     */
    @Select("""
            SELECT COUNT(*) AS signTotal,
                   SUM(CASE WHEN sign_status = 1 THEN 1 ELSE 0 END) AS signDone
            FROM biz_inpatient_record
            WHERE del_flag = 0
              AND record_status >= 2
            """)
    QcIndicatorVO selectSignIndicator();

    /**
     * 质控侧超时草稿看板：草稿态且就诊日期早于今天的门诊病历，左联在途移交单。
     * deptIds 为科室数据权限收口集合（null = 全院）；移交单只关联「待代补」在途那一条。
     */
    @Select("<script>" + """
            SELECT m.id AS recordId, m.regist_id AS registId, m.record_no AS recordNo,
                   m.patient_id AS patientId, m.patient_name AS patientName, m.gender, m.age,
                   m.dept_id AS deptId, m.dept_name AS deptName,
                   m.doctor_id AS doctorId, m.doctor_name AS doctorName,
                   m.visit_date AS visitDate,
                   DATEDIFF(CURDATE(), m.visit_date) AS overdueDays,
                   h.id AS handoverId, h.handover_no AS handoverNo, h.status AS handoverStatus,
                   h.receiver_name AS receiverName, h.reason AS reason
            FROM biz_medical_record m
            LEFT JOIN biz_emr_draft_handover h
                   ON h.record_id = m.id AND h.status = 1 AND h.del_flag = 0
            WHERE m.del_flag = 0
              AND m.record_status = 1
              AND m.visit_date &lt; CURDATE()
              <if test="q.deptId != null"> AND m.dept_id = #{q.deptId} </if>
              <if test="q.keyword != null and q.keyword != ''">
                AND (m.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                     OR m.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))
              </if>
              <if test="q.handoverStatus != null and q.handoverStatus == 0"> AND h.id IS NULL </if>
              <if test="q.handoverStatus != null and q.handoverStatus == 1"> AND h.id IS NOT NULL </if>
              <if test="deptIds != null">
                AND m.dept_id IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>
              </if>
            ORDER BY m.visit_date ASC, m.id ASC
            </script>
            """)
    IPage<QcOverdueDraftVO> selectOverdueDraftPage(IPage<QcOverdueDraftVO> page,
                                                   @Param("q") QcOverdueDraftPageQueryDTO query,
                                                   @Param("deptIds") List<Long> deptIds);

}
