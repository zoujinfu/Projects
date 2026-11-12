package com.mnd.healthhub.pay.gateway;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.pay.PayGateway;
import com.mnd.healthhub.pay.PayNotification;
import com.mnd.healthhub.pay.PayProperties;
import com.mnd.healthhub.pay.PayQueryResult;
import com.mnd.healthhub.pay.PrepayResult;
import com.mnd.healthhub.pay.RefundNotification;
import com.mnd.healthhub.pay.RefundRequest;
import com.mnd.healthhub.pay.RefundResult;
import com.mnd.healthhub.pay.crypto.PayCryptoUtil;
import com.mnd.healthhub.pay.crypto.PaySignUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.URI;
import java.time.Instant;
import java.util.Enumeration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 本地模拟支付网关（{@code pay.mode=mock}，默认启用）。
 *
 * <p>它不连微信，但对回调报文的处理与真实支付**一模一样**：
 * 校验证书序列号 → 校验时间戳防重放 → SHA256withRSA 验签 → AES-256-GCM 解密 resource。
 * 唯一「假」的地方是：密钥是启动时内存生成的，回调是模拟平台自己造的。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "pay", name = "mode", havingValue = "mock", matchIfMissing = true)
public class MockPayGateway implements PayGateway {

    /** 回调时间戳允许的最大偏差（秒），防止重放攻击 */
    private static final long MAX_TIMESTAMP_DRIFT_SECONDS = 300L;

    /** 模拟收银台页面路径（静态资源放在 src/main/resources/static/mock-pay.html） */
    private static final String MOCK_PAY_PAGE_PATH = "/mock-pay.html";

    private final PayProperties payProperties;

    private final MockPayKeyStore mockPayKeyStore;

    /** 模拟平台的「订单库」，主动查单时用它回答「这笔单到底付没付」 */
    private final MockWechatPlatform mockWechatPlatform;

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public String mode() {
        return "mock";
    }

    @Override
    public PrepayResult prepay(String outTradeNo, int amountFen, String description) {
        // 模拟「微信那边已经生成了一笔待支付订单」，把金额与描述暂存 Redis（真实场景这一步发生在微信侧）
        stringRedisTemplate.opsForValue().set(RedisKeyConstant.paySessionKey(outTradeNo),
                amountFen + "|" + description,
                payProperties.getPayTimeoutSeconds(),
                TimeUnit.SECONDS);

        // 真实微信支付这里返回 weixin://wxpay/bizpayurl?pr=xxx，扫码后由微信收银台处理；
        // 模拟模式指到一个本地页面，页面上点一下按钮就相当于「用户扫码并付款成功」。
        // 页面地址按「当前请求的 host」动态拼：用 127.0.0.1 访问就生成 127.0.0.1 的二维码，
        // 用局域网 IP / 公网 IP / 域名访问就生成对应地址，手机扫码才打得开。
        String codeUrl = buildPayPageUrl(outTradeNo);
        log.info("【模拟支付】创建预支付单成功：outTradeNo={}，amountFen={}，codeUrl={}", outTradeNo, amountFen, codeUrl);
        return new PrepayResult(outTradeNo, amountFen, codeUrl);
    }

    /**
     * 生成二维码里的收银台地址。优先级：
     * <ol>
     *     <li>当前请求的 host（用局域网/公网地址访问接口时，二维码就是这个地址，最准）；</li>
     *     <li>请求来自 localhost/127.0.0.1 时，自动换成<b>本机局域网 IP</b>
     *         —— 否则二维码是 localhost，手机扫了会解析到手机自己，什么都打不开；</li>
     *     <li>兜底：配置文件里的 {@code pay.mock.pay-page-url}。</li>
     * </ol>
     */
    private String buildPayPageUrl(String outTradeNo) {
        try {
            RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
            if (attributes instanceof ServletRequestAttributes) {
                String base = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
                String host = URI.create(base).getHost();
                if (StrUtil.isNotBlank(host) && !isLoopbackHost(host)) {
                    return base + MOCK_PAY_PAGE_PATH + "?outTradeNo=" + outTradeNo;
                }
                String lanIp = detectLanIp();
                if (lanIp != null) {
                    String lanBase = ServletUriComponentsBuilder.fromCurrentContextPath().host(lanIp).build().toUriString();
                    log.warn("【模拟支付】下单请求来自 {}，二维码自动改用局域网地址 {}{}（手机需与电脑在同一网络）",
                            host, lanBase, MOCK_PAY_PAGE_PATH);
                    return lanBase + MOCK_PAY_PAGE_PATH + "?outTradeNo=" + outTradeNo;
                }
            }
        } catch (Exception e) {
            log.warn("【模拟支付】按当前请求 host 生成收银台地址失败：{}", e.getMessage());
        }
        log.warn("【模拟支付】回落到配置项 pay.mock.pay-page-url 生成收银台地址，手机可能打不开");
        return payProperties.getMock().getPayPageUrl() + "?outTradeNo=" + outTradeNo;
    }

