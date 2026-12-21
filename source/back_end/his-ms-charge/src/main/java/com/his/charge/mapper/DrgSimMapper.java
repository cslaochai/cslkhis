package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.DrgSimResult;
import com.his.charge.vo.CcMccRowVO;
import com.his.charge.vo.DrgDiagPrefixVO;
import com.his.charge.vo.DrgAdrgRowVO;
import com.his.charge.vo.DrgGroupRowVO;
import com.his.charge.vo.DrgMdcRowVO;
import com.his.charge.vo.DrgRegroupCandidateVO;
import com.his.charge.vo.DrgSchemeDataHealthVO;
import com.his.charge.vo.DrgSchemeRowVO;
import com.his.charge.vo.DrgSetRowVO;
import com.his.charge.vo.DrgSummaryListRowVO;
import com.his.charge.vo.DrgSummaryRowVO;
import com.his.charge.vo.InsuranceUploadPayloadVO;
import com.his.charge.vo.SettlementDiagnosisVO;
import com.his.charge.vo.SettlementOperationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DRG 模拟 Mapper：模拟结果走 MP，病案首页与分组方案目录（三级目录 + 码集合 + 并发症合并症）跨模块只读走裸 SQL。
 */
@Mapper
public interface DrgSimMapper extends BaseMapper<DrgSimResult> {

    /**
     * 病案首页 + 实际费用（首页快照优先，没有再看出院结算账单；单条模拟/批量模拟共用）。
     *
     * <p>费用用标量子查询而不是 LEFT JOIN 账单表：一次住院除了出院结算还可能有中途结算账单，
     * join 会把一行首页放大成多行，DRG 模拟就凭空多出几个病例。</p>
     * <p>取的维度是规则 DSL 要用的那几列（性别/年龄与单位/出生体重）；住院天数与手术编码
     * 由结果行快照或明细查询另取，官方规则不看它们。</p>
     */
    String SUMMARY_SELECT = """
            SELECT s.id AS summaryId, s.patient_name AS patientName,
                   s.admission_id AS admissionId, s.gender AS gender, s.age AS age, s.age_unit AS ageUnit,
                   s.main_diagnosis_code AS mainDiagnosisCode, s.main_diagnosis_name AS mainDiagnosisName,
                   (SELECT d.yb_code FROM biz_inpatient_diagnosis d
                     WHERE d.del_flag = 0 AND d.diag_type = 1 AND d.admission_id = s.admission_id
                       AND d.yb_code IS NOT NULL AND d.yb_code <> ''
                     ORDER BY d.seq_no, d.id LIMIT 1) AS mainDiagnosisYbCode,
                   s.is_surgery AS isSurgery, s.inpatient_days AS inpatientDays,
                   s.birth_weight AS birthWeight,
                   IFNULL(IFNULL(s.total_amount, (
                       SELECT SUM(b.total_amount) FROM biz_settlement_bill b
                        WHERE b.del_flag = 0 AND b.encounter_type = 2 AND b.bill_type = 4
                          AND b.bill_status <> 4 AND b.encounter_id = s.admission_id)), 0) AS actualAmount
              FROM biz_inpatient_summary s
             WHERE s.del_flag = 0
            """;

    @Select(SUMMARY_SELECT + " AND s.id = #{summaryId} LIMIT 1")
    DrgSummaryRowVO selectSummary(@Param("summaryId") Long summaryId);

    /**
     * 通过住院 encounterId（= 首页 admission_id）查病案首页。
     *
     * <p>一次住院只允许一份有效首页，直接 LIMIT 1；没有返回 null —— 由调用方决定是报错还是跳过。
     */
    @Select(SUMMARY_SELECT + " AND s.admission_id = #{encounterId} LIMIT 1")
    DrgSummaryRowVO selectSummaryByEncounter(@Param("encounterId") Long encounterId);

    @Select(SUMMARY_SELECT + " ORDER BY s.id DESC LIMIT #{limit}")
    List<DrgSummaryRowVO> selectSummaries(@Param("limit") int limit);

