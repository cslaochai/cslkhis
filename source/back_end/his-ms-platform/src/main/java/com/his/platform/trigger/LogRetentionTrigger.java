package com.his.platform.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.platform.mapper.SysFieldChangeLogMapper;
import com.his.platform.mapper.SysOperLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 日志表保留策略：每天凌晨把 {@code sys_oper_log} 与 {@code sys_field_change_log} 收到保留窗口内。
 *
 * <p><b>为什么要有它</b>：这两张表只增不减，实测 {@code sys_oper_log} 888MB / 158 万行、
 * {@code sys_field_change_log} 732MB 数据 + 518MB 索引 / 353 万行，合计 2.1GB。
 * InnoDB 缓冲池只有 128MB，日志页把业务表页持续挤出去，
 * {@code biz_fee_record}（72MB）的聚合本来该在内存里做，结果每次都要回磁盘随机读，
 * 5 秒的查询拖到 9 秒。
 *
 * <p><b>两条规则同时生效</b>：
 * <ol>
 *   <li>时间窗口：删除早于 {@code days} 天的行；</li>
 *   <li>行数上限：{@code maxRows} 行封顶，超出就按 id 从最老的删。</li>
 * </ol>
 * 为什么不能只按时间：仿真全速跑的时候一天就能写 35 万行，99% 的数据都落在 30 天内，
 * 单靠「保留 30 天」一行都删不掉（实测可删 1.6 万行 / 158 万行）。行数上限才是真正兜住容量的一条。
 *
 * <p><b>为什么分批</b>：一次删几百万行会撑大 undo、长时间持锁，仿真还在写库，直接把写入拖死。
 * 这里每批 {@code batch} 行、每轮最多 {@code maxBatches} 批，删不完第二天继续。
 *
 * <p><b>为什么物理删</b>：两张表都继承 {@code BaseEntity}，{@code del_flag} 带 {@code @TableLogic}，
 * 走 {@code remove()} 只会软删，行还占着同样的数据页，缓冲池照样被冲刷——这条铁律写错了，
 * 整个清理就是自欺欺人。所以 mapper 上是显式 {@code @Delete}。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LogRetentionTrigger {

    private final SysOperLogMapper sysOperLogMapper;
    private final SysFieldChangeLogMapper sysFieldChangeLogMapper;

    /**
     * 保留天数。默认 30。
     */
    @Value("${his.log.retention.days:30}")
    private int retentionDays;

    /**
     * 操作日志行数上限。默认 50 万行（约 280MB），超出按最老 id 删。
     */
    @Value("${his.log.retention.oper-max-rows:500000}")
    private long operMaxRows;

    /**
     * 字段变更日志行数上限。默认 50 万行（约 180MB + 75MB 索引）。
     */
    @Value("${his.log.retention.field-max-rows:500000}")
    private long fieldMaxRows;

    /**
     * 单批删除行数。5000 行一批，一个事务内的 undo 与锁范围都可控。
     */
    @Value("${his.log.retention.batch:5000}")
    private int batch;

    /**
     * 单轮最多跑多少批，防止一次清理占满 IO。200 批 = 100 万行/轮。
     */
    @Value("${his.log.retention.max-batches:200}")
    private int maxBatches;

    /**
     * 开关。<b>默认关闭</b>——删除不可回滚，必须由人工确认后显式置 true 才允许跑。
     *
     * <p>当前库 30 天内的日志行占 99.9%（{@code sys_field_change_log} 353 万行全在 30 天内），
     * 「保留 30 天」这个条件等于一行都删不掉；而「50 万行上限」等于只留最近 4 天。
     * 两个口径都不对，保留策略待定，代码留着备将来决策，不参与日常调度。
     */
    @Value("${his.log.retention.enabled:false}")
    private boolean enabled;

    /**
     * 每天 03:30 检查。选这个点是因为日结在 00:10、归档在 01:00 之后，避开所有批量任务。
     */
    @Scheduled(cron = "0 30 3 * * ?")
    public void purgeDaily() {
        if (!enabled) {
            log.debug("[日志保留] 已关闭（his.log.retention.enabled=false），本轮跳过");
            return;
        }
        try {
            SystemOperatorContext.bindSystemTask();
            LocalDateTime before = LocalDateTime.now().minusDays(retentionDays);
            log.info("[日志保留] 开始：保留 {} 天（早于 {} 删除），单批 {} 行，单轮上限 {} 批",
                    retentionDays, before, batch, maxBatches);

            long t0 = System.currentTimeMillis();
            int operByTime = purgeByTime("操作日志", before,
                    n -> sysOperLogMapper.purgeBefore(before, n));
            int fieldByTime = purgeByTime("字段变更日志", before,
                    n -> sysFieldChangeLogMapper.purgeBefore(before, n));

            int operByRows = purgeByRows("操作日志", operMaxRows, n -> sysOperLogMapper.purgeOldest(n));
            int fieldByRows = purgeByRows("字段变更日志", fieldMaxRows, n -> sysFieldChangeLogMapper.purgeOldest(n));

            log.info("[日志保留] 完成：操作日志删 {} 行（超期 {} + 超限 {}），字段变更日志删 {} 行（超期 {} + 超限 {}），耗时 {} ms",
                    operByTime + operByRows, operByTime, operByRows,
                    fieldByTime + fieldByRows, fieldByTime, fieldByRows,
                    System.currentTimeMillis() - t0);
        } catch (Exception e) {
            // 清理失败不能带崩定时线程，第二天重试
            log.error("[日志保留] 清理失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }

    /**
     * 按时间窗分批删，返回实际删除行数。
     */
    private int purgeByTime(String table, LocalDateTime before, BatchPurger purger) throws InterruptedException {
        int total = 0;
        for (int i = 0; i < maxBatches; i++) {
            int deleted = purger.purge(batch);
            total += deleted;
            // 不足一批说明已删干净
            if (deleted < batch) {
                break;
            }
            // 让出一小会儿，别和仿真写入抢 IO
            Thread.sleep(20L);
        }
        if (total > 0) {
            log.info("[日志保留] {} 超期（早于 {}）删除 {} 行", table, before.toLocalDate(), total);
        }
        return total;
    }

    /**
     * 按行数上限分批删最老的行，返回实际删除行数。
     */
    private int purgeByRows(String table, long maxRows, BatchPurger purger) throws InterruptedException {
        long current = currentRows(table);
        if (current <= maxRows) {
            return 0;
        }
        log.info("[日志保留] {} 现有 {} 行，超过上限 {} 行，开始按最老顺序删", table, current, maxRows);
        int total = 0;
        for (int i = 0; i < maxBatches && current - total > maxRows; i++) {
            int deleted = purger.purge(batch);
            total += deleted;
            if (deleted < batch) {
                break;
            }
            Thread.sleep(20L);
        }
        log.info("[日志保留] {} 超限删除 {} 行，剩余约 {} 行", table, total, current - total);
        return total;
    }

    /**
     * 精确行数。用 mapper 的 selectCount 会带上 {@code del_flag=0}，这里直接问 information_schema
     * 拿不到实时值，改为 selectCount —— 日志表没有软删行，两者等价。
     */
    private long currentRows(String table) {
        return "操作日志".equals(table)
                ? sysOperLogMapper.selectCount(null)
                : sysFieldChangeLogMapper.selectCount(null);
    }

    /**
     * 一批删除动作，按行数返回影响行数。
     */
    @FunctionalInterface
    private interface BatchPurger {
        int purge(int limit);
    }
}
