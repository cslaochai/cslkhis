package com.his.charge.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 医保结算与联网通道配置（his.insurance.*）。
 * <ul>
 *   <li>enabled：医保联网结算总开关。false = 不支持医保结算，结算时按自费原价走，不查医保；</li>
 *   <li>channel：联网通道。参保状态只认 remote（医保前置机），mock 通道永远查不到参保；</li>
 *   <li>channel.interfaces：HIS 侧医保交易清单，编号与《医疗保障信息平台定点医药机构接口规范（基线版）》一致。</li>
 * </ul>
 * HIS 与前置机同属院内可信域，走内网明文 JSON；国密加签加密由前置机在局端段（前置↔医保局）完成，HIS 侧不持医保证书。
 */
@Slf4j
@Data
@Component
@ConfigurationProperties(prefix = "his.insurance")
public class InsuranceProperties {

    /**
     * 医保联网结算总开关：true=支持医保结算（按 channel.mode 远程查参保）；
     * false=不支持医保结算，结算时按自费原价走，不查医保
     */
    private boolean enabled = true;

    /**
     * 联网通道参数（his.insurance.channel.*）
     */
    private Channel channel = new Channel();

    @Data
    public static class Channel {

        /**
         * 通道实现：remote=调医保结算经办平台（参保核验的唯一来源）；mock=报文/对账联调，查不到参保
         */
        private String mode = "remote";

        /**
         * 医保前置系统（csmig）根地址：HIS → csmig(8091) → csmis(8090, 医保局端mock)
         */
        private String baseUrl = "http://localhost:8091/mig";

        /**
         * 连接超时（毫秒）
         */
        private int connectTimeoutMs = 5000;

        /**
         * 读取超时（毫秒）
         */
        private int readTimeoutMs = 15000;

        /**
         * 前置系统接口路径（his.insurance.channel.paths.*），相对 base-url
         */
        private Paths paths = new Paths();

        /**
         * HIS 侧医保交易清单（his.insurance.channel.interfaces）。
         *
         * <p>编号与名称逐字对齐国标表 1，前置机另有全量清单；这里只登记 HIS 会发起的交易，
         * used=false 表示接口已登记、业务链路尚未接入，避免「以为在用、其实没接」。
         */
        private List<InterfaceDef> interfaces = new ArrayList<>();

        /** 按编号取交易定义，未登记返回 null */
        public InterfaceDef find(String code) {
            for (InterfaceDef def : interfaces) {
                if (def.getCode() != null && def.getCode().equals(code)) {
                    return def;
                }
            }
            return null;
        }

        /**
         * 按交易编号取前置机路径：实际调用以清单为准，不在代码里写死路径。
         * 清单里没登记时退回规范约定 /gateway/{编号}，保证新接交易不会因为漏登记而发不出去。
         */
        public String pathOf(String code) {
            InterfaceDef def = find(code);
            return def != null && def.getPath() != null ? def.getPath() : "/gateway/" + code;
        }

        /**
         * 启动即校验清单：编号格式、是否重复、路径是否与编号对应。
         * 有错直接起不来，避免带着错口径接生产流量。
         */
        @PostConstruct
        public void validateInterfaces() {
            if (interfaces == null || interfaces.isEmpty()) {
                // 单模块启动（如只起 his-ms-charge 跑单测）时不会导入 his-web 的领域配置，这里不阻断启动
                log.warn("[医保通道] 未加载医保交易清单（his.insurance.channel.interfaces），仅整包启动时需要");
                return;
            }
            Set<String> seen = new HashSet<>();
            for (InterfaceDef def : interfaces) {
                String code = def.getCode();
                if (code == null || !code.matches("\\d{4}[A-Z]?")) {
                    throw new IllegalStateException("医保交易编号不合规：" + code);
                }
                if (!seen.add(code)) {
                    throw new IllegalStateException("医保交易编号重复：" + code);
                }
                if (def.getPath() == null || !def.getPath().equals("/gateway/" + code)) {
                    throw new IllegalStateException("交易 " + code + " 的路径与编号不一致：" + def.getPath());
                }
            }
            long used = interfaces.stream().filter(InterfaceDef::isUsed).count();
            log.info("[医保通道] 交易清单已加载 {} 条，已接入 {} 条，待接入 {} 条",
                    interfaces.size(), used, interfaces.size() - used);
        }

        /**
         * 单个交易的定义：编号、规范名称、前置路径、所处业务环节、是否已接入
         */
        @Data
        public static class InterfaceDef {
            /** 国标交易编号，如 2207 */
            private String code;
            /** 规范名称，逐字照抄表 1 */
            private String name;
            /** 前置机路径，必须等于 /gateway/{code} */
            private String path;
            /** 业务环节：参保核验 / 门诊 / 住院 / 待遇 / 审核 / 对账 / 报盘 */
            private String stage;
            /** true=HIS 已有调用点；false=已登记未接入 */
            private boolean used;
            /** 使用约束或待办说明 */
            private String note;
        }
    }

    /**
     * 通道层自用的两个路径。业务交易路径不在这里：一律由 {@code interfaces} 清单按编号提供，
     * 避免同一个 1101 在配置里写两遍、改一处漏一处。
     */
    @Data
    public static class Paths {

        /**
         * 通用报文上送路径，{msgType} 由业务报文类型替换
         */
        private String send = "/gateway/{msgType}";

        /**
         * 日对账账单拉取路径（院内运维口，非国标交易）
         */
        private String dayBill = "/gateway/dayBill";
    }
}
