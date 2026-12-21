package com.his.charge.trigger;

import cn.hutool.json.JSONUtil;
import com.his.charge.mapper.DrgSimMapper;
import com.his.charge.service.DrgSimService;
import com.his.charge.support.DrgSchemeCache;
import com.his.charge.vo.DrgRegroupCandidateVO;
import com.his.charge.vo.DrgSimVO;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.DrgSimStatusEnum;
import com.his.common.support.SystemOperatorContext;
import com.his.common.util.TextUtil;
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
import java.util.List;

/**
 * 出院病案入组补跑：把「只在出院结算那一刻入组」补成持续收敛的链路。
 *
 * <p><b>三类候选，两条处置</b>：
 * <ol>
 *   <li>已出院 + 主诊断已编码 + 当前版本还没有分组结果 → 直接补跑入组
 *       （首页是结算之后才建、或结算链路当时静默跳过的，都在这一轮补上）；</li>
 *   <li>已出院 + 主诊断编码为空 → 入组跑不了，转「编码待办」给病案编码员，
 *       补录后由 {@code InpatientServiceImpl#saveSummary} → 端口 regroupByAdmission 立即重跑；</li>
 *   <li>已出组但没进组（0000 未入组 / 歧义组）→ 编码质量问题，与第 2 类合并进同一张汇总待办。</li>
 * </ol>
 *
 * <p><b>为什么不一有异常就报错</b>：病案首页存在的时间点本来就晚于出院结算（编码员要等病历回收），
 * 补跑是常态而不是异常。日志只记「本轮补了几条」，不刷错误。
 *
 * <p><b>待办每人每天一条</b>：第一版按「病案 × 收件人」逐条投，实测一次生成 285 条刷满收件箱。
 * 编码员的真实工作方式是拿一份待补编码清单干一整批，所以按天汇总一条（bizId = yyyyMMdd），
 * 正文给「未编码 X 例、已出组未入组 Y 例 + 最近 5 个患者」，处置仍在编码工作台就地完成；
 * 当天全部处理完则按同一个 bizId 把这条置为已处理。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DrgRegroupTrigger {

    /**
     * 编码待办接收人权限码：编码任务池的编辑权（即病案编码员的处置权），不是页面查看权
     */
    private static final String CODER_PERMISSION = "emr:codeTask:edit";

    /**
     * 系统管理员角色编码：持业务码但非业务处置岗，按权限码圈人时排除（同病历质控口径）
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    /**
     * 同一病案同一收件人的待办判重时窗（小时）
     */
    private static final int TODO_DEDUP_HOURS = 24;

    /**
     * 短码未入组重算的冷却时窗（小时）：同一批 0000 结果行不必每 5 分钟重算一遍
     */
    private static final int SHORT_CODE_COOL_HOURS = 6;

    private final DrgSimMapper drgSimMapper;
    private final DrgSimService drgSimService;
    private final DrgSchemeCache drgSchemeCache;
    private final SysMessageService sysMessageService;
    private final SystemFacadeService systemFacadeService;

    @Value("${his.drg.regroup.enabled:true}")
    private boolean enabled;

    /**
     * 每轮最多补多少条：冷启动时库里有历史出院病案，一次全捞会把规则引擎和 DB 一起压住
     */
    @Value("${his.drg.regroup.batch:50}")
    private int batch;

    /**
     * 未编码待办只看最近多少天出院：存量历史空编码首页由病案室专项清理，不在收件箱里刷
     */
    @Value("${his.drg.regroup.uncoded-days:7}")
    private int uncodedDays;

    @Value("${his.drg.regroup.todo-enabled:true}")
    private boolean todoEnabled;

    /**
     * 每 5 分钟一轮：先补分组，再催未编码。initialDelay 60 秒，等应用启动自检跑完。
     */
    @Scheduled(initialDelay = 60000L, fixedDelay = 300000L)
    public void run() {
        if (!enabled) {
            return;
        }
        try {
            SystemOperatorContext.bindSystemTask();
            String version = drgSchemeCache.getDefaultVersion();
            if (!TextUtil.hasText(version)) {
                // 版本未配置时入不了组，也不该按某个版本悄悄跑
                log.info("[DRG补跑] 未配置 DRG 分组方案版本（参数 drg.version），本轮跳过");
                return;
            }
            int regrouped = regroupPending(version);
            // 历史欠账：短码（I50.9 这类 3~5 位缩写码）写下的 0000 结果行，按短码归一口径重算一遍
            int retried = regroupShortCodes(version);
            // 未编码 + 已出组未入组：这两类都是编码员的活，合并成每人每天一条汇总，不逐条刷收件箱
            List<DrgRegroupCandidateVO> uncoded = todoEnabled
                    ? drgSimMapper.listUncodedDischarged(uncodedDays, batch) : List.of();
            List<DrgRegroupCandidateVO> notGrouped = todoEnabled
                    ? drgSimMapper.listNotGrouped(version, uncodedDays, batch) : List.of();
            // 列表按 batch 截断，待办正文要的是真实总数
            int notGroupedTotal = todoEnabled ? drgSimMapper.countNotGrouped(version, uncodedDays) : 0;
            int reminded = 0;
            if (todoEnabled) {
                reminded = remindDaily(uncoded.size(), notGroupedTotal, uncoded, notGrouped);
            }
            if (regrouped > 0 || retried > 0 || reminded > 0 || !uncoded.isEmpty() || notGroupedTotal > 0) {
                log.info("[DRG补跑] 版本 {}：本轮补跑入组 {} 条，短码重算 {} 条，未编码 {} 例，已出组未入组 {} 例，汇总待办投递 {} 人",
                        version, regrouped, retried, uncoded.size(), notGroupedTotal, reminded);
            }
        } catch (Exception e) {
            // 补跑失败不能带崩定时线程，下一轮继续
            log.error("[DRG补跑] 本轮失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }

    /**
     * 第一类：已出院、主诊断已编码、当前版本无结果行 → 补跑入组
     */
    private int regroupPending(String version) {
        List<DrgRegroupCandidateVO> candidates = drgSimMapper.listPendingRegroup(version, batch);
        if (candidates.isEmpty()) {
            return 0;
        }
        int done = 0;
        for (DrgRegroupCandidateVO c : candidates) {
            try {
                DrgSimVO.SimResult r = drgSimService.simulateByEncounter(c.getAdmissionId(), version);
                if (r == null) {
                    // 首页在补跑过程中被删/主诊断被清空：静默跳过，下一轮再看
                    continue;
                }
                done++;
                if (DrgSimStatusEnum.GROUPED.is(r.getSimStatus())) {
                    // 出组成功即闭环：当年按病案投出的逐条待办（历史口径）就地置已处理
                    closeTodoBySummary(c.getSummaryId());
                }
            } catch (Exception e) {
                // 单条失败不影响本轮其它病案
                log.warn("[DRG补跑] 首页 {} 补跑失败：{}", c.getSummaryId(), e.getMessage());
            }
        }
        return done;
    }

    /**
     * 第三类：已出组但没进组、主诊断还是位数不足的缩写码 → 按短码归一口径重算一次。
     *
     * <p>不加这一步，改造之前写下的 0000 结果行会永久留在那里：补跑只扫「没有结果行」，
     * 它们有结果行，于是 186 条近 7 天的未入组成了没人负责的死角。
     */
    private int regroupShortCodes(String version) {
        List<DrgRegroupCandidateVO> candidates =
                drgSimMapper.listShortCodeUngrouped(version, uncodedDays, SHORT_CODE_COOL_HOURS, batch);
        int done = 0;
        for (DrgRegroupCandidateVO c : candidates) {
            try {
                if (drgSimService.simulateByEncounter(c.getAdmissionId(), version) != null) {
                    done++;
                }
            } catch (Exception e) {
                log.warn("[DRG补跑] 首页 {} 短码重算失败：{}", c.getSummaryId(), e.getMessage());
            }
        }
        return done;
    }

    /**
     * 编码待办汇总：每人每天一条，不在收件箱里按病例逐条刷。
     *
     * <p><b>为什么不逐条投</b>：实测一次打开开关就生成 285 条（48 个病案 × 6 个编码员），
     * 收件箱变成一串同名待办，人只会整体忽略。编码员的真实工作方式是拿一份「待补编码清单」
     * 干一整批，所以这里给「今天还剩多少例 + 最近几例是谁」，处置仍在病案首页/编码工作台就地完成。
     *
     * @return 实际投递人数
     */
    private int remindDaily(int uncodedTotal, int notGroupedTotal,
                            List<DrgRegroupCandidateVO> uncoded, List<DrgRegroupCandidateVO> notGrouped) {
        int total = uncodedTotal + notGroupedTotal;
        // bizId 取当天日期（yyyyMMdd）：天然「每人每天一条」，补录进度在同一条消息里滚动更新
        long bizId = Long.parseLong(LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE));
        if (total == 0) {
            // 全部处理完 → 把今天的汇总待办置已处理（每天只可能有一条，不用逐例关单）
            closeTodoByBizId(bizId);
            return 0;
        }
        List<EmployeeBriefVO> receivers = systemFacadeService
                .listEmployeesByPermissionExcludingRole(CODER_PERMISSION, SYSTEM_ADMIN_ROLE_CODE);
        if (receivers.isEmpty()) {
            log.warn("[DRG补跑] 未找到持有 {} 的编码员，本轮汇总待办未发出", CODER_PERMISSION);
            return 0;
        }
        String title = "DRG 待补编码 " + total + " 例";
        StringBuilder content = new StringBuilder();
        content.append("未编码 ").append(uncodedTotal).append(" 例，已出组未入组 ")
                .append(notGroupedTotal).append(" 例");
        List<String> names = new ArrayList<>();
        for (DrgRegroupCandidateVO c : uncoded) {
            addName(names, c);
        }
        for (DrgRegroupCandidateVO c : notGrouped) {
            addName(names, c);
        }
        if (!names.isEmpty()) {
            content.append("；最近：").append(String.join("、", names));
        }
        content.append("。补录编码后系统自动重跑入组");
        java.util.Map<String, String> payloadMap = new java.util.LinkedHashMap<>();
        payloadMap.put("uncoded", String.valueOf(uncodedTotal));
        payloadMap.put("notGrouped", String.valueOf(notGroupedTotal));
        payloadMap.put("bizDate", LocalDate.now().toString());
        String payload = JSONUtil.toJsonStr(payloadMap);
        int sent = 0;
        for (EmployeeBriefVO receiver : receivers) {
            Long receiverId = receiver.getId();
            if (receiverId == null) {
                continue;
            }
            try {
                // 同一人同一天只投一次；进度变化不重发，避免每次补跑都顶上来一条新待办
                if (sysMessageService.sentWithinHours(BizTypeEnum.DRG_UNGROUPED.getType(),
                        bizId, receiverId, "warning", TODO_DEDUP_HOURS)) {
                    continue;
                }
                sysMessageService.sendSystemMessage(receiverId, receiver.getEmpName(), title, content.toString(),
                        BizTypeEnum.DRG_UNGROUPED.getType(), bizId, "warning", payload, 0);
                sent++;
            } catch (Exception e) {
                log.warn("[DRG补跑] 汇总待办发送失败 receiver={}：{}", receiverId, e.getMessage());
            }
        }
        return sent;
    }

    /**
     * 最近病例名（最多 5 个，够定位到人又不把正文写成一张表）
     */
    private static void addName(List<String> names, DrgRegroupCandidateVO c) {
        if (names.size() >= 5 || !TextUtil.hasText(c.getPatientName())) {
            return;
        }
        names.add(c.getPatientName().trim());
    }

    /**
     * 出组后闭环：把该首页名下待处理的 DRG 待办置为已处理（历史逐条口径的存量消息）
     */
    private void closeTodoBySummary(Long summaryId) {
        closeTodoByBizId(summaryId);
    }

    /**
     * 按 bizId 闭环待办（bizId 既是首页 id，也可能是 yyyyMMdd 的当日汇总键）
     */
    private void closeTodoByBizId(Long bizId) {
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.DRG_UNGROUPED.getType(), bizId, 1);
        } catch (Exception e) {
            log.warn("[DRG补跑] bizId={} 待办闭环失败：{}", bizId, e.getMessage());
        }
    }
}
