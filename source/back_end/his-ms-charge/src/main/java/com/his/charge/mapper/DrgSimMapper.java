package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.DrgSimResult;
import com.his.charge.vo.CcMccRowVO;
import com.his.charge.vo.DrgDiagPrefixVO;
import com.his.charge.vo.DrgAdrgRowVO;
import com.his.charge.vo.DrgGroupRowVO;
import com.his.charge.vo.DrgMdcRowVO;
import com.his.charge.vo.DrgSchemeDataHealthVO;
import com.his.charge.vo.DrgSchemeRowVO;
import com.his.charge.vo.DrgSetRowVO;
import com.his.charge.vo.DrgSummaryListRowVO;
import com.his.charge.vo.DrgSummaryRowVO;
import com.his.charge.vo.InsuranceUploadPayloadVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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
     */
    @Select("""
            SELECT icd_code FROM biz_inpatient_diagnosis
             WHERE del_flag = 0 AND diag_type = 2 AND admission_id = #{admissionId}
            """)
    List<String> selectOtherDiagCodes(@Param("admissionId") Long admissionId);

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
