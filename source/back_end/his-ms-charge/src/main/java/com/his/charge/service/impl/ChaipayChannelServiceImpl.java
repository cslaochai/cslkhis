package com.his.charge.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.his.charge.config.ChaipayProperties;
import com.his.charge.service.ChaipayChannelService;
import com.his.charge.service.PayChannelResult.TradeState;
import com.his.charge.service.PayChannelService.ChannelTrade;
import com.his.charge.support.ChaipaySigner;
import com.his.charge.vo.PayOrderVO;
import com.his.common.enums.PayOrderBizTypeEnum;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
        if (TextUtil.hasText(properties.getMerchantNo())) {
            params.put("merchant_no", properties.getMerchantNo());
        }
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

    /**
     * 原路退回。不校验 {@code enabled} 总开关：那个开关管的是「还能不能新收款」，
     * 已经收进来的钱要退，不能因为渠道被停用就退不出去（关掉开关反而卡住退费）。
     */
    @Override
    public String refund(String tradeNo, String outRefundNo, BigDecimal amount, String reason) {
        if (!TextUtil.hasText(tradeNo)) {
            throw new BusinessException("缺少渠道交易号，无法原路退回");
        }
        if (!TextUtil.hasText(outRefundNo)) {
            throw new BusinessException("缺少退费单号，渠道无法按单号幂等退款");
        }
        Map<String, String> params = base("chaipay.trade.refund");
        params.put("trade_no", tradeNo);
        params.put("out_refund_no", outRefundNo);
        params.put("refund_amount", amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        params.put("refund_reason", TextUtil.cut(TextUtil.trimToEmpty(reason), 100));

        JSONObject response = post("/trade/refund", params);
        String refundNo = response.getString("refund_no");
        if (!TextUtil.hasText(refundNo)) {
            throw new BusinessException("chaipay 未返回退款单号：" + response.getString("msg"));
        }
        log.info("[chaipay·退款] tradeNo={} 退费单号={} 金额={} 平台退款单号={}",
                tradeNo, outRefundNo, params.get("refund_amount"), refundNo);
        return refundNo;
    }

    // ------------------------------------------------------------------ 协议层

    /**
     * 拉对账单：GET + 请求签名，返回 CSV 原文，逐行转成带符号的流水。
     *
     * <p>文件本身不签名（真实支付宝另发一份签名文件校验整包），所以这里只依赖
     * 请求验签 + 传输层；接入正式环境要补整包校验，否则中间人改一行金额也没人发现。
     */
    @Override
    public List<ChannelTrade> downloadBill(LocalDate billDate) {
        assertEnabled("拉取对账单");
        Map<String, String> params = new LinkedHashMap<>();
        params.put("app_id", properties.getAppId());
        params.put("bill_date", billDate.format(DateTimeFormatter.ISO_LOCAL_DATE));
        params.put("sign_type", SIGN_TYPE);
        params.put("sign", ChaipaySigner.sign(params, properties.getAppPrivateKey()));

        String query = params.entrySet().stream()
                .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
                .collect(java.util.stream.Collectors.joining("&"));
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getGatewayUrl() + "/bill/download?" + query))
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                // 平台把验签失败、日期非法都回 400 + 纯文本，直接抛出去比返回空账单好：
                // 空账单会让对账页显示「差异 0」，看起来一切正常
                throw new BusinessException("chaipay 对账单下载失败：" + TextUtil.cut(response.body(), 200));
            }
            List<ChannelTrade> trades = parseBill(response.body());
            log.info("[chaipay·对账] 账单日={} 下载{}笔（含退款负数行）", billDate, trades.size());
            return trades;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("chaipay 对账单下载失败：" + e.getMessage());
        }
    }

    /**
     * CSV 解析：trade_no,out_trade_no,amount,currency,status,gmt_payment,refunded。
     *
     * <p>只认「钱真的动了」的行：收款 TRADE_SUCCESS/TRADE_FINISHED、退款 REFUND_SUCCESS；
     * 金额为 0 的行不进台账（勾不出任何差，只会把入口数做大）。
     */
    private List<ChannelTrade> parseBill(String csv) {
        List<ChannelTrade> trades = new ArrayList<>();
        if (!TextUtil.hasText(csv)) {
            return trades;
        }
        String[] lines = csv.split("\\R");
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] fields = line.split(",", -1);
            if (fields.length < 6) {
                log.warn("[chaipay·对账] 对账单行列数不足，跳过：{}", line);
                continue;
            }
            String tradeNo = fields[0].trim();
            String status = fields[4].trim();
            if (!PAID_TRADE_STATUSES.contains(status) && !"REFUND_SUCCESS".equals(status)) {
                continue;
            }
            BigDecimal amount;
            try {
                amount = new BigDecimal(fields[2].trim());
            } catch (NumberFormatException e) {
                log.warn("[chaipay·对账] 对账单行金额非法，跳过：{}", line);
                continue;
            }
            if (amount.signum() == 0) {
                continue;
            }
            trades.add(new ChannelTrade(tradeNo, parseBillTime(fields[5].trim()), amount));
        }
        return trades;
    }

    private LocalDateTime parseBillTime(String value) {
        if (!TextUtil.hasText(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, TS);
        } catch (RuntimeException e) {
            log.warn("[chaipay·对账] 对账单行时间无法解析：{}", value);
            return null;
        }
    }

    private static String encode(String value) {
        return java.net.URLEncoder.encode(value == null ? "" : value, java.nio.charset.StandardCharsets.UTF_8);
    }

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
        String scene = Objects.equals(order.getBizType(), PayOrderBizTypeEnum.INPATIENT_DEPOSIT.getCode())
                ? "住院预交金" : "门诊缴费";
        String patient = TextUtil.trimToEmpty(order.getPatientName());
        return patient.isEmpty() ? scene + " " + order.getPayNo() : scene + " " + patient + " " + order.getPayNo();
    }

    private void assertEnabled(String action) {
        if (!properties.isEnabled()) {
            throw new BusinessException("chaipay 支付未启用（pay.chaipay.enabled=false），拒绝" + action);
        }
    }
}
