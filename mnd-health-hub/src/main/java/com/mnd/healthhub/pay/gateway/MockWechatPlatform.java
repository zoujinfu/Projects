package com.mnd.healthhub.pay.gateway;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.json.JSONUtil;
import com.mnd.healthhub.db.entity.TradeOrderEntity;
import com.mnd.healthhub.pay.PayCallbackRequest;
import com.mnd.healthhub.pay.PayProperties;
import com.mnd.healthhub.pay.PayQueryResult;
import com.mnd.healthhub.pay.RefundRequest;
import com.mnd.healthhub.pay.RefundResult;
import com.mnd.healthhub.pay.crypto.PayCryptoUtil;
import com.mnd.healthhub.pay.crypto.PaySignUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟「微信支付平台」发出的支付成功通知。
 *
 * <p>产出的 body 与微信支付 v3 的真实回调结构完全一致（event_type=TRANSACTION.SUCCESS，
 * resource 里是 AES-256-GCM 加密后的交易明文），请求头用模拟平台私钥签名，
 * 因此可以走通真实回调接口的全套校验：序列号 → 时间戳 → 验签 → 解密 → 幂等。</p>
 *
 * <p>另外它还扮演「微信的订单库」：生成过支付成功回调的订单会被登记到 {@link #paidOrders}，
 * 主动查单（{@link #query(String)}）读的就是这份状态 —— 有了它才能演示「回调丢了但钱已经付了」的场景。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "pay", name = "mode", havingValue = "mock", matchIfMissing = true)
public class MockWechatPlatform {

    private static final DateTimeFormatter RFC3339 = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private final PayProperties payProperties;

    private final MockPayKeyStore mockPayKeyStore;

    /**
     * 模拟平台上「已支付」的订单：outTradeNo → transactionId。
     * 真实场景是微信的订单库，这里放在内存里（进程重启即清空，演示足够）。
     */
    private final Map<String, String> paidOrders = new ConcurrentHashMap<>();

    /**
     * 模拟平台上「已退款」的订单：outTradeNo → 微信退款单号。
     * 退款回调里的 refund_id 就从这里取（真实场景由微信生成）。
     */
    private final Map<String, String> refundedOrders = new ConcurrentHashMap<>();

    /**
     * 组装一条「支付成功」回调。
     *
     * @param order 交易订单（必须有 outTradeNo 与 totalAmount）
     * @return body + headers
     */
    public PayCallbackRequest buildPaySuccessNotify(TradeOrderEntity order) {
        int amountFen = order.getTotalAmount() == null
                ? 0
                : order.getTotalAmount().movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).intValueExact();
        // 32 位微信支付订单号（真实值由微信生成，这里模拟一个）
        String transactionId = "42000" + RandomUtil.randomNumbers(27);

        // 登记到「平台侧订单库」：主动查单时读的就是它（真实微信这里是微信的数据库）
        paidOrders.put(order.getOutTradeNo(), transactionId);

        String plain = JSONUtil.createObj()
                .set("out_trade_no", order.getOutTradeNo())
                .set("transaction_id", transactionId)
                .set("trade_state", "SUCCESS")
                .set("trade_state_desc", "支付成功")
                .set("success_time", OffsetDateTime.now().format(RFC3339))
                .set("amount", JSONUtil.createObj()
                        .set("total", amountFen)
                        .set("payer_total", amountFen)
                        .set("currency", "CNY"))
                .toString();

        String resourceNonce = PaySignUtil.randomNonce(12);
        String associatedData = "transaction";
        String ciphertext = PayCryptoUtil.encrypt(payProperties.getApiV3Key(), associatedData, resourceNonce, plain);

        String body = JSONUtil.createObj()
                .set("id", UUID.randomUUID().toString().replace("-", ""))
                .set("create_time", OffsetDateTime.now().format(RFC3339))
                .set("event_type", "TRANSACTION.SUCCESS")
                .set("resource_type", "encrypt-resource")
                .set("summary", "支付成功")
                .set("resource", JSONUtil.createObj()
                        .set("original_type", "transaction")
                        .set("algorithm", "AEAD_AES_256_GCM")
                        .set("ciphertext", ciphertext)
                        .set("associated_data", associatedData)
                        .set("nonce", resourceNonce))
                .toString();

        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String requestNonce = PaySignUtil.randomNonce(32);
        String signature = PaySignUtil.sign(PaySignUtil.buildMessage(timestamp, requestNonce, body),
                mockPayKeyStore.getPlatformPrivateKey());

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Wechatpay-Serial", mockPayKeyStore.getPlatformSerial());
        headers.put("Wechatpay-Timestamp", timestamp);
        headers.put("Wechatpay-Nonce", requestNonce);
        headers.put("Wechatpay-Signature", signature);
        headers.put("Wechatpay-SignType", "WECHATPAY2-SHA256-RSA2048");

        log.info("【模拟支付】已生成平台回调：outTradeNo={}，amountFen={}，transactionId={}",
                order.getOutTradeNo(), amountFen, transactionId);
        return new PayCallbackRequest(body, headers);
    }

    /**
     * 模拟「微信查单接口」：已生成过支付成功回调的订单视为已支付。
     *
     * <p>注意：真实微信的查单结果由微信维护，与「你有没有收到回调」无关 ——
     * 这正是主动查单能补救「回调丢失」的原因。</p>
     *
     * @param outTradeNo 商户订单号
     * @return 查单结果（未支付时 tradeState = NOTPAY）
     */
    public PayQueryResult query(String outTradeNo) {
        String transactionId = paidOrders.get(outTradeNo);
        if (transactionId == null) {
            return PayQueryResult.notPaid(outTradeNo, "NOTPAY");
        }
        return PayQueryResult.success(outTradeNo, transactionId);
    }

    /**
     * 模拟「微信退款接口」：直接退款成功，并登记退款单号供退款回调使用。
     *
     * <p>真实微信退款可能是异步的（同步只返回 PROCESSING），mock 模式为了演示直接返回 SUCCESS；
     * 两条路径的业务代码完全一样，区别只在 {@link RefundResult#isSuccess()} 的返回值。</p>
     *
     * @param request 退款申请
     * @return 退款结果（状态固定 SUCCESS）
     */
    public RefundResult refund(RefundRequest request) {
        String refundId = "50300" + RandomUtil.randomNumbers(24);
        refundedOrders.put(request.getOutTradeNo(), refundId);
        log.info("【模拟支付】退款成功：outTradeNo={}，outRefundNo={}，refundId={}，退款金额={}分",
                request.getOutTradeNo(), request.getOutRefundNo(), refundId, request.getRefundFen());
        return new RefundResult(request.getOutRefundNo(), refundId, "SUCCESS");
    }

    /**
     * 组装一条「退款成功」回调（event_type=REFUND.SUCCESS，resource 里是加密后的退款单明文）。
     *
     * <p>结构与真实微信 v3 一致，因此可以走通退款回调接口的全套校验：
     * 序列号 → 时间戳 → 验签 → AES-256-GCM 解密 → 幂等改单。</p>
     *
     * @param order 交易订单（必须有 outTradeNo、outRefundNo、totalAmount，且已支付）
     * @return body + headers
     */
    public PayCallbackRequest buildRefundSuccessNotify(TradeOrderEntity order) {
        int amountFen = order.getTotalAmount() == null
                ? 0
                : order.getTotalAmount().movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).intValueExact();
        String refundId = refundedOrders.getOrDefault(order.getOutTradeNo(), "50300" + RandomUtil.randomNumbers(24));

        String plain = JSONUtil.createObj()
                .set("mchid", payProperties.getWechat().getMchId())
                .set("out_trade_no", order.getOutTradeNo())
                .set("transaction_id", order.getTransactionId())
                .set("out_refund_no", order.getOutRefundNo())
                .set("refund_id", refundId)
                .set("refund_status", "SUCCESS")
                .set("success_time", OffsetDateTime.now().format(RFC3339))
                .set("amount", JSONUtil.createObj()
                        .set("total", amountFen)
                        .set("refund", amountFen)
                        .set("payer_total", amountFen)
                        .set("payer_refund", amountFen))
                .toString();

        String resourceNonce = PaySignUtil.randomNonce(12);
        String associatedData = "refund";
        String ciphertext = PayCryptoUtil.encrypt(payProperties.getApiV3Key(), associatedData, resourceNonce, plain);

        String body = JSONUtil.createObj()
                .set("id", UUID.randomUUID().toString().replace("-", ""))
                .set("create_time", OffsetDateTime.now().format(RFC3339))
                .set("event_type", "REFUND.SUCCESS")
                .set("resource_type", "encrypt-resource")
                .set("summary", "退款成功")
                .set("resource", JSONUtil.createObj()
                        .set("original_type", "refund")
                        .set("algorithm", "AEAD_AES_256_GCM")
                        .set("ciphertext", ciphertext)
                        .set("associated_data", associatedData)
                        .set("nonce", resourceNonce))
                .toString();

        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String requestNonce = PaySignUtil.randomNonce(32);
        String signature = PaySignUtil.sign(PaySignUtil.buildMessage(timestamp, requestNonce, body),
                mockPayKeyStore.getPlatformPrivateKey());

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Wechatpay-Serial", mockPayKeyStore.getPlatformSerial());
        headers.put("Wechatpay-Timestamp", timestamp);
        headers.put("Wechatpay-Nonce", requestNonce);
        headers.put("Wechatpay-Signature", signature);
        headers.put("Wechatpay-SignType", "WECHATPAY2-SHA256-RSA2048");

        log.info("【模拟支付】已生成退款回调：outTradeNo={}，outRefundNo={}，amountFen={}",
                order.getOutTradeNo(), order.getOutRefundNo(), amountFen);
        return new PayCallbackRequest(body, headers);
    }

    /**
     * 把金额换算成「分」。
     *
     * @param amount 元
     * @return 分
     */
    public static int toFen(BigDecimal amount) {
        return amount == null ? 0 : amount.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).intValueExact();
    }
}
