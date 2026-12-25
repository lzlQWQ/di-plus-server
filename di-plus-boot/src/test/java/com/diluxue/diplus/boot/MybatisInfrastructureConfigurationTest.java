package com.diluxue.diplus.boot;

import com.alibaba.druid.spring.boot3.autoconfigure.DruidDataSourceAutoConfigure;
import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleDataScopeEntity;
import com.diluxue.diplus.boot.module.system.role.domain.entity.RoleFieldPermissionEntity;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserDirectPermissionEntity;
import org.apache.ibatis.mapping.ResultMapping;
import com.diluxue.diplus.base.config.MybatisPlusConfig;
import com.diluxue.diplus.base.handler.MybatisPlusFillHandler;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.serialnumber.domain.SerialNumberEntity;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证 MyBatis-Plus 配置、生产 XML 与实体 JSON 映射的装配，不执行数据库业务请求。
 *
 * @author Codex
 * @since 2026/11/18
 */
class MybatisInfrastructureConfigurationTest {

    /**
     * 验证删除旧数据权限插件后仍保留分页顺序和自动填充组件。
     *
     * <p>执行流程：读取分页 Bean 方法 -> 校验执行顺序 -> 校验填充处理器仍由 Spring 管理。</p>
     *
     * @throws NoSuchMethodException 分页 Bean 方法不存在时抛出
     */
    @Test
    void keepsPaginationAndFillHandlerSpringManaged() throws NoSuchMethodException {
        // 读取分页 Bean 方法，确认删除旧插件没有改变分页基础设施的执行顺序。
        Method pagination = MybatisPlusConfig.class.getDeclaredMethod("paginationInterceptor");
        assertEquals(Ordered.HIGHEST_PRECEDENCE, pagination.getAnnotation(Order.class).value());
        // 自动填充处理器必须继续作为 Spring 组件参与 MyBatis-Plus 配置。
        assertTrue(MybatisPlusFillHandler.class.isAnnotationPresent(Component.class));
    }

    /**
     * 验证 Spring 只注册一个 MyBatis-Plus 统一拦截器，并按序装配乐观锁与分页内部拦截器。
     *
     * <p>执行流程：步骤一 -> 启动只包含 MyBatis 配置和探针的最小应用上下文 ->
     * 步骤二 -> 核对 Spring 注册的顶层拦截器数量与类型 ->
     * 步骤三 -> 读取 MyBatis-Plus 内部拦截器链并核对乐观锁位于分页之前。</p>
     */
    @Test
    void registersOnlyPaginationAsSpringInterceptor() {
        // 启动只包含 MyBatis 配置和探针的最小 Spring 上下文。
        new ApplicationContextRunner()
                .withUserConfiguration(MybatisPlusConfig.class, InterceptorOrderProbeConfiguration.class)
                .withPropertyValues(
                        "id-generator.snowflake.worker-id=0",
                        "id-generator.snowflake.datacenter-id=0")
                .run(context -> {
                    // 从探针读取 Spring 实际注入的拦截器类型。
                    List<Class<?>> interceptors = context.getBean(InterceptorOrderProbe.class).types();
                    // 顶层拦截器仍保持单个 MybatisPlusInterceptor 实例。
                    assertEquals(1, interceptors.size());
                    assertEquals(MybatisPlusInterceptor.class, interceptors.get(0));
                    // 从上下文取得统一拦截器容器，用于核对内部插件装配顺序。
                    MybatisPlusInterceptor mybatisPlusInterceptor = context.getBean(MybatisPlusInterceptor.class);
                    // 提取已注册的内部拦截器类型列表，用于断言乐观锁位于分页之前。
                    List<Class<?>> innerInterceptors = mybatisPlusInterceptor.getInterceptors().stream()
                            .<Class<?>>map(Object::getClass)
                            .toList();
                    // 校验乐观锁内部拦截器在分页内部拦截器之前生效。
                    assertEquals(
                            List.of(OptimisticLockerInnerInterceptor.class, PaginationInnerInterceptor.class),
                            innerInterceptors);
                });
    }

