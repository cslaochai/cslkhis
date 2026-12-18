package com.his.iot.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.iot.service.IotDeviceRentalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 共享设备到点自动归还。
 *
 * <p>临床申请时填的「预计归还时间」就是答应把泵还回来的时点。到点不还的后果是实打实的：
 * 泵一直绑在患者身上（大屏显示还在输液）、共享池可借数被永久占掉、患者出院后绑定也清不掉；
 * 超期未还的单没人认领，会一直挂在使用中。
 *
 * <p>所以每分钟扫一遍「使用中 + 预计归还时间已到（含已超期）」，按人工路径（归还 → 验收）
 * 走完并解绑。只置「待验收」是不够的——仿真口径下泵不会真被人送回设备科，
 * 解绑那步在验收里，卡在待验收等于没还。
 *
 * <p>逐单独立事务：一台泵的绑定已被换机解掉时只失败这一单，不影响同批其它单。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeviceRentalAutoReturnTrigger {

    /** 单轮上限：一分钟内到期单不可能上百，超出的下一分钟继续 */
    private static final int BATCH_LIMIT = 100;

    private final IotDeviceRentalService deviceRentalService;

    /** 每分钟第 0 秒扫一次：到点即还，不做「提醒若干小时后再强制退」的两段式 */
    @Scheduled(cron = "0 * * * * ?")
    public void scheduledAutoReturn() {
        // 定时任务没有登录态：归还人/验收人要落"系统定时任务"，否则审计列拿不到操作人直接写库失败
        SystemOperatorContext.bindSystemTask();
        try {
            List<Long> dueIds = deviceRentalService.listDueReturnOrderIds(BATCH_LIMIT);
            int done = 0;
            for (Long id : dueIds) {
                try {
                    deviceRentalService.autoReturnOne(id);
                    done++;
                } catch (Exception e) {
                    // 单笔失败留日志：下一轮还会扫到，人工也能在设备租借页补还
                    log.error("[设备借还] 到点自动归还失败，申请单 {}：{}", id, e.getMessage(), e);
                }
            }
            if (done > 0) {
                log.info("[设备借还] 到点自动归还 {} 单", done);
            }
        } catch (Exception e) {
            log.error("[设备借还] 扫描到期借用单失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