    /**
     * 出院后还没分组的首页（自动补跑候选）：已出院 + 主诊断已编码 + 当前版本无结果行。
     *
     * <p>为什么按「首页有没有结果行」而不是按结算账单判断：分组是首页维度的产物，
     * 一次住院可能有多张结算账单（中途结算 + 出院结算），按账单判断会把同一病例重跑多次。
     */
    @Select("""
            SELECT s.id AS summaryId, s.admission_id AS admissionId, s.patient_id AS patientId,
                   s.patient_name AS patientName, s.main_diagnosis_code AS mainDiagCode
              FROM biz_inpatient_summary s
              LEFT JOIN biz_drg_sim_result r
                     ON r.summary_id = s.id AND r.version = #{version} AND r.del_flag = 0
             WHERE s.del_flag = 0 AND s.discharge_time IS NOT NULL
               AND s.main_diagnosis_code IS NOT NULL AND s.main_diagnosis_code <> ''
               AND r.id IS NULL
             ORDER BY s.discharge_time DESC, s.id DESC
             LIMIT #{limit}
            """)
    List<DrgRegroupCandidateVO> listPendingRegroup(@Param("version") String version, @Param("limit") int limit);

    /**
     * 出院后主诊断仍未编码的首页（转编码待办候选）。
     *
     * <p>{@code days} 限定在最近 N 天内：存量历史首页（dev 库里常年挂着几百条空编码）不该
     * 在开关第一次打开时把编码员的收件箱一次性刷满，历史欠账由病案室的专项清理处理。
     */
    @Select("""
            SELECT s.id AS summaryId, s.admission_id AS admissionId, s.patient_id AS patientId,
                   s.patient_name AS patientName, s.main_diagnosis_code AS mainDiagCode
              FROM biz_inpatient_summary s
             WHERE s.del_flag = 0 AND s.discharge_time IS NOT NULL
               AND s.discharge_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY)
               AND (s.main_diagnosis_code IS NULL OR s.main_diagnosis_code = '')
             ORDER BY s.discharge_time DESC, s.id DESC
             LIMIT #{limit}
            """)
    List<DrgRegroupCandidateVO> listUncodedDischarged(@Param("days") int days, @Param("limit") int limit);

    /**
     * 首页出院时间：自动重跑只在「已出院」的首页上做，在院草稿随保存反复重跑没有意义。
     *
     * @return 未出院 / 首页不存在返回 {@code null}
     */
    /**
     * 已出组但没进组的存量结果（sim_status 2-未分组 / 3-歧义组）→ 编码质量待办候选。
     *
     * <p>为什么单列这一类：补跑扫描按「还没有结果行」取候选，这些病案已经有结果行（组号 0000 或 ?QY），
     * 永远不会再被扫到 —— 缺了这条，227 条「已出组但未入组」的病案在收件箱里没有任何人负责。
     */
    @Select("""
            SELECT s.id AS summaryId, s.admission_id AS admissionId, s.patient_id AS patientId,
                   s.patient_name AS patientName, s.main_diagnosis_code AS mainDiagCode
              FROM biz_drg_sim_result r
              JOIN biz_inpatient_summary s ON s.id = r.summary_id AND s.del_flag = 0
             WHERE r.del_flag = 0 AND r.version = #{version}
               AND r.sim_status IN (2, 3)
               AND s.discharge_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY)
             ORDER BY r.update_time DESC, s.id DESC
             LIMIT #{limit}
            """)
    List<DrgRegroupCandidateVO> listNotGrouped(@Param("version") String version,
                                              @Param("days") int days, @Param("limit") int limit);

    @Select("SELECT s.discharge_time FROM biz_inpatient_summary s "
            + " WHERE s.del_flag = 0 AND s.admission_id = #{encounterId} LIMIT 1")
    LocalDateTime dischargeTimeOfEncounter(@Param("encounterId") Long encounterId);

    /**
     * 已出组但未入组、且主诊断是「位数不足」的缩写码 → 重算候选。
     *
     * <p>这批是历史欠账：结果行是短码未归一之前写下的（0000），补跑只扫「没有结果行」永远轮不到它们。
     * 加 6 小时冷却，避免同一批每 5 分钟反复重算。
     */
    @Select("""
            SELECT s.id AS summaryId, s.admission_id AS admissionId, s.patient_id AS patientId,
                   s.patient_name AS patientName, s.main_diagnosis_code AS mainDiagCode
              FROM biz_drg_sim_result r
              JOIN biz_inpatient_summary s ON s.id = r.summary_id AND s.del_flag = 0
             WHERE r.del_flag = 0 AND r.version = #{version} AND r.sim_status IN (2, 3)
               AND s.discharge_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY)
               AND CHAR_LENGTH(REPLACE(s.main_diagnosis_code, '.', '')) < 6
               AND r.update_time < DATE_SUB(NOW(), INTERVAL #{coolHours} HOUR)
             ORDER BY s.discharge_time DESC, s.id DESC
             LIMIT #{limit}
            """)
    List<DrgRegroupCandidateVO> listShortCodeUngrouped(@Param("version") String version,
                                                      @Param("days") int days,
                                                      @Param("coolHours") int coolHours,
                                                      @Param("limit") int limit);

