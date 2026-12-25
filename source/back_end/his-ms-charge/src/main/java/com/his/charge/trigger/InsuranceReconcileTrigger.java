package com.his.charge.trigger;

import cn.hutool.json.JSONUtil;
import com.his.charge.service.InsuranceSettlementService;
import com.his.charge.vo.ReconcileResultVO;
import com.his.common.enums.BizTypeEnum;
import com.his.common.support.SystemOperatorContext;
import com.his.common.util.NumUtil;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 医保报盘 T+1 日对账：自动跑昨天账期，账不平才投待办。
 *
 * <p><b>为什么要有这个任务</b>：对账原来只能在医保结算页手点「报盘日对账」，
 * 没人点就没人知道账不平。真实医院是 T+1 固定跑，差异当天就到经办人手上。
 *
 * <p><b>为什么每小时扫而不是凌晨一次 cron</b>：账期只有「昨天」一个值，
 * 内存里记着已跑过的账期，同一天只跑一遍；凌晨 01:10 落在 cron 上，
 * 开发机白天才起服务就永远不跑——按小时补扫，起来就能补上，且天然幂等。
 *
 * <p><b>账平要闭环</b>：上一轮投过差异待办、这一轮补平了，按同一 bizId
 * 把待办置已处理，不能让人对着已经平掉的账反复确认。
 *
 * <p><b>网关不通不算差异</b>：{@code reconcile()} 里要拉局端账单，
 * 前置机没起会抛异常。这种只记日志、不置已跑标记，下一轮继续试——
 * 把「拉不到账」写成「账不平」会把人骗去查一堆不存在的长短款。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InsuranceReconcileTrigger {

    /**
     * 对账待办接收人权限码：报盘与审核的编辑权，即真能勾对差异的经办岗
     */
    private static final String RECONCILE_PERMISSION = "finance:insurance:edit";

    /**
     * 系统管理员角色编码：持业务码但非业务处置岗，按权限码圈人时排除
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    /**
     * 同一账期同一收件人的待办判重时窗（小时）
     */
    private static final int TODO_DEDUP_HOURS = 24;

    /**
     * 待办正文最多列几条差异：列全了正文变成一张表，收件箱里读不完
     */
    private static final int MAX_DIFF_IN_CONTENT = 3;

    private final InsuranceSettlementService insuranceSettlementService;
    private final SysMessageService sysMessageService;
    private final SystemFacadeService systemFacadeService;

    @Value("${his.insurance.reconcile.enabled:true}")
    private boolean enabled;

    /**
     * 已跑过的账期日。同一账期只对一次；换日自动重跑。
     * 进程重启会清空，重复跑是幂等的（只读 + 判重发送）。
     */
    private volatile LocalDate lastReconciledDate;

    /**
     * 每小时一轮，启动 2 分钟后先跑一次。
     */
    @Scheduled(initialDelay = 120000L, fixedDelay = 3600000L)
    public void run() {
        if (!enabled) {
            return;
        }
        LocalDate billDate = LocalDate.now().minusDays(1);
        if (billDate.equals(lastReconciledDate)) {
            return;
        }
        try {
            SystemOperatorContext.bindSystemTask();
            ReconcileResultVO result = insuranceSettlementService.reconcile(billDate);
            lastReconciledDate = billDate;
            if (Boolean.TRUE.equals(result.getMatched())) {
                // 账平：把该账期发过的差异待办收口
                closeTodo(billDate);
                return;
            }
            int reminded = remind(billDate, result);
            log.info("[医保对账] 账期 {} 不平：本地 {} 笔 / 医保侧 {} 笔，差异 {} 条，待办投递 {} 人",
                    billDate, result.getLocalCount(), result.getRemoteCount(),
                    result.getDiffs() == null ? 0 : result.getDiffs().size(), reminded);
        } catch (Exception e) {
            // 前置机不通/超时：下一轮重试，不置已跑标记
            log.warn("[医保对账] 账期 {} 本轮失败：{}", billDate, e.getMessage());
        } finally {
            SystemOperatorContext.clear();
        }
    }

    /**
     * 差异待办：每人每账期一条，不按差异条数逐条投。
     *
     * @return 实际投递人数
     */
    private int remind(LocalDate billDate, ReconcileResultVO result) {
        List<EmployeeBriefVO> receivers = systemFacadeService
                .listEmployeesByPermissionExcludingRole(RECONCILE_PERMISSION, SYSTEM_ADMIN_ROLE_CODE);
        if (receivers.isEmpty()) {
            log.warn("[医保对账] 未找到持有 {} 的经办岗，账期 {} 的差异待办未发出",
                    RECONCILE_PERMISSION, billDate);
            return 0;
        }
        long bizId = Long.parseLong(billDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        List<ReconcileResultVO.Diff> diffs = result.getDiffs() == null ? List.of() : result.getDiffs();
        String title = "医保对账不平 " + diffs.size() + " 条（" + billDate + "）";
        StringBuilder content = new StringBuilder();
        content.append("本地 ").append(result.getLocalCount()).append(" 笔 / ¥")
                .append(NumUtil.plain(result.getLocalTotal()))
                .append("，医保侧 ").append(result.getRemoteCount()).append(" 笔 / ¥")
                .append(NumUtil.plain(result.getRemoteTotal()));
        List<String> issues = new ArrayList<>();
        for (ReconcileResultVO.Diff diff : diffs) {
            if (issues.size() >= MAX_DIFF_IN_CONTENT) {
                break;
            }
            issues.add(diff.getIssue() + "（" + diff.getSettlementNo() + "）");
        }
        if (!issues.isEmpty()) {
            content.append("；").append(String.join("、", issues));
        }
        content.append("。到医保结算页逐笔勾对");
        Map<String, String> payloadMap = new LinkedHashMap<>();
        payloadMap.put("billDate", billDate.toString());
        payloadMap.put("localCount", String.valueOf(result.getLocalCount()));
        payloadMap.put("remoteCount", String.valueOf(result.getRemoteCount()));
        payloadMap.put("localTotal", NumUtil.plain(result.getLocalTotal()));
        payloadMap.put("remoteTotal", NumUtil.plain(result.getRemoteTotal()));
        payloadMap.put("diffCount", String.valueOf(diffs.size()));
        String payload = JSONUtil.toJsonStr(payloadMap);
        int sent = 0;
        for (EmployeeBriefVO receiver : receivers) {
            Long receiverId = receiver.getId();
            if (receiverId == null) {
                continue;
            }
            try {
                if (sysMessageService.sentWithinHours(BizTypeEnum.INSURANCE_RECONCILE.getType(),
                        bizId, receiverId, "warning", TODO_DEDUP_HOURS)) {
                    continue;
                }
                sysMessageService.sendSystemMessage(receiverId, receiver.getEmpName(), title, content.toString(),
                        BizTypeEnum.INSURANCE_RECONCILE.getType(), bizId, "warning", payload, 0);
                sent++;
            } catch (Exception e) {
                log.warn("[医保对账] 差异待办发送失败 receiver={}：{}", receiverId, e.getMessage());
            }
        }
        return sent;
    }

    /**
     * 账平后按账期日 bizId 闭环差异待办
     */
    private void closeTodo(LocalDate billDate) {
        try {
            long bizId = Long.parseLong(billDate.format(DateTimeFormatter.BASIC_ISO_DATE));
            sysMessageService.closeTodoByBiz(BizTypeEnum.INSURANCE_RECONCILE.getType(), bizId, 1);
        } catch (Exception e) {
            log.warn("[医保对账] 账期 {} 待办闭环失败：{}", billDate, e.getMessage());
        }
    }
}
