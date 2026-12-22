package com.diluxue.diplus.boot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.config.CacheConfig;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.config.RestClientConfig;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Redis 缓存序列化多态类型还原与 RestClient 消息转换器顺序契约测试。
 *
 * @author Codex
 * @since 2026/08/20
 */
class JsonInfrastructureTest {

    /**
     * 用于验证缓存视图对象序列化还原的员工主键。
     */
    private static final long SAMPLE_USER_ID = 99L;

    /**
     * 用于验证缓存视图对象序列化还原的商户主键。
     */
    private static final long SAMPLE_MERCHANT_ID = 108L;

    /**
     * 期望的 RestClient 消息转换器总数。
     */
    private static final int EXPECTED_CONVERTER_COUNT = 2;

    /**
     * 验证缓存序列化器能够完整还原集合元素具体类型、长整型集合及 Java 8 日期时间类型。
     *
     * 执行流程：步骤一 -> 反射获取 CacheConfig 内部 ObjectMapper 并构建 Redis JSON 序列化器 ->
     * 步骤二 -> 序列化并反序列化 UserVO 集合、Long 集合及 LocalDateTime ->
     * 步骤三 -> 断言反序列化后的运行时具体类型与字段值完全一致。
     *
     * @throws Exception 反射调用失败时抛出
     */
    @Test
    void cacheSerializerRestoresCollectionElementTypesAndJavaTime() throws Exception {
        // 获取缓存专用 ObjectMapper 工厂方法
        Method method = CacheConfig.class.getDeclaredMethod("cacheObjectMapper");
        // 允许测试直接调用包内受保护方法构建真实缓存映射器
        method.setAccessible(true);
        // 调用配置方法生成生产同款缓存 ObjectMapper
        ObjectMapper mapper = (ObjectMapper) method.invoke(new CacheConfig());
        // 构建通用 Jackson Redis 序列化器
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer(mapper);

        // 构造携带员工与商户归属信息的视图样本，验证集合元素多态类型信息保留
        UserVO user = new UserVO();
        user.setId(SAMPLE_USER_ID);
        user.setRealName("测试员工");
        user.setDepartmentId(SAMPLE_MERCHANT_ID);
        user.setDepartmentName("总公司");
        // 封装为 ArrayList 集合验证容器与元素类型双重还原
        ArrayList<UserVO> users = new ArrayList<>();
        users.add(user);
        // 执行序列化与反序列化往返转换
        Object userResult = serializer.deserialize(serializer.serialize(users));
        assertInstanceOf(ArrayList.class, userResult);
        assertInstanceOf(UserVO.class, ((ArrayList<?>) userResult).get(0));
        // 提取还原后的首个员工视图核对主键与商户归属字段
        UserVO restoredUser = (UserVO) ((ArrayList<?>) userResult).get(0);
        assertEquals(SAMPLE_USER_ID, restoredUser.getId());
        assertEquals(SAMPLE_MERCHANT_ID, restoredUser.getDepartmentId());
        assertEquals("总公司", restoredUser.getDepartmentName());

        // 构造小数值 Long 集合验证往返后仍保持 Long 元素相等性
        ArrayList<Long> ids = new ArrayList<>(List.of(1L, 2L));
        // 执行主键集合序列化与反序列化
        Object idsResult = serializer.deserialize(serializer.serialize(ids));
        assertEquals(List.of(1L, 2L), idsResult);

        // 构造固定本地日期时间样本（不依赖系统当前时钟）验证时间模块注册
        LocalDateTime date = LocalDateTime.of(2026, 8, 20, 13, 14, 15);
        assertEquals(date, serializer.deserialize(serializer.serialize(date)));

        // 构造包含完整嵌套 ScopeRule（含超大雪花 Long 部门 ID）与 FieldGrant 的 UserPermission 验证缓存往返
        UserPermission permission = new UserPermission();
        permission.setRoleList(new ArrayList<>(List.of("DEPT_LEADER", "AUDITOR")));
        permission.setPermissionList(new ArrayList<>(List.of("system:user:query", "system:user:update")));
        permission.setMenuIdList(new ArrayList<>(List.of(4L, 107L, 90071992547409931L)));
        permission.setDataScopeItemList(new ArrayList<>(List.of(
                new UserPermission.ScopeRule(1, 0, new ArrayList<>()),
                new UserPermission.ScopeRule(1, 3, new ArrayList<>(List.of(2001L, 90071992547409933L)))
        )));
        permission.setFieldPermissions(new ArrayList<>(List.of(
                new UserPermission.FieldGrant("systemUser", "phone", Boolean.TRUE, Boolean.FALSE),
                new UserPermission.FieldGrant("systemUser", "remark", Boolean.TRUE, Boolean.TRUE)
        )));
        Object restoredPermissionObj = serializer.deserialize(serializer.serialize(permission));
        assertInstanceOf(UserPermission.class, restoredPermissionObj);
        UserPermission restoredPermission = (UserPermission) restoredPermissionObj;
        assertEquals(permission, restoredPermission);
        assertInstanceOf(UserPermission.ScopeRule.class, restoredPermission.getDataScopeItemList().get(1));
        assertInstanceOf(Long.class, restoredPermission.getDataScopeItemList().get(1).getDepartmentIds().get(1));
        assertInstanceOf(UserPermission.FieldGrant.class, restoredPermission.getFieldPermissions().get(0));

        // 构造全部为空列表的 UserPermission 验证空权限快照可无损往返
        UserPermission emptyPermission = new UserPermission();
        emptyPermission.setRoleList(new ArrayList<>());
        emptyPermission.setPermissionList(new ArrayList<>());
        emptyPermission.setMenuIdList(new ArrayList<>());
        emptyPermission.setDataScopeItemList(new ArrayList<>());
        emptyPermission.setFieldPermissions(new ArrayList<>());
        assertEquals(emptyPermission, serializer.deserialize(serializer.serialize(emptyPermission)));
    }

    /**
     * 验证 RestClient 配置保持字符串转换器优先及表单/JSON 媒体类型兼容顺序。
     *
     * 执行流程：步骤一 -> 构建兼容 JSON 映射器并读取 RestClient 转换器列表 ->
     * 步骤二 -> 断言转换器数量、类型顺序及支持的媒体类型集合。
     */
    @Test
    void restClientKeepsConverterOrderAndMediaTypes() {
        // 创建外部 HTTP 客户端使用的兼容 ObjectMapper
        ObjectMapper mapper = new LegacyJsonConfig().legacyJsonMapper();
        // 获取配置的 HTTP 消息转换器列表
        List<HttpMessageConverter<?>> converters = new RestClientConfig(mapper).converters();
        assertEquals(EXPECTED_CONVERTER_COUNT, converters.size());
        assertInstanceOf(StringHttpMessageConverter.class, converters.get(0));
        assertInstanceOf(MappingJackson2HttpMessageConverter.class, converters.get(1));
        assertEquals(List.of(MediaType.APPLICATION_FORM_URLENCODED, MediaType.APPLICATION_JSON),
                converters.get(1).getSupportedMediaTypes());
    }
}
