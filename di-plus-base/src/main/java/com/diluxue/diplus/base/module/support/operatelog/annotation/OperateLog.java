package com.diluxue.diplus.base.module.support.operatelog.annotation;

import java.lang.annotation.*;

/**
 * 用户操作日志 注解
 *
 * @author lzl
 * @date 2026-08-19
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Documented
public @interface OperateLog {

    /**
     * 是否在响应审计摘要中记录 {@code ResponseDTO.data} 内容；
     * 对于顶层直接返回敏感凭据（如创建员工、重置密码返回的明文密码）的接口，必须显式设为 {@code false}。
     *
     * @return {@code true} 记录脱敏后的数据摘要，{@code false} 跳过整个 {@code data} 摘要
     */
    boolean recordResponseData() default true;
}