    /**
     * 已出组未入组的真实条数（列表查询有 batch 上限，待办文案要用全量数，不能拿「前 50」当真数）
     */
    @Select("""
            SELECT COUNT(*)
              FROM biz_drg_sim_result r
              JOIN biz_inpatient_summary s ON s.id = r.summary_id AND s.del_flag = 0
             WHERE r.del_flag = 0 AND r.version = #{version} AND r.sim_status IN (2, 3)
               AND s.discharge_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY)
            """)
    int countNotGrouped(@Param("version") String version, @Param("days") int days);

    /**
     * 3 位缩写码 → 同名 6 位标准码（最多返回 3 个候选，调用方只认唯一命中）。
     *
     * <p>病案首页里混着两套码：{@code code_std = 0} 的院内历史缩写码（如 {@code I50.9 心力衰竭}），
     * 和 {@code code_std = 1} 的医保 2.0 标准码（如 {@code I50.900 心力衰竭}）。DRG 目录按 6 位码收录，
     * 拿 {@code I50.9} 去精确比对必然「未命中任何 MDC」，这是 dev 库里 20/21 例未入组的真因。
     *
     * <p>只按「同名」归一、且只接受唯一候选：多个候选说明缩写码本身分不清亚目，交给编码员补录，
     * 不替临床猜。
     */
    @Select("""
            SELECT DISTINCT i.icd_code
              FROM sys_icd10 i
             WHERE i.del_flag = 0 AND i.status = 1 AND i.code_std = 1
               AND CHAR_LENGTH(REPLACE(i.icd_code, '.', '')) = 6
               AND i.icd_name = (SELECT s.icd_name FROM sys_icd10 s
                                  WHERE s.del_flag = 0 AND s.status = 1 AND s.icd_code = #{code} LIMIT 1)
             LIMIT 3
            """)
    List<String> standardCodesOfShortCode(@Param("code") String code);

    /**
     * 可模拟首页列表（带已有模拟结果标记，结果按版本隔离）
     *
     * <p>只取主诊断已编码的首页：分组第一事实是主诊断，没有 ICD 的首页进来只会渲染成
     * 「编码缺失，需补录」的死行（dev 库里 338 条首页有 288 条如此），把在院草稿顶到最上面。</p>
     */
    @Select("""
            SELECT s.id AS summaryId, s.patient_name AS patientName, s.dept_name AS deptName,
                   s.discharge_time AS dischargeTime,
                   s.main_diagnosis_code AS mainDiagnosisCode, s.main_diagnosis_name AS mainDiagnosisName,
                   s.is_surgery AS isSurgery, r.drg_code AS drgCode, r.profit_amount AS profitAmount
              FROM biz_inpatient_summary s
              LEFT JOIN biz_drg_sim_result r ON r.summary_id = s.id AND r.version = #{version} AND r.del_flag = 0
             WHERE s.del_flag = 0 AND s.main_diagnosis_code IS NOT NULL AND s.main_diagnosis_code <> ''
             ORDER BY s.update_time DESC, s.id DESC
             LIMIT #{limit}
            """)
    List<DrgSummaryListRowVO> summaryList(@Param("limit") int limit, @Param("version") String version);

    /**
     * DRG 细分组目录（含规则原文与 ADRG 内排序；组表页与分组方案快照共用这一条查询）
     */
    @Select("""
            SELECT id, drg_code AS drgCode, drg_name AS drgName, mdc_code AS mdcCode, adrg_code AS adrgCode,
                   drg_rule AS drgRule, sort_no AS sortNo, row_kind AS rowKind,
                   weight, pay_standard AS payStandard, source, version, status
              FROM biz_drg_group WHERE del_flag = 0 AND status = 1 AND version = #{version} ORDER BY sort_no, drg_code
            """)
    List<DrgGroupRowVO> groupList(@Param("version") String version);

