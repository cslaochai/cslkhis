package com.his.outpatient.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.outpatient.dto.OpdLogPageQueryDTO;
import com.his.outpatient.vo.OpdLogListVO;
import com.his.outpatient.vo.OpdLogStatsVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 门诊日志
 */
@Mapper
public interface ClincOpdLogMapper {

    /**
     * 门诊日志分页（基表=挂号，LEFT JOIN 队列）。
     */
    IPage<OpdLogListVO> selectOpdLogPage(IPage<OpdLogListVO> page, @Param("q") OpdLogPageQueryDTO q);

    /**
     * 门诊日志分页总数（与分页同一套 WHERE）。默认的 MyBatis-Plus 自动 count 会把
     * 队列/账单关联原样带上、每行跑一次「最新排队行」子查询；无状态筛选时纯属白算，
     * 故拆出来走覆盖索引。
     */
    long countOpdLogPage(@Param("q") OpdLogPageQueryDTO q);

    /**
     * 门诊日志统计条的状态计数（total + 各状态），与分页同一套 WHERE。
     * 平均时长不在本查询里算（那要向 biz_queue 逐行取时间），见 {@link #selectOpdLogAvgMinutes}。
     */
    OpdLogStatsVO selectOpdLogStats(@Param("q") OpdLogPageQueryDTO q);

    /**
     * 门诊日志统计条的平均候诊/平均就诊时长：从 biz_queue 单表覆盖索引算，只填这两个字段。
     */
    OpdLogStatsVO selectOpdLogAvgMinutes(@Param("q") OpdLogPageQueryDTO q);

    /**
     * 同步就诊状态冗余列（按挂号主键）。口径同查询侧的 logStatusExpr。
     */
    int syncLogStatusByIds(@Param("registIds") List<Long> registIds);

    /**
     * 同步就诊状态冗余列（按挂号费账单）：缴费、退费、作废后调用。
     */
    int syncLogStatusByBill(@Param("billId") Long billId);

    /**
     * 同步就诊状态冗余列（按就诊日）：日终结转批量收口后调用。
     */
    int syncLogStatusByVisitDate(@Param("visitDate") LocalDate visitDate);

    /**
     * 挑出「就诊日不早于 fromDate」且冗余列与事实不一致的挂号主键：对账任务先读后写的第一步。
     * 普通查询不加锁，调用方拿到 id 再按主键小批量写回。
     */
    List<Long> selectLogStatusDriftIds(@Param("fromDate") LocalDate fromDate, @Param("limit") int limit);
}
