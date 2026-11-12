package com.mnd.healthhub.front.controller;

import com.mnd.healthhub.common.R;
import com.mnd.healthhub.db.entity.TradeOrderEntity;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.service.TradeOrderService;
import com.mnd.healthhub.pay.PayCallbackRequest;
import com.mnd.healthhub.pay.gateway.MockWechatPlatform;
import com.mnd.healthhub.pay.service.PayOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模拟支付接口（只在 {@code pay.mode=mock} 时注册，切到真实微信支付后这些接口自动消失）。
 *
 * <p>它的作用是扮演「用户扫码付款」这一步：
 * 模拟平台按微信 v3 的格式造一条支付成功通知（真加密、真签名），交给与真实回调完全相同的业务处理链路。</p>
 */
@Slf4j
@RestController
@RequestMapping("/front/pay/mock")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "pay", name = "mode", havingValue = "mock", matchIfMissing = true)
@Tag(name = "模拟支付（mock 模式）")
public class MockPayController {

    private final MockWechatPlatform mockWechatPlatform;

    private final PayOrderService payOrderService;

    private final TradeOrderService tradeOrderService;

    @PostMapping("/notify/{outTradeNo}")
    @Operation(summary = "模拟用户支付成功", description = "生成一条微信 v3 格式的支付成功回调并走真实处理链路（验签→解密→幂等改单）")
    public R mockPay(@PathVariable("outTradeNo") String outTradeNo) {
        TradeOrderEntity order = payOrderService.getOrderByOutTradeNo(outTradeNo);
        PayCallbackRequest callback = mockWechatPlatform.buildPaySuccessNotify(order);
        Map<String, Object> result = payOrderService.handleNotify(callback.getBody(), callback.getHeaders());
        return R.ok("模拟支付成功").put("result", result);
    }

    @GetMapping("/preview/{outTradeNo}")
    @Operation(summary = "预览模拟回调报文", description = "返回签名加密后的 body 与请求头，可用 curl 回放到 POST /front/pay/notify 做端到端验证")
    public R preview(@PathVariable("outTradeNo") String outTradeNo) {
        TradeOrderEntity order = payOrderService.getOrderByOutTradeNo(outTradeNo);
        PayCallbackRequest callback = mockWechatPlatform.buildPaySuccessNotify(order);
        return R.ok().put("body", callback.getBody()).put("headers", callback.getHeaders());
    }

    @PostMapping("/refund/{outTradeNo}")
    @Operation(summary = "模拟退款成功", description = "生成一条 REFUND.SUCCESS 回调并走真实处理链路（验签→解密→幂等改单）；需先调 PUT /front/order/refund 发起退款")
    public R mockRefund(@PathVariable("outTradeNo") String outTradeNo) {
        TradeOrderEntity order = payOrderService.getOrderByOutTradeNo(outTradeNo);
        if (order.getOutRefundNo() == null) {
            throw new HisException("该订单还没发起退款，请先调用 PUT /front/order/refund", 400);
        }
        PayCallbackRequest callback = mockWechatPlatform.buildRefundSuccessNotify(order);
        Map<String, Object> result = tradeOrderService.handleRefundNotify(callback.getBody(), callback.getHeaders());
        return R.ok("模拟退款成功").put("result", result);
    }
}
