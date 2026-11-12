package com.mnd.healthhub.pay;

import java.util.Map;

/**
 * 支付网关抽象。
 *
 * <p>业务代码只依赖这个接口，不关心底层是「真实微信支付」还是「本地模拟支付」。
 * 回调报文一律按微信支付 v3 的格式处理（HTTP 头 {@code Wechatpay-*} + 签名 + AES-256-GCM 加密的 resource），
 * 所以 mock 模式下走的是与真实支付**完全相同的验签、解密、幂等逻辑**，日后换真商户号不用改业务代码。</p>
 */
public interface PayGateway {

    /**
     * 创建预支付单（微信 Native 支付的下单接口）。
     *
     * @param outTradeNo  商户订单号
     * @param amountFen   金额（分）
     * @param description 商品描述
     * @return 预支付结果（含 code_url）
     */
    PrepayResult prepay(String outTradeNo, int amountFen, String description);

    /**
     * 关闭支付单（订单超时关单时调用）。
     *
     * @param outTradeNo 商户订单号
     */
    void close(String outTradeNo);

    /**
     * 主动查单：向支付渠道查询某笔订单的真实状态。
     *
     * <p>用途：回调可能丢失、也可能延迟到达，前端轮询时用它兜底 ——
     * 查到已支付就把本地订单补成「已付款」（更新 SQL 带 {@code order_status} 守卫，天然幂等）。</p>
     *
     * @param outTradeNo 商户订单号
     * @return 统一的查单结果（未支付时 {@code success = false}）
     */
    PayQueryResult query(String outTradeNo);

    /**
     * 解析支付结果通知：验签 + 解密 + 转成统一对象。
     *
     * @param body    回调报文的原始 body（必须与参与验签的 body 完全一致）
     * @param headers 回调请求头（大小写不敏感，至少含 Wechatpay-Serial/Timestamp/Nonce/Signature）
     * @return 支付通知
     */
    PayNotification parseNotify(String body, Map<String, String> headers);

    /**
     * 申请退款（整单全额）。
     *
     * <p>「申请成功」不等于「退款到账」：真实微信可能同步返回 {@code PROCESSING}，
     * 最终结果以退款回调为准；mock 模式为了演示直接返回 {@code SUCCESS}。</p>
     *
     * @param request 退款申请（商户订单号、商户退款单号、退款金额分）
     * @return 退款结果（含微信退款单号与状态）
     */
    RefundResult refund(RefundRequest request);

    /**
     * 解析退款结果通知：验签 + 解密 + 转成统一对象。
     *
     * @param body    回调报文的原始 body（必须与参与验签的 body 完全一致）
     * @param headers 回调请求头（大小写不敏感，至少含 Wechatpay-Serial/Timestamp/Nonce/Signature）
     * @return 退款通知
     */
    RefundNotification parseRefundNotify(String body, Map<String, String> headers);

    /** 当前支付模式标识（mock/wechat），用于日志与前端展示 */
    String mode();
}
