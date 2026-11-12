package com.mnd.healthhub.pay.gateway;

import cn.hutool.core.util.StrUtil;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.pay.PayGateway;
import com.mnd.healthhub.pay.PayNotification;
import com.mnd.healthhub.pay.PayProperties;
import com.mnd.healthhub.pay.PayQueryResult;
import com.mnd.healthhub.pay.PrepayResult;
import com.mnd.healthhub.pay.RefundNotification;
import com.mnd.healthhub.pay.RefundRequest;
import com.mnd.healthhub.pay.RefundResult;
import com.mnd.healthhub.pay.crypto.PaySignUtil;
import com.wechat.pay.java.core.Config;
import com.wechat.pay.java.core.RSAAutoCertificateConfig;
import com.wechat.pay.java.core.notification.NotificationParser;
import com.wechat.pay.java.core.notification.RequestParam;
import com.wechat.pay.java.service.payments.model.Transaction;
import com.wechat.pay.java.service.payments.nativepay.NativePayService;
import com.wechat.pay.java.service.payments.nativepay.model.Amount;
import com.wechat.pay.java.service.payments.nativepay.model.CloseOrderRequest;
import com.wechat.pay.java.service.payments.nativepay.model.PrepayRequest;
import com.wechat.pay.java.service.payments.nativepay.model.PrepayResponse;
import com.wechat.pay.java.service.payments.nativepay.model.QueryOrderByOutTradeNoRequest;
import com.wechat.pay.java.service.refund.RefundService;
import com.wechat.pay.java.service.refund.model.AmountReq;
import com.wechat.pay.java.service.refund.model.CreateRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * 真实微信支付网关（{@code pay.mode=wechat} 时启用），基于官方 SDK wechatpay-java。
 *
 * <p>需要先在 application.yaml 的 {@code pay.wechat} 里填好商户号、商户私钥路径、证书序列号、AppID，
 * 并把 {@code pay.api-v3-key} 换成自己的 APIv3 密钥，然后 {@code pay.mode} 改成 {@code wechat} 即可，
 * 业务代码（下单、回调、关单）完全不用改。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "pay", name = "mode", havingValue = "wechat")
public class WechatPayGateway implements PayGateway {

    private static final DateTimeFormatter RFC3339 = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private final PayProperties payProperties;

    private volatile Config config;

    private volatile NativePayService nativePayService;

    private volatile NotificationParser notificationParser;

    private volatile RefundService refundService;

    @Override
    public String mode() {
        return "wechat";
    }

    @Override
    public PrepayResult prepay(String outTradeNo, int amountFen, String description) {
        PrepayRequest request = new PrepayRequest();
        request.setAppid(payProperties.getWechat().getAppId());
        request.setMchid(payProperties.getWechat().getMchId());
        request.setDescription(description);
        request.setOutTradeNo(outTradeNo);
        request.setNotifyUrl(payProperties.getNotifyUrl());
        request.setTimeExpire(OffsetDateTime.now()
                .plusSeconds(payProperties.getPayTimeoutSeconds())
                .format(RFC3339));
        Amount amount = new Amount();
        amount.setTotal(amountFen);
        amount.setCurrency("CNY");
        request.setAmount(amount);

        PrepayResponse response = nativePayService().prepay(request);
        log.info("【微信支付】创建预支付单成功：outTradeNo={}，amountFen={}", outTradeNo, amountFen);
        return new PrepayResult(outTradeNo, amountFen, response.getCodeUrl());
    }

    @Override
    public void close(String outTradeNo) {
        CloseOrderRequest request = new CloseOrderRequest();
        request.setMchid(payProperties.getWechat().getMchId());
        request.setOutTradeNo(outTradeNo);
        nativePayService().closeOrder(request);
        log.info("【微信支付】已关闭支付单：outTradeNo={}", outTradeNo);
    }

    @Override
    public PayQueryResult query(String outTradeNo) {
        QueryOrderByOutTradeNoRequest request = new QueryOrderByOutTradeNoRequest();
        request.setMchid(payProperties.getWechat().getMchId());
        request.setOutTradeNo(outTradeNo);
        try {
            Transaction transaction = nativePayService().queryOrderByOutTradeNo(request);
            String tradeState = transaction.getTradeState() == null ? null : transaction.getTradeState().name();
            log.info("【微信支付】主动查单：outTradeNo={}，tradeState={}", outTradeNo, tradeState);
            return new PayQueryResult(outTradeNo, tradeState, transaction.getTransactionId(),
                    "SUCCESS".equalsIgnoreCase(tradeState));
        } catch (Exception e) {
            // 查单失败（网络抖动/未配置/订单不存在）不能把前端轮询打成 500：先当作未支付，下次轮询再试
            log.warn("【微信支付】主动查单失败：outTradeNo={}", outTradeNo, e);
            return PayQueryResult.notPaid(outTradeNo, "UNKNOWN");
        }
    }

