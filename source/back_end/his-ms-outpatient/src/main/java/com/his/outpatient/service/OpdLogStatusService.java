package com.his.outpatient.service;

import java.time.LocalDate;

/**
 * 就诊状态冗余列（{@code biz_appoint_info.log_status}）同步。
 *
 * <p>就诊状态是「挂号状态 + 最新队列状态 + 挂号费是否结清」三方派生出来的口径
 * （见 {@code OpdLogStatusEnum} 与 {@code ClincOpdLogMapper.xml#logStatusExpr}）。
 * 每次列表都现算，1.9 万行时带状态筛选要 600ms 以上且用不上索引；这里把结果落到冗余列，
 * 状态一变就同步，查询侧只读列。
 *
 * <p>调用约定：凡是改了挂号状态、队列状态、挂号费账单状态的地方，同事务内调一次；
 * 日终结转这类批量收口按就诊日整批刷新；再由对账任务兜底近几天的活号。
 */
public interface OpdLogStatusService {

    /**
     * 按挂号主键同步（单条）。
     */
    void refresh(Long registId);

    /**
     * 按挂号费账单同步：缴费、退费、作废后调用（账单变了，「未缴费」可能翻成「待签到」）。
     */
    void refreshByBill(Long billId);

    /**
     * 按就诊日整批同步：日终结转把所有未接诊的挂号收口成「未就诊/爽约」之后调用。
     */
    void refreshByVisitDate(LocalDate visitDate);

    /**
     * 重算「就诊日不早于 N 天前」的行：对账任务兜底，防止漏调用导致冗余列与事实漂移。
     */
    void refreshSinceDays(int days);
}
