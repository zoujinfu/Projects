package com.mnd.healthhub.front.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.config.satoken.StpCustomerUtil;
import com.mnd.healthhub.front.controller.form.CloseOrderForm;
import com.mnd.healthhub.front.controller.form.CreatePaymentForm;
import com.mnd.healthhub.front.controller.form.OrderPageQueryForm;
import com.mnd.healthhub.front.controller.form.RefundForm;
import com.mnd.healthhub.front.service.TradeOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/front/order")
@Slf4j
@Tag(name = "交易订单", description = "交易订单相关接口")
@RequiredArgsConstructor
public class TradeOrderController {

    /** 退款回调请求头（微信只认这几个） */
    private static final String[] REFUND_NOTIFY_HEADERS = {"Wechatpay-Serial", "Wechatpay-Timestamp",
            "Wechatpay-Nonce", "Wechatpay-Signature", "Wechatpay-SignType"};

    private final TradeOrderService tradeOrderService;

    /**
     * 创建体检套餐交易订单，返回付款二维码（base64）。
     *
     * <p>风控拦截时返回 {@code illegal = true}，前端提示「今日下单已达上限」。</p>
     */
    @PostMapping
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    @Operation(summary = "创建交易订单", description = "校验风控 → 商品快照 → 落订单 → 调用支付网关 → 返回付款二维码")
    public R createPayment(
            @Parameter(description = "下单参数", required = true)
            @RequestBody @Valid CreatePaymentForm form) {

        int customerId = StpCustomerUtil.getLoginIdAsInt();
        log.info("收到下单请求,用户: {},商品: {},数量: {}", customerId, form.getGoodsId(), form.getBuyCount());

        Map<String, Object> result = tradeOrderService.createPayment(customerId, form.getGoodsId(), form.getBuyCount());
        if (result == null) {
            // 触发风控：按教程约定用 illegal 标记，不是异常
            return R.ok().put("illegal", true);
        }
        return R.ok().put("illegal", false).put("result", result);
    }

    /**
     * 查询支付结果。
     *
     * <p>先查库：已支付直接返回；未支付则主动向支付渠道查单，查到已支付就补单
     * （用于兜底「用户付了钱但回调丢了」的情况）。</p>
     */
    @GetMapping("/payment-result")
    @Operation(summary = "查询支付结果", description = "已支付直接返回；未支付时主动查单并补单（回调丢失兜底）")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    public R getPaymentResult(
            @Parameter(description = "商户订单号", required = true, example = "5F8E9A2B3C4D5E6F7G8H9I0J1K2L3M4N")
            @RequestParam("outTradeNo") String outTradeNo) {

        int customerId = StpCustomerUtil.getLoginIdAsInt();
        return R.ok().put("payResult", tradeOrderService.queryPaymentResult(customerId, outTradeNo));
    }

    /**
     * 为未付款订单重新发起支付（订单列表页「付款」按钮）。
     *
     * <p>与创建订单时一样返回付款二维码；超过 20 分钟有效期会先关单，再提示用户重新下单。</p>
     */
    @GetMapping("/pay")
    @Operation(summary = "未付款订单重新发起支付", description = "校验归属、状态与有效期后重新获取支付二维码")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    public R prepay(
            @Parameter(description = "商户订单号", required = true)
            @RequestParam("outTradeNo") String outTradeNo) {

        int customerId = StpCustomerUtil.getLoginIdAsInt();
        log.info("未付款订单重新发起支付,用户: {},订单号: {}", customerId, outTradeNo);
        return R.ok("获取支付二维码成功").put("result", tradeOrderService.prepayUnpaidOrder(customerId, outTradeNo));
    }

    /**
     * 客户主动关闭未支付订单（订单列表页「取消订单」按钮）。
     */
    @PutMapping("/close")
    @Operation(summary = "取消未支付订单", description = "先关闭支付渠道订单，再把订单状态改为「已关闭」（SQL 守卫 order_status=1）")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    public R close(@RequestBody @Valid CloseOrderForm form) {
        int customerId = StpCustomerUtil.getLoginIdAsInt();
        tradeOrderService.closeOrder(customerId, form.getOrderId());
        return R.ok("订单已关闭");
    }

    @GetMapping("/list")
    @Operation(summary = "查询用户订单列表", description = "分页查询当前登录用户的订单，支持关键字与订单状态筛选")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    public R getOrderList(@Valid @ParameterObject OrderPageQueryForm form) {
        PageResult<Map<String, Object>> pageResult = tradeOrderService.queryPage(form);
        return R.ok().put("result", pageResult);
    }


    @PutMapping("/refund")
    @Operation(summary = "申请退款", description = "整单全额退款：校验归属/支付状态/是否已预约/是否已申请，登记退款单号后调支付网关")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    public R refund(@RequestBody @Valid RefundForm form) {
        Integer customerId = StpCustomerUtil.getLoginIdAsInt();
        tradeOrderService.refund(customerId, form.getOrderId());
        return R.ok("退款申请已提交");
    }

    /**
     * 退款结果回调（平台 → 我们）。
     *
     * <p>与支付回调一样，必须原样保留微信要求的响应格式：处理成功返回 204 无包体，
     * 失败返回 500 + {@code {"code":"FAIL","message":"..."}} 让微信重试，所以异常自己 catch。</p>
     */
    @PostMapping("/refund/notify")
    @Operation(summary = "退款结果通知", description = "微信退款到账后回调：验签、解密、幂等把订单改成「已退款」")
    public ResponseEntity<Map<String, String>> refundNotify(HttpServletRequest request) {
        try {
            String body = readBody(request);
            Map<String, String> headers = new HashMap<>();
            for (String name : REFUND_NOTIFY_HEADERS) {
                headers.put(name, request.getHeader(name));
            }
            Map<String, Object> result = tradeOrderService.handleRefundNotify(body, headers);
            log.info("【退款】回调处理完成：{}", result);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("【退款】回调处理失败：{}", e.getMessage(), e);
            Map<String, String> fail = new HashMap<>();
            fail.put("code", "FAIL");
            fail.put("message", e.getMessage());
            return ResponseEntity.status(500).body(fail);
        }
    }

    private String readBody(HttpServletRequest request) throws Exception {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }
}
