package com.diluxue.diplus.base.module.support.datachangelog.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据变动字段注解
 *
 * @author lzl
 * @date 2026-08-19
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface DataChangeLogFieldBigDecimal {
    int scale() default 2;
}
