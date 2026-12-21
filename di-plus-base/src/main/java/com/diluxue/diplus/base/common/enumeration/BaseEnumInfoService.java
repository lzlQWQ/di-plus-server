package com.diluxue.diplus.base.common.enumeration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/** 由 Spring 管理的枚举文档格式化器。 */
@Component
public class BaseEnumInfoService {

    private final ObjectMapper objectMapper;

    public BaseEnumInfoService(@Qualifier(LegacyJsonConfig.LEGACY_JSON_MAPPER) ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String getInfo(Class<? extends BaseEnum> clazz) {
        return BaseEnumInfoFormatter.format(clazz, objectMapper);
    }
}
