package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.dao.SaTokenDao;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.NamespacedSaTokenDao;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.constant.AdminCacheConst;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import org.junit.jupiter.api.Test;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Redis 命名空间边界、登录缓存代次原子初始化/换代及 Spring Cache 代次键格式测试。
 *
 * @author lzl
 * @since 2026/10/21
 */
class RedisNamespaceTest {

    /**
     * 验证 Sa-Token DAO 所有读写与搜索操作均严格落在同一命名空间前缀内。
     *
     * 执行流程：步骤一 -> 调用全部字符串、对象、TTL 与搜索方法 -> 步骤二 -> 验证底层全部加前缀且搜索剥离前缀。
     */
    @Test
    void namespacesAllStorageOperationsAndStripsSearchResults() {
        SaTokenDao raw = mock(SaTokenDao.class);
        NamespacedSaTokenDao dao = new NamespacedSaTokenDao(raw, "di-plus:test:");
        dao.set("Authorization:admin:token:a", "1:1", 10);
        dao.get("Authorization:admin:token:a");
        dao.update("k", "v");
        dao.delete("k");
        dao.getTimeout("k");
        dao.updateTimeout("k", 20);
        dao.setObject("o", List.of("a"), 10);
        dao.getObject("o");
        dao.getObject("o", List.class);
        dao.updateObject("o", List.of("b"));
        dao.deleteObject("o");
        dao.getObjectTimeout("o");
        dao.updateObjectTimeout("o", 30);
        verify(raw).set("di-plus:test:Authorization:admin:token:a", "1:1", 10);
        verify(raw).get("di-plus:test:Authorization:admin:token:a");
        verify(raw).update("di-plus:test:k", "v");
        verify(raw).delete("di-plus:test:k");
        verify(raw).getTimeout("di-plus:test:k");
        verify(raw).updateTimeout("di-plus:test:k", 20);
        verify(raw).setObject("di-plus:test:o", List.of("a"), 10);
        verify(raw).getObject("di-plus:test:o");
        verify(raw).getObject("di-plus:test:o", List.class);
        verify(raw).updateObject("di-plus:test:o", List.of("b"));
        verify(raw).deleteObject("di-plus:test:o");
        verify(raw).getObjectTimeout("di-plus:test:o");
        verify(raw).updateObjectTimeout("di-plus:test:o", 30);
        when(raw.searchData("di-plus:test:Authorization:admin:", "", 0, 10, true))
                .thenReturn(List.of("di-plus:test:Authorization:admin:token:a"));
        assertEquals(List.of("Authorization:admin:token:a"),
                dao.searchData("Authorization:admin:", "", 0, 10, true));
    }

