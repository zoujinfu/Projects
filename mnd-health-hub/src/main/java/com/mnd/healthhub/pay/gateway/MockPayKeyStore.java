package com.mnd.healthhub.pay.gateway;

import com.mnd.healthhub.pay.crypto.PaySignUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * 模拟微信支付平台的密钥仓库。
 *
 * <p>启动时在内存里生成一对 RSA-2048 密钥，扮演「微信支付平台证书」：
 * 私钥用来给回调报文签名，公钥用来验签。密钥只存在于内存中，进程重启即更换，
 * 不会写入任何文件，也不会进 git —— 这就是「没有真商户号也能跑通全链路」的关键。</p>
 */
@Slf4j
@Component
public class MockPayKeyStore {

    private final KeyPair keyPair;

    private final String platformSerial;

    public MockPayKeyStore() {
        this.keyPair = PaySignUtil.generateRsaKeyPair();
        this.platformSerial = PaySignUtil.generateSerial(this.keyPair.getPublic());
        log.warn("【模拟支付】已在内存中生成模拟「微信支付平台」密钥对，证书序列号={}；进程重启后会更换，仅用于本地演示",
                this.platformSerial);
    }

    /** 模拟平台的私钥（给回调报文签名） */
    public PrivateKey getPlatformPrivateKey() {
        return keyPair.getPrivate();
    }

    /** 模拟平台的公钥（验签用） */
    public PublicKey getPlatformPublicKey() {
        return keyPair.getPublic();
    }

    /** 模拟平台的证书序列号 */
    public String getPlatformSerial() {
        return platformSerial;
    }
}
