package com.his.common.annotation;

import com.his.common.enums.OperModuleEnum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注 Controller 归属的日志业务模块。
 *
 * <p>操作日志拦截器据此把写操作归到 {@link OperModuleEnum} 对应的一级业务域；
 * 未标注的 Controller 兜底 {@link OperModuleEnum#OTHER}。注解标在 Controller 类上。</p>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperModule {

    /**
     * 归属业务模块
     */
    OperModuleEnum value();
}
