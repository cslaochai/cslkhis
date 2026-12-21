package com.his.charge.support;

import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.enums.ArrearsFeeClassEnum;
import com.his.common.util.TextUtil;
import com.his.spi.service.SystemConfigFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

/**
 * 住院欠费管控阈值的唯一读写处（585 起：来源 sys_config 的 charge.arrears.* 键）。
 *
 * <p>为什么阈值不放收费表：欠费多少算欠、到多少停费，是全院判定口径（提醒、欠费榜、医嘱闸门三处共用）。
 * 口径放「系统管理 → 参数设置」，改一次即全院生效，并且和其它参数一样留变更原因。
 * {@code biz_arrears_policy} 单行保留作历史留档，判定不再读它。
 *
 * <p>缺省值与 597 铺底一致：参数被误删/清空时按缺省判定，不至于一夜之间全员不提醒或全员被停费。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ArrearsPolicySettings {

    /** 预警线缺省 1 万元 */
    public static final BigDecimal DEFAULT_WARN_LINE = new BigDecimal("10000.00");

    /** 停费线缺省 2 万元 */
    public static final BigDecimal DEFAULT_STOP_LINE = new BigDecimal("20000.00");

    private static final String ENABLED = "1";
    private static final String DISABLED = "0";

    /** 停费类别缺省：检查、检验、治疗 */
    private static final String DEFAULT_STOP_CLASSES = "2,3,4";

    /** 绿色通道免停费缺省开启：胸痛/卒中/创伤的时间窗不容许等家属缴费 */
    private static final String DEFAULT_GREEN_CHANNEL_EXEMPT = ENABLED;

    private final SystemConfigFacadeService systemConfigFacadeService;

    /**
     * 欠费预警线（元）：欠费达到该值才写告警并发催缴站内信。
     */
    public BigDecimal warnLine() {
        return decimal(SystemConfigKeyConst.CHARGE_ARREARS_WARN_LINE, DEFAULT_WARN_LINE);
    }

    /**
     * 欠费停费线（元）：欠费达到该值且停费开关打开时拦截择期类新开医嘱。
     */
    public BigDecimal stopLine() {
        return decimal(SystemConfigKeyConst.CHARGE_ARREARS_STOP_LINE, DEFAULT_STOP_LINE);
    }

    /**
     * 停费管控是否开启（缺省关闭：先提醒、后停费，别一上线就把在院患者全停）。
     */
    public boolean stopEnabled() {
        String v = systemConfigFacadeService.getConfigValue(
                SystemConfigKeyConst.CHARGE_ARREARS_STOP_ENABLED, DISABLED);
        return ENABLED.equals(v == null ? null : v.trim());
    }

    /**
     * 被拦截的费用类别码值集合（药品/手术/输血由调用侧排除，与本配置无关）。
     */
    public Set<Integer> stopClasses() {
        return ArrearsFeeClassEnum.parseCodes(stopClassesText());
    }

    /**
     * 停费类别码值串（页面回显用）：参数原样返回，空则给缺省串。
     */
    public String stopClassesText() {
        String v = systemConfigFacadeService.getConfigValue(
                SystemConfigKeyConst.CHARGE_ARREARS_STOP_CLASSES, DEFAULT_STOP_CLASSES);
        return TextUtil.hasText(v) ? v.trim() : DEFAULT_STOP_CLASSES;
    }

    /**
     * 绿色通道（胸痛/卒中/创伤中心）患者住院期间是否免停费、免催缴。
     */
    public boolean greenChannelExempt() {
        String v = systemConfigFacadeService.getConfigValue(
                SystemConfigKeyConst.CHARGE_ARREARS_GREEN_CHANNEL_EXEMPT, DEFAULT_GREEN_CHANNEL_EXEMPT);
        return ENABLED.equals(v == null ? null : v.trim());
    }

    /**
     * 保存阈值（参数设置页与欠费管控页共用这一个写入口，两处入口不会写出两套口径）。
     *
     * @param stopClasses        逗号分隔码值串；为空则不动原值（页面未改这一项时不要把它洗成空）
     * @param greenChannelExempt 绿色通道免停费（1/0）；null 则不动原值
     */
    public void save(BigDecimal warnLine, BigDecimal stopLine, int stopEnabled, String stopClasses,
                     Integer greenChannelExempt) {
        systemConfigFacadeService.setConfigValue(SystemConfigKeyConst.CHARGE_ARREARS_WARN_LINE,
                "住院欠费预警线（元）", money(warnLine));
        systemConfigFacadeService.setConfigValue(SystemConfigKeyConst.CHARGE_ARREARS_STOP_LINE,
                "住院欠费停费线（元）", money(stopLine));
        systemConfigFacadeService.setConfigValue(SystemConfigKeyConst.CHARGE_ARREARS_STOP_ENABLED,
                "住院欠费停费管控", String.valueOf(stopEnabled));
        if (TextUtil.hasText(stopClasses)) {
            systemConfigFacadeService.setConfigValue(SystemConfigKeyConst.CHARGE_ARREARS_STOP_CLASSES,
                    "住院欠费停费费用类别", stopClasses.trim());
        }
        if (greenChannelExempt != null) {
            systemConfigFacadeService.setConfigValue(SystemConfigKeyConst.CHARGE_ARREARS_GREEN_CHANNEL_EXEMPT,
                    "住院绿色通道免停费", String.valueOf(greenChannelExempt));
        }
    }

    /**
     * 金额参数统一两位小数落库：留痕要能逐字比对，写法漂移会把「没改」记成「改成 1000.00」。
     */
    private String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private BigDecimal decimal(String key, BigDecimal defaultValue) {
        String v = systemConfigFacadeService.getConfigValue(key, null);
        if (!TextUtil.hasText(v)) {
            return defaultValue;
        }
        try {
            return new BigDecimal(v.trim());
        } catch (NumberFormatException ex) {
            // 参数被写成非数字：按缺省判定并留日志，别让医嘱闸门因一个错字全放行/全拦死
            log.warn("[欠费管控] 参数 {} 值不合法（{}），按缺省 {} 判定", key, v, defaultValue.toPlainString());
            return defaultValue;
        }
    }
}
