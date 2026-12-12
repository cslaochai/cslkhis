package com.his.outpatient.trigger;

import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.util.TextUtil;
import com.his.outpatient.mapper.EmergencyMapper;
import com.his.spi.service.SystemFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 急诊候诊滞留收口。
 *
 * <p><b>要解决的问题</b>：急诊单的候诊时长是读时现算（{@code now - admission_time}），
 * 只要状态还是「候诊」就一直往上涨；而日终结转只收挂号单和队列行，不收急诊单。
 * 结果是跨日没人接诊的急诊会永久留在大屏上（实测有单挂到 996 分钟），
 * 而且在界面上也关不掉 —— 日终结转已把挂号置「未就诊」、队列置「已失效」，
 * 接诊/离院回写时守卫不认这两个状态。
 *
 * <p><b>为什么按小时不按自然日</b>：急诊 24 小时开放，凌晨到院的患者本来就跨日，
 * 按「就诊日」收会把正在看的人一起判掉。阈值走系统参数
 * {@link SystemConfigKeyConst#EMERGENCY_WAIT_STALE_CLOSE_HOURS}（默认 12 小时，
 * 夹在 1~72），盖得住一个夜班又能挡住僵尸单。
 *
 * <p><b>只收「候诊」</b>：诊治中/留观跨日是正常的临床过程，另有留观 48/72 小时预警，
 * 不能被这条扫掉。
 *
 * <p>可重入：同一批行收过一次就不再命中（状态已离开候诊）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmergencyStaleCloseJob {

    /**
     * 阈值兜底（小时）：系统参数读不到时用。12 小时 = 傍晚到院、次日清晨还在诊都不算滞留。
     */
    private static final int DEFAULT_STALE_CLOSE_HOURS = 12;

    /**
     * 阈值下限/上限：参数被写成 0 等于「把此刻还在候诊的人一次性清空」，
     * 写成四位数等于「永不收口」，两种都得挡住。
     */
    private static final int MIN_STALE_HOURS = 1;

    private static final int MAX_STALE_HOURS = 72;

    /**
     * 留痕文案，与 {@code EmergencyMapper#closeStaleWaiting} 里
     * {@code remark LIKE '%急诊滞留收口%'} 的判据逐字对应，改这里必须同步改 SQL。
     */
    private static final String MARKER = "【急诊滞留收口 自动转离院】";

    /**
     * 定时任务没有登录态，操作人落系统值（与日终结转 {@code system:dayEndSettle} 同口径）
     */
    private static final String OPERATOR = "system:emergencyStaleClose";

    /**
     * 页面顺手跑的最小间隔：大屏 30 秒轮询一次，不能每轮都打一次 UPDATE
     */
    private static final long MIN_INTERVAL_MS = 10 * 60 * 1000L;

    private final EmergencyMapper emergencyMapper;

    private final SystemFacadeService systemFacadeService;

    private final AtomicLong lastRunAt = new AtomicLong(0L);

    /**
     * 每天 00:20 跑一轮：排在日终结转（00:10）之后 —— 那一步刚把挂号置「未就诊」、
     * 队列置「已失效」，这里紧跟着把还挂在候诊的急诊单收掉，两处口径同时收敛。
     */
    @Scheduled(cron = "0 20 0 * * ?")
    public void scheduledClose() {
        sweep(true);
    }

    /**
     * 进急诊相关页面顺手跑一轮，10 分钟内最多一次。
     *
     * <p>和日终结转的「进页面补跑」同一个思路：进程停过夜时，定时任务不会补历史，
     * 靠这次兜住。失败只记日志，不影响本次查询。
     *
     * @return 本次实际收口的条数
     */
    public int ensureClosed() {
        long now = System.currentTimeMillis();
        if (now - lastRunAt.get() < MIN_INTERVAL_MS) {
            return 0;
        }
        return sweep(false);
    }

    /**
     * 立刻跑一轮（日终结转收尾时调用，不吃节流）
     *
     * @return 本次实际收口的条数
     */
    public int closeNow() {
        return sweep(false);
    }

    private int sweep(boolean scheduled) {
        lastRunAt.set(System.currentTimeMillis());
        try {
            int hours = staleCloseHours();
            LocalDateTime cutoff = LocalDateTime.now().minusHours(hours);
            int closed = emergencyMapper.closeStaleWaiting(cutoff, hours, MARKER, OPERATOR);
            if (closed > 0) {
                log.warn("[急诊滞留] {}收口 {} 条：入急诊早于 {}（阈值 {} 小时）仍停在候诊，已置「离院」",
                        scheduled ? "定时任务" : "页面补跑", closed, cutoff, hours);
            }
            return closed;
        } catch (Exception e) {
            // 收口是维护动作，失败不能把调用方的查询/结转一起拖挂，下一轮还会再扫到
            log.warn("[急诊滞留] 收口失败：{}", e.getMessage());
            return 0;
        }
    }

    /**
     * 阈值小时数：系统参数优先，读不到/非法回落到 {@link #DEFAULT_STALE_CLOSE_HOURS}。
     */
    private int staleCloseHours() {
        try {
            String value = systemFacadeService.findConfigValue(
                    SystemConfigKeyConst.EMERGENCY_WAIT_STALE_CLOSE_HOURS);
            if (TextUtil.hasText(value)) {
                return Math.min(MAX_STALE_HOURS, Math.max(MIN_STALE_HOURS, Integer.parseInt(value.trim())));
            }
        } catch (Exception ignored) {
            // 参数读不到就用默认值：收口不能因为配置表出问题而失效
        }
        return DEFAULT_STALE_CLOSE_HOURS;
    }
}