package com.diluxue.diplus.base.module.support.audit.async;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 审计异步执行器配置。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Data
@ConfigurationProperties(prefix = "audit.async")
public class AuditAsyncProperties {

    /** 通用日志核心线程数。 */
    private int commonCorePoolSize = 2;
    /** 通用日志最大线程数。 */
    private int commonMaxPoolSize = 4;
    /** 通用日志有界队列容量。 */
    private int commonQueueCapacity = 1000;
    /** 数据变更日志核心线程数。 */
    private int dataChangeCorePoolSize = 1;
    /** 数据变更日志最大线程数。 */
    private int dataChangeMaxPoolSize = 2;
    /** 数据变更日志有界队列容量。 */
    private int dataChangeQueueCapacity = 500;
    /** 线程池关闭时等待在途任务的秒数。 */
    private int awaitTerminationSeconds = 10;
    /** 单条事件最大重试次数。 */
    private int maxRetries = 2;
}
