package com.diluxue.diplus.base.module.support.datachangelog.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 字段标签
 *
 * @author lzl
 * @date 2026-08-19
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface DataChangeLogFieldLabel {
    /**
     * 本属性的注释信息
     * @return
     */
    String value() default "";

}
