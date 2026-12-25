package com.his.platform.spi;

import com.his.spi.service.JobLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

/**
 * 基于 Redis SET NX EX 的调度锁实现。
 *
 * <p>释放用 owner token 比对后删除，避免本实例执行超过 TTL、锁过期被别人拿到后，
 * finally 里误删对方的锁。Redis 不可用时 fail-closed（本轮跳过）：催办类任务重复投递的
 * 代价高于延迟一轮，且 Redis 本就是登录/缓存/序列的核心依赖，故障期间实例不宜各自扫描。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobLockServiceImpl implements JobLockService {

    private static final String KEY_PREFIX = "his:lock:job:";

    /** 仅当 value 仍是自己的 token 才删除，原子 compare-and-del。 */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then "
                    + "return redis.call('del', KEYS[1]) "
                    + "else return 0 end",
            Long.class);

    private final StringRedisTemplate stringRedisTemplate;

    /** 进程级标识：区分不同 JVM；每轮抢锁再拼 UUID，区分同一 JVM 的不同调度轮次。 */
    private final String instanceId = ProcessHandle.current().pid() + "-" + UUID.randomUUID();

    @Override
    public boolean runWithLock(String jobKey, Duration ttl, Runnable task) {
        String key = KEY_PREFIX + jobKey;
        String token = instanceId + ":" + UUID.randomUUID();

        Boolean acquired;
        try {
            acquired = stringRedisTemplate.opsForValue().setIfAbsent(key, token, ttl);
        } catch (Exception e) {
            log.error("[调度锁] Redis 异常，本轮跳过 job={}：{}", jobKey, e.getMessage(), e);
            return false;
        }
        if (!Boolean.TRUE.equals(acquired)) {
            log.info("[调度锁] 其他实例正在执行，本轮跳过 job={}", jobKey);
            return false;
        }

        try {
            task.run();
            return true;
        } finally {
            try {
                stringRedisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(key), token);
            } catch (Exception e) {
                // 删除失败不影响业务结果，key 有 TTL 兜底，到期自动释放
                log.warn("[调度锁] 释放失败，等待 TTL 过期 job={}：{}", jobKey, e.getMessage());
            }
        }
    }
}
