package com.diluxue.diplus.boot.module.system.design;

import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.util.Timeout;
import org.springframework.stereotype.Component;
import java.net.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.check;

/** 保存配置与发件箱共用的密封和公网 HTTPS 边界。 */
@Component
public class WebhookTransport {
    private final SecureRandom random = new SecureRandom();
    private volatile byte[] secret;

    /** 优先读部署密钥 -> 单机首次使用生成本机专用密钥 -> 校验长度，不以数据库口令代替。 */
    private synchronized byte[] key() {
        if (secret != null) return secret;
        try {
            String configured = System.getenv("DIPLUS_WEBHOOK_KEY");
            byte[] bytes;
            if (configured != null) bytes = Base64.getDecoder().decode(configured);
            else {
                Path dir = Files.createDirectories(Path.of(System.getProperty("user.home"), ".diplus"));
                Path path = dir.resolve("webhook.key");
                if (Files.notExists(path)) {
                    byte[] fresh = new byte[32];
                    random.nextBytes(fresh);
                    try {
                        Files.createFile(path, Files.getFileStore(dir).supportsFileAttributeView("posix")
                            ? new java.nio.file.attribute.FileAttribute<?>[]{java.nio.file.attribute.PosixFilePermissions.asFileAttribute(
                                java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"))}
                            : new java.nio.file.attribute.FileAttribute<?>[0]);
                        Files.write(path, fresh);
                    } catch (FileAlreadyExistsException concurrent) {
                        // 另一进程完成初始化时只读取其文件。
                    }
                }
                bytes = Files.readAllBytes(path);
            }
            if (bytes.length != 32) throw new GeneralSecurityException();
            return secret = bytes;
        } catch (Exception e) { throw new IllegalStateException("Webhook 密钥不可用"); }
    }

    /** 计算非敏感指纹 -> 只让持有同一密钥的实例领取事件。 */
    String keyId() {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key()),0,8); }
        catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    /** 生成随机向量 -> 绑定用途、主键与版本 -> 输出密文。 */
    String seal(String purpose,byte[] plain) {
        byte[] iv = new byte[12];
        random.nextBytes(iv);
        return Base64.getEncoder().encodeToString(iv) + "." +
                Base64.getEncoder().encodeToString(crypt(Cipher.ENCRYPT_MODE,purpose,iv,plain));
    }

    /** 分离向量 -> 验证上下文并解封。 */
    byte[] open(String purpose,String sealed) {
        String[] parts=sealed.split("\\.",2);
        return crypt(Cipher.DECRYPT_MODE,purpose,Base64.getDecoder().decode(parts[0]),Base64.getDecoder().decode(parts[1]));
    }

    /** 使用平台密码库 -> 校验失败时不输出原文。 */
    private byte[] crypt(int mode,String purpose,byte[] iv,byte[] data) {
        try {
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode,new SecretKeySpec(key(),"AES"),new GCMParameterSpec(128,iv));
            cipher.updateAAD(purpose.getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(data);
        } catch (GeneralSecurityException e) {throw new IllegalStateException("无法读取 Webhook 密文，请检查实例密钥");}
    }

    /** 仅允许全球单播地址 -> 额外排除共享地址、文档段、隧道和保留网段。 */
    static boolean external(InetAddress addr) {
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress() || addr.isMulticastAddress()) return false;
        byte[] bytes=addr.getAddress();
        int a=bytes[0]&255, b=bytes[1]&255, c=bytes[2]&255;
        if (bytes.length==16) return a>=32 && a<=63 && !(a==32 && (b==2 || b==1 && (c<=1 || c==13 && (bytes[3]&255)==184)))
                && !(a==63 && b==255);
        return a>0 && a<224 && !(a==100 && b>=64 && b<=127) && !(a==192 && (b==0 || b==88 && c==99))
                && !(a==198 && (b==18 || b==19 || b==51 && c==100)) && !(a==203 && b==0 && c==113)
                && !(a==168 && b==63 && c==129 && (bytes[3]&255)==16);
    }

    /** 校验协议与主机 -> 解析全部地址 -> 任一不满足即拒绝。 */
    static URI validate(String value) {
        URI uri=null;
        try { if(value!=null && value.length()<=2048) uri=new URI(value); }
        catch(URISyntaxException invalid) { check(false,"接收地址格式无效"); }
        check(uri!=null && "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null && uri.getUserInfo()==null
                && uri.getFragment()==null && !uri.getHost().contains("%") && (uri.getPort()==-1 || uri.getPort()>0 && uri.getPort()<=65535),
                "请填写公网 HTTPS 地址，不支持用户信息和片段");
        try { resolvePublic(uri.getHost()); }
        catch (UnknownHostException ex) {check(false,"目标不可解析或包含非公网地址");}
        return uri;
    }

    /** 连接时重新解析 -> 直接把已检查的地址交给连接池，禁止重定向和自动重试。 */
    static InetAddress[] resolvePublic(String host) throws UnknownHostException {
        InetAddress[] all=InetAddress.getAllByName(host);
        for(var addr:all) if(!external(addr)) throw new UnknownHostException("非公网地址");
        return all;
    }

    /** 核对目标 -> 单次 POST -> 仅保留状态码。 */
    String post(String address, Map<String,String> headers, String requestId, byte[] body) throws Exception {
        URI uri=validate(address);
        var manager = PoolingHttpClientConnectionManagerBuilder.create().setDnsResolver(new DnsResolver(){
            public InetAddress[] resolve(String host) throws UnknownHostException { return resolvePublic(host); }
            public String resolveCanonicalHostname(String host) {return host;}
        }).setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(3)).build()).build();
        try(var client=HttpClients.custom().setConnectionManager(manager).disableRedirectHandling().disableAutomaticRetries()
                .disableCookieManagement().disableContentCompression().setDefaultRequestConfig(RequestConfig.custom()
                        .setResponseTimeout(Timeout.ofSeconds(5)).build()).build()){
            var post=new HttpPost(uri);
            post.setEntity(new ByteArrayEntity(body,ContentType.APPLICATION_JSON));
            post.setHeader("X-Request-Id",requestId);
            headers.forEach((k,v)->post.setHeader(k,v.replace("{{requestId}}",requestId)));
            try(var response=client.executeOpen(null,post,null)){return "HTTP_"+response.getCode();}
        }
    }
}
