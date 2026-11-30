package com.his.medicaltech.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.medicaltech.config.SimlabProperties;
import com.his.medicaltech.entity.BizInspectionRecord;
import com.his.medicaltech.mapper.BizInspectionRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 在检单子的 MQ 重发（崩溃恢复兜底）。
 *
 * <p>原来靠仿真平台启动时反向拉 HIS 的 {@code /medicaltech/inspection/listPage} 补齐队列，
 * 那是一次「仿真 → HIS」的 HTTP 直调，还得在仿真侧存 HIS 账号密码登录拿 token。
 * 改成 MQ 后反过来：HIS 自己定时扫「已签到/检查中且无结果」的单子，按 MQ 重发 ARRIVED，
 * 仿真平台重启丢内存队列也能自己补齐，两边谁都不再需要对方的接口和凭据。
 *
 * <p>仿真侧对重复 ARRIVED 做了幂等（已在排队的不重置计时），所以重发不会把单子永远顶回去。
 * 仅 MQ 模式下运行；HTTP 模式保持原来的「仿真侧启动对账」。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SimlabTaskRepublisher {

    private static final int BATCH_LIMIT = 100;
    /** 只补发至少 1 分钟没动过的单子，避开刚签到还在链路中来回的那一下。 */
    private static final int QUIET_MINUTES = 1;

    private final SimlabProperties props;
    private final BizInspectionRecordMapper recordMapper;
    private final SimlabNotifyClient notifyClient;

    @Scheduled(initialDelayString = "${his.simlab.republish-initial-delay-ms:180000}",
            fixedDelayString = "${his.simlab.republish-interval-ms:600000}")
    public void republish() {
        if (!props.isEnabled() || !props.isRepublishEnabled()) {
            return;
        }
        if (!"mq".equalsIgnoreCase(props.getTransport())) {
            return;
        }
        try {
            LambdaQueryWrapper<BizInspectionRecord> qw = new LambdaQueryWrapper<BizInspectionRecord>()
                    .in(BizInspectionRecord::getRecordStatus, 2, 3)
                    .isNull(BizInspectionRecord::getResultDescription)
                    .lt(BizInspectionRecord::getUpdateTime, LocalDateTime.now().minusMinutes(QUIET_MINUTES))
                    .orderByAsc(BizInspectionRecord::getCheckInTime)
                    .last("limit " + BATCH_LIMIT);
            List<BizInspectionRecord> pending = recordMapper.selectList(qw);
            if (pending.isEmpty()) {
                return;
            }
            int resent = 0;
            for (BizInspectionRecord record : pending) {
                // 已有结果描述的空串也算「已出结果」，上面的 isNull 只能挡 null，这里再兜一层
                if (record.getResultDescription() != null && !record.getResultDescription().isBlank()) {
                    continue;
                }
                notifyClient.notifyArrived(record);
                resent++;
            }
            if (resent > 0) {
                log.info("[simlab-mq] 在检单子补发 ARRIVED {} 条（共查到 {} 条）", resent, pending.size());
            }
        } catch (Exception e) {
            log.warn("[simlab-mq] 在检单子补发失败：{}", e.getMessage());
        }
    }
}
