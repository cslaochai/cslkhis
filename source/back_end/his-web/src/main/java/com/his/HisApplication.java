package com.his;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 启动类。
 */
@SpringBootApplication
/*
 * 扫描范围必须是显式包列表：原写法 com.his.**.mapper 会让 Spring 递归遍历整个 com/his 目录树
 * （4588 个 class 全扫一遍），启动扫描段实测多花数秒；而真实 Mapper 全部落在「模块根下一层」，
 * 递归换不到任何东西。
 *
 * 维护规则：新增模块带 Mapper 时必须在此追加 com.his.<模块>.mapper，漏了会在启动注入时报
 * NoSuchBeanDefinition（能立刻发现，不会静默）。唯一的分层子域是医保结算
 * com.his.charge.settle.mapper（AGENTS §4.1 的 4 处例外之一），单独列出。
 */
@MapperScan({
        "com.his.medicaltech.mapper",
        "com.his.clinical.mapper",
        "com.his.inpatient.mapper",
        "com.his.pharmacy.mapper",
        "com.his.platform.mapper",
        "com.his.charge.mapper",
        "com.his.charge.settle.mapper",
        "com.his.outpatient.mapper",
        "com.his.patient.mapper",
        "com.his.operation.mapper",
        "com.his.ai.mapper",
        "com.his.app.mapper",
        "com.his.iot.mapper",
        "com.his.workflow.mapper"
})
@EnableScheduling
@EnableAsync
/*
 * 死锁重试：MySQL 1213（Deadlock found）与 1205（lock wait timeout）是「重跑一次就好」类错误，
 * 重试拦截器注册在事务拦截器外层（spring-retry 的 order 为 LOWEST_PRECEDENCE-1，事务为 LOWEST_PRECEDENCE），
 * 所以每次重试都是一次全新的独立事务，不会复用已被 InnoDB 回滚的旧事务。
 */
@EnableRetry
public class HisApplication {

    /**
     * 启动阶段剖析：BufferingApplicationStartup 记录每个 Bean 的创建耗时，
     * 启动后 GET /actuator/startup 可按 duration 排序（需 management.endpoints.web.exposure.include 含 startup）。
     * 容量 4096 步，内存开销可忽略；不做剖析时它是纯观察者，不影响启动行为。
     */
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(HisApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(4096));
        application.run(args);
    }
}