    private boolean isLoopbackHost(String host) {
        return "localhost".equalsIgnoreCase(host)
                || "::1".equals(host)
                || "0:0:0:0:0:0:0:1".equals(host)
                || host.startsWith("127.");
    }

    /**
     * 探测本机可用的局域网 IPv4：优先无线/有线网卡，跳过 docker0/br-/veth/tun 这些虚拟网卡。
     */
    private String detectLanIp() {
        String fallback = null;
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface nic = interfaces.nextElement();
                if (!nic.isUp() || nic.isLoopback()) {
                    continue;
                }
                String name = nic.getName();
                if (name.startsWith("docker") || name.startsWith("br-") || name.startsWith("veth")
                        || name.startsWith("tun") || name.startsWith("Meta") || name.startsWith("virbr")) {
                    continue;
                }
                for (InterfaceAddress address : nic.getInterfaceAddresses()) {
                    InetAddress ip = address.getAddress();
                    if (ip instanceof Inet4Address && !ip.isLoopbackAddress() && ip.isSiteLocalAddress()) {
                        if (name.startsWith("wl") || name.startsWith("en") || name.startsWith("eth")) {
                            return ip.getHostAddress();
                        }
                        if (fallback == null) {
                            fallback = ip.getHostAddress();
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("【模拟支付】探测本机局域网 IP 失败：{}", e.getMessage());
        }
        return fallback;
    }

    @Override
    public void close(String outTradeNo) {
        stringRedisTemplate.delete(RedisKeyConstant.paySessionKey(outTradeNo));
        log.info("【模拟支付】已关闭支付单：outTradeNo={}", outTradeNo);
    }

    @Override
    public PayQueryResult query(String outTradeNo) {
        // 真实微信支付：GET /v3/pay/transactions/out-trade-no/{out_trade_no}；
        // 模拟模式：问模拟平台的「订单库」（生成过支付成功回调的订单即为已支付）
        PayQueryResult result = mockWechatPlatform.query(outTradeNo);
        log.info("【模拟支付】主动查单：outTradeNo={}，tradeState={}，transactionId={}",
                outTradeNo, result.getTradeState(), result.getTransactionId());
        return result;
    }

    @Override
    public PayNotification parseNotify(String body, Map<String, String> headers) {
        DecryptedResource resource = verifyAndDecrypt(body, headers);
        JSONObject transaction = resource.plain();

        PayNotification notification = new PayNotification();
        notification.setOutTradeNo(transaction.getStr("out_trade_no"));
        notification.setTransactionId(transaction.getStr("transaction_id"));
        notification.setTradeState(transaction.getStr("trade_state"));
        notification.setSuccessTime(transaction.getStr("success_time"));
        JSONObject amount = transaction.getJSONObject("amount");
        notification.setAmountFen(amount == null ? null : amount.getInt("total"));
        notification.setRawBody(body);
        log.info("【模拟支付】回调解析成功：eventType={}，outTradeNo={}，transactionId={}，tradeState={}，amountFen={}",
                resource.root().getStr("event_type"), notification.getOutTradeNo(), notification.getTransactionId(),
                notification.getTradeState(), notification.getAmountFen());
        return notification;
    }

    @Override
    public RefundResult refund(RefundRequest request) {
        RefundResult result = mockWechatPlatform.refund(request);
        // 退款后支付单不再需要，顺手清掉 Redis 里的模拟支付会话
        stringRedisTemplate.delete(RedisKeyConstant.paySessionKey(request.getOutTradeNo()));
        log.info("【模拟支付】退款申请成功：outTradeNo={}，outRefundNo={}，refundStatus={}",
                request.getOutTradeNo(), request.getOutRefundNo(), result.getRefundStatus());
        return result;
    }

    @Override
    public RefundNotification parseRefundNotify(String body, Map<String, String> headers) {
        DecryptedResource resource = verifyAndDecrypt(body, headers);
        JSONObject refund = resource.plain();

        RefundNotification notification = new RefundNotification();
        notification.setOutRefundNo(refund.getStr("out_refund_no"));
        notification.setRefundId(refund.getStr("refund_id"));
        notification.setOutTradeNo(refund.getStr("out_trade_no"));
        notification.setRefundStatus(refund.getStr("refund_status"));
        notification.setSuccessTime(refund.getStr("success_time"));
        JSONObject amount = refund.getJSONObject("amount");
        notification.setRefundAmountFen(amount == null ? null : amount.getInt("refund"));
        notification.setRawBody(body);
        log.info("【模拟支付】退款回调解析成功：eventType={}，outTradeNo={}，outRefundNo={}，refundStatus={}",
                resource.root().getStr("event_type"), notification.getOutTradeNo(), notification.getOutRefundNo(),
                notification.getRefundStatus());
        return notification;
    }

    /**
     * 支付/退款回调共用的校验与解密：请求头 → 证书序列号 → 时间戳防重放 → RSA 验签 → AES-256-GCM 解密。
     *
     * @param body    回调原始 body
     * @param headers 回调请求头
     * @return 外层报文与解密后的明文
     */
    private DecryptedResource verifyAndDecrypt(String body, Map<String, String> headers) {
        String serial = PaySignUtil.header(headers, "Wechatpay-Serial");
        String timestamp = PaySignUtil.header(headers, "Wechatpay-Timestamp");
        String nonce = PaySignUtil.header(headers, "Wechatpay-Nonce");
        String signature = PaySignUtil.header(headers, "Wechatpay-Signature");

        if (StrUtil.hasBlank(serial, timestamp, nonce, signature)) {
            throw new HisException("支付回调缺少 Wechatpay-* 请求头", 400);
        }
        if (!mockPayKeyStore.getPlatformSerial().equalsIgnoreCase(serial)) {
            throw new HisException("回调证书序列号不匹配，疑似伪造通知", 401);
        }
        long drift;
        try {
            drift = Math.abs(Instant.now().getEpochSecond() - Long.parseLong(timestamp));
        } catch (NumberFormatException e) {
            throw new HisException("回调时间戳格式错误：" + timestamp, 400);
        }
        if (drift > MAX_TIMESTAMP_DRIFT_SECONDS) {
            throw new HisException("回调时间戳超出允许范围（" + drift + " 秒），疑似重放攻击", 401);
        }

        String message = PaySignUtil.buildMessage(timestamp, nonce, body);
        if (!PaySignUtil.verify(message, signature, mockPayKeyStore.getPlatformPublicKey())) {
            throw new HisException("回调验签失败", 401);
        }

        JSONObject root = JSONUtil.parseObj(body);
        String resourceType = root.getStr("resource_type");
        if (!"encrypt-resource".equals(resourceType)) {
            throw new HisException("回调 resource_type 非法：" + resourceType, 400);
        }
        JSONObject resource = root.getJSONObject("resource");
        if (resource == null) {
            throw new HisException("回调缺少 resource 节点", 400);
        }
        String plain = PayCryptoUtil.decrypt(payProperties.getApiV3Key(),
                resource.getStr("associated_data"),
                resource.getStr("nonce"),
                resource.getStr("ciphertext"));
        return new DecryptedResource(root, JSONUtil.parseObj(plain));
    }

    /** 解密后的回调：外层报文（取 event_type）+ 内层明文 */
    private record DecryptedResource(JSONObject root, JSONObject plain) {
    }
}
