package com.his.spi.service;

import java.time.Duration;

/**
 * 定时任务多实例调度互斥端口。
 *
 * <p>每个后端实例各自触发 {@code @Scheduled}，多实例连同一个库时同一轮扫描会被并发执行。
 * 业务层的「N 小时内发过」是先查后写，挡不住多实例同时查到未发送而重复投递；
 * 调度锁保证同一时刻全局只有一个实例执行该任务。
 *
 * <p>锁只收口调度并发，不替代业务判重：发送节流/幂等仍保留，作为锁 TTL 过期、
 * 任务执行超过 TTL 等极端情况下的第二道防线。
 */
public interface JobLockService {

    /**
     * 抢到调度锁才执行任务，执行完（或异常）在 finally 释放。
     *
     * @param jobKey 业务任务名（如 {@code inpatient-leave-overdue}），实现统一加 Redis key 前缀
     * @param ttl    锁兜底过期时间：应大于任务常规耗时、小于调度间隔，避免实例宕机后长期占锁
     * @param task    实际调度逻辑
     * @return true=本实例获锁并执行；false=其他实例持锁跳过，或 Redis 异常按 fail-closed 本轮不执行
     */
    boolean runWithLock(String jobKey, Duration ttl, Runnable task);
}
