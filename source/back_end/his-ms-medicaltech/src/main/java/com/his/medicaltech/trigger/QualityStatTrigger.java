package com.his.medicaltech.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.medicaltech.service.QualityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 数据质量规则统计重算触发器。
 *
 * <p>总览页的 23 条规则要扫 biz_patient 29.4 万行、biz_fee_record 44 万行，同步算一次 20s 量级，
 * 挂在接口上必然请求超时。这里每小时把结果重算进 biz_quality_rule_stat，接口只读快照。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QualityStatTrigger {

    private final QualityService qualityService;

    // 每小时 20 分 40 秒：错开每 10 分钟那批任务的秒位（15/25/35/45/50），避免同时齐发抢 IO
    @Scheduled(cron = "40 20 * * * ?")
    public void scheduledRefresh() {
        try {
            SystemOperatorContext.bindSystemTask();
            qualityService.refreshStat();
        } catch (Exception e) {
            // 统计失败保留上一版快照：报表数字旧一点可接受，把它变成接口报错不行
            log.error("[数据质量统计] 重算失败，继续沿用上一版快照：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
