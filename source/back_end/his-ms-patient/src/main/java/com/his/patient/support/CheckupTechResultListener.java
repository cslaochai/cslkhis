package com.his.patient.support;

import com.his.patient.service.impl.CheckupTechSyncService;
import com.his.spi.dto.TechResultPublishedDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 体检结果的医技回填入口（事件驱动）。
 *
 * <p>医技审核落库后发 {@link TechResultPublishedDTO}，这里只处理「这一张单」对应的体检结果行，
 * 不再靠定时任务扫全表。AFTER_COMMIT 保证回滚掉的审核不会推进体检；失败只记日志，
 * 由 {@link CheckupTechSyncJob} 兜底对账捞回。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CheckupTechResultListener {

    private final CheckupTechSyncService checkupTechSyncService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTechResultPublished(TechResultPublishedDTO event) {
        if (event == null || event.getTechRecordId() == null) {
            return;
        }
        try {
            checkupTechSyncService.syncByTechRecord(event.getTechRecordType(), event.getTechRecordId());
        } catch (Exception e) {
            log.warn("[体检回填] 医技结果推送处理失败 type={} trid={} {}: {}", event.getTechRecordType(),
                    event.getTechRecordId(), e.getClass().getSimpleName(), e.getMessage());
        }
    }
}
