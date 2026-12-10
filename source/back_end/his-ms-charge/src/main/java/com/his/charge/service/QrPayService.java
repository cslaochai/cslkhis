package com.his.charge.service;

import com.his.charge.dto.QrPayCreateDTO;
import com.his.charge.vo.QrPayCreateVO;
import com.his.charge.vo.QrPayResultVO;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Map;

/**
 * 收费台扫码收款（医院出码、患者扫）：把「账单 → 支付单 → 渠道出码 → 到账入账」串起来。
 *
 * <p>与柜面现金/扫码枪（付款码被扫）是两条相反的链路：被扫是收银员扫患者的付款码，
 * 当场就知道结果；主扫由患者手机扫码后自己付，结果只能靠渠道通知或前端轮询回来。
 */
public interface QrPayService {

    /**
     * 按账单出码（金额取账单实时应缴，前端传不进金额）。
     *
     * <p>出的是<b>支付宝原生码</b>（当面付预下单返回的码串，只有支付宝能扫）；把
     * {@code pay.aggregated.alipay-qr-enabled} 关掉才回到聚合码：一张码微信/支付宝/云闪付都能扫，
     * 渠道由医院聚合网关识别。两种形态入参都没有渠道，渠道由形态决定。
     * 同一账单已有活着的码 → 直接返回原来那张（不出网、不占节流闸）：
     * 现金与扫码来回切、点刷新、重开弹层都不该重出一张码，那会把患者手上那张作废。
     */
    QrPayCreateVO create(QrPayCreateDTO dto);

    /**
     * 关掉这张账单上所有待支付码（收银员切到现金、关掉收款弹层时调）。
     *
     * <p>同一账单可能同时挂着聚合码与小程序侧指定渠道的码，只关「当前显示的那张」等于把另一张还活着的码
     * 留在渠道侧 —— 现金已经进抽屉，患者再扫一下就成同一笔账收两次。
     */
    void closePendingByBill(Long billId);

    /**
     * 轮询收款结果：渠道查单是收款事实的来源，通知只是加速。
     * 渠道已实收而本地未入账时，本方法兜底入账 —— 公网回调断了也不会漏账。
     */
    QrPayResultVO queryResult(String payNo);

    /**
     * 住院预交金出码：押金没有「应收账单」，金额由收银员录入，其余链路与账单收款同一套
     * （建单去重 → 渠道出码 → 回调/轮询 → 入账为预交金流水）。
     *
     * <p>入参是已翻译好的身份（入院ID / 患者），本接口不查住院域 —— 那层翻译属于住院账务服务。
     */
    QrPayCreateVO createDeposit(DepositCreateSpec spec);

    /**
     * 押金码轮询：渠道已实收而本地未入账时兜底入账；过期未付由服务端关单。
     */
    QrPayResultVO queryDepositResult(String payNo);

    /**
     * 关掉一笔押金码（收银员改成现金或关掉弹层）。
     */
    void closeDeposit(String payNo);

    /**
     * 押金出码入参（内部指令，不是 HTTP 入参）。
     */
    record DepositCreateSpec(Long admissionId, Long patientId, String patientName, BigDecimal amount)
            implements Serializable {
    }

    /**
     * 关单（收银员取消本次收款）：本地置已关闭 + 尽力关闭渠道侧交易。
     */
    void close(String payNo);

    /**
     * 模拟收款（聚合码处于模拟模式时的验收入口）：把「患者已照单付款」这件事登记进聚合模拟存储，
     * 之后前端轮询查单就会按实收入账。真模式调用一律拒绝。
     *
     * @param channel 模拟这笔收款落在哪个资金渠道（1-微信 2-支付宝 3-云闪付），不传默认微信
     */
    void mockMarkPaid(String payNo, Integer channel);

    /**
     * 支付宝异步通知（收费侧）：应答体是渠道协议要求的裸文本，不是统一响应结构。
     */
    String confirmByAlipayNotify(Map<String, String> params);

    /**
     * chaipay 异步通知（收费侧）：应答体同样是渠道协议要求的裸文本。
     */
    String confirmByChaipayNotify(Map<String, String> params);

    /**
     * 微信异步通知（收费侧）。通道未接通，一律不受理。
     */
    String confirmByWxNotify(String body);
}
