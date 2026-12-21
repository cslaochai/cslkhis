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
     * 账务归属月：用 {@code book_date} 的左闭右开区间，不再按 {@code DATE_FORMAT(book_time,'%Y-%m')} 比较。
     *
     * <p>原来那个写法把列包进函数，{@code idx_fee_dept_time} 只剩 dept_id 能用，
     * {@code book_time} 部分全废，每行都要做一次字符串格式化：
     * 急诊科单月 484ms、全院单月 958ms。换成日期区间后走 idx_fee_bookdate_main，
     * 单科室 170ms、全院 190ms。
     */
    String MONTH_RANGE = "AND f.book_date >= CONCAT(#{month}, '-01') "
            + "AND f.book_date < DATE_ADD(CONCAT(#{month}, '-01'), INTERVAL 1 MONTH) ";

    /**
     * 不 GROUP BY：同一 dept_id 若有多份科室名快照，分组会返回多行让 Map 接收方直接炸
     */
    String DEPT_REVENUE_SQL = "SELECT IFNULL(MAX(f.dept_name), '未分配科室') deptName, "
            + "ROUND(IFNULL(" + REVENUE + ", 0), 2) revenue, "
            + "ROUND(IFNULL(SUM(CASE WHEN f.item_type IN (2,3,4) THEN f.amount ELSE 0 END), 0), 2) drugRevenue "
            + "FROM biz_fee_record f "
            + "WHERE f.del_flag = 0 AND f.dept_id = #{deptId} " + MONTH_RANGE;
    String HOSPITAL_REVENUE_SQL = "SELECT ROUND(IFNULL(" + REVENUE + ", 0), 2) revenue FROM biz_fee_record f "
            + "WHERE f.del_flag = 0 " + MONTH_RANGE;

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
