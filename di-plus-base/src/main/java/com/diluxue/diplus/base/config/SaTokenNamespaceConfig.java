package com.diluxue.diplus.base.config;

import cn.dev33.satoken.dao.SaTokenDao;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.redis.NamespacedSaTokenDao;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * 启动时注册管理端认证实例并装饰实际 DAO。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Configuration
public class SaTokenNamespaceConfig {

    @Bean
    public static BeanPostProcessor tokenNamespaceProcessor(Environment environment) {
        StpAdminUtil.getLogic();
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String name) {
                if (bean instanceof SaTokenDao dao && !(dao instanceof NamespacedSaTokenDao)) {
                    return new NamespacedSaTokenDao(dao, RedisKeyConst.APPLICATION_NAMESPACE + ":" + environment.getRequiredProperty("spring.profiles.active") + ":");
                }
                return bean;
            }
        };
    }
}