    /**
     * MDC 目录（官方判定顺序：先按 group_step 排先期分组，再按 sort_no）
     */
    @Select("""
            SELECT mdc_code AS mdcCode, mdc_name AS mdcName, mdc_rule AS mdcRule,
                   pre_group_flag AS preGroupFlag, group_step AS groupStep,
                   rule_source AS ruleSource, verified, sort_no AS sortNo
              FROM biz_drg_mdc WHERE del_flag = 0 AND status = 1 AND version = #{version}
             ORDER BY group_step, sort_no
            """)
    List<DrgMdcRowVO> mdcList(@Param("version") String version);

    /**
     * ADRG 目录（按 MDC 内判定顺序）
     */
    @Select("""
            SELECT adrg_code AS adrgCode, adrg_name AS adrgName, adrg_rule AS adrgRule,
                   mdc_code AS mdcCode, sort_no AS sortNo, row_kind AS rowKind
              FROM biz_drg_adrg WHERE del_flag = 0 AND status = 1 AND version = #{version} ORDER BY sort_no
            """)
    List<DrgAdrgRowVO> adrgList(@Param("version") String version);

    /**
     * 分组方案头（标准来源、规则可信度、官方预期规模）
     *
     * <p>本表只回答"有哪些版本"，不回答"哪版是默认"：默认版本只由「医保付费」参数（sys_config）+ Redis 决定。
     */
    @Select("""
            SELECT version, scheme_code AS schemeCode, scheme_name AS schemeName, standard_no AS standardNo,
                   publish_date AS publishDate, effective_date AS effectiveDate, source_file AS sourceFile,
                   rule_source AS ruleSource, verified,
                   expected_mdc AS expectedMdc, expected_adrg AS expectedAdrg, expected_drg AS expectedDrg,
                   status
              FROM biz_drg_scheme WHERE del_flag = 0 AND version = #{version} LIMIT 1
            """)
    DrgSchemeRowVO scheme(@Param("version") String version);

    /**
     * 规则引用的码集合（集合编号 → 精确码，含 CC/MCC 排除组）
     */
    @Select("""
            SELECT set_code AS setCode, icd_code AS icdCode
              FROM biz_drg_set WHERE del_flag = 0 AND status = 1 AND version = #{version}
            """)
    List<DrgSetRowVO> setList(@Param("version") String version);

    /**
     * 主手术编码列表（is_main=1，首页可标多条）
     */
    @Select("""
            SELECT operation_code FROM biz_inpatient_operation
             WHERE del_flag = 0 AND is_main = 1 AND admission_id = #{admissionId}
            """)
    List<String> selectMainOperCodes(@Param("admissionId") Long admissionId);

    /**
     * 其他手术编码列表（规则里的 QTSS，与主手术合成「手术清单」参与联合手术判定）
     */
    @Select("""
            SELECT operation_code FROM biz_inpatient_operation
             WHERE del_flag = 0 AND is_main = 0 AND admission_id = #{admissionId}
            """)
    List<String> selectOtherOperCodes(@Param("admissionId") Long admissionId);

    /**
     * 其他诊断编码列表（diag_type=2）
     *
     * <p>优先取医保贯标码：CC/MCC 目录按贯标码收录，拿临床码去比会把本该升档的病例判成不伴合并症。
     * 该诊断还没贯标时退回临床码，至少不丢这一条事实。
     */
    @Select("""
            SELECT IFNULL(NULLIF(yb_code, ''), icd_code) FROM biz_inpatient_diagnosis
             WHERE del_flag = 0 AND diag_type = 2 AND admission_id = #{admissionId}
            """)
    List<String> selectOtherDiagCodes(@Param("admissionId") Long admissionId);

    /**
     * 临床诊断码 → 医保贯标码（sys_icd_mapping.src_kind=1）
     *
     * <p>大小写不敏感：医保 2.0 扩展位规范是小写 x，院内字典与历史映射里混着大写 X。
     * 查不到返回 null，由调用方决定退回临床码还是判未入组，不在这里编造映射。
     */
    @Select("""
            SELECT yb_code FROM sys_icd_mapping
             WHERE del_flag = 0 AND src_kind = 1
               AND UPPER(src_code) = UPPER(#{code})
               AND yb_code IS NOT NULL AND yb_code <> ''
             LIMIT 1
            """)
    String ybCodeOfDiagCode(@Param("code") String code);

