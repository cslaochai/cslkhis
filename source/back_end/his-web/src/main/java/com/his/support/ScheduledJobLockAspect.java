package com.his.support;

import com.his.spi.service.JobLockService;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 定时任务多实例互斥切面：给所有 {@link Scheduled} 方法统一套一层 Redis 调度锁，
 * 业务 trigger 无需逐个接入。
 *
 * <p>锁 key = {@code 类简名.方法名}，同一任务在多个后端实例间全局只有一个实例执行；
 * 不同任务 key 不同，互不阻塞。锁只收口调度并发，业务层自身的判重/幂等仍保留。
 *
 * <p>TTL 仅作实例宕机/执行超时的兜底，正常结束在 finally 立即释放：
 * <ul>
 *   <li>fixedDelay/fixedRate：取调度间隔的 3 倍，夹在 20s~30min；</li>
 *   <li>cron 无法静态换算间隔，用 {@code his.schedule.lock.cron-ttl-seconds}（默认 240s，
 *       小于最常见的 5 分钟周期）。日结/归档等长任务若单次执行可能超过该值，靠自身按日期
 *       幂等兜底，或后续为其单独加长 TTL。</li>
 * </ul>
 *
 * <p>本地连接保活类任务（如 SSE heartbeat 遍历的是本实例内存中的 emitter）不能全局互斥，
 * 否则连接落在其他实例上的客户端会因收不到心跳被断开。这类按 {@link #EXCLUDED_JOBS}
 * 与配置 {@code his.schedule.lock.exclude}（逗号分隔，填「类简名.方法名」或仅方法名）豁免，
 * 每个实例各自执行。
 */
@Slf4j
@Aspect
@Component
public class ScheduledJobLockAspect {

    /** 豁免全局锁的本地任务：SSE 心跳依赖各实例自己的内存连接表。 */
    private static final Set<String> EXCLUDED_JOBS = Set.of(
            "MessagePushService.heartbeat",
            "IotAlarmPushService.heartbeat");

    private static final long MIN_FIXED_TTL_MS = 20_000L;
    private static final long MAX_FIXED_TTL_MS = 1_800_000L;

    private final JobLockService jobLockService;
    private final Environment environment;
    private final long cronTtlSeconds;
    private final Set<String> excludedJobs;

    public ScheduledJobLockAspect(JobLockService jobLockService,
                                  Environment environment,
                                  @Value("${his.schedule.lock.cron-ttl-seconds:240}") long cronTtlSeconds,
                                  @Value("${his.schedule.lock.exclude:}") String extraExclude) {
        this.jobLockService = jobLockService;
        this.environment = environment;
        this.cronTtlSeconds = cronTtlSeconds;
        Set<String> excludes = new HashSet<>(EXCLUDED_JOBS);
        if (extraExclude != null && !extraExclude.isBlank()) {
            Arrays.stream(extraExclude.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .forEach(excludes::add);
        }
        this.excludedJobs = Set.copyOf(excludes);
    }

    @Around("@annotation(scheduled)")
    public Object aroundScheduled(ProceedingJoinPoint pjp, Scheduled scheduled) throws Throwable {
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        String jobKey = signature.getDeclaringType().getSimpleName() + "." + signature.getName();

        if (excludedJobs.contains(jobKey) || excludedJobs.contains(signature.getName())) {
            return pjp.proceed();
        }

        Duration ttl = resolveTtl(scheduled);
        Object[] result = new Object[1];
        // Runnable 不允许抛受检异常：proceed 的 Throwable 包装穿透，锁仍由 JobLockService 的 finally 释放。
        boolean ran = jobLockService.runWithLock(jobKey, ttl, () -> {
            try {
                result[0] = pjp.proceed();
            } catch (RuntimeException | Error re) {
                throw re;
            } catch (Throwable t) {
                throw new ScheduledInvokeException(t);
            }
        });
        // 未获锁（其他实例执行中）或 Redis 异常 fail-closed 时本轮跳过：调度方法返回值本就被忽略。
        return ran ? result[0] : null;
    }

    private Duration resolveTtl(Scheduled scheduled) {
        long intervalMs = -1L;
        if (scheduled.fixedDelay() > 0) {
            intervalMs = scheduled.fixedDelay();
        } else if (scheduled.fixedRate() > 0) {
            intervalMs = scheduled.fixedRate();
        } else {
            String raw = !scheduled.fixedDelayString().isBlank() ? scheduled.fixedDelayString()
                    : (!scheduled.fixedRateString().isBlank() ? scheduled.fixedRateString() : null);
            if (raw != null) {
                intervalMs = parseIntervalMs(environment.resolvePlaceholders(raw).trim());
            }
        }
        if (intervalMs > 0) {
            long ttlMs = Math.min(MAX_FIXED_TTL_MS,
                    Math.max(MIN_FIXED_TTL_MS, intervalMs * 3L));
            return Duration.ofMillis(ttlMs);
        }
        return Duration.ofSeconds(cronTtlSeconds);
    }

    /** 兼容毫秒数字与 {@link Duration#parse}（如 PT10S）两种写法；无法解析时退回 cron 默认 TTL。 */
    private long parseIntervalMs(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignore) {
            // 不是纯数字，尝试 Duration 文本
        }
        try {
            return Duration.parse(value).toMillis();
        } catch (Exception ignore) {
            return -1L;
        }
    }

    /** 把目标方法的受检异常包装成运行时异常穿透锁回调，不改变原异常语义。 */
    private static class ScheduledInvokeException extends RuntimeException {
        ScheduledInvokeException(Throwable cause) {
            super(cause);
        }
    }
}
