package com.diluxue.diplus.base.module.support.cache;

import cn.hutool.core.util.StrUtil;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.constant.ReloadConst;
import com.diluxue.diplus.base.module.support.redis.CustomRedisCacheManager;
import com.diluxue.diplus.base.module.support.reload.core.annoation.Reload;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * redis 缓存实现
 *
 * @author lzl
 * @date 2026-08-19
 */
public class RedisCacheServiceImpl implements CacheService {

    @Resource
    private RedisCacheManager redisCacheManager;

    @Resource
    private RedisConnectionFactory redisConnectionFactory;

    @Resource
    private SystemEnvironment systemEnvironment;

    /**
     * 获取所有缓存名称
     */
    @Override
    public List<String> cacheNames() {
        return Lists.newArrayList(redisCacheManager.getCacheNames());
    }

    /**
     * 某个缓存下的所有 key
     * 缓存 key 前缀形态为 {项目名}:{环境}:cache:{cacheName}:，与 CustomRedisCacheManager 写入时的前缀规则保持一致
     */
    @Override
    public List<String> cacheKey(String cacheName) {
        RedisCache cache = (RedisCache) redisCacheManager.getCache(cacheName);
        if (cache == null) {
            return Lists.newArrayList();
        }
        // 获取 Redis 连接
        RedisConnection connection = redisConnectionFactory.getConnection();
        // 完整缓存 key 前缀，形态为 {项目名}:{环境}:cache:{cacheName}:，用于从完整 key 中还原业务 key
        String cacheKeyPrefix = CustomRedisCacheManager.buildCacheKeyPrefix(systemEnvironment) + cacheName + ":";
        // 根据指定的 key 模式获取所有匹配的键
        Set<byte[]> keys = connection.keyCommands().keys((cacheKeyPrefix + "*").getBytes());

        if (keys != null) {
            return keys.stream().map(key -> {
                String redisKey = StrUtil.str(key, "utf-8");
                // 去掉已知前缀还原业务 key，兼容业务 key 内含冒号的多段形态
                return redisKey.startsWith(cacheKeyPrefix) ? redisKey.substring(cacheKeyPrefix.length()) : redisKey;
            }).collect(Collectors.toList());
        }
        connection.close();
        return Lists.newArrayList(cacheName);
    }

    /**
     * 移除某个 key
     */
    @Override
    public void removeCache(String cacheName) {
        RedisCache cache = (RedisCache) redisCacheManager.getCache(cacheName);
        if (cache != null) {
            cache.clear();
        }
    }

    @Reload(ReloadConst.CACHE_SERVICE)
    public void clearAllCache() {
        Collection<String> cacheNames = redisCacheManager.getCacheNames();
        for (String name : cacheNames) {
            RedisCache cache = (RedisCache) redisCacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }
    }
}
