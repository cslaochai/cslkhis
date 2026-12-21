package com.his.outpatient.service;

import com.his.outpatient.dto.DayEndSettleDTO;
import com.his.outpatient.vo.DayEndSettleResultVO;

/**
 * 日终结转 —— 给「昨天的号」收尾。
 */
public interface DayEndSettleService {

    /**
     * 结转某一天。{@code settleDate} 为空按 DTO 里的语义由实现决定。
     *
     * @throws com.his.common.exception.BusinessException 当传入的不是过去日期（当天还在营业，不能结转）
     */
    DayEndSettleResultVO settle(DayEndSettleDTO settleDTO);

    /**
     * 补跑「昨天及以前<b>全部</b>还留着遗留记录的就诊日」，不设天数上限。
     *
     * <p><b>只许定时任务调用</b>（{@code DayEndSettleTrigger} 每天 00:10），
     * 任何查询接口都不得顺手调它：它是批处理写操作，会一次改掉几十天的数据，
     * 挂在查询上就是把读页面变成写任务（2026-12-21 挂号预约首屏卡十几分钟的事故）。
     */
    DayEndSettleResultVO settlePending(boolean dryRun);
}
