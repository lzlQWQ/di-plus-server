package com.diluxue.diplus.base.common.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import javax.crypto.Cipher;

/**
 * 登录密码和支付密码共用的 RSA 编解码，明文业务规则由调用方校验。
 * @author lzl
 * @since 2026/12/04
 */
public final class RsaUtil {
    /** 不允许创建工具实例。执行流程：仅供静态方法调用。 */
    private RsaUtil() { }

    /**
     * 解析 PKCS#8 私钥。执行流程：去掉 PEM 包装和空白 -> Base64 解码 -> 解析私钥。
     * @param encoded 已配置的私钥文本
     * @return RSA 私钥
     * @throws GeneralSecurityException 私钥格式不支持
     */
    public static PrivateKey parsePrivateKey(String encoded) throws GeneralSecurityException {
        // 配置可为 PEM 或纯 Base64，两种形式使用同一密钥格式。
        String compact = encoded.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "").replaceAll("\\s+", "");
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(compact)));
    }

    /**
     * 解密 UTF-8 密码。执行流程：解码密文 -> PKCS#1 解密 -> 按 UTF-8 返回原文。
     * @param key RSA 私钥
     * @param ciphertext Base64 密文
     * @return UTF-8 原文
     * @throws GeneralSecurityException 密文或填充无效
     */
    public static String decryptUtf8(PrivateKey key, String ciphertext) throws GeneralSecurityException {
        // Cipher 每次请求独立创建，不共享可变的加解密状态。
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.DECRYPT_MODE, key);
        return new String(cipher.doFinal(Base64.getDecoder().decode(ciphertext.replaceAll("\\s+", ""))), StandardCharsets.UTF_8);
    }

    /**
     * 从私钥派生 SPKI 公钥。执行流程：读取 CRT 参数 -> 生成公钥 -> Base64 编码。
     * @param key RSA CRT 私钥
     * @return X.509 SPKI Base64 公钥
     * @throws GeneralSecurityException 私钥类型或公钥参数无效
     */
    public static String publicKey(PrivateKey key) throws GeneralSecurityException {
        if (!(key instanceof RSAPrivateCrtKey crt)) {
            throw new GeneralSecurityException("RSA 私钥必须为 CRT 格式");
        }
        // 公钥始终从当前私钥派生，避免分别配置造成不匹配。
        RSAPublicKeySpec spec = new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent());
        return Base64.getEncoder().encodeToString(KeyFactory.getInstance("RSA").generatePublic(spec).getEncoded());
    }
}
