package com.diluxue.diplus.boot.config;

import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * XXL-JOB 执行器 Spring 配置。
 *
 * <p>执行流程：绑定执行器配置 -> 仅在显式启用时校验必要连接参数 ->
 * 创建并配置 XXL-JOB Spring 执行器。</p>
 *
 * @author lzl
 * @since 2026/09/08
 */
@Slf4j
@Configuration
@EnableConfigurationProperties(XxlJobProperties.class)
public class XxlJobConfiguration {

    /**
     * 创建 XXL-JOB Spring 执行器。
     *
     * <p>执行流程：校验调度中心地址和访问令牌 -> 创建执行器 ->
     * 写入管理端及执行器参数 -> 返回由 Spring 管理生命周期的执行器。</p>
     *
     * @param properties XXL-JOB 类型化配置
     * @return 已完成必要参数初始化的 Spring 执行器
     * @throws IllegalStateException 显式启用但调度中心地址或访问令牌为空时抛出
     */
    @Bean(destroyMethod = "destroy")
    @ConditionalOnProperty(prefix = "xxl.job.executor", name = "enabled", havingValue = "true")
    public XxlJobSpringExecutor xxlJobExecutor(XxlJobProperties properties) {
        // 在创建外部连接组件前校验必要参数，使错误配置在应用启动阶段立即暴露。
        validateRequiredProperties(properties);

        // 创建 Spring 执行器实例，后续由容器负责初始化、任务扫描与关闭。
        XxlJobSpringExecutor executor = new XxlJobSpringExecutor();
        // 写入调度中心连接参数，供执行器注册、回调和心跳请求使用。
        executor.setAdminAddresses(properties.getAdmin().getAddresses());
        executor.setTimeout(properties.getAdmin().getTimeout());
        // 写入执行器身份、网络和安全参数，供调度中心发现并安全调用当前实例。
        executor.setEnabled(properties.getExecutor().isEnabled());
        executor.setAppname(properties.getExecutor().getAppName());
        executor.setAccessToken(properties.getAccessToken());
        executor.setAddress(properties.getExecutor().getAddress());
        executor.setIp(properties.getExecutor().getIp());
        executor.setPort(properties.getExecutor().getPort());
        // 写入日志参数，限定任务运行时的本地存储和清理行为。
        executor.setLogPath(properties.getExecutor().getLogPath());
        executor.setLogRetentionDays(properties.getExecutor().getLogRetentionDays());

        log.info("XXL-JOB执行器配置 - 配置校验完成，等待执行器生命周期启动, appName: {}",
                properties.getExecutor().getAppName());
        return executor;
    }

    /**
     * 校验启用执行器所需的敏感连接参数。
     *
     * <p>执行流程：校验调度中心地址 -> 地址为空时记录错误并抛出异常；
     * 地址有效时校验访问令牌 -> 令牌为空时记录错误并抛出异常 -> 全部有效时正常返回。</p>
     *
     * @param properties XXL-JOB 类型化配置
     * @throws IllegalStateException 调度中心地址或访问令牌为空时抛出
     */
    private void validateRequiredProperties(XxlJobProperties properties) {
        // 校验调度中心地址，避免执行器启用后无法完成注册和回调。
        if (!StringUtils.hasText(properties.getAdmin().getAddresses())) {
            // 构造启动失败异常，并使用非敏感的执行器名称辅助定位错误配置。
            IllegalStateException exception = new IllegalStateException(
                    "启用 XXL-JOB 时 xxl.job.admin.addresses 不能为空");
            log.error("XXL-JOB执行器配置 - 调度中心地址校验失败, appname: {}",
                    properties.getExecutor().getAppName(), exception);
            throw exception;
        }

        // 校验执行器应用名称，避免端口启动后因无法注册而形成仅本地监听的假在线状态。
        if (!StringUtils.hasText(properties.getExecutor().getAppName())) {
            // 构造启动失败异常，只暴露无敏感信息的配置键。
            IllegalStateException exception = new IllegalStateException(
                    "启用 XXL-JOB 时 xxl.job.executor.app-name 不能为空");
            log.error("XXL-JOB执行器配置 - 执行器应用名称校验失败", exception);
            throw exception;
        }

        // 仅判断访问令牌是否为空，禁止在日志或异常中输出令牌内容。
        if (!StringUtils.hasText(properties.getAccessToken())) {
            // 构造启动失败异常，并使用非敏感的执行器名称辅助定位错误配置。
            IllegalStateException exception = new IllegalStateException(
                    "启用 XXL-JOB 时 xxl.job.access-token 不能为空");
            log.error("XXL-JOB执行器配置 - 访问令牌校验失败, appname: {}",
                    properties.getExecutor().getAppName(), exception);
            throw exception;
        }
    }
}
