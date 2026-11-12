package com.mnd.healthhub.front.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.front.controller.form.OrderPageQueryForm;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public interface TradeOrderService {

    Map<String, Object> createPayment(int customerId, @NotNull(message = "商品ID不能为空") @Min(value = 1, message = "商品ID必须大于0") Integer goodsId, @Min(value = 1, message = "购买数量至少为 1") @NotNull(message = "购买数量不能为空") Integer buyCount);

    boolean getPaymentResult(String outTradeNo);

    /**
     * 查询支付结果（带归属校验）：订单已支付直接返回；未支付时主动向支付渠道查单并补单。
     *
     * @param customerId 当前登录客户 id，用于校验订单归属
     * @param outTradeNo 商户订单号
     * @return outTradeNo / paid / orderStatus / orderStatusDesc / transactionId / totalAmount / payMode
     */
    Map<String, Object> queryPaymentResult(int customerId, String outTradeNo);

    PageResult<Map<String, Object>> queryPage(@Valid OrderPageQueryForm form);

    /**
     * 为「未付款」订单重新发起支付（订单列表页「付款」按钮）。
     *
     * <p>校验：订单存在且属于当前客户、状态为未付款、未超过 20 分钟支付有效期。
     * 通过后复用同一个商户订单号重新调用支付网关拿二维码，并返回剩余有效期（秒）。</p>
     *
     * @param customerId 当前登录客户 id，用于校验订单归属
     * @param outTradeNo 商户订单号
     * @return outTradeNo / totalAmount / amountFen / qrCodeBase64 / payMode / expireSeconds
     */
    Map<String, Object> prepayUnpaidOrder(Integer customerId, String outTradeNo);

    /**
     * 客户主动关闭「未付款」订单。
     *
     * <p>先调支付网关关单（避免旧二维码仍能付款），再用 SQL 守卫 {@code order_status = 1}
     * 把订单改成「已关闭」；并发支付/回调时只会有一方生效。</p>
     *
     * @param customerId 当前登录客户 id，用于校验订单归属
     * @param orderId    订单 id
     */
    void closeOrder(Integer customerId, @NotNull(message = "订单ID不能为空") @Min(value = 1, message = "订单ID不能小于1") Integer orderId);

    /**
     * 申请退款（整单全额）。
     *
     * <p>校验：订单存在且属于当前客户、状态为「已付款」、未产生体检预约、未发起过退款。
     * 校验通过后先登记退款单号（并发守卫），再调支付网关退款；网关同步返回成功时直接把订单改成「已退款」，
     * 否则等退款回调 {@link #handleRefundNotify} 落最终状态。</p>
     *
     * @param customerId 当前登录客户 id，用于校验订单归属
     * @param orderId    订单 id
     */
    void refund(Integer customerId, @NotNull(message = "订单ID不能为空") @Min(value = 1, message = "订单ID不能小于1") Integer orderId);

    /**
     * 处理退款结果通知：验签 → 解密 → 校验退款单归属 → 幂等把订单改成「已退款」。
     *
     * @param body    回调 body 原文
     * @param headers 回调请求头
     * @return 处理结果说明（processed / reason / orderStatus）
     */
    Map<String, Object> handleRefundNotify(String body, Map<String, String> headers);

    void checkOrderOwnerShip(@NotNull(message = "订单号不能为空") @Min(value = 1, message = "订单号必须大于等于1") Integer orderId, int customerId);
}
