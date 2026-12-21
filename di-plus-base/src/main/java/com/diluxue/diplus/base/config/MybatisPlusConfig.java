package com.diluxue.diplus.base.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * MyBatis-Plus 核心插件与事务基础设施配置。
 *
 * @author lzl
 * @date 2026-08-19
 */
@EnableTransactionManagement
@Configuration
@EnableConfigurationProperties(SnowflakeIdGeneratorProperties.class)
public class MybatisPlusConfig {

    /**
     * 注册 MyBatis-Plus 统一拦截器链，包含乐观锁与分页内部拦截器。
     *
     * <p>执行流程：步骤一 -> 创建 MyBatis-Plus 拦截器容器 ->
     * 步骤二 -> 先注册乐观锁内部拦截器以支持 {@code @Version} 自动校验与递增 ->
     * 步骤三 -> 再注册 MySQL 分页内部拦截器 -> 步骤四 -> 返回装配完成的拦截器实例。</p>
     *
     * @return 已注册乐观锁与分页内部拦截器的 MyBatis-Plus 拦截器
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public MybatisPlusInterceptor paginationInterceptor() {
        // 创建 MyBatis-Plus 统一拦截器容器，按官方推荐顺序挂载内部拦截器
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 先注册乐观锁拦截器，仅对标注 @Version 且传入非空版本号实体的框架更新生效
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        // 再注册 MySQL 分页拦截器，置于链尾以避免影响前置拦截器的 SQL 改写
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }

}