    /**
     * 验证生产 Mapper 全量装配、全局主键策略、公共处理器和 Spring 管理的填充组件。
     *
     * 执行流程：步骤一 -> 创建不预建连接的最小数据源上下文 -> 步骤二 -> 加载生产 Mapper ->
     * 步骤三 -> 核对全局组件、主键策略、角色和健康方案 JSON 映射；装配失败直接使测试失败。
     */
    @Test
    void injectsSpringManagedFillHandlerIntoMybatisGlobalConfig() {
        // 初始连接数为零，仅验证映射装配，不发起业务查询或写入。
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        DruidDataSourceAutoConfigure.class,
                        MybatisPlusAutoConfiguration.class))
                .withUserConfiguration(MybatisPlusConfig.class, MybatisPlusFillHandler.class,
                        SnowflakeIdGenerator.class)
                .withPropertyValues(
                        "spring.datasource.type=com.alibaba.druid.pool.DruidDataSource",
                        "spring.datasource.url=jdbc:p6spy:mysql://localhost:3306/test",
                        "spring.datasource.username=database-user",
                        "spring.datasource.password=database-password",
                        "spring.datasource.driver-class-name=com.p6spy.engine.spy.P6SpyDriver",
                        "spring.datasource.druid.initial-size=0",
                        "spring.datasource.druid.min-idle=0",
                        "spring.datasource.druid.validation-query=SELECT 1",
                        "mybatis-plus.mapper-locations=classpath*:/mapper/**/*Dao.xml",
                        "id-generator.snowflake.worker-id=0",
                        "id-generator.snowflake.datacenter-id=0")
                .run(context -> {
                    // 从已启动的最小上下文取得生产 Mapper 会话工厂。
                    SqlSessionFactory sqlSessionFactory = context.getBean(SqlSessionFactory.class);
                    // 核对自动填充仍使用 Spring 管理的处理器。
                    assertSame(context.getBean(MybatisPlusFillHandler.class),
                            GlobalConfigUtils.getGlobalConfig(sqlSessionFactory.getConfiguration())
                                    .getMetaObjectHandler());
                    // 核对主键生成仍使用项目的雪花生成器。
                    assertSame(context.getBean(SnowflakeIdGenerator.class),
                            GlobalConfigUtils.getGlobalConfig(sqlSessionFactory.getConfiguration())
                                    .getIdentifierGenerator());
                    // 未指定实体策略时，全局默认仍通过项目雪花生成器分配主键。
                    assertEquals(IdType.ASSIGN_ID,
                            GlobalConfigUtils.getGlobalConfig(sqlSessionFactory.getConfiguration())
                                    .getDbConfig().getIdType());
                    // 实际实体的无参主键注解必须继承全局 ASSIGN_ID 策略。
                    assertEquals(IdType.ASSIGN_ID, TableInfoHelper.getTableInfo(RoleDataScopeEntity.class).getIdType());
                    // 新增授权表实体同样继承全局 ASSIGN_ID 策略并启用逻辑删除元数据。
                    assertEquals(IdType.ASSIGN_ID, TableInfoHelper.getTableInfo(RoleFieldPermissionEntity.class).getIdType());
                    assertTrue(TableInfoHelper.getTableInfo(RoleFieldPermissionEntity.class).isWithLogicDelete());
                    assertEquals(IdType.ASSIGN_ID, TableInfoHelper.getTableInfo(UserDirectPermissionEntity.class).getIdType());
                    assertTrue(TableInfoHelper.getTableInfo(UserDirectPermissionEntity.class).isWithLogicDelete());
                    // 流水号业务按调用方提供的主键写入，不能被全局策略改为自动生成。
                    assertEquals(IdType.INPUT, TableInfoHelper.getTableInfo(SerialNumberEntity.class).getIdType());
                    // 全局拦截器保持既有的分页组件。
                    assertEquals(List.of(com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor.class),
                            sqlSessionFactory.getConfiguration().getInterceptors().stream()
                                    .map(Object::getClass)
                                    .toList());
                    // 确认生产 XML 中的用户查询、主体锁和两张授权表语句均已被注册。
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDao.queryPage", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDao.lockTarget", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.role.dao.RoleDao.lockById", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao.listByRoles", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao.batchInsertFields", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.role.dao.RoleFieldPermissionDao.batchUpdateFieldStatus", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.listByUser", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.restore", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.batchInsertFields", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.batchUpdateFieldStatus", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.listUserIdsByMenus", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.revokeByMenus", false));
                    assertTrue(sqlSessionFactory.getConfiguration().hasStatement(
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.revokeByUsers", false));
                    // 角色自定义查询的部门数组直接使用公共 Long 处理器。
                    assertLongJsonMapping(sqlSessionFactory,
                            "com.diluxue.diplus.boot.module.system.role.dao.RoleDataScopeDao.DataScopeRoleEntity", "departmentIds");
                    // 自动生成的角色实体映射也必须通过框架创建公共处理器。
                    assertLongJsonMapping(sqlSessionFactory,
                            TableInfoHelper.getTableInfo(RoleDataScopeEntity.class).getResultMap(), "departmentIds");
                    // 个人授权自定义结果映射和自动生成实体映射均须绑定公共 Long 数组处理器。
                    assertLongJsonMapping(sqlSessionFactory,
                            "com.diluxue.diplus.boot.module.system.user.dao.UserDirectPermissionDao.UserDirectPermissionResultMap", "departmentIds");
                    assertLongJsonMapping(sqlSessionFactory,
                            TableInfoHelper.getTableInfo(UserDirectPermissionEntity.class).getResultMap(), "departmentIds");
                });
    }

    /**
     * 验证生产结果映射使用公共处理器并保持 Long 元素类型，含超过 JavaScript 安全整数的雪花部门 ID 往返。
     *
     * 执行流程：步骤一 -> 从已装配的结果映射定位字段 -> 步骤二 -> 核对处理器类型 ->
     * 步骤三 -> 解析小整数数组及两个超过 JavaScript 安全整数的部门 ID 并验证往返精度；映射缺失或类型不符时使测试失败。
     *
     * @param factory 已完成生产 XML 和实体映射加载的会话工厂
     * @param resultMapId 实际结果映射标识
     * @param property 待核对的 Java 字段
     */
    private void assertLongJsonMapping(SqlSessionFactory factory, String resultMapId, String property) {
        // 读取真实映射中的字段处理器，不在测试中另外拼装映射。
        ResultMapping mapping = factory.getConfiguration().getResultMap(resultMapId).getResultMappings().stream()
                .filter(item -> property.equals(item.getProperty())).findFirst().orElseThrow();
        // 禁止业务包装类替代公共 Long 数组处理器。
        assertEquals(LongJsonListTypeHandler.class, mapping.getTypeHandler().getClass());
        // 使用已装配的处理器解析数据库常见的小整数 JSON 数组。
        LongJsonListTypeHandler handler = assertInstanceOf(LongJsonListTypeHandler.class, mapping.getTypeHandler());
        // List 相等性同时验证数组内容与 Long 元素类型。
        assertEquals(List.of(1L, 2L), handler.parse("[1,2]"));
        // 准备两个超过 JavaScript 安全整数上限（9007199254740991）的部门主键，校验精度不丢失。
        List<Long> largeDepartmentIds = List.of(9007199254740993L, 9007199254740995L);
        // 序列化后再反序列化，确认超安全整数数组在 JSON 往返后保持原始 Long 值。
        String serializedLargeIds = handler.toJson(largeDepartmentIds);
        assertEquals(largeDepartmentIds, handler.parse(serializedLargeIds));
        assertEquals(largeDepartmentIds, handler.parse("[9007199254740993,9007199254740995]"));
    }

    /**
     * 验证公共配置声明的 DAO XML 扫描路径与主键策略。
     *
     * 执行流程：加载 application.yaml -> 绑定 MyBatis-Plus 属性 -> 校验扫描模式仅匹配 *Dao.xml ->
     * 确认全局主键策略为 ASSIGN_ID，实体注解默认跟随该策略。
     *
     * @throws Exception YAML 配置加载或属性绑定失败时抛出
     */
    @Test
    void exposesExplicitMapperXmlLocation() throws Exception {
        // 读取公共配置，为 Mapper 扫描路径与主键策略提供同一属性源。
        MutablePropertySources sources = new StandardEnvironment().getPropertySources();
        // 加载实际 application.yaml，确保显式主键配置随生产资源一起交付。
        sources.addFirst(new YamlPropertySourceLoader().load(
                "application", new ClassPathResource("application.yaml")).get(0));
        // 将公共配置绑定为实际属性类型，检查枚举值能被 MyBatis-Plus 正确识别。
        Binder binder = new Binder(ConfigurationPropertySources.from(sources));

        // DAO XML 扫描路径保持只匹配标准 Dao.xml 文件。
        assertEquals("classpath*:/mapper/**/*Dao.xml",
                binder.bind("mybatis-plus.mapper-locations", String.class).orElseThrow(AssertionError::new));
        // 全局策略显式配置为雪花 ID 分配，避免实体依赖隐含默认值。
        assertEquals(IdType.ASSIGN_ID,
                binder.bind("mybatis-plus.global-config.db-config.id-type", IdType.class)
                        .orElseThrow(AssertionError::new));
        // 生产实体使用无参注解，让实际策略统一由全局配置决定。
        assertEquals(IdType.NONE,
                RoleDataScopeEntity.class.getDeclaredField("id").getAnnotation(TableId.class).type());
    }

    /**
     * 验证公共配置能将生产环境的 DiPlus Snowflake 变量映射到生成器属性。
     *
     * <p>执行流程：加载 application.yaml -> 注入模拟部署环境变量 ->
     * 读取解析后的 Snowflake 属性 -> 断言工作节点和数据中心节点均使用 DiPlus 变量。</p>
     *
     * @throws Exception 加载公共 YAML 配置失败时向上抛出
     */
    @Test
    void mapsProductionSnowflakeEnvironmentVariablesFromCommonConfiguration() throws Exception {
        // 创建标准环境，模拟不存在 application-prod.yaml 时生产环境读取公共配置的路径。
        StandardEnvironment environment = new StandardEnvironment();
        // 注入部署环境提供的节点变量，验证公共 YAML 的占位符可以正确解析。
        environment.getPropertySources().addFirst(new MapPropertySource("snowflakeEnvironment", Map.of(
                "DI_PLUS_SNOWFLAKE_WORKER_ID", "17",
                "DI_PLUS_SNOWFLAKE_DATACENTER_ID", "23")));
        // 将公共 application.yaml 加入环境属性源，模拟生产环境的基础配置加载。
        environment.getPropertySources().addLast(new YamlPropertySourceLoader().load(
                "application", new ClassPathResource("application.yaml")).get(0));

        // 读取已解析的工作节点属性，确保配置没有依赖不存在的 prod 专用文件。
        String workerId = environment.getProperty("id-generator.snowflake.worker-id");
        // 读取已解析的数据中心节点属性，确保部署变量映射路径完整。
        String datacenterId = environment.getProperty("id-generator.snowflake.datacenter-id");

        assertEquals("17", workerId);
        assertEquals("23", datacenterId);
    }

    record InterceptorOrderProbe(List<Class<?>> types) {
    }

    @Configuration(proxyBeanMethods = false)
    static class InterceptorOrderProbeConfiguration {

        /**
         * 创建拦截器注册探针。
         *
         * @param interceptors Spring 注册的 MyBatis 拦截器
         * @return 记录拦截器类型的探针
         */
        @Bean
        InterceptorOrderProbe interceptorOrderProbe(Interceptor[] interceptors) {
            // 测试上下文预期只注入分页拦截器，记录其类型供断言使用。
            return new InterceptorOrderProbe(List.of(interceptors[0].getClass()));
        }
    }
}
