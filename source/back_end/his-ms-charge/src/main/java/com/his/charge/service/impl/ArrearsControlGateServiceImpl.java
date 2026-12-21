package com.his.charge.service.impl;


import com.his.charge.service.ArrearsControlGateService;
import com.his.charge.service.InpatientAccountService;
import com.his.charge.support.ArrearsPolicySettings;
import com.his.common.enums.ArrearsFeeClassEnum;
import com.his.common.util.TextUtil;
import com.his.spi.service.GreenChannelFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 欠费管控 Gate 实现（SPI：接口声明在 his-system.api，本类是 his-charge 侧实现）。
 *
 * <p>阈值来源 585 起改为 sys_config（{@link ArrearsPolicySettings}），与「参数设置」页同一组参数。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ArrearsControlGateServiceImpl implements ArrearsControlGateService {

    /**
     * 永不拦截的医嘱类别：1-药品 6-手术 7-输血（治疗生命线，与配置无关）
     */
    private static final Set<Integer> NEVER_STOP_CLASSES = Set.of(1, 6, 7);

    private final ArrearsPolicySettings arrearsPolicySettings;

    private final InpatientAccountService inpatientAccountService;

    private final GreenChannelFacadeService greenChannelFacadeService;

    @Override
    public CheckResult checkNewOrder(OrderCheck command) {
        // 先看开关：关闭时一条参数都不用再读（开医嘱是高频路径）
        if (!arrearsPolicySettings.stopEnabled() || command == null || command.getAdmissionId() == null) {
            return CheckResult.allow();
        }
        // 绿色通道优先于额度：胸痛/卒中/创伤的时间窗不容许等家属缴费，达线也不拦
        if (arrearsPolicySettings.greenChannelExempt()) {
            String greenChannel = greenChannelFacadeService.greenChannelOf(command.getAdmissionId());
            if (TextUtil.hasText(greenChannel)) {
                return CheckResult.allow();
            }
        }
        BigDecimal stopLine = arrearsPolicySettings.stopLine();
        if (stopLine.signum() <= 0) {
            return CheckResult.allow();
        }
        BigDecimal arrears = inpatientAccountService.arrearsView(command.getAdmissionId()).arrearsAmount();
        if (arrears.compareTo(stopLine) < 0) {
            return CheckResult.allow();
        }

        Set<Integer> stopClasses = arrearsPolicySettings.stopClasses();
        Set<Integer> hit = command.getOrderClasses() == null ? Set.of()
                : command.getOrderClasses().stream()
                .filter(c -> !NEVER_STOP_CLASSES.contains(c))
                .filter(stopClasses::contains)
                .collect(Collectors.toSet());
        if (hit.isEmpty()) {
            return CheckResult.allow();
        }
        String classNames = hit.stream().map(c -> ArrearsFeeClassEnum.getLabel(c, "其他")).collect(Collectors.joining("、"));
        return CheckResult.deny(String.format(
                "该患者已欠费 %.2f 元（停费线 %.2f 元），按院方管控策略暂停「%s」类新开医嘱；药品/手术/急救类不受影响，请通知在出院结算后办理缴费",
                arrears, stopLine, classNames));
    }
}
