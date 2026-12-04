package com.his.iot.support;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 设备类型码值校验：取值直接查 {@link DeviceTypeSchema} 注册表，DTO 里不再抄一份字面量清单。
 * <p>
 * 抄字面量的那份清单没有编译期约束，注册表加了类型、DTO 忘改，接口就会把合法类型判成非法
 * （2026-12-04 {@code /iot/telemetry/historyList} 报「设备类型取值不合法」：{@code @AllowedValues}
 * 还停在 11 类，注册表已是 22 类，影像/生命支持/后勤 10 类全部被拦）。
 */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = IotDeviceTypeValidator.class)
public @interface IotDeviceType {

    String message() default "设备类型取值不合法";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /**
     * 空串是否放行。默认 true，对应「空=全部类型」的查询条件；
     * 单值查询要求必填时另加 {@code @NotBlank}，不靠本开关表达。
     */
    boolean allowBlank() default true;
}
