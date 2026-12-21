package com.diluxue.diplus.base.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.json.deserializer.LegacyLocalDateDeserializer;
import com.diluxue.diplus.base.common.json.deserializer.LegacyLocalDateTimeDeserializer;
import com.diluxue.diplus.base.common.json.serializer.LegacyDateSerializer;
import com.diluxue.diplus.base.common.json.serializer.LegacyLocalDateSerializer;
import com.diluxue.diplus.base.common.json.serializer.LegacyLocalDateTimeSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 历史业务文本兼容 Mapper 配置。 */
@Configuration
public class LegacyJsonConfig {

    public static final String LEGACY_JSON_MAPPER = "legacyJsonMapper";

    /**
     * 创建并注册应用主 ObjectMapper。
     *
     * 执行流程：使用 Spring Boot 构建器创建已应用全部定制的主 Mapper -> 注册给 MyBatis-Plus JSON TypeHandler ->
     * 返回同一实例作为 Spring 主 Bean。
     *
     * @param builder Spring Boot 提供的 ObjectMapper 构建器
     * @return 应用和 MyBatis-Plus 共同使用的主 ObjectMapper
     */
    @Bean
    @Primary
    public ObjectMapper primaryObjectMapper(Jackson2ObjectMapperBuilder builder) {
        // 保留 Spring Boot 对 JavaTime、Long 与 BigDecimal 等类型的统一定制配置。
        ObjectMapper primaryObjectMapper = builder.createXmlMapper(false).build();
        // 让数据库 JSON TypeHandler 使用主 Mapper，避免日期时间类型退化为未注册 JavaTimeModule 的默认格式。
        JacksonTypeHandler.setObjectMapper(primaryObjectMapper);
        return primaryObjectMapper;
    }

    @Bean(name = LEGACY_JSON_MAPPER)
    public ObjectMapper legacyJsonMapper() {
        JavaTimeModule javaTimeModule = new JavaTimeModule();
        javaTimeModule.addSerializer(LocalDate.class, new LegacyLocalDateSerializer());
        javaTimeModule.addSerializer(LocalDateTime.class, new LegacyLocalDateTimeSerializer());
        javaTimeModule.addSerializer(java.util.Date.class, new LegacyDateSerializer());
        javaTimeModule.addDeserializer(LocalDate.class, new LegacyLocalDateDeserializer());
        javaTimeModule.addDeserializer(LocalDateTime.class, new LegacyLocalDateTimeDeserializer());

        return JsonMapper.builder()
                .addModule(javaTimeModule)
                // 历史配置数据可能包含以下宽松 JSON 写法。
                .enable(JsonReadFeature.ALLOW_SINGLE_QUOTES)
                .enable(JsonReadFeature.ALLOW_UNQUOTED_FIELD_NAMES)
                .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS)
                .enable(JsonReadFeature.ALLOW_TRAILING_COMMA)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .configure(DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT, true)
                .configure(DeserializationFeature.ACCEPT_EMPTY_ARRAY_AS_NULL_OBJECT, true)
                .configure(DeserializationFeature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS, false)
                .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, true)
                .configure(SerializationFeature.WRITE_DATE_TIMESTAMPS_AS_NANOSECONDS, false)
                // 历史业务文本会省略值为 null 的 Bean 或 Map 字段。
                .serializationInclusion(JsonInclude.Include.NON_NULL)
                .build();
    }
}
