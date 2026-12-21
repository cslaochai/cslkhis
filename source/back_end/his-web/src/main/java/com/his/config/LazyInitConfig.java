package com.his.config;

import com.his.platform.support.PasswordCipherService;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.boot.LazyInitializationExcludeFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * 启动懒加载的「必须 eager」白名单。
 *
 * <p>背景：启动慢的最大一段不是某个类初始化重，而是 414 个 Mapper + 346 个 ServiceImpl 在
 * refresh 期间被逐个创建（MyBatis 要在 Mapper bean 创建时解析注解 SQL 注册 MappedStatement）。
 * dev profile 因此默认开 {@code spring.main.lazy-initialization=true}（application-dev.yml），
 * 把这些 bean 推迟到首次真正用到时再建，Started 能提前一截。
 *
 * <p>但有三类 bean 绝不能跟着懒，否则代价从「启动慢」变成「首个请求卡死」：
 * <ul>
 *   <li>{@link DataSource}：懒了就是首个请求才建 Hikari 池（实测 +0.9s），且
 *       ConnectionValidator 的 fail-fast 失去意义；</li>
 *   <li>{@link SqlSessionFactory}：懒了意味着首个请求才 buildSqlSessionFactory，
 *       那一步要把 mapper/**&#47;*.xml 全解析一遍，首个页面会等好几秒；</li>
 *   <li>{@link SqlSessionTemplate}：Statements 缓存与 SqlSession 代理都挂在它上面，跟着工厂一起提前建。</li>
 *   <li>{@link JmxHikariExcludeConfig}：构造时要把 dataSource 从 MBeanExporter 的导出名单里摘掉；
 *       懒了这段就不执行，连接池自注册的 PoolConfig MXBean 与 Spring 的 dataSource 导出会撞同名
 *       ObjectName，启动直接 InstanceAlreadyExistsException。</li>
 *   <li>{@link PasswordCipherService}：@PostConstruct 要校验 his.security.sm2.private-key 已配置；
 *       懒了这道守门就不执行，缺配置会拖到首次登录才暴露，失去「启动即拒绝」的意义。</li>
 * </ul>
 *
 * <p>注意 {@code @Bean} 必须是 static：{@code LazyInitializationBeanFactoryPostProcessor}
 * 在执行 BeanFactoryPostProcessor 阶段就要拿到这个 filter，非 static 的 @Bean 会迫使本配置类
 * 提前实例化，触发「配置类不能在这里被初始化」的告警链。
 *
 * <p>生产 profile 不设 lazy-initialization（默认 false），本 filter 不生效，行为与改造前一致。
 */
@Configuration(proxyBeanMethods = false)
public class LazyInitConfig {

    @Bean
    static LazyInitializationExcludeFilter lazyInitExcludeFilter() {
        LazyInitializationExcludeFilter eagerTypes = LazyInitializationExcludeFilter.forBeanTypes(
                DataSource.class, SqlSessionFactory.class, SqlSessionTemplate.class,
                JmxHikariExcludeConfig.class, PasswordCipherService.class);
        return (beanName, beanDefinition, beanType) ->
                eagerTypes.isExcluded(beanName, beanDefinition, beanType)
                        || JmxHikariExcludeConfig.class.getName().equals(beanDefinition.getBeanClassName());
    }
}
