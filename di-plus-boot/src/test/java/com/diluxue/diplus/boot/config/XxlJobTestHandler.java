package com.diluxue.diplus.boot.config;

import com.xxl.job.core.handler.annotation.XxlJob;
import org.springframework.stereotype.Component;

/**
 * XXL-JOB 配置测试使用的任务处理器，仅用于验证测试域可以声明 Bean 模式任务。
 *
 * @author lzl
 * @since 2026/09/08
 */
@Component
class XxlJobTestHandler {

    /**
     * 执行测试任务。
     *
     * <p>执行流程：接收 XXL-JOB 调用 -> 不访问业务依赖 -> 正常结束测试任务。</p>
     */
    @XxlJob("xxlJobConfigurationTestHandler")
    void execute() {
        // 测试处理器无需业务副作用，仅保留空实现验证注解式任务声明。
    }
}
