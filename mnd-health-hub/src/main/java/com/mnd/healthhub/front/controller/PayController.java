package com.mnd.healthhub.front.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.mnd.healthhub.common.R;
import com.mnd.healthhub.config.satoken.StpCustomerUtil;
import com.mnd.healthhub.front.controller.form.CreatePayOrderForm;
import com.mnd.healthhub.pay.service.PayOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;

/**
 * 业务端支付接口（对应教程 05 的支付主线）。
 *
 * <p>{@code /front/pay/notify} 是「平台 → 我们」的回调接口，必须原样保留微信要求的响应格式
 * （处理成功返回 204 无包体，失败返回 500 + {@code {"code":"FAIL","message":"..."}} 让微信重试），
 * 所以这里的异常必须自己 catch，不能交给全局异常处理器包装成 R。</p>
 */
@Slf4j
@RestController
@RequestMapping("/front/pay")
@RequiredArgsConstructor
@Tag(name = "支付管理")
public class PayController {

    /** 回调请求头（WeChat 只认这几个） */
    private static final String[] NOTIFY_HEADERS = {"Wechatpay-Serial", "Wechatpay-Timestamp", "Wechatpay-Nonce",
            "Wechatpay-Signature", "Wechatpay-SignType"};

    private final PayOrderService payOrderService;

    @PostMapping("/create")
    @SaCheckLogin(type = StpCustomerUtil.TYPE)
    @Operation(summary = "创建支付订单", description = "落库未付款订单 + 调用支付网关下单，返回二维码（mock 模式返回本地模拟支付页面地址）")
    public R create(@RequestBody @Valid CreatePayOrderForm form) {
        int customerId = StpCustomerUtil.getLoginIdAsInt();
        return R.ok("下单成功").put("payInfo", payOrderService.createPayOrder(customerId, form));
    }

    @GetMapping("/result")
    @Operation(summary = "查询支付结果", description = "前端轮询该接口判断是否支付成功（可改用 WebSocket 推送，见教程 05 第 2049 行）")
    public R result(@RequestParam("outTradeNo") String outTradeNo) {
        return R.ok().put("payResult", payOrderService.queryPayResult(outTradeNo));
    }

    @PostMapping("/notify")
    @Operation(summary = "支付结果通知", description = "微信服务器（或本地模拟平台）支付成功后回调，内部做验签、解密、金额校验与幂等改单")
    public ResponseEntity<Map<String, String>> notify(HttpServletRequest request) {
        try {
            String body = readBody(request);
            Map<String, String> headers = new HashMap<>();
            for (String name : NOTIFY_HEADERS) {
                headers.put(name, request.getHeader(name));
            }
            Map<String, Object> result = payOrderService.handleNotify(body, headers);
            log.info("【支付】回调处理完成：{}", result);
            // 微信要求：处理成功返回 2xx 且无包体
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            log.error("【支付】回调处理失败：{}", e.getMessage(), e);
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