    /**
     * 病案诊断明细（带名称与入院病情，喂医保 4101 用）
     *
     * <p>医保端的分组事实就靠这张明细：只报一条主诊断，其他诊断里的 MCC/CC 丢光，
     * 分出来的组必然比本院预判低一档。
     *
     * <p>码取 {@code yb_code}（医保版贯标码）而不是 {@code icd_code}：后者是院内临床码，
     * 医保端不认。为空时传空串交给上传前校验拦住，不回退临床码冒充贯标码。
     */
    @Select("""
            SELECT diag_type AS diagType, IFNULL(yb_code, '') AS diagCode, icd_name AS diagName,
                   admit_condition AS admitCondition
              FROM biz_inpatient_diagnosis
             WHERE del_flag = 0 AND admission_id = #{admissionId}
             ORDER BY diag_type, seq_no, id
            """)
    List<InsuranceUploadPayloadVO.Diag> selectDiagRows(@Param("admissionId") Long admissionId);

    /**
     * 病案手术操作明细（主手术排第一，喂医保 4101 用）
     *
     * <p>同诊断：码取 {@code yb_code}，不回退 {@code operation_code}。
     */
    @Select("""
            SELECT IFNULL(yb_code, '') AS operCode, operation_name AS operName,
                   IF(is_main = 1, 1, seq_no) AS operSeq,
                   DATE_FORMAT(operation_date, '%Y-%m-%d') AS operDate
              FROM biz_inpatient_operation
             WHERE del_flag = 0 AND admission_id = #{admissionId}
             ORDER BY is_main DESC, seq_no, id
            """)
    List<InsuranceUploadPayloadVO.Oper> selectOperRows(@Param("admissionId") Long admissionId);

    /**
     * 病案首页诊断明细（清单还没维护编码明细时，详情页用它把临床码/入院病情/CC·MCC 列全）。
     *
     * <p>与 {@link #selectDiagRows} 的区别：那条喂 4101，只取贯标码；这条看账，临床码必须带出来，
     * 否则页面上只剩一个医保码，看不出这单靠什么分 DRG 组。
     */
    @Select("""
            SELECT diag_type AS diagType, seq_no AS seqNo, icd_code AS icdCode, icd_name AS icdName,
                   yb_code AS ybCode, admit_condition AS admitCondition, cc_level AS ccLevel
              FROM biz_inpatient_diagnosis
             WHERE del_flag = 0 AND admission_id = #{admissionId}
             ORDER BY diag_type, seq_no, id
            """)
    List<SettlementDiagnosisVO> selectCaseDiagnoses(@Param("admissionId") Long admissionId);

    /**
     * 病案首页手术操作明细（口径同上：临床码、级别、主手术标记一起带出）
     */
    @Select("""
            SELECT seq_no AS seqNo, operation_code AS operCode, operation_name AS operName,
                   yb_code AS ybCode, operation_level AS operLevel, is_main AS isMain,
                   operation_date AS operDate
              FROM biz_inpatient_operation
             WHERE del_flag = 0 AND admission_id = #{admissionId}
             ORDER BY is_main DESC, seq_no, id
            """)
    List<SettlementOperationVO> selectCaseOperations(@Param("admissionId") Long admissionId);

    /**
     * 并发症合并症级别（目录判定，不靠手工填）：同一归一码在启用版本里的 CC/MCC 归属。
     *
     * <p>病案首页的 cc_level 常年空着，而 CC/MCC 本来就是按目录判出来的——详情页不能因为首页没填就显示"-"。
     */
    @Select("""
            SELECT c.cc_level FROM biz_drg_ccmcc c
             WHERE c.del_flag = 0 AND c.status = 1 AND c.version = #{version}
               AND REPLACE(REPLACE(UPPER(c.icd_code), '.', ''), ' ', '')
                   = REPLACE(REPLACE(UPPER(#{code}), '.', ''), ' ', '')
             LIMIT 1
            """)
    String ccLevelOf(@Param("version") String version, @Param("code") String code);

    /**
     * 并发症合并症目录（启用的，含每行挂的排除组编号）
     */
    @Select("""
            SELECT icd_code AS icdCode, cc_level AS ccLevel, excl_group AS exclGroup
              FROM biz_drg_ccmcc WHERE del_flag = 0 AND status = 1 AND version = #{version}
            """)
    List<CcMccRowVO> ccmccList(@Param("version") String version);