    @Override
    public PayNotification parseNotify(String body, Map<String, String> headers) {
        RequestParam requestParam = new RequestParam.Builder()
                .serialNumber(PaySignUtil.header(headers, "Wechatpay-Serial"))
                .signature(PaySignUtil.header(headers, "Wechatpay-Signature"))
                .timestamp(PaySignUtil.header(headers, "Wechatpay-Timestamp"))
                .nonce(PaySignUtil.header(headers, "Wechatpay-Nonce"))
                .signType(PaySignUtil.header(headers, "Wechatpay-SignType"))
                .body(body)
                .build();

        Transaction transaction = notificationParser().parse(requestParam, Transaction.class);
        PayNotification notification = new PayNotification();
        notification.setOutTradeNo(transaction.getOutTradeNo());
        notification.setTransactionId(transaction.getTransactionId());
        notification.setTradeState(transaction.getTradeState() == null ? null : transaction.getTradeState().name());
        notification.setSuccessTime(transaction.getSuccessTime());
        notification.setAmountFen(transaction.getAmount() == null ? null : transaction.getAmount().getTotal());
        notification.setRawBody(body);
        log.info("【微信支付】回调解析成功：outTradeNo={}，tradeState={}", notification.getOutTradeNo(),
                notification.getTradeState());
        return notification;
    }

    @Override
    public RefundResult refund(RefundRequest request) {
        CreateRequest createRequest = new CreateRequest();
        createRequest.setOutTradeNo(request.getOutTradeNo());
        createRequest.setOutRefundNo(request.getOutRefundNo());
        createRequest.setReason(request.getReason());
        createRequest.setNotifyUrl(payProperties.getRefundNotifyUrl());
        AmountReq amount = new AmountReq();
        amount.setRefund((long) request.getRefundFen());
        amount.setTotal((long) request.getTotalFen());
        amount.setCurrency("CNY");
        createRequest.setAmount(amount);

        com.wechat.pay.java.service.refund.model.Refund refund = refundService().create(createRequest);
        String status = refund.getStatus() == null ? null : refund.getStatus().name();
        log.info("【微信支付】退款申请成功：outTradeNo={}，outRefundNo={}，refundId={}，refundStatus={}",
                request.getOutTradeNo(), request.getOutRefundNo(), refund.getRefundId(), status);
        return new RefundResult(request.getOutRefundNo(), refund.getRefundId(), status);
    }

    @Override
    public RefundNotification parseRefundNotify(String body, Map<String, String> headers) {
        RequestParam requestParam = new RequestParam.Builder()
                .serialNumber(PaySignUtil.header(headers, "Wechatpay-Serial"))
                .signature(PaySignUtil.header(headers, "Wechatpay-Signature"))
                .timestamp(PaySignUtil.header(headers, "Wechatpay-Timestamp"))
                .nonce(PaySignUtil.header(headers, "Wechatpay-Nonce"))
                .signType(PaySignUtil.header(headers, "Wechatpay-SignType"))
                .body(body)
                .build();

        com.wechat.pay.java.service.refund.model.RefundNotification refund =
                notificationParser().parse(requestParam,
                        com.wechat.pay.java.service.refund.model.RefundNotification.class);

        RefundNotification notification = new RefundNotification();
        notification.setOutRefundNo(refund.getOutRefundNo());
        notification.setRefundId(refund.getRefundId());
        notification.setOutTradeNo(refund.getOutTradeNo());
        notification.setRefundStatus(refund.getRefundStatus() == null ? null : refund.getRefundStatus().name());
        notification.setSuccessTime(refund.getSuccessTime());
        notification.setRefundAmountFen(refund.getAmount() == null || refund.getAmount().getRefund() == null
                ? null : refund.getAmount().getRefund().intValue());
        notification.setRawBody(body);
        log.info("【微信支付】退款回调解析成功：outTradeNo={}，outRefundNo={}，refundStatus={}",
                notification.getOutTradeNo(), notification.getOutRefundNo(), notification.getRefundStatus());
        return notification;
    }

    private Config config() {
        if (config == null) {
            synchronized (this) {
                if (config == null) {
                    PayProperties.Wechat wechat = payProperties.getWechat();
                    if (StrUtil.hasBlank(wechat.getMchId(), wechat.getMerchantSerialNo(),
                            wechat.getPrivateKeyPath(), wechat.getAppId())) {
                        throw new HisException("微信支付未配置：请在 application.yaml 的 pay.wechat 下填写 "
                                + "mch-id / merchant-serial-no / private-key-path / app-id");
                    }
                    if (StrUtil.isBlank(payProperties.getApiV3Key())) {
                        throw new HisException("微信支付未配置：请在 application.yaml 的 pay.api-v3-key 填写 APIv3 密钥");
                    }
                    config = new RSAAutoCertificateConfig.Builder()
                            .merchantId(wechat.getMchId())
                            .privateKeyFromPath(wechat.getPrivateKeyPath())
                            .merchantSerialNumber(wechat.getMerchantSerialNo())
                            .apiV3Key(payProperties.getApiV3Key())
                            .build();
                    log.info("【微信支付】已加载商户配置：mchId={}", wechat.getMchId());
                }
            }
        }
        return config;
    }

    private NativePayService nativePayService() {
        if (nativePayService == null) {
            synchronized (this) {
                if (nativePayService == null) {
                    nativePayService = new NativePayService.Builder().config(config()).build();
                }
            }
        }
        return nativePayService;
    }

    private NotificationParser notificationParser() {
        if (notificationParser == null) {
            synchronized (this) {
                if (notificationParser == null) {
                    notificationParser = new NotificationParser((RSAAutoCertificateConfig) config());
                }
            }
        }
        return notificationParser;
    }

    private RefundService refundService() {
        if (refundService == null) {
            synchronized (this) {
                if (refundService == null) {
                    refundService = new RefundService.Builder().config(config()).build();
                }
            }
        }
        return refundService;
    }
}
