package com.diluxue.diplus.base.module.support.audit.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;
import java.util.List;

/**
 * 审计 Web 组件配置。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Configuration
public class AuditWebConfiguration {

    /**
     * 创建可信代理解析器。
     *
     * @param trustedProxyCidrs 逗号分隔的可信代理 CIDR
     * @return IP 解析器
     */
    @Bean
    public ClientIpResolver clientIpResolver(
            @Value("${audit.client-ip.trusted-proxies:}") String trustedProxyCidrs) {
        List<String> cidrs = trustedProxyCidrs == null || trustedProxyCidrs.isBlank()
                ? List.of()
                : Arrays.stream(trustedProxyCidrs.split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
        return new ClientIpResolver(cidrs);
    }
}
