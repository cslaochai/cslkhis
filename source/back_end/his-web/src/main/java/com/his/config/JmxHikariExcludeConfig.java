package com.his.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.jmx.export.MBeanExporter;

import javax.sql.DataSource;

/**
 * 连接池自注册的 MXBean 与 Spring JMX 导出的互斥声明。
 *
 * <p>问题：{@code register-mbeans=true} 时 Hikari 池在启动时就把自己注册成
 * {@code com.zaxxer.hikari:type=PoolConfig (HikariPool-1)}；而 {@link HikariDataSource} 实现了
 * {@code HikariConfigMXBean}，Spring 的 {@link MBeanExporter} 会把它当 MBean 再导出一次，同名二次
 * 注册直接抛 {@code InstanceAlreadyExistsException}，启动中止。
 *
 * <p>Boot 自带的同一条互斥声明在 {@code DataSourceJmxConfiguration.Hikari} 里，但它是个没有任何
 * bean 依赖的配置类：dev 开了 {@code spring.main.lazy-initialization} 之后没人取它，就被懒掉了，
 * 互斥不执行。本类在项目内复刻这条声明，并由 {@link LazyInitConfig} 强制 eager，
 * 保证在 {@link MBeanExporter#afterSingletonsInstantiated} 之前把 dataSource 摘出导出名单。
 */
@Configuration(proxyBeanMethods = false)
public class JmxHikariExcludeConfig {

    JmxHikariExcludeConfig(DataSource dataSource, ObjectProvider<MBeanExporter> mBeanExporter) {
        mBeanExporter.ifUnique(exporter -> {
            if (dataSource instanceof HikariDataSource hikari && hikari.isRegisterMbeans()) {
                exporter.addExcludedBean("dataSource");
            }
        });
    }
}
