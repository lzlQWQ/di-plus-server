package com.diluxue.diplus.base.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrimaryObjectMapperContextTest {

    @Test
    void keepsPrimaryMapperContractWhenLegacyMapperIsDefined() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
                .withUserConfiguration(LegacyJsonConfig.class, JsonConfig.class)
                .run(context -> {
                    ObjectMapper primary = context.getBean(ObjectMapper.class);
                    assertSame(primary, context.getBean("primaryObjectMapper"));
                    assertNotSame(primary, context.getBean(LegacyJsonConfig.LEGACY_JSON_MAPPER));
                    assertSame(primary, JacksonTypeHandler.getObjectMapper());

                    String json = primary.writeValueAsString(new PrimaryContract(
                            new BigDecimal("12.30"), 922337203685477000L,
                            LocalDateTime.of(2026, 8, 20, 13, 14, 15)));
                    assertTrue(json.contains("\"amount\":\"12.30\""));
                    assertTrue(json.contains("\"id\":\"922337203685477000\""));
                    assertTrue(json.contains("\"when\":\"2026-08-20 13:14:15\""));
                });
    }

    static class PrimaryContract {
        public BigDecimal amount;
        public Long id;
        public LocalDateTime when;

        PrimaryContract(BigDecimal amount, Long id, LocalDateTime when) {
            this.amount = amount;
            this.id = id;
            this.when = when;
        }
    }
}
