package com.diluxue.diplus.boot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * XXL-JOB 执行器类型化配置。
 *
 * <p>执行流程：Spring 绑定 {@code xxl.job} 配置 -> 按管理端与执行器分组保存参数 ->
 * 由执行器配置类完成启用校验和实例初始化。</p>
 *
 * @author lzl
 * @since 2026/09/08
 */
@Data
@ConfigurationProperties(prefix = XxlJobProperties.CONFIG_PREFIX)
public class XxlJobProperties {

    /**
     * XXL-JOB 配置前缀，用于统一绑定管理端和执行器参数。
     */
    public static final String CONFIG_PREFIX = "xxl.job";

    /**
     * 调度中心连接配置。
     */
    private Admin admin = new Admin();

    /**
     * 执行器与调度中心通信使用的访问令牌。
     */
    private String accessToken = "";

    /**
     * 当前应用的执行器配置。
     */
    private Executor executor = new Executor();

    /**
     * XXL-JOB 调度中心连接参数。
     *
     * @author lzl
     * @since 2026/09/08
     */
    @Data
    public static class Admin {

        /**
         * 调度中心地址列表，多个地址使用英文逗号分隔。
         */
        private String addresses = "";

        /**
         * 调度中心请求超时时间，单位为秒。
         */
        private int timeout = 3;
    }

    /**
     * XXL-JOB 执行器运行参数。
     *
     * @author lzl
     * @since 2026/09/08
     */
    @Data
    public static class Executor {

        /**
         * 是否启用 XXL-JOB 执行器，默认关闭以避免未配置调度中心时建立外部连接。
         */
        private boolean enabled;

        /**
         * 执行器应用名称，用于调度中心识别执行器集群。
         */
        private String appName = "di-plus-boot";

        /**
         * 执行器注册地址；为空时由 XXL-JOB 根据 IP 和端口生成。
         */
        private String address = "";

        /**
         * 执行器注册 IP；为空时由 XXL-JOB 自动探测。
         */
        private String ip = "";

        /**
         * 执行器通信端口。
         */
        private int port = 9999;

        /**
         * 任务执行日志存储目录。
         */
        private String logPath = "./logs/xxl-job/jobhandler";

        /**
         * 任务执行日志保留天数，小于 XXL-JOB 生效阈值时不自动清理。
         */
        private int logRetentionDays = 30;

    }
}
