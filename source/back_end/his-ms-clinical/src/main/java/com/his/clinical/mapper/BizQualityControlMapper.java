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
            COALESCE(m.record_no, r.record_no)         AS record_no,
            COALESCE(m.patient_no, r.patient_no)       AS patient_no,
            COALESCE(m.patient_name, r.patient_name)   AS patient_name,
            COALESCE(m.dept_name, r.dept_name)         AS dept_name,
            COALESCE(m.doctor_name, r.doctor_name)     AS doctor_name,
            r.record_type                              AS record_type,
            COALESCE(m.record_status, r.record_status) AS record_status
            """;

    /**
     * 按记录来源决定 JOIN 哪张病历表 ——
     * 这正是新增 record_source 要解决的问题：以前 record_id 是个不知道 JOIN 谁的裸 ID。
     *
     * <p>两个 LEFT JOIN 都带 {@code del_flag = 0}：病历被删了不该让质控单从列表里消失，
     * 只是它的病历号显示为空。
     */
    String QC_VO_JOINS = """
            FROM biz_quality_control q
            LEFT JOIN biz_medical_record   m ON q.record_source = 'OUTPATIENT' AND m.id = q.record_id AND m.del_flag = 0
            LEFT JOIN biz_inpatient_record r ON q.record_source = 'INPATIENT'  AND r.id = q.record_id AND r.del_flag = 0
            """;

    /**
     * 质控单分页
     *
     * <p>deptIds 是 DeptScopeProvider 收口后的科室集合（见 QualityControlServiceImpl#scopedDeptIds）：
     * null = 当前角色不限科室（全院）；非 null = 只能看集合内科室（按病历归属科室收口，
     * 质控单本身无科室列，取门诊/住院文书两表的 COALESCE）。
     */
    @Select("<script>" + "SELECT " + QC_VO_COLUMNS + QC_VO_JOINS + """
            WHERE q.del_flag = 0
              AND (#{q.patientId} IS NULL OR q.patient_id = #{q.patientId})
              AND (#{q.recordSource} IS NULL OR q.record_source = #{q.recordSource})
              AND (#{q.qcType} IS NULL OR q.qc_type = #{q.qcType})
              AND (#{q.triggerSource} IS NULL OR q.trigger_source = #{q.triggerSource})
              AND (#{q.qcStatus} IS NULL OR q.qc_status = #{q.qcStatus})
              AND (#{q.qcResult} IS NULL OR q.qc_result = #{q.qcResult})
              AND (#{q.keyword} IS NULL OR #{q.keyword} = ''
                   OR q.qc_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR r.record_no LIKE CONCAT('%', #{q.keyword}, '%')
                   OR m.patient_name LIKE CONCAT('%', #{q.keyword}, '%')
                   OR r.patient_name LIKE CONCAT('%', #{q.keyword}, '%'))
              <if test="deptIds != null"> AND COALESCE(m.dept_id, r.dept_id) IN
                <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach></if>
            ORDER BY q.qc_time DESC, q.id DESC
            </script>
            """)
    IPage<BizQualityControlVO> selectQcPage(IPage<BizQualityControlVO> page, @Param("q") QcPageQueryDTO query,
                                            @Param("deptIds") List<Long> deptIds);

    /**
     * 按 ID 读单张质控单（与分页查询同形）。执行质控与查看详情都必须走它，
     * 不能拿刚落库的实体直接搬字段 —— 实体里没有跨表快照。
     */
    @Select("SELECT " + QC_VO_COLUMNS + QC_VO_JOINS + """
            WHERE q.del_flag = 0 AND q.id = #{qcId}
            """)
    BizQualityControlVO selectQcById(@Param("qcId") Long qcId);

    /**
     * 门诊病历候选（待质控工作台）；deptIds 为科室数据权限收口集合（null = 全院）
     */
    @Select("""
            <script>
            SELECT 'OUTPATIENT' AS record_source, m.id AS record_id, m.record_no, m.patient_id, m.patient_no,
                   m.patient_name, m.gender, m.age, m.dept_name, m.doctor_name,
                   CAST(NULL AS SIGNED) AS record_type, m.record_status,
                   CAST(m.visit_date AS DATETIME) AS record_time,
                   q.id AS last_qc_id, q.qc_no AS last_qc_no, q.qc_time AS last_qc_time,
                   q.score AS last_score, q.severity_max AS last_severity_max, q.qc_result AS last_result
            FROM biz_medical_record m
            LEFT JOIN biz_quality_control q ON q.id = (
                SELECT q2.id FROM biz_quality_control q2
                WHERE q2.del_flag = 0 AND q2.record_source = 'OUTPATIENT' AND q2.record_id = m.id
                ORDER BY q2.qc_time DESC, q2.id DESC LIMIT 1)
            WHERE m.del_flag = 0
              AND (#{q.recordStatus} IS NULL OR m.record_status = #{q.recordStatus})
              AND (#{q.onlyUnQced} IS NULL OR #{q.onlyUnQced} = FALSE OR q.id IS NULL)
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
     */
    @Select("""
            <script>
            SELECT 'INPATIENT' AS record_source, r.id AS record_id, r.record_no, r.patient_id, r.patient_no,
                   r.patient_name, r.gender, r.age, r.dept_name, r.doctor_name,
                   r.record_type, r.record_status, r.record_time,
                   q.id AS last_qc_id, q.qc_no AS last_qc_no, q.qc_time AS last_qc_time,
                   q.score AS last_score, q.severity_max AS last_severity_max, q.qc_result AS last_result
            FROM biz_inpatient_record r
            LEFT JOIN biz_quality_control q ON q.id = (
                SELECT q2.id FROM biz_quality_control q2
                WHERE q2.del_flag = 0 AND q2.record_source = 'INPATIENT' AND q2.record_id = r.id
                ORDER BY q2.qc_time DESC, q2.id DESC LIMIT 1)
            WHERE r.del_flag = 0
              AND (#{q.recordStatus} IS NULL OR r.record_status = #{q.recordStatus})
              AND (#{q.recordType} IS NULL OR r.record_type = #{q.recordType})
              AND (#{q.onlyUnQced} IS NULL OR #{q.onlyUnQced} = FALSE OR q.id IS NULL)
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
            FROM biz_quality_control
            WHERE del_flag = 0
            <if test="deptIds != null"> AND (
                 EXISTS (SELECT 1 FROM biz_medical_record m WHERE m.del_flag = 0
                         AND biz_quality_control.record_source = 'OUTPATIENT' AND m.id = biz_quality_control.record_id
                         AND m.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>)
              OR EXISTS (SELECT 1 FROM biz_inpatient_record r WHERE r.del_flag = 0
                         AND biz_quality_control.record_source = 'INPATIENT' AND r.id = biz_quality_control.record_id
                         AND r.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>)
            )</if>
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
            FROM biz_quality_control_issue
            WHERE 1 = 1
            <if test="deptIds != null"> AND (
                 EXISTS (SELECT 1 FROM biz_medical_record m WHERE m.del_flag = 0
                         AND biz_quality_control_issue.record_source = 'OUTPATIENT' AND m.id = biz_quality_control_issue.record_id
                         AND m.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>)
              OR EXISTS (SELECT 1 FROM biz_inpatient_record r WHERE r.del_flag = 0
                         AND biz_quality_control_issue.record_source = 'INPATIENT' AND r.id = biz_quality_control_issue.record_id
                         AND r.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>)
            )</if>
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
            FROM biz_quality_control_issue
            WHERE 1 = 1
            <if test="deptIds != null"> AND (
                 EXISTS (SELECT 1 FROM biz_medical_record m WHERE m.del_flag = 0
                         AND biz_quality_control_issue.record_source = 'OUTPATIENT' AND m.id = biz_quality_control_issue.record_id
                         AND m.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>)
              OR EXISTS (SELECT 1 FROM biz_inpatient_record r WHERE r.del_flag = 0
                         AND biz_quality_control_issue.record_source = 'INPATIENT' AND r.id = biz_quality_control_issue.record_id
                         AND r.dept_id IN <foreach collection="deptIds" item="d" open="(" separator="," close=")">#{d}</foreach>)
            )</if>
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
     * 质控单汇总：窗口期内的总数、通过数、否决数、甲乙级数与平均分。
     *
     * <p>通过/等级口径与 {@code QcRuleEngine} 一致：最高严重度 &lt; 2 才算通过，
     * 有否决项（=3）必为丙级，不参与甲乙级统计。
     */
    @Select("""
            SELECT COUNT(*) AS totalQc,
                   SUM(CASE WHEN severity_max < 2 THEN 1 ELSE 0 END) AS passQc,
                   SUM(CASE WHEN severity_max >= 3 THEN 1 ELSE 0 END) AS vetoQc,
                   SUM(CASE WHEN severity_max < 2 AND score >= 90 THEN 1 ELSE 0 END) AS gradeAQc,
                   SUM(CASE WHEN severity_max < 2 AND score >= 75 AND score < 90 THEN 1 ELSE 0 END) AS gradeBQc,
                   ROUND(AVG(score), 1) AS avgScore
            FROM biz_quality_control
            WHERE del_flag = 0
              AND create_time >= #{since}
            """)
    QcIndicatorVO selectQcIndicator(@Param("since") LocalDateTime since);

    /**
     * 窗口期内跑过质控的住院文书数（时限达标率分母）。
     */
    @Select("""
            SELECT COUNT(DISTINCT q.record_id) AS inpatientQc
            FROM biz_quality_control q
            WHERE q.del_flag = 0
              AND q.record_source = 'INPATIENT'
              AND q.create_time >= #{since}
            """)
    QcIndicatorVO countInpatientQc(@Param("since") LocalDateTime since);

    /**
     * 命中时限规则（F06 入院记录 24h / F07 首次病程 8h / F08 出院记录 24h）的住院文书数。
     */
    @Select("""
            SELECT COUNT(DISTINCT q.record_id) AS deadlineViolation
            FROM biz_quality_control q
            JOIN biz_quality_control_issue i ON i.qc_id = q.id
            WHERE q.del_flag = 0
              AND q.record_source = 'INPATIENT'
              AND q.create_time >= #{since}
              AND i.rule_code IN ('F06', 'F07', 'F08')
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
     */
    @Select("""
            SELECT COALESCE(r.dept_name, m.dept_name, '未知科室') AS deptName,
                   COUNT(*) AS totalQc,
                   SUM(CASE WHEN q.severity_max < 2 THEN 1 ELSE 0 END) AS passQc,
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
     * 7 日归档率：分母是已出院的病历（按住院登记 admission_id 去重），
     * 分子是出院后 7 日内完成归档的。未归档的一律计入未达标，不从这里剔除，
     * 否则拖两个月的病历反而抬高比率。
     */
    @Select("""
            SELECT COUNT(DISTINCT r.admission_id) AS archiveTotal,
                   COUNT(DISTINCT CASE WHEN r.archive_time IS NOT NULL
                        AND TIMESTAMPDIFF(DAY, s.discharge_time, r.archive_time) <= 7
                        THEN r.admission_id END) AS archiveOnTime
            FROM biz_inpatient_record r
            JOIN biz_inpatient_summary s
                 ON s.admission_id = r.admission_id AND s.del_flag = 0
            WHERE r.del_flag = 0
              AND s.discharge_time IS NOT NULL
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