    /**
     * 验证登录缓存代次键命名、并发初始化原子胜出、换代取旧写新及 LoginManager 六个缓存注解键格式。
     *
     * 执行流程：步骤一 -> 装配真实 RedisService 与原子内存模拟脚本执行器 ->
     * 步骤二 -> 验证生成键名符合 di-plus:test:login-generation:{id} 且并发初始化全部获得同一胜出随机代次 ->
     * 步骤三 -> 验证 rotateLoginGeneration 首次无旧值返回 null、后续原子返回旧代次并切换不重复新随机串 ->
     * 步骤四 -> 反射校验 LoginManager 全部 6 个缓存方法注解名与 admin:{id}:{generation} 表达式。
     *
     * @throws Exception 并发等待或反射失败时抛出
     */
    @Test
    @SuppressWarnings("unchecked")
    void loginGenerationKeyInitializesAtomicallyRotatesAndMatchesCacheAnnotations() throws Exception {
        // 使用单锁内存表模拟 Redis 单线程原子执行 Lua 脚本
        Map<String, String> store = new ConcurrentHashMap<>();
        StringRedisTemplate stringRedisTemplate = mock(StringRedisTemplate.class);
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), any(Object[].class)))
                .thenAnswer(invocation -> {
                    RedisScript<?> script = invocation.getArgument(0);
                    List<String> keys = invocation.getArgument(1);
                    String key = keys.get(0);
                    String arg = invocation.getArgument(2).toString();
                    String lua = script.getScriptAsString();
                    synchronized (store) {
                        if (lua.contains("local previous")) {
                            return store.put(key, arg);
                        }
                        String existing = store.get(key);
                        if (existing != null && !existing.isEmpty()) {
                            return existing;
                        }
                        store.put(key, arg);
                        return arg;
                    }
                });

        RedisService redisService = new RedisService();
        ReflectionTestUtils.setField(redisService, "stringRedisTemplate", stringRedisTemplate);
        ReflectionTestUtils.setField(redisService, "systemEnvironment",
                new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.TEST));

        // 核对 RedisKeyConst 与 generateRedisKey 生成的标准命名空间键
        assertEquals("login-generation:", RedisKeyConst.LOGIN_GENERATION);
        assertEquals("di-plus:test:login-generation:88",
                redisService.generateRedisKey(RedisKeyConst.LOGIN_GENERATION, "88"));

        // 未初始化直接换代：返回 null 并写入全新随机代次
        assertNull(redisService.rotateLoginGeneration(99L));
        String rotatedFirst = store.get("di-plus:test:login-generation:99");
        assertNotNull(rotatedFirst);
        assertEquals(rotatedFirst, redisService.rotateLoginGeneration(99L));
        assertNotEquals(rotatedFirst, store.get("di-plus:test:login-generation:99"));

        // 并发初始化同一缺失键：所有并发线程必须读到完全一致的胜出随机代次
        int concurrency = 8;
        CountDownLatch ready = new CountDownLatch(concurrency);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        try {
            List<Callable<String>> tasks = IntStream.range(0, concurrency)
                    .<Callable<String>>mapToObj(i -> () -> {
                        ready.countDown();
                        assertTrue(start.await(5, TimeUnit.SECONDS));
                        return redisService.getOrInitLoginGeneration(42L);
                    })
                    .toList();
            List<Future<String>> futures = tasks.stream().map(executor::submit).toList();
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            Set<String> observed = new HashSet<>();
            for (Future<String> future : futures) {
                observed.add(future.get(5, TimeUnit.SECONDS));
            }
            assertEquals(1, observed.size());
            String winner = observed.iterator().next();
            assertEquals(winner, store.get("di-plus:test:login-generation:42"));

            // 换代返回胜出旧值并写入不同随机新值
            String previous = redisService.rotateLoginGeneration(42L);
            assertEquals(winner, previous);
            String next = redisService.getOrInitLoginGeneration(42L);
            assertNotEquals(winner, next);
        } finally {
            executor.shutdownNow();
        }

        // 核对 LoginManager 全部 6 个缓存方法签名、缓存名与内部键 admin:{id}:{generation}
        Method getUser = LoginManager.class.getMethod("getRequestAdminUser", Long.class, String.class);
        Cacheable getUserCache = getUser.getAnnotation(Cacheable.class);
        assertEquals(AdminCacheConst.Login.REQUEST_USER, getUserCache.value()[0]);
        assertEquals("'admin:' + #requestUserId + ':' + #generation", getUserCache.key());

        Method loadUser = LoginManager.class.getMethod("loadLoginInfo", UserEntity.class, String.class);
        CachePut loadUserCache = loadUser.getAnnotation(CachePut.class);
        assertEquals(AdminCacheConst.Login.REQUEST_USER, loadUserCache.value()[0]);
        assertEquals("'admin:' + #userEntity.id + ':' + #generation", loadUserCache.key());

        Method getPerm = LoginManager.class.getMethod("getUserPermission", Long.class, String.class);
        Cacheable getPermCache = getPerm.getAnnotation(Cacheable.class);
        assertEquals(AdminCacheConst.Login.USER_PERMISSION, getPermCache.value()[0]);
        assertEquals("'admin:' + #userId + ':' + #generation", getPermCache.key());

        Method loadPerm = LoginManager.class.getMethod("loadUserPermission", Long.class, String.class);
        CachePut loadPermCache = loadPerm.getAnnotation(CachePut.class);
        assertEquals(AdminCacheConst.Login.USER_PERMISSION, loadPermCache.value()[0]);
        assertEquals("'admin:' + #userId + ':' + #generation", loadPermCache.key());

        Method clearPerm = LoginManager.class.getMethod("clearUserPermission", Long.class, String.class);
        CacheEvict clearPermCache = clearPerm.getAnnotation(CacheEvict.class);
        assertEquals(AdminCacheConst.Login.USER_PERMISSION, clearPermCache.value()[0]);
        assertEquals("'admin:' + #userId + ':' + #generation", clearPermCache.key());

        Method clearUser = LoginManager.class.getMethod("clearUserLoginInfo", Long.class, String.class);
        CacheEvict clearUserCache = clearUser.getAnnotation(CacheEvict.class);
        assertEquals(AdminCacheConst.Login.REQUEST_USER, clearUserCache.value()[0]);
        assertEquals("'admin:' + #userId + ':' + #generation", clearUserCache.key());
    }
}
