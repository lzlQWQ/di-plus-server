package com.diluxue.diplus.base.module.support.redis;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 指定 test.localRedisPort 连接本机隔离实例，禁止读写业务代次键。
 * @author Codex
 * @date 2026-12-23
 */
@Tag("integration")
@EnabledIfSystemProperty(named = "test.localRedisPort", matches = "[0-9]+")
class RedisLoginGenerationTest {
    /** 使用专用随机键，验证无版本的旧会话、版本升级、同版本重启和主动授权变更。 */
    @Test
    void verifiedMigrationChangesLoginGenerationOnlyOnce() {
        LettuceConnectionFactory factory = new LettuceConnectionFactory("127.0.0.1", Integer.getInteger("test.localRedisPort"));
        factory.setDatabase(2);
        factory.afterPropertiesSet();
        StringRedisTemplate template = new StringRedisTemplate(factory);
        String key = "di-plus:test:login-generation:" + UUID.randomUUID();
        RedisService service = new RedisService() {
            @Override
            public String generateRedisKey(String prefix, String id) {
                return key;
            }
        };
        ReflectionTestUtils.setField(service, "stringRedisTemplate", template);
        try {
            String old = service.getOrInitLoginGeneration(1L);
            assertEquals(old, service.getOrInitLoginGeneration(1L));
            ReflectionTestUtils.setField(service, "verifiedSchema", new RedisService.VerifiedSchema("20261223.09"));
            String before = service.getOrInitLoginGeneration(1L);
            assertNotEquals(old, before);
            ReflectionTestUtils.setField(service, "verifiedSchema", new RedisService.VerifiedSchema("20261223.10"));
            String after = service.getOrInitLoginGeneration(1L);
            assertNotEquals(before, after);
            assertEquals(after, service.getOrInitLoginGeneration(1L));
            assertEquals(after, service.rotateLoginGeneration(1L));
            String rotated = service.getOrInitLoginGeneration(1L);
            assertNotEquals(after, rotated);
            assertEquals(rotated, service.getOrInitLoginGeneration(1L));
        } finally {
            template.delete(key);
            factory.destroy();
        }
    }
}
