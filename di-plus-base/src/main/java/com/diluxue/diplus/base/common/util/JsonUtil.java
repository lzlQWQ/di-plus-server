package com.diluxue.diplus.base.common.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.List;

/** 业务文本和持久化 JSON 值的统一工具。Mapper 由 Spring 注入，避免创建全局竞争 Mapper。 */
@Component
public class JsonUtil {

    private final ObjectMapper objectMapper;

    public JsonUtil(@Qualifier(LegacyJsonConfig.LEGACY_JSON_MAPPER) ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String toJson(Object value) {
        return write(value, false);
    }

    public String toPrettyJson(Object value) {
        return write(value, true);
    }

    public <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON 反序列化失败", e);
        }
    }

    public <T> List<T> fromJsonList(String json, Class<T> elementClass) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JavaType listType = objectMapper.getTypeFactory().constructCollectionType(List.class, elementClass);
            return objectMapper.readValue(json, listType);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON 列表反序列化失败", e);
        }
    }

    private String write(Object value, boolean pretty) {
        if (value == null) {
            return "null";
        }
        try {
            return (pretty ? objectMapper.writerWithDefaultPrettyPrinter() : objectMapper.writer())
                    .writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON 序列化失败", e);
        }
    }
}
