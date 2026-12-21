package com.diluxue.diplus.base.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Snowflake 主键生成器节点配置。
 *
 * <p>执行流程：Spring 绑定部署配置 -> 校验工作节点和数据中心节点取值范围 ->
 * 将有效节点参数提供给主键生成器。</p>
 *
 * @author lzl
 * @since 2026/08/28
 */
@Data
@Validated
@ConfigurationProperties(prefix = SnowflakeIdGeneratorProperties.CONFIG_PREFIX)
public class SnowflakeIdGeneratorProperties {

    /**
     * Snowflake 配置前缀，统一承载工作节点与数据中心节点参数。
     */
    public static final String CONFIG_PREFIX = "id-generator.snowflake";

    /**
     * 工作节点标识，MyBatis-Plus Snowflake 算法限定为 0 至 31。
     */
    @NotNull(message = "id-generator.snowflake.worker-id 不能为空")
    @Min(value = 0L, message = "id-generator.snowflake.worker-id 不能小于 0")
    @Max(value = 31L, message = "id-generator.snowflake.worker-id 不能大于 31")
    private Long workerId;

    /**
     * 数据中心节点标识，MyBatis-Plus Snowflake 算法限定为 0 至 31。
     */
    @NotNull(message = "id-generator.snowflake.datacenter-id 不能为空")
    @Min(value = 0L, message = "id-generator.snowflake.datacenter-id 不能小于 0")
    @Max(value = 31L, message = "id-generator.snowflake.datacenter-id 不能大于 31")
    private Long datacenterId;
}
