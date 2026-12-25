package com.his.medicaltech.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.medicaltech.service.QualityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * 数据质量统计重算触发器。
 *
 * <p>总览页的 23 条规则要扫 biz_patient 29.4 万行、biz_fee_record 44 万行，明细还要按规则把 source 表再扫一遍，
 * 整批 80s 量级，挂在接口上必然请求超时。这里每天凌晨把「分母/命中 + 问题明细」重算进快照表，接口只读快照。
 *
 * <p>按天而不是按小时：数据质量是治理报表，数字不会分钟级变化，而每天一次的全表扫 IO 尖峰放业务低谷最安全。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QualityStatTrigger {

    private final QualityService qualityService;

    // 每天 02:40：避开白天业务高峰，也不与每 10 分钟那批任务（15/25/35/45/50 秒）撞在一起
    @Scheduled(cron = "40 40 2 * * ?")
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

    /**
     * 启动后快照为空（首次部署、或加了明细快照表的新版本刚升级）时后台补算一次。
     *
     * <p>不放在启动主流程里同步跑：80s 会把应用启动拖到不可接受。放异步，只补这一次，之后都交给每日任务。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void bootstrapIfSnapshotEmpty() {
        if (qualityService.statSnapshotReady()) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                SystemOperatorContext.bindSystemTask();
                qualityService.refreshStat();
                log.info("[数据质量统计] 启动兜底补算完成");
            } catch (Exception e) {
                log.error("[数据质量统计] 启动兜底补算失败，等每日任务重算：{}", e.getMessage(), e);
            } finally {
                SystemOperatorContext.clear();
            }
        });
    }
}
