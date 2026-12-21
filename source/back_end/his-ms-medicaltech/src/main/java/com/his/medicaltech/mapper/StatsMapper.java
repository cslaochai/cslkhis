package com.his.medicaltech.mapper;

import com.his.medicaltech.vo.StatsOverviewVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

/**
 * 报表统计聚合 Mapper（跨模块只读，全部裸 SQL，一处收口；列名已按 information_schema 逐字核对）。
 *
 * <p>科室下钻：deptId 可空，空 = 全院口径。仅对挂科室列的主表（挂号/住院/费用/处方）按 dept_id 收窄；
 * 结算账单、支付流水、发药记录、床位快照不挂科室列，维持全院口径，不加科室条件。
 *
 * <p>注意：包进 {@code <script>} 的语句按 XML 解析，比较符须转义（{@code &lt;&gt;} / {@code &lt;=} / {@code &lt;}）；
 * 未包 {@code <script>} 的纯文本语句保持裸符号，不转义。
 */
@Mapper
public interface StatsMapper {

    String NET = "SUM(f.amount)";

    /**
     * 费用类统计全部改查日汇总表 {@code biz_fee_daily_summary}
     * （按日 × 科室 × 项目类型 × 就诊类型预聚合，30 天约 3 万行 vs 明细 23 万行）。
     *
     * <p>汇总表是派生数据：没有 del_flag，维护时按天整段重算，明细里 {@code del_flag = 1}
     * 的行根本不会进汇总，所以这里不需要再过滤。{@code WHERE 1 = 1} 只是给后面的
     * {@code AND} 片段一个锚点，避免某个查询不带区间条件时拼出裸 {@code WHERE}。
     */
    String FEE_FROM = "FROM biz_fee_daily_summary f WHERE 1 = 1 ";
    /**
     * 日期区间条件走 {@code stat_date}（汇总表的日期列）。
     */
    String FEE_RANGE = "AND f.stat_date >= #{start} "
            + "AND f.stat_date &lt;= #{end} ";

    // 门诊（挂号信息，时间轴 visit_date）
    // 口径：regist_status 5-已退号不计入门诊量；初/复诊只认 visit_type（revisit_type 已废弃全 NULL）
    String DISCHARGE_WHERE = "a.del_flag = 0 AND a.admit_status &lt;&gt; 7 AND a.discharge_time IS NOT NULL "
            + "AND a.discharge_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND a.discharge_time &lt;= CONCAT(#{end}, ' 23:59:59') ";

    // 可选科室条件片段（<script> 内 <if> 解析；deptId 为空时整段不拼入）
    String DEPT_OP = "<if test=\"deptId != null\"> AND dept_id = #{deptId} </if>";
    String DEPT_IP = "<if test=\"deptId != null\"> AND a.dept_id = #{deptId} </if>";
    String DEPT_FEE = "<if test=\"deptId != null\"> AND f.dept_id = #{deptId} </if>";
    String DEPT_PRES = "<if test=\"deptId != null\"> AND dept_id = #{deptId} </if>";
    String DEPT_PRES_P = "<if test=\"deptId != null\"> AND p.dept_id = #{deptId} </if>";

