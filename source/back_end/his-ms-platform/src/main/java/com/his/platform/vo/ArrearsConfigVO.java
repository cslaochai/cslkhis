package com.his.platform.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 住院欠费管控参数 VO（来源 sys_config：charge.arrears.warn_line / stop_line / stop_enabled / green_channel_exempt）
 */
@Data
public class ArrearsConfigVO {

    /** 欠费预警线（元）：达到该值才发欠费提醒（站内信 + 告警），未达线只提示不催缴 */
    private BigDecimal warnLine;

    /** 欠费停费线（元）：达到该值且停费开关打开时拦截择期检查/检验/治疗类新开医嘱 */
    private BigDecimal stopLine;

    /** 停费管控开关（1-开启 0-关闭）：关闭时欠费只提示不拦截 */
    private Integer stopEnabled;

    /** 绿色通道免停费（1-开启 0-关闭）：胸痛/卒中/创伤中心患者住院期间不停费、不催缴 */
    private Integer greenChannelExempt;
}
