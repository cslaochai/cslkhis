package com.his.charge.service;

import com.his.charge.service.PayChannelResult.TradeState;
import com.his.charge.vo.PayOrderVO;

import java.util.Map;

/**
 * chaipay 支付出口。与 {@link AlipayChannelService} 的契约逐条对齐：
 * 出码、关单、验签、查单、状态判定，一个不少 —— 换一个渠道，业务侧不该改调用方式。
 */
public interface ChaipayChannelService {

    /**
     * 当面付预下单：返回可直接画成二维码的码串。失败抛业务异常，不返回空码。
     * 同一支付单号重复调用由网关幂等返回同一张码，所以出码失败重试是安全的。
     */
    String precreate(PayOrderVO order);

    /**
     * 关闭渠道侧交易。失败返回 false 只留痕不抛异常：本地单已关闭是既成事实。
     */
    boolean closeTrade(String payNo);

    /**
     * 异步通知验签：只回答「这条通知是不是 chaipay 签的、是不是发给本应用的」。
     */
    boolean verifyNotify(Map<String, String> params);

    /**
     * 主动查单。渠道明确回答「没有这笔交易」返回 null；调用失败抛异常 ——
     * 不能把「没查成」说成「还没付」，否则界面一直停在等待付款，钱其实已经进了平台。
     */
    TradeState queryTrade(String payNo);

    /**
     * 渠道状态原文是否「钱已实收」。状态字面量收口在渠道层。
     */
    boolean isPaidStatus(String tradeStatus);
}
