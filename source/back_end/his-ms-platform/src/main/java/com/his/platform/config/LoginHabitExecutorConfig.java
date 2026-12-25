package com.his.platform.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 登录痕迹（最后登录时间/IP/登录次数）专用线程池。
 *
 * <p><b>为什么要异步</b>：这条 UPDATE 只写登录时间和次数，与登录结果无关，
 * 却挂在登录主流程里同步跑。批量并发登录（压测、仿真造数、早高峰集中打卡）时，
 * 同一账号的 update 会在 {@code sys_user} 行锁上互相排队，实测撞到过
 * 50 秒锁等待后抛 {@code Lock wait timeout exceeded}，用户看到的就是「登录报 500」。
 *
 * <p><b>为什么用自己的池</b>：登录是入口动作，不能与其他后台任务共用队列；
 * 队列满时用 {@link ThreadPoolExecutor.DiscardPolicy} 直接丢弃——丢一条登录痕迹无所谓，
 * 绝不能像 AbortPolicy 那样把异常抛回登录线程。
 */
@Configuration
public class LoginHabitExecutorConfig {

    public static final String BEAN_NAME = "loginHabitExecutor";

    @Bean(BEAN_NAME)
    public ThreadPoolTaskExecutor loginHabitExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("login-habit-");
        // 丢弃而不是回落到请求线程：登录必须永远不被这条 UPDATE 拖慢
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(false);
        return executor;
    }
}
