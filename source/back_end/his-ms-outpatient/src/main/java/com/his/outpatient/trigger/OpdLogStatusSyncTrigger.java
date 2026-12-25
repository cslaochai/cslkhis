package com.his.outpatient.trigger;

import com.his.outpatient.service.OpdLogStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 就诊状态冗余列对账：每 10 分钟重算「就诊日 = 今天及未来 1 天」的行。
 *
 * <p>为什么需要它：{@code biz_appoint_info.log_status} 是冗余列，靠各业务写点（挂号/缴费/签到/
 * 叫号/完诊/过号/退号/日结/急诊流转）逐个调用同步。少一处调用，门诊日志就会把「已就诊」显示成
 * 「待签到」—— 这类漂移页面上一眼看着像数据错了，但没有任何报错。对账任务兜住这个漏。
 *
 * <p>为什么只算近两天：整表重算实测 18s（1.9 万行逐行取最新队列行 + 账单状态），每 10 分钟跑不起；
 * 会漂的只有还活着的号（今天 + 明天预约），按 visit_date 走 idx_visit_date_log，一两千行秒级完成。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpdLogStatusSyncTrigger {

    private final OpdLogStatusService opdLogStatusService;

    /**
     * 对账窗口：就诊日不早于「昨天」。跨日之后日终结转会把历史行收成终态，重算结果与已存值一致。
     */
    // 秒位刻意错开：质控重扫(25)/随访(35)/草稿超时(45)/检查爽约(50) 同样每 10 分钟一次，
    // 全部落在第 0 秒时七个任务齐发抢 IO（实测本任务 3.8s、随访 2.1s），错开后本任务 1.5s
    @Scheduled(cron = "15 */10 * * * ?")
    public void reconcile() {
        try {
            opdLogStatusService.refreshSinceDays(1);
        } catch (Exception e) {
            // 对账失败不抛：它是兜底任务，抛出去只会污染调度线程日志，下一轮会自己重试
            log.error("[就诊状态对账] 执行失败", e);
        }
    }
}
