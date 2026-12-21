package com.diluxue.diplus.base.common.json.annotation;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记在 Jackson 序列化为 JSON 时元素始终按字符串输出的集合，常用于 Long 或 Integer 数值集合。
 *
 * <p>执行流程：Jackson 发现集合注解 -> 为每个元素调用 ToStringSerializer ->
 * 保持数组结构并输出字符串元素；OpenAPI 同时声明数组元素为 string/int64。</p>
 *
 * @author lzl
 * @since 2026/08/28
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@JsonSerialize(contentUsing = ToStringSerializer.class)
@ArraySchema(schema = @Schema(type = "string", format = "int64"))
public @interface SerializeElementsAsString {
}
