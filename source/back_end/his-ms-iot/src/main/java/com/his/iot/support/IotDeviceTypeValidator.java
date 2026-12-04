package com.his.iot.support;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * {@link IotDeviceType} 的校验实现：只认 {@link DeviceTypeSchema} 注册表里的类型码。
 * <p>
 * 不注入任何 Bean，Hibernate Validator 直接反射实例化即可，不改变现有校验链路。
 */
public class IotDeviceTypeValidator implements ConstraintValidator<IotDeviceType, String> {

    private boolean allowBlank;

    @Override
    public void initialize(IotDeviceType annotation) {
        this.allowBlank = annotation.allowBlank();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        if (value.isBlank()) {
            return allowBlank;
        }
        return DeviceTypeSchema.of(value) != null;
    }
}