    /**
     * 诊断编码在字典里的口径归属（1-存在医保版贯标码 0-只有历史缩写码 null-字典无此码）。
     *
     * <p>按归一口径比较（去点、去空格、大写）：首页存的是字典原样（如 J18.001），分组事实存的是
     * 归一码（J18001），直接等值查询永远查不到。取 MAX 而不是 LIMIT 1：同一归一码若同时存在贯标行与
     * 历史行，说明该码本身能被官方集合命中，不该提示改码。
     */
    @Select("""
            SELECT MAX(code_std) FROM sys_icd10
             WHERE del_flag = 0
               AND REPLACE(REPLACE(UPPER(icd_code), '.', ''), ' ', '') = #{code}
            """)
    Integer diagCodeStd(@Param("code") String code);

    /**
     * 手术操作编码在字典里的口径归属，口径同上（sys_icd9cm3 的编码列是 op_code）
     */
    @Select("""
            SELECT MAX(code_std) FROM sys_icd9cm3
             WHERE del_flag = 0
               AND REPLACE(REPLACE(UPPER(op_code), '.', ''), ' ', '') = #{code}
            """)
    Integer operCodeStd(@Param("code") String code);

    /**
     * 检查目标 DI 集合是否存在（MDCA 先期分组等特殊 MDC 没有主诊断集合）
     */
    @Select("""
            SELECT COUNT(*) FROM biz_drg_set
             WHERE del_flag = 0 AND status = 1 AND version = #{version} AND set_code = #{setCode}
            """)
    int diagPrefixExists(@Param("version") String version, @Param("setCode") String setCode);

    /**
     * 实时聚合 DI_xxx 集合的 ICD-10 前3位前缀分布（只读，仅用于前端目录页展示提示）。
     *
     * <p>ICD-10 编码的前3位是章节编号（如 G40=癫痫、G93=其他神经系统疾患），
     * 直接对前3位分组统计即可，避免硬编码范围不准的问题。
     */
    @Select("""
            SELECT SUBSTR(icd_code, 1, 3) AS prefix, COUNT(*) AS count
              FROM biz_drg_set
             WHERE del_flag = 0 AND status = 1 AND version = #{version} AND set_code = #{setCode}
             GROUP BY SUBSTR(icd_code, 1, 3)
             ORDER BY prefix
            """)
    List<DrgDiagPrefixVO> diagPrefixes(@Param("version") String version, @Param("setCode") String setCode);

    /**
     * 方案数据健康度：启用行数 + 层级一致性 + 排除组引用，一条 SQL 取证。
     *
     * <p>用子查询而不是 JOIN 拼多个计数，避免不同基数相乘导致计数失真。
     */
    @Select("""
            SELECT
              (SELECT COUNT(*) FROM biz_drg_mdc   WHERE version = #{v} AND del_flag = 0 AND status = 1) AS mdcEnabled,
              (SELECT COUNT(*) FROM biz_drg_adrg  WHERE version = #{v} AND del_flag = 0 AND status = 1) AS adrgEnabled,
              (SELECT COUNT(*) FROM biz_drg_group WHERE version = #{v} AND del_flag = 0 AND status = 1) AS groupEnabled,
              (SELECT COUNT(*) FROM biz_drg_ccmcc WHERE version = #{v} AND del_flag = 0 AND status = 1) AS ccmccEnabled,
              (SELECT COUNT(*) FROM biz_drg_set   WHERE version = #{v} AND del_flag = 0 AND status = 1) AS setEnabled,
              (SELECT COUNT(*) FROM biz_drg_group g
                 JOIN biz_drg_adrg a
                   ON a.adrg_code = g.adrg_code AND a.version = g.version AND a.del_flag = 0
                WHERE g.version = #{v} AND g.del_flag = 0 AND g.mdc_code <> a.mdc_code) AS groupMdcMismatch,
              (SELECT COUNT(DISTINCT c.excl_group) FROM biz_drg_ccmcc c
                WHERE c.version = #{v} AND c.del_flag = 0 AND c.excl_group IS NOT NULL
                  AND NOT EXISTS (SELECT 1 FROM biz_drg_set s
                                   WHERE s.version = c.version AND s.del_flag = 0
                                     AND s.set_code = c.excl_group)) AS missingExclSets
            """)
    DrgSchemeDataHealthVO dataHealth(@Param("v") String version);
}
