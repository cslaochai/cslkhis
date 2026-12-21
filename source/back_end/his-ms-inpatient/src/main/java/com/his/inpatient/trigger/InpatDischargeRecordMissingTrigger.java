package com.his.inpatient.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.inpatient.service.InpatientRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 出院记录「应建而未建」扫描触发器（inpat-discharge-missing 发送方）。
 *
 * <p>与 {@link InpatDraftOverdueTrigger} 分工：那份扫「草稿挂着不提交」，
 * 这份扫「出院满 24 小时一份出院记录都没有」——后者在没有文书行时是扫不到的，
 * 只能从病案首页反查，所以单独一条链路。
 *
 * <p>规范时限：出院后 24 小时（出院记录，MER-TL-03 / 质控规则 F08），无节假日顺延。
 * 每轮同时落一张 F08 病案质控单（质控域幂等），催办 24h 判重，补齐签名后待办闭环。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InpatDischargeRecordMissingTrigger {

    private static final int BATCH_LIMIT = 200;

    private final InpatientRecordService inpatientRecordService;

    @Scheduled(cron = "${his.discharge.missing-record-cron:0 20 * * * ?}")
    public void scheduledRemindMissingDischargeRecords() {
        try {
            SystemOperatorContext.bindSystemTask();
            inpatientRecordService.remindMissingDischargeRecords(BATCH_LIMIT);
        } catch (Exception e) {
            // 催办+质控登记是兜底手段，失败只记日志，不能带崩调度线程
            log.error("[出院记录补录催办] 扫描定时任务失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
