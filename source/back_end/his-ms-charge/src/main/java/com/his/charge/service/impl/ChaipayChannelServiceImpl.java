package com.his.charge.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.his.charge.config.ChaipayProperties;
import com.his.charge.service.ChaipayChannelService;
import com.his.charge.service.PayChannelResult.TradeState;
import com.his.charge.support.ChaipaySigner;
import com.his.charge.vo.PayOrderVO;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * chaipay 渠道实现：走 HTTP + RSA2 与开放平台交互。
 *
 * <p>没有引入 SDK，是因为开放平台的协议本来就只是「表单 + 签名」：把签名、验签、查单
 * 这三件事自己写一遍，比包一层 SDK 更容易讲清楚钱是在哪一步确认的。
 */
@Service
public class ChaipayChannelServiceImpl implements ChaipayChannelService {

    private static final Logger log = LoggerFactory.getLogger(ChaipayChannelServiceImpl.class);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String SIGN_TYPE = "RSA2";

    /** 渠道侧「钱已收到」的状态原文，与 chaipay 平台侧保持一致 */
    private static final Set<String> PAID_TRADE_STATUSES = Set.of("TRADE_SUCCESS", "TRADE_FINISHED");

    private final ChaipayProperties properties;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public ChaipayChannelServiceImpl(ChaipayProperties properties) {
        this.properties = properties;
    }

    @Override
    public String precreate(PayOrderVO order) {
        assertEnabled("出码");
        Map<String, String> params = base("chaipay.trade.precreate");
        params.put("out_trade_no", order.getPayNo());
        params.put("total_amount", order.getAmount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        params.put("currency", properties.getCurrency());
        params.put("subject", subjectOf(order));
        params.put("notify_url", properties.getNotifyUrl());

        JSONObject response = post("/trade/precreate", params);
        String qrCode = response.getString("qr_code");
        if (!TextUtil.hasText(qrCode)) {
            throw new BusinessException("chaipay 未返回二维码：" + response.getString("msg"));
        }
        log.info("[chaipay·出码] payNo={} tradeNo={} 金额={}",
                order.getPayNo(), response.getString("trade_no"), params.get("total_amount"));
        return qrCode;
    }

    @Override
    public boolean closeTrade(String payNo) {
        try {
            Map<String, String> params = base("chaipay.trade.close");
            params.put("out_trade_no", payNo);
            post("/trade/close", params);
            return true;
        } catch (RuntimeException e) {
            log.warn("[chaipay·关单] 渠道关单失败，本地单已关闭，仅留痕 payNo={} err={}", payNo, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean verifyNotify(Map<String, String> params) {
        if (params == null) {
            return false;
        }
        String appId = params.get("app_id");
        if (!properties.getAppId().equals(appId)) {
            log.warn("[chaipay·回调] app_id 不匹配：{}", appId);
            return false;
        }
        return ChaipaySigner.verify(params, properties.getChaipayPublicKey());
    }

    @Override
    public TradeState queryTrade(String payNo) {
        assertEnabled("查单");
        Map<String, String> params = base("chaipay.trade.query");
        params.put("out_trade_no", payNo);

        JSONObject response;
        try {
            response = post("/trade/query", params);
        } catch (BusinessException e) {
            // 网关明确说「没有这笔交易」不是失败，是「还没付」；其它错误照样往上抛
            if (TextUtil.hasText(e.getMessage()) && e.getMessage().contains("不存在")) {
                return null;
            }
            throw e;
        }
        String tradeNo = response.getString("trade_no");
        String tradeStatus = response.getString("trade_status");
        BigDecimal totalAmount = new BigDecimal(response.getString("total_amount"))
                .setScale(2, java.math.RoundingMode.HALF_UP);
        return new TradeState(tradeNo, tradeStatus, totalAmount);
    }

    @Override
    public boolean isPaidStatus(String tradeStatus) {
        return tradeStatus != null && PAID_TRADE_STATUSES.contains(tradeStatus);
    }

    // ------------------------------------------------------------------ 协议层

    private Map<String, String> base(String method) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("app_id", properties.getAppId());
        params.put("method", method);
        params.put("charset", "utf-8");
        params.put("version", "1.0");
        params.put("timestamp", LocalDateTime.now().format(TS));
        params.put("sign_type", SIGN_TYPE);
        return params;
    }

    private JSONObject post(String path, Map<String, String> params) {
        params.put("sign", ChaipaySigner.sign(params, properties.getAppPrivateKey()));
        String body = ChaipaySigner.toFormBody(params);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getGatewayUrl() + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = JSONObject.parseObject(response.body());
            if (json == null) {
                throw new BusinessException("chaipay 网关返回空响应");
            }
            if (!"10000".equals(json.getString("code"))) {
                throw new BusinessException("chaipay 返回失败：" + json.getString("code") + " " + json.getString("msg"));
            }
            Map<String, String> signed = new LinkedHashMap<>();
            json.forEach((k, v) -> signed.put(k, v == null ? null : String.valueOf(v)));
            if (!ChaipaySigner.verify(signed, properties.getChaipayPublicKey())) {
                throw new BusinessException("chaipay 响应验签失败，响应可能被篡改");
            }
            return json;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("chaipay 网关调用失败：" + e.getMessage());
        }
    }

    private String subjectOf(PayOrderVO order) {
        String patient = TextUtil.trimToEmpty(order.getPatientName());
        return patient.isEmpty() ? "门诊缴费 " + order.getPayNo() : "门诊缴费 " + patient + " " + order.getPayNo();
    }

    private void assertEnabled(String action) {
        if (!properties.isEnabled()) {
            throw new BusinessException("chaipay 支付未启用（pay.chaipay.enabled=false），拒绝" + action);
        }
    }
}
