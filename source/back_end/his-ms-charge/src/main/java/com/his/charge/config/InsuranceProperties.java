package com.his.charge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 医保结算与联网通道配置（his.insurance.*）。
 * <ul>
 *   <li>enabled：医保联网结算总开关。false = 不支持医保结算，结算时按自费原价走，不查医保；</li>
 *   <li>channel：联网通道。参保状态只认 remote（医保前置机），mock 通道永远查不到参保。</li>
 * </ul>
 * HIS 与前置机同属院内可信域，走内网明文 JSON；国密加签加密由前置机在局端段（前置↔医保局）完成，HIS 侧不持医保证书。
 */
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
    }

    /**
     * 医保前置系统各能力的接口路径：与前置机 GatewayController 的路由契约一一对应
     */
    @Data
    public static class Paths {

        /**
         * 通用报文上送路径，{msgType} 由业务报文类型替换
         */
        private String send = "/gateway/{msgType}";

        /**
         * 日对账账单拉取路径
         */
        private String dayBill = "/gateway/dayBill";

        /**
         * 参保人信息查询路径
         */
        private String personQuery = "/insure/person/query";

        /**
         * 门诊预结算（国标 2206：门急诊结算-门诊预结算）路径
         */
        private String preSettle = "/gateway/2206";

        /**
         * 门诊正式结算（国标 2207：门急诊结算-门诊结算）路径
         */
        private String formalSettle = "/gateway/2207";

        /**
         * 门诊结算撤销（国标 2208：门急诊结算-门诊结算撤销）路径。
         *
         * <p>仅用于实时结算不确定态冲正。注意与报盘撤销区分：报盘的「结算信息上传/撤销」
         * 走 {@link #send} 的 2304/2305 报文类型，不经过本路径。
         */
        private String cancel = "/gateway/2208";
    }
}