    @Select("<script>SELECT COUNT(*) FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} " + DEPT_OP + "</script>")
    Long countRegistTotal(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} AND regist_status &lt;&gt; 5 " + DEPT_OP + "</script>")
    Long countVisit(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} AND regist_status = 5 " + DEPT_OP + "</script>")
    Long countCancel(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} AND regist_status &lt;&gt; 5 AND visit_type = 1 "
            + DEPT_OP + "</script>")
    Long countFirstVisit(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} AND regist_status &lt;&gt; 5 AND visit_type = 2 "
            + DEPT_OP + "</script>")
    Long countRevisit(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} AND regist_status &lt;&gt; 5 "
            + "AND medical_insurance_type IS NOT NULL AND medical_insurance_type &lt;&gt; '自费' "
            + "AND medical_insurance_type NOT LIKE '%商业%' " + DEPT_OP + "</script>")
    Long countInsurance(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT DATE_FORMAT(visit_date, '%m-%d') AS d, "
            + "SUM(CASE WHEN regist_status &lt;&gt; 5 THEN 1 ELSE 0 END) AS n, "
            + "SUM(CASE WHEN regist_status = 5 THEN 1 ELSE 0 END) AS cancels "
            + "FROM biz_appoint_info WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} "
            + DEPT_OP + " GROUP BY visit_date ORDER BY visit_date</script>")
    List<StatsOverviewVO.OpTrendRow> opTrend(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT IFNULL(dept_name, '未分配科室') AS name, COUNT(*) AS cnt "
            + "FROM biz_appoint_info WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} "
            + "AND regist_status &lt;&gt; 5 " + DEPT_OP + " GROUP BY name ORDER BY cnt DESC LIMIT 10</script>")
    List<StatsOverviewVO.NameCountRow> opDeptTop(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT regist_type AS code, COUNT(*) AS cnt FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} AND regist_status &lt;&gt; 5 "
            + DEPT_OP + " GROUP BY code ORDER BY code</script>")
    List<StatsOverviewVO.CodeCountRow> opTypeDist(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT regist_source AS code, COUNT(*) AS cnt FROM biz_appoint_info "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} AND regist_status &lt;&gt; 5 "
            + DEPT_OP + " GROUP BY code ORDER BY code</script>")
    List<StatsOverviewVO.CodeCountRow> opSourceDist(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    // 住院（入院记录）

    @Select("<script>SELECT CASE WHEN age IS NULL THEN '未填' WHEN age &lt; 1 THEN '婴儿(&lt;1)' "
            + "WHEN age &lt;= 14 THEN '儿童(1-14)' WHEN age &lt;= 40 THEN '青年(15-40)' "
            + "WHEN age &lt;= 65 THEN '中年(41-65)' ELSE '老年(65+)' END AS name, COUNT(*) AS cnt "
            + "FROM biz_appoint_info WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} "
            + "AND regist_status &lt;&gt; 5 " + DEPT_OP + " GROUP BY name ORDER BY cnt DESC</script>")
    List<StatsOverviewVO.NameCountRow> opAgeDist(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_admission a "
            + "WHERE a.del_flag = 0 AND a.admit_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND a.admit_time &lt;= CONCAT(#{end}, ' 23:59:59') " + DEPT_IP + "</script>")
    Long countAdmit(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_admission a WHERE " + DISCHARGE_WHERE + DEPT_IP + "</script>")
    Long countDischarge(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT IFNULL(SUM(GREATEST(TIMESTAMPDIFF(MINUTE, a.admit_time, a.discharge_time), 0) / 1440), 0) "
            + "FROM biz_admission a WHERE " + DISCHARGE_WHERE + DEPT_IP + "</script>")
    BigDecimal sumBedDays(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_admission a WHERE a.del_flag = 0 "
            + "AND a.admit_time &lt;= CONCAT(#{end}, ' 23:59:59') "
            + "AND (a.discharge_time IS NULL OR a.discharge_time > CONCAT(#{end}, ' 23:59:59')) "
            + DEPT_IP + "</script>")
    Long countInHospitalAt(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    /**
     * 在院与占用床位都是「当前时点」快照，不支持回看历史日期，也不随科室收窄。
     */
    @Select("SELECT IFNULL(SUM(CASE WHEN bed_status = 2 THEN 1 ELSE 0 END), 0) AS occupied, "
            + "IFNULL(SUM(CASE WHEN bed_status <> 0 THEN 1 ELSE 0 END), 0) AS total "
            + "FROM sys_bed WHERE del_flag = 0")
    StatsOverviewVO.BedStat bedStat();

    @Select("<script>SELECT DATE_FORMAT(d.dt, '%m-%d') AS d, SUM(d.admits) AS admits, SUM(d.discharges) AS discharges "
            + "FROM (SELECT DATE(a.admit_time) dt, COUNT(*) admits, 0 discharges FROM biz_admission a "
            + "WHERE a.del_flag = 0 AND a.admit_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND a.admit_time &lt;= CONCAT(#{end}, ' 23:59:59') " + DEPT_IP + " GROUP BY dt "
            + "UNION ALL "
            + "SELECT DATE(a.discharge_time) dt, 0 admits, COUNT(*) discharges FROM biz_admission a "
            + "WHERE " + DISCHARGE_WHERE + DEPT_IP + " GROUP BY DATE(a.discharge_time)) d "
            + "GROUP BY d.dt ORDER BY d.dt</script>")
    List<StatsOverviewVO.IpTrendRow> ipTrend(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT IFNULL(d.dept_name, '未分配科室') AS dept_name, "
            + "SUM(CASE WHEN a.admit_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND a.admit_time &lt;= CONCAT(#{end}, ' 23:59:59') THEN 1 ELSE 0 END) AS admits, "
            + "COUNT(*) AS discharges, "
            + "ROUND(AVG(GREATEST(TIMESTAMPDIFF(MINUTE, a.admit_time, a.discharge_time), 0) / 1440), 1) AS avg_los "
            + "FROM biz_admission a LEFT JOIN sys_department d ON d.id = a.dept_id AND d.del_flag = 0 "
            + "WHERE " + DISCHARGE_WHERE + DEPT_IP
            + " GROUP BY dept_name ORDER BY discharges DESC LIMIT 10</script>")
    List<StatsOverviewVO.IpDeptRow> ipDischargeDeptTop(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    // 住院结算（L2 出院结算账单 bill_type=4，排除 4-已作废）
    // 账单不挂科室列（encounter_id 与住院记录关联存在两套编号、关联不上），科室下钻时维持全院口径。

    @Select("SELECT COUNT(*) AS settle_count, IFNULL(SUM(s.total_amount), 0) AS total_amount, "
            + "IFNULL(SUM(s.pool_amount), 0) AS insurance_amount, "
            + "IFNULL(SUM(s.payable_amount), 0) AS patient_pay_amount, "
            + "IFNULL(SUM(GREATEST(s.payable_amount - s.paid_amount, 0)), 0) AS arrears_amount "
            + "FROM biz_settlement_bill s "
            + "WHERE s.del_flag = 0 AND s.encounter_type = 2 AND s.bill_type = 4 AND s.bill_status <> 4 "
            + "AND s.bill_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND s.bill_time <= CONCAT(#{end}, ' 23:59:59')")
    StatsOverviewVO.IpSettleSummary ipSettle(@Param("start") String start, @Param("end") String end);

    @Select("SELECT IFNULL(NULLIF(s.insurance_type, ''), IF(s.settlement_mode = 2, '医保未登记', '自费')) AS name, "
            + "COUNT(*) AS cnt "
            + "FROM biz_settlement_bill s "
            + "WHERE s.del_flag = 0 AND s.encounter_type = 2 AND s.bill_type = 4 AND s.bill_status <> 4 "
            + "AND s.bill_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND s.bill_time <= CONCAT(#{end}, ' 23:59:59') "
            + "GROUP BY name ORDER BY cnt DESC")
    List<StatsOverviewVO.NameCountRow> ipInsuranceDist(@Param("start") String start, @Param("end") String end);

    // 收入（L1 记账费用记账流水明细口径）

    @Select("<script>SELECT IFNULL(ROUND(" + NET + ", 2), 0) " + FEE_FROM + FEE_RANGE + DEPT_FEE + "</script>")
    BigDecimal sumRevenue(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT IFNULL(ROUND(" + NET + ", 2), 0) " + FEE_FROM + "AND f.item_type IN (2, 3, 4) " + FEE_RANGE + DEPT_FEE + "</script>")
    BigDecimal sumDrugRevenue(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    /**
     * item_type=8 耗材材料（字典 his_charge_item_type），与门诊/住院正交
     */
    @Select("<script>SELECT IFNULL(ROUND(" + NET + ", 2), 0) " + FEE_FROM + "AND f.item_type = 8 " + FEE_RANGE + DEPT_FEE + "</script>")
    BigDecimal sumMaterialRevenue(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    /**
     * 门诊/住院按 encounter_type 分（1-门诊 2-住院），不再靠 source_id 是否为空猜
     */
    @Select("<script>SELECT IFNULL(ROUND(" + NET + ", 2), 0) " + FEE_FROM + "AND f.encounter_type = 1 " + FEE_RANGE + DEPT_FEE + "</script>")
    BigDecimal sumOutpatientRevenue(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT IFNULL(ROUND(" + NET + ", 2), 0) " + FEE_FROM + "AND f.encounter_type = 2 " + FEE_RANGE + DEPT_FEE + "</script>")
    BigDecimal sumInpatientRevenue(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    /**
     * 收入按天趋势：{@code GROUP BY f.stat_date} 而不是按 DATE_FORMAT 表达式分组——
     * 按表达式分组必须建临时表，按索引列分组才能吃到 {@code uk_fee_daily} 的最左前缀。
     */
    @Select("<script>SELECT DATE_FORMAT(f.stat_date, '%m-%d') AS d, ROUND(" + NET + ", 2) AS amt "
            + FEE_FROM + FEE_RANGE + DEPT_FEE
            + " GROUP BY f.stat_date ORDER BY f.stat_date</script>")
    List<StatsOverviewVO.DateAmountRow> revTrend(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT CASE f.item_type WHEN 1 THEN '挂号费' WHEN 2 THEN '西药' WHEN 3 THEN '中成药' "
            + "WHEN 4 THEN '中药饮片' WHEN 5 THEN '检查' WHEN 6 THEN '检验' WHEN 7 THEN '治疗' WHEN 8 THEN '耗材材料' "
            + "ELSE CONCAT('其他(', f.item_type, ')') END AS name, "
            + "ROUND(" + NET + ", 2) AS amt "
            + FEE_FROM + FEE_RANGE + DEPT_FEE
            + " GROUP BY f.item_type ORDER BY f.item_type</script>")
    List<StatsOverviewVO.NameAmountRow> revTypeDist(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    /**
     * 科室收入 TOP10：两段式——内层只按 dept_id 聚合金额（index-only），外层补科室名。
     * 原来 {@code GROUP BY f.dept_name} 是按 varchar 快照分组，既走不了索引，
     * 又会让改过名的同一科室拆成两根柱子。
     */
    @Select("<script>SELECT COALESCE(NULLIF(TRIM(d.dept_name), ''), '未分配科室') AS name, t.amt FROM ("
            + "SELECT f.dept_id, ROUND(" + NET + ", 2) AS amt " + FEE_FROM + FEE_RANGE + DEPT_FEE
            + " GROUP BY f.dept_id) t "
            + "LEFT JOIN sys_department d ON d.id = t.dept_id AND d.del_flag = 0 "
            + "ORDER BY t.amt DESC LIMIT 10</script>")
    List<StatsOverviewVO.NameAmountRow> revDeptTop(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    /**
     * 支付方式构成（L3 流水口径）：一笔钱一行，amount 收正退负，
     * 所以同一渠道的退款会把该渠道金额往回冲，笔数是流水笔数而不是收费单数。
     * 支付流水不挂科室列，科室下钻时维持全院口径。
     */
    @Select("SELECT t.pay_method AS code, COUNT(*) AS cnt, IFNULL(ROUND(SUM(t.amount), 2), 0) AS amt "
            + "FROM biz_payment_txn t "
            + "WHERE t.del_flag = 0 AND t.txn_status = 1 "
            + "AND t.txn_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND t.txn_time <= CONCAT(#{end}, ' 23:59:59') "
            + "GROUP BY t.pay_method ORDER BY t.pay_method")
    List<StatsOverviewVO.CodeCountAmountRow> revPayDist(@Param("start") String start, @Param("end") String end);

    /**
     * 期间退费额（取退款流水绝对值）与退款流水笔数；支付流水不挂科室列，维持全院口径。
     */
    @Select("SELECT IFNULL(ROUND(SUM(-t.amount), 2), 0) FROM biz_payment_txn t "
            + "WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.direction = 2 "
            + "AND t.txn_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND t.txn_time <= CONCAT(#{end}, ' 23:59:59')")
    BigDecimal sumRefundAmount(@Param("start") String start, @Param("end") String end);

    @Select("SELECT COUNT(*) FROM biz_payment_txn t "
            + "WHERE t.del_flag = 0 AND t.txn_status = 1 AND t.direction = 2 "
            + "AND t.txn_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND t.txn_time <= CONCAT(#{end}, ' 23:59:59')")
    Long countRefundBill(@Param("start") String start, @Param("end") String end);

    // 药事

    @Select("<script>SELECT COUNT(*) FROM biz_prescription "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} "
            + "AND prescription_status >= 2 AND prescription_status &lt;&gt; 5 " + DEPT_PRES + "</script>")
    Long countPresc(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT COUNT(*) FROM biz_prescription "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} "
            + "AND prescription_status >= 2 AND prescription_status &lt;&gt; 5 AND prescription_source = #{source} "
            + DEPT_PRES + "</script>")
    Long countPrescBySource(@Param("start") String start, @Param("end") String end,
                            @Param("source") Integer source, @Param("deptId") Long deptId);

    @Select("<script>SELECT prescription_type AS code, COUNT(*) AS cnt, IFNULL(SUM(total_amount), 0) AS amt "
            + "FROM biz_prescription "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} "
            + "AND prescription_status >= 2 AND prescription_status &lt;&gt; 5 " + DEPT_PRES
            + " GROUP BY code ORDER BY code</script>")
    List<StatsOverviewVO.CodeCountAmountRow> phPrescTypeDist(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT IFNULL(SUM(return_count), 0) FROM biz_prescription "
            + "WHERE del_flag = 0 AND visit_date BETWEEN #{start} AND #{end} " + DEPT_PRES + "</script>")
    Long sumPrescReturnCount(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    @Select("<script>SELECT d.drug_name, IFNULL(d.specification, '') AS specification, IFNULL(d.unit, '') AS unit, "
            + "SUM(d.quantity) AS qty, ROUND(SUM(d.amount), 2) AS amt "
            + "FROM biz_prescription_detail d JOIN biz_prescription p "
            + "ON p.id = d.prescription_id AND p.del_flag = 0 "
            + "WHERE d.del_flag = 0 AND p.visit_date BETWEEN #{start} AND #{end} "
            + "AND p.prescription_status >= 2 AND p.prescription_status &lt;&gt; 5 "
            + "AND IFNULL(d.detail_status, 1) &lt;&gt; 3 " + DEPT_PRES_P
            + " GROUP BY d.drug_name, specification, unit ORDER BY amt DESC LIMIT 10</script>")
    List<StatsOverviewVO.DrugRankRow> phDrugTop(@Param("start") String start, @Param("end") String end, @Param("deptId") Long deptId);

    /**
     * 发药记录不挂科室列，科室下钻时维持全院口径。
     */
    @Select("SELECT DATE_FORMAT(dispensing_time, '%m-%d') AS d, ROUND(IFNULL(SUM(amount), 0), 2) AS amt "
            + "FROM biz_drug_dispensing "
            + "WHERE del_flag = 0 AND dispensing_status = 2 "
            + "AND dispensing_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND dispensing_time <= CONCAT(#{end}, ' 23:59:59') "
            + "GROUP BY d ORDER BY d")
    List<StatsOverviewVO.DateAmountRow> phDispTrend(@Param("start") String start, @Param("end") String end);

    @Select("SELECT COUNT(*) AS cnt, IFNULL(ROUND(SUM(amount), 2), 0) AS amt "
            + "FROM biz_drug_dispensing "
            + "WHERE del_flag = 0 AND dispensing_status = 3 "
            + "AND dispensing_time >= CONCAT(#{start}, ' 00:00:00') "
            + "AND dispensing_time <= CONCAT(#{end}, ' 23:59:59')")
    StatsOverviewVO.ReturnStat phReturnStat(@Param("start") String start, @Param("end") String end);
}
