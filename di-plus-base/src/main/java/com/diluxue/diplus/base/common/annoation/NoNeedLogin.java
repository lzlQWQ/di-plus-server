package com.diluxue.diplus.base.common.annoation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 不需要登录注解
 *
 * @author lzl
 * @date 2026-08-19
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface NoNeedLogin {
    /**
     * 用户端公开接口是否尝试识别当前用户，以便按会员身份展示价格。
     * @return 默认不读取令牌；开启后识别失败仍允许匿名访问
     */
    boolean resolveUser() default false;
}
