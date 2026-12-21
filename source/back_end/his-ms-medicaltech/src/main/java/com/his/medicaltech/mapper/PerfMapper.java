package com.his.medicaltech.mapper;

import com.his.medicaltech.vo.PerfDeptRevenueRowVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

/**
 * 绩效成本 Mapper：科室收入从 L1 费用记账流水聚合（跨模块裸 SQL，一处收口）。
 */
@Mapper
public interface PerfMapper {

    /**
     * 记账行带符号，红冲即负行，净额 SUM 现算；账务归属月看 book_time
     */
    String REVENUE = "SUM(f.amount)";

    /**
     * 账务归属月：用 {@code stat_date} 的左闭右开区间。
     *
     * <p>本 Mapper 查的是日汇总表 {@code biz_fee_daily_summary}（月度约 2–3 万行），
     * 不是明细表（23 万行）。月度绩效只关心月合计，走汇总表少扫 8 倍行数。
     *
     * <p>注意本常量拼进的是纯文本 SQL（未包 {@code <script>}），比较符必须裸写 {@code <}。
     */
    String MONTH_RANGE = "AND f.stat_date >= CONCAT(#{month}, '-01') "
            + "AND f.stat_date < DATE_ADD(CONCAT(#{month}, '-01'), INTERVAL 1 MONTH) ";

    /**
     * 不 GROUP BY：汇总表按 dept_id 聚合过，一个科室已经不可能出多行。
     *
     * <p>科室名从 {@code sys_department} 取——汇总表只存 dept_id，不存名称快照。
     * 人数不挂科室时 deptId 传的是真实科室 id，查不到名落「未分配科室」。
     */
    String DEPT_REVENUE_SQL = "SELECT IFNULL(NULLIF(TRIM("
            + "(SELECT d.dept_name FROM sys_department d WHERE d.id = #{deptId} AND d.del_flag = 0)), ''), "
            + "'未分配科室') deptName, "
            + "ROUND(IFNULL(" + REVENUE + ", 0), 2) revenue, "
            + "ROUND(IFNULL(SUM(CASE WHEN f.item_type IN (2,3,4) THEN f.amount ELSE 0 END), 0), 2) drugRevenue "
            + "FROM biz_fee_daily_summary f "
            + "WHERE f.dept_id = #{deptId} " + MONTH_RANGE;
    String HOSPITAL_REVENUE_SQL = "SELECT ROUND(IFNULL(" + REVENUE + ", 0), 2) FROM biz_fee_daily_summary f "
            + "WHERE 1 = 1 " + MONTH_RANGE;

    /**
     * 月度科室收入（净额）+ 药品收入（item_type 2西药 3中成药 4中药饮片）
     */
    @Select(DEPT_REVENUE_SQL)
    PerfDeptRevenueRowVO sumDeptRevenue(@Param("deptId") Long deptId, @Param("month") String month);

    /**
     * 全院月度收入（补未分配口径用）
     */
    @Select(HOSPITAL_REVENUE_SQL)
    BigDecimal sumHospitalRevenue(@Param("month") String month);
}
