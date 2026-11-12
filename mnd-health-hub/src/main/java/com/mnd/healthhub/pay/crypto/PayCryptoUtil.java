package com.mnd.healthhub.pay.crypto;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 微信支付 v3 回调报文加解密工具：AEAD_AES_256_GCM。
 *
 * <p>真实回调里 {@code resource} 节点就是这套算法加密的，mock 模式用同一个类反着加密一份，
 * 所以「解密」这条代码路径与真实微信支付完全一致。</p>
 */
public final class PayCryptoUtil {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private static final int GCM_TAG_LENGTH = 128;

    private static final int API_V3_KEY_LENGTH = 32;

    private PayCryptoUtil() {
    }

    /**
     * 解密（处理真实回调）。
     *
     * @param apiV3Key        APIv3 密钥（32 位）
     * @param associatedData  resource.associated_data
     * @param nonce           resource.nonce
     * @param ciphertext      resource.ciphertext（Base64）
     * @return 明文 JSON
     */
    public static String decrypt(String apiV3Key, String associatedData, String nonce, String ciphertext) {
        try {
            Cipher cipher = buildCipher(Cipher.DECRYPT_MODE, apiV3Key, associatedData, nonce);
            byte[] plain = cipher.doFinal(Base64.getDecoder().decode(ciphertext));
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalArgumentException("微信支付回调报文解密失败：" + e.getMessage(), e);
        }
    }

    /**
     * 加密（mock 模式伪造平台回调）。
     *
     * @param apiV3Key       APIv3 密钥（32 位）
     * @param associatedData resource.associated_data
     * @param nonce          resource.nonce（12 位）
     * @param plaintext      明文
     * @return Base64 密文
     */
    public static String encrypt(String apiV3Key, String associatedData, String nonce, String plaintext) {
        try {
            Cipher cipher = buildCipher(Cipher.ENCRYPT_MODE, apiV3Key, associatedData, nonce);
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new IllegalArgumentException("微信支付回调报文加密失败：" + e.getMessage(), e);
        }
    }

    private static Cipher buildCipher(int mode, String apiV3Key, String associatedData, String nonce) throws Exception {
        if (apiV3Key == null || apiV3Key.getBytes(StandardCharsets.UTF_8).length != API_V3_KEY_LENGTH) {
            throw new IllegalArgumentException("pay.api-v3-key 必须是 " + API_V3_KEY_LENGTH + " 位字符，当前长度："
                    + (apiV3Key == null ? 0 : apiV3Key.length()));
        }
        SecretKeySpec key = new SecretKeySpec(apiV3Key.getBytes(StandardCharsets.UTF_8), "AES");
        GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, nonce.getBytes(StandardCharsets.UTF_8));
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, key, spec);
        if (associatedData != null && !associatedData.isEmpty()) {
            cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
        }
        return cipher;
    }
}
