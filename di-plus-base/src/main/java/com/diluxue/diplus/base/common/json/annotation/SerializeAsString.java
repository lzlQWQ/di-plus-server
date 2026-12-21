package com.diluxue.diplus.base.common.json.annotation;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记在 Jackson 序列化为 JSON 时始终按字符串输出的属性，常用于 Long 或 Integer 数值字段。
 *
 * <p>执行流程：Jackson 发现该注解 -> 调用 ToStringSerializer ->
 * 输出字符串，Java 属性类型保持不变；OpenAPI 同时声明为 string/int64。</p>
 *
 * @author lzl
 * @since 2026/08/28
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@JsonSerialize(using = ToStringSerializer.class)
@Schema(type = "string", format = "int64")
public @interface SerializeAsString {
}
