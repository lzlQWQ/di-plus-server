package com.diluxue.diplus.base.module.support.audit.async;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * 审计专用有界执行器配置。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Configuration
@EnableConfigurationProperties(AuditAsyncProperties.class)
public class AuditAsyncConfiguration {

    /** 通用审计执行器 Bean 名称。 */
    public static final String COMMON_EXECUTOR = "auditCommonExecutor";
    /** 数据变更审计执行器 Bean 名称。 */
    public static final String DATA_CHANGE_EXECUTOR = "auditDataChangeExecutor";

    /**
     * 创建登录、操作和错误日志执行器。
     *
     * @param properties 审计执行器配置
     * @return Spring 托管的有界执行器
     */
    @Bean(name = COMMON_EXECUTOR, destroyMethod = "shutdown")
    public ThreadPoolTaskExecutor auditCommonExecutor(AuditAsyncProperties properties) {
        return createExecutor("audit-common-", properties.getCommonCorePoolSize(), properties.getCommonMaxPoolSize(),
                properties.getCommonQueueCapacity(), properties.getAwaitTerminationSeconds());
    }

    /**
     * 创建数据变更日志执行器。
     *
     * @param properties 审计执行器配置
     * @return Spring 托管的有界执行器
     */
    @Bean(name = DATA_CHANGE_EXECUTOR, destroyMethod = "shutdown")
    public ThreadPoolTaskExecutor auditDataChangeExecutor(AuditAsyncProperties properties) {
        return createExecutor("audit-data-change-", properties.getDataChangeCorePoolSize(), properties.getDataChangeMaxPoolSize(),
                properties.getDataChangeQueueCapacity(), properties.getAwaitTerminationSeconds());
    }

    private ThreadPoolTaskExecutor createExecutor(String threadName, int corePoolSize, int maxPoolSize,
                                                   int queueCapacity, int awaitTerminationSeconds) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Math.max(1, corePoolSize));
        executor.setMaxPoolSize(Math.max(Math.max(1, corePoolSize), maxPoolSize));
        executor.setQueueCapacity(Math.max(1, queueCapacity));
        executor.setThreadNamePrefix(threadName);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(Math.max(0, awaitTerminationSeconds));
        executor.setRejectedExecutionHandler(new AuditRejectedExecutionHandler());
        executor.initialize();
        return executor;
    }
}
