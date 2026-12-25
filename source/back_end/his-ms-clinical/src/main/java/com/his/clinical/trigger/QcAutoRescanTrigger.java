package com.his.clinical.trigger;

import com.his.clinical.service.QualityControlService;
import com.his.clinical.service.RecordQcFlowService;
import com.his.common.support.SystemOperatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 自动质控补扫触发器（质控域自取，不靠结诊方来回调）。
 *
 * <p>门诊侧兜的是「结诊收尾丢失」，住院侧兜的是「提交后没人跑引擎」——
 * 住院文书原先是纯人工质控，这里补上之后，提交过的住院文书会在 10 分钟内被自动跑一遍。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QcAutoRescanTrigger {

    private static final int BATCH_LIMIT = 200;

    private final QualityControlService qualityControlService;

    private final RecordQcFlowService recordQcFlowService;

    // 秒位与就诊对账(15)/随访(35)/草稿超时(45)/检查爽约(50) 错开，避免七个 10 分钟任务同时齐发抢 IO
    @Scheduled(cron = "25 */10 * * * ?")
    public void scheduledRescan() {
        try {
            SystemOperatorContext.bindSystemTask();
            qualityControlService.autoRescanOutpatientQc(BATCH_LIMIT);
            qualityControlService.autoRescanInpatientQc(BATCH_LIMIT);
            qualityControlService.remindOverdueOutpatientDrafts(BATCH_LIMIT);
            // 二级质控产出 → 三级质控（人审流转）：机器判不通过且病案已归档的自动进科级待审队列，
            // 否则质控单只进不出、流转单永远只有人工点出来的那几张
            recordQcFlowService.autoStartFromFailedQc(BATCH_LIMIT);
        } catch (Exception e) {
            // 定时任务失败只记日志：补齐是兜底路径，不能拖住调度线程
            log.error("[质控补扫] 自动质控补扫失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
