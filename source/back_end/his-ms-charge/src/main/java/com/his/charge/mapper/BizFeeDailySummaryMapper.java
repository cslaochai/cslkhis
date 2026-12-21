package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.BizFeeDailySummary;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

/**
 * 费用日汇总维护：整段重算（DELETE + INSERT SELECT），不做增量累加。
 *
 * <p>为什么整段重算：收费链路有记账、红冲、整单撤销、结算回写四条写入路径，
 * 任何一条漏改增量就是账不平；整段重算天然幂等，代价是单天 150–250ms。
 */
@Mapper
public interface BizFeeDailySummaryMapper extends BaseMapper<BizFeeDailySummary> {

    /**
     * 清掉某一天的汇总行（物理删，派生数据没有留档价值）。
     */
    @Delete("DELETE FROM biz_fee_daily_summary WHERE stat_date = #{statDate}")
    int deleteByDate(@Param("statDate") LocalDate statDate);

    /**
     * 从明细重算某一天。口径：{@code del_flag = 0}，含红冲负行（负数照加，净额语义）。
     */
    @Insert("INSERT INTO biz_fee_daily_summary "
            + "(stat_date, dept_id, item_type, encounter_type, amount, fee_count) "
            + "SELECT f.book_date, IFNULL(f.dept_id, 0), f.item_type, f.encounter_type, "
            + "ROUND(SUM(f.amount), 2), COUNT(*) "
            + "FROM biz_fee_record f "
            + "WHERE f.del_flag = 0 AND f.book_date = #{statDate} "
            + "GROUP BY f.book_date, IFNULL(f.dept_id, 0), f.item_type, f.encounter_type")
    int insertDay(@Param("statDate") LocalDate statDate);

    /**
     * 汇总表已覆盖到哪一天。
     */
    @Select("SELECT MAX(stat_date) FROM biz_fee_daily_summary")
    LocalDate maxStatDate();

    /**
     * 明细表最早有数据的那一天（冷启动补算的起点）。
     */
    @Select("SELECT MIN(book_date) FROM biz_fee_record WHERE del_flag = 0")
    LocalDate minFeeDate();
}
