package com.diluxue.diplus.base.module.support.datachangelog.annotation;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 字段枚举
 *
 * @author lzl
 * @date 2026-08-19
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface DataChangeLogFieldEnum {

    Class<? extends BaseEnum> enumClass() default BaseEnum.class;

}
