package com.diluxue.diplus.base.module.support.audit.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 扩展审计字段安全规则。
 *
 * <p>密码、令牌、验证码、密钥和安全请求头等硬拒绝字段优先级高于此注解，不能通过注解恢复明文。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditField {

    /** 字段处理策略。 */
    AuditFieldPolicy policy() default AuditFieldPolicy.PLAIN;

    /** 自定义脱敏实现。 */
    Class<? extends AuditMaskStrategy> strategy() default DefaultAuditMaskStrategy.class;
}
