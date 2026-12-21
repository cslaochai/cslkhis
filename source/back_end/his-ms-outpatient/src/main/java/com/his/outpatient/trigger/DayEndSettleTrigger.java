package com.his.outpatient.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.outpatient.service.DayEndSettleService;
import com.his.outpatient.vo.DayEndSettleResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 日终结转的唯一触发点：定时任务。
 *
 * <p><b>不许再挂到任何查询/页面上（2026-12-21 事故）</b>：结转是批处理写操作 ——
 * 一次跑几十天、每天四条 UPDATE、逐张作废待支付账单（每条带一次红冲）。
 * 它原先在「昨天及更早的遗留没收口」时由挂号预约 / 分诊台 / 门诊日志的查询顺手触发，
 * 并且同步跑在<b>请求线程</b>里、外面还包着 {@code synchronized}：
 * 于是「今天第一次点开挂号预约」的那一发 {@code /appoint/listPage} 自己变成了结转执行者
 * （实测 47 张单跑 8 分钟未完，每张 11 秒全表扫），期间所有并发查询全堵在同一把锁上。
 *
 * <p>结论：查询只读自己的数据，结转只由 00:10 的定时任务做。代价是<b>服务半夜没开着，
 * 那一天的结转就空着</b>，要等下一次 00:10 才会一次补齐 —— 这是自觉接受的取舍：
 * 宁可数据晚半天收口，也不许任何人点页面点出十分钟转圈。
 * 急用可以走手工重放接口 {@code POST /appoint/dayEndSettle/run}。
 *
 * <p>结转范围由 {@link DayEndSettleService#settlePending} 自己算：昨天及以前<b>全部</b>
 * 还有遗留的日期，不设天数上限。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DayEndSettleTrigger {

    private final DayEndSettleService dayEndSettleService;

    private final EmergencyStaleCloseJob emergencyStaleCloseJob;

    /**
     * 每天 00:10 结转「昨天及以前所有还留着的遗留」。
     *
     * <p>时间点的选择：<b>不能是当天 23:5x</b>。门诊结束时间没有硬边界（晚班、留观、加号），
     * 23:50 跑会把还在诊的患者判成「未就诊」。放到次日 00:10，被结转的那一天一定已经过完了，
     * 「不许结转今天」这条护栏也就自然满足。
     *
     * <p>跑的是 {@code settlePending} 而不是只跑昨天：进程停过几天时一次性把中间每一天补齐，
     * 且不设天数上限（按「有遗留记录的日期」逐日跑，而不是按自然日铺开），
     * 所以积压多少天就补多少天。
     */
    @Scheduled(cron = "0 10 0 * * ?")
    public void scheduledDayEndSettle() {
        try {
            SystemOperatorContext.bindSystemTask();
            DayEndSettleResultVO r = dayEndSettleService.settlePending(false);
            log.info("[日终结转] 定时任务：{}", r.getMessage());
            closeStaleEmergency();
        } catch (Exception e) {
            log.error("[日终结转] 定时任务失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }

    /**
     * 急诊滞留候诊收口。单独 try：收口失败不能把日终结转一起判失败（下一轮还会再扫到）。
     *
     * <p>这一步必须排在结转之后：结转刚把挂号置「未就诊」、队列置「已失效」，
     * 这里紧跟着把还挂在候诊的急诊单收掉，两处口径同时收敛。
     */
    private void closeStaleEmergency() {
        try {
            emergencyStaleCloseJob.closeNow();
        } catch (Exception e) {
            log.warn("[日终结转] 急诊滞留收口失败（不影响结转）：{}", e.getMessage());
        }
    }
}
