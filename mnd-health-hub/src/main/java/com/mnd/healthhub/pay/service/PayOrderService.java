package com.mnd.healthhub.pay.service;

import com.mnd.healthhub.db.entity.TradeOrderEntity;
import com.mnd.healthhub.front.controller.form.CreatePayOrderForm;

import java.util.Map;

/**
 * 支付业务服务：下单、回调、查询，与教程 05 的支付主线对应，只是把「微信」换成了可切换的支付网关。
 */
public interface PayOrderService {

    /**
     * 创建支付订单：落 trade_order（未付款）+ 调支付网关下单，返回二维码等信息。
     *
     * @param customerId 当前登录客户 id
     * @param form       下单表单
     * @return outTradeNo / amountFen / totalAmount / codeUrl / qrCodeBase64 / payMode / expireSeconds
     */
    Map<String, Object> createPayOrder(Integer customerId, CreatePayOrderForm form);

    /**
     * 处理支付结果通知：验签 → 解密 → 金额校验 → 幂等更新订单状态。
     *
     * @param body    回调 body 原文
     * @param headers 回调请求头
     * @return 处理结果说明
     */
    Map<String, Object> handleNotify(String body, Map<String, String> headers);

    /**
     * 查询订单支付状态（前端轮询用）。
     *
     * @param outTradeNo 商户订单号
     * @return 订单状态信息
     */
    Map<String, Object> queryPayResult(String outTradeNo);

    /**
     * 按商户订单号取订单，不存在则抛异常。
     *
     * @param outTradeNo 商户订单号
     * @return 订单实体
     */
    TradeOrderEntity getOrderByOutTradeNo(String outTradeNo);
}
