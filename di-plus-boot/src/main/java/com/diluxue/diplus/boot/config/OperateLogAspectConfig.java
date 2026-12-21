package com.diluxue.diplus.boot.config;

import com.diluxue.diplus.base.module.support.operatelog.core.OperateLogAspect;
import com.diluxue.diplus.base.module.support.operatelog.core.OperateLogConfig;
import org.springframework.context.annotation.Configuration;

/**
 * 操作日志切面 配置
 *
 * @author lzl
 * @date 2026-08-19
 */
@Configuration
public class OperateLogAspectConfig extends OperateLogAspect{

    /**
     * 配置信息
     */
    @Override
    public OperateLogConfig getOperateLogConfig() {
        return OperateLogConfig.builder().corePoolSize(1).queueCapacity(10000).build();
    }


}