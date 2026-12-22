package com.diluxue.diplus.base.config;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import com.diluxue.diplus.base.common.json.serializer.LongJsonSerializer;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/**
 * json 序列化配置
 *
 * @author lzl
 * @date 2026-08-19
 */
@Configuration
public class JsonConfig {

    @Autowired(required = false)
    private FieldAccess fieldAccess;

    /**
     * 定制主 ObjectMapper 序列化与反序列化规则，并接入字段级权限属性过滤模块。
     *
     * <p>执行流程：步骤一 -> 注册日期时间及长整型、高精度数值字符串序列化规则 ->
     * 步骤二 -> 在 ObjectMapper 构建完成后安装字段权限过滤模块，按当前请求动态省略无查看权属性。</p>
     *
     * @return 主 Jackson 构建定制器
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer customizer() {
        return builder -> {
            builder.deserializers(new LocalDateDeserializer(DatePattern.NORM_DATE_FORMAT.getDateTimeFormatter()));
            builder.deserializers(new LocalDateTimeDeserializer(DatePattern.NORM_DATETIME_FORMAT.getDateTimeFormatter()));
            builder.serializers(new LocalDateSerializer(DatePattern.NORM_DATE_FORMAT.getDateTimeFormatter()));
            builder.serializers(new LocalDateTimeSerializer(DatePattern.NORM_DATETIME_FORMAT.getDateTimeFormatter()));
            builder.serializerByType(Long.class, LongJsonSerializer.INSTANCE);
            builder.serializerByType(Long.TYPE, LongJsonSerializer.INSTANCE);
            builder.serializerByType(BigInteger.class, ToStringSerializer.instance);
            builder.serializerByType(BigDecimal.class, ToStringSerializer.instance);
            // 在默认模块与序列化器安装完毕后追加字段权限模块，保留原空值、脱敏与数字格式规则。
            builder.postConfigurer(mapper -> mapper.registerModule(FieldAccess.jacksonModule(this::resolveFieldAccess)));
        };
    }

    /**
     * 解析当前生效的字段权限注册表实例，优先复用容器注入 Bean，未注入时回退线程或默认实例。
     *
     * <p>执行流程：步骤一 -> 若容器已注入 FieldAccess 则直接返回 ->
     * 步骤二 -> 否则返回 FieldAccess.current() 兼容无参独立构造与单测场景。</p>
     *
     * @return 当前生效的字段权限注册表；未注册时返回 {@code null}
     */
    private FieldAccess resolveFieldAccess() {
        return fieldAccess != null ? fieldAccess : FieldAccess.current();
    }


    /**
     * string 转为 LocalDateTime 配置类
     *
     * @author lzl
     */
    @Configuration
    public static class StringToLocalDateTime implements Converter<String, LocalDateTime> {

        @Override
        public LocalDateTime convert(String str) {
            if (StringUtils.isBlank(str)) {
                return null;
            }
            LocalDateTime localDateTime;
            try {
                localDateTime = LocalDateTimeUtil.parse(str, DatePattern.NORM_DATETIME_FORMAT.getDateTimeFormatter());
            } catch (DateTimeParseException e) {
                throw new RuntimeException("请输入正确的日期格式：yyyy-MM-dd HH:mm:ss");
            }
            return localDateTime;
        }
    }


    /**
     * string 转为 LocalDate 配置类
     *
     * @author lzl
     */
    @Configuration
    public static class StringToLocalDate implements Converter<String, LocalDate> {

        @Override
        public LocalDate convert(String str) {
            if (StringUtils.isBlank(str)) {
                return null;
            }
            LocalDate localDate;
            try {
                localDate = LocalDateTimeUtil.parseDate(str, DatePattern.NORM_DATE_FORMAT.getDateTimeFormatter());
            } catch (DateTimeParseException e) {
                throw new RuntimeException("请输入正确的日期格式：yyyy-MM-dd");
            }
            return localDate;
        }
    }
}