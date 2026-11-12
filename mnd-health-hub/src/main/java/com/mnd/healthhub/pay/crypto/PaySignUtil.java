package com.mnd.healthhub.pay.crypto;

import cn.hutool.crypto.SecureUtil;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;
import java.util.Map;

/**
 * 微信支付 v3 签名工具（含平台证书序列号计算），mock 与真实支付共用同一套算法。
 *
 * <p>微信支付 v3 的签名规则：对待签名串 {@code timestamp\n nonce\n body\n} 做 SHA256withRSA 签名后 Base64。
 * 验签则用「平台证书公钥」验同样的串。</p>
 */
public final class PaySignUtil {

    private static final String SIGN_ALGORITHM = "SHA256withRSA";

    private static final String NONCE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private PaySignUtil() {
    }

    /**
     * 拼装待签名串（微信 v3 规范：每行以 \n 结尾）。
     *
     * @param timestamp 时间戳（秒）
     * @param nonce     随机串
     * @param body      报文体
     * @return 待签名串
     */
    public static String buildMessage(String timestamp, String nonce, String body) {
        return timestamp + "\n" + nonce + "\n" + body + "\n";
    }

    /**
     * 用私钥签名。
     *
     * @param message    待签名串
     * @param privateKey 私钥
     * @return Base64 签名值
     */
    public static String sign(String message, PrivateKey privateKey) {
        try {
            Signature signature = Signature.getInstance(SIGN_ALGORITHM);
            signature.initSign(privateKey);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signature.sign());
        } catch (Exception e) {
            throw new IllegalStateException("微信支付签名失败：" + e.getMessage(), e);
        }
    }

    /**
     * 用公钥验签。
     *
     * @param message        待签名串
     * @param signatureBase64 回调头里的 Wechatpay-Signature
     * @param publicKey      平台证书公钥
     * @return true=验签通过
     */
    public static boolean verify(String message, String signatureBase64, PublicKey publicKey) {
        try {
            Signature signature = Signature.getInstance(SIGN_ALGORITHM);
            signature.initVerify(publicKey);
            signature.update(message.getBytes(StandardCharsets.UTF_8));
            return signature.verify(Base64.getDecoder().decode(signatureBase64));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 计算「证书序列号」：微信支付用公钥证书的 SHA-256 摘要（十六进制、大写）作为平台证书序列号。
     *
     * @param publicKey 公钥
     * @return 序列号
     */
    public static String generateSerial(PublicKey publicKey) {
        return SecureUtil.sha256(Base64.getEncoder().encodeToString(publicKey.getEncoded())).toUpperCase();
    }

    /**
     * 生成指定长度的随机串（字母+数字）。
     *
     * @param length 长度，微信 v3 的 nonce 一般是 32 位，AES-GCM 的 nonce 是 12 位
     * @return 随机串
     */
    public static String randomNonce(int length) {
        java.security.SecureRandom random = new java.security.SecureRandom();
        StringBuilder builder = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            builder.append(NONCE_CHARS.charAt(random.nextInt(NONCE_CHARS.length())));
        }
        return builder.toString();
    }

    /**
     * 生成 RSA-2048 密钥对（模拟微信支付平台证书用）。
     *
     * @return 密钥对
     */
    public static KeyPair generateRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("生成 RSA 密钥对失败：" + e.getMessage(), e);
        }
    }

    /**
     * 大小写不敏感地取请求头。
     *
     * @param headers 请求头
     * @param name    头名称
     * @return 头值，不存在返回 null
     */
    public static String header(Map<String, String> headers, String name) {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        String value = headers.get(name);
        if (value != null) {
            return value;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }
}
