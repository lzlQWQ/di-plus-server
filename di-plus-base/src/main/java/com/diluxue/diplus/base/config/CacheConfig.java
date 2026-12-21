package com.diluxue.diplus.base.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.module.support.cache.CacheService;
import com.diluxue.diplus.base.module.support.cache.CaffeineCacheServiceImpl;
import com.diluxue.diplus.base.module.support.cache.RedisCacheServiceImpl;
import com.diluxue.diplus.base.module.support.redis.CustomRedisCacheManager;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

/**
 * 缓存配置
 *
 */
@Configuration
public class CacheConfig {

    private static final String REDIS_CACHE = "redis";

    private static final String CAFFEINE_CACHE = "caffeine";


    @Resource
    private RedisConnectionFactory redisConnectionFactory;

    @Resource
    private SystemEnvironment systemEnvironment;

    /**
     * 创建自定义Redis缓存管理器Bean 整合spring-cache
     * Redis连接工厂，用于建立与Redis服务器的连接
     * 缓存 key 前缀由 CustomRedisCacheManager 基于系统环境统一拼接为 {项目名}:{环境}:cache:
     * 声明具体返回类型，供容器在实例化前识别 RedisCacheManager 注入候选。
     * 执行流程：创建非阻塞缓存写入器 -> 配置空值策略及值序列化 -> 创建自定义缓存管理器。
     *
     * @return 支持自定义过期时间及统一缓存前缀的 Redis 缓存管理器
     */
    @Bean
    @ConditionalOnProperty(prefix = "spring.cache", name = {"type"}, havingValue = REDIS_CACHE)
    public CustomRedisCacheManager cacheManager() {
        // 使用非阻塞模式的缓存写入器，适用于大多数高并发场景
        RedisCacheWriter redisCacheWriter = RedisCacheWriter.nonLockingRedisCacheWriter(redisConnectionFactory);

        // 构建默认缓存配置
        RedisCacheConfiguration defaultCacheConfig = RedisCacheConfiguration.defaultCacheConfig()
                // 禁止缓存 null 值，避免缓存穿透
                .disableCachingNullValues()
                // 缓存使用独立 mapper，并写入类型信息，以便恢复实际集合/元素类型。
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer(cacheObjectMapper())));

        // 返回自定义缓存管理器，支持 cacheName#ttl 格式与永久缓存（#-1），key 前缀由系统环境统一拼接
        return new CustomRedisCacheManager(redisCacheWriter, defaultCacheConfig, systemEnvironment);
    }

    private ObjectMapper cacheObjectMapper() {
        ObjectMapper mapper = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false)
                .configure(SerializationFeature.WRITE_DATE_TIMESTAMPS_AS_NANOSECONDS, false)
                .configure(DeserializationFeature.READ_DATE_TIMESTAMPS_AS_NANOSECONDS, false)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .serializationInclusion(JsonInclude.Include.NON_NULL)
                .build();
        mapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        // 这里必须使用 EVERYTHING：LocalDateTime 等值类型是 final，缓存读取仍需恢复具体类型。
        mapper.activateDefaultTyping(LaissezFaireSubTypeValidator.instance, ObjectMapper.DefaultTyping.EVERYTHING);
        return mapper;
    }


@Bean
@ConditionalOnProperty(prefix = "spring.cache", name = {"type"}, havingValue = REDIS_CACHE)
public CacheService redisCacheService() {
    return new RedisCacheServiceImpl();
}

@Bean
@ConditionalOnProperty(prefix = "spring.cache", name = {"type"}, havingValue = CAFFEINE_CACHE)
public CacheService caffeineCacheService() {
    return new CaffeineCacheServiceImpl();
}

}
