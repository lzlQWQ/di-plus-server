package com.diluxue.diplus.base.module.support.audit.async;

import com.diluxue.diplus.base.module.support.audit.event.AuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.AuditEventType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.Executor;

/**
 * 将审计事件路由到隔离的 Spring 托管执行器。
 *
 * <p>事件已在发布前完成不可变快照，因此消费者不读取请求线程上下文。消费者异常被隔离并记录，
 * 不会回传到业务请求。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Slf4j
@Component
public class AuditEventDispatcher implements AuditEventPublisher {

    private final Executor commonExecutor;
    private final Executor dataChangeExecutor;
    private final List<AuditEventConsumer> consumers;
    private final int maxRetries;

    /**
     * 创建事件分发器。
     *
     * @param commonExecutor 通用日志执行器
     * @param dataChangeExecutor 数据变更执行器
     * @param consumers 事件消费者
     */
    @Autowired
    public AuditEventDispatcher(@Qualifier(AuditAsyncConfiguration.COMMON_EXECUTOR) Executor commonExecutor,
                                @Qualifier(AuditAsyncConfiguration.DATA_CHANGE_EXECUTOR) Executor dataChangeExecutor,
                                List<AuditEventConsumer> consumers,
                                AuditAsyncProperties properties) {
        this.commonExecutor = commonExecutor;
        this.dataChangeExecutor = dataChangeExecutor;
        this.consumers = consumers == null ? List.of() : List.copyOf(consumers);
        this.maxRetries = properties == null ? 0 : Math.max(0, properties.getMaxRetries());
    }

    /** 供轻量单元测试使用的兼容构造器。 */
    public AuditEventDispatcher(Executor commonExecutor, Executor dataChangeExecutor, List<AuditEventConsumer> consumers) {
        this.commonExecutor = commonExecutor;
        this.dataChangeExecutor = dataChangeExecutor;
        this.consumers = consumers == null ? List.of() : List.copyOf(consumers);
        this.maxRetries = 0;
    }

    /**
     * 将事件提交到对应有界队列。
     *
     * @param event 已完成快照的审计事件
     */
    @Override
    public void publish(AuditEventCommand event) {
        if (event == null || event.context() == null) {
            return;
        }
        Executor executor = event.eventType() == AuditEventType.DATA_CHANGE ? dataChangeExecutor : commonExecutor;
        executor.execute(() -> {
            for (AuditEventConsumer consumer : consumers) {
                consumeWithRetry(consumer, event);
            }
        });
    }

    private void consumeWithRetry(AuditEventConsumer consumer, AuditEventCommand event) {
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                consumer.consume(event);
                return;
            } catch (Throwable exception) {
                if (attempt >= maxRetries) {
                    // 驱动和映射异常可能携带参数及原始 SQL，只保留类型和尝试次数。
                    log.error("审计日志投递 - 消费最终失败, eventType: {}, attempts: {}, exceptionType: {}",
                            event.eventType(), attempt + 1, exception.getClass().getName());
                } else {
                    log.warn("审计日志投递 - 消费失败准备重试, eventType: {}, attempt: {}",
                            event.eventType(), attempt + 1);
                }
            }
        }
    }
}
