package com.diluxue.diplus.base.module.support.errorlog.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 统一接口错误日志持久化实体。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder
@TableName("error_log")
public class ErrorLogEntity extends BaseEntity {

    /** 日志主键标识。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 请求关联标识。 */
    private String requestId;

    /** 分布式追踪标识。 */
    private String traceId;

    /** 操作者用户主键标识。 */
    @SerializeAsString
    private Long userId;

    /** 操作者用户类型编码。 */
    private Integer userType;

    /** 操作者名称快照。 */
    private String userName;

    /**
     * 来源应用编码，区分管理端、用户端、开放接口、系统任务与工作人员端请求。
     *
     * @see AuditSourceAppEnum
     */
    private Integer sourceApp;

    /** 事件发生时间。 */
    private LocalDateTime occurTime;

    /** 客户端真实 IP 地址。 */
    private String ip;

    /** 客户端 IP 归属地区。 */
    private String ipRegion;

    /** 可信代理转发地址链。 */
    private String ipChain;

    /** 客户端终端类型编码。 */
    private Integer clientType;

    /** 原始 User-Agent 请求头。 */
    private String userAgent;

    /** 服务实例标识。 */
    private String serverInstance;

    /** 业务模块名称。 */
    private String module;

    /** 接口业务操作说明。 */
    private String operation;

    /** 实际请求地址。 */
    private String url;

    /** 标准化路由模板。 */
    private String routePath;

    /** HTTP 请求方法。 */
    private String method;

    /** 安全脱敏清洗后的请求参数摘要。 */
    private String param;

    /** 业务错误响应码。 */
    private String responseCode;

    /** 面向用户的脱敏错误提示消息。 */
    private String responseMessage;

    /** HTTP 响应状态码。 */
    private Integer httpStatus;

    /** 错误分类编码。 */
    private Integer errorType;

    /** 错误级别编码。 */
    private Integer errorLevel;

    /** 系统异常类名。 */
    private String exceptionClass;

    /** 脱敏清洗后的系统异常内部消息。 */
    private String exceptionMessage;

    /** 异常聚合指纹。 */
    private String exceptionFingerprint;

    /** 受限脱敏异常堆栈。 */
    private String stackTrace;

    /** 接口处理耗时毫秒数。 */
    private Long durationMs;

    /** 逻辑删除标记，0 表示有效，1 表示已删除。 */
    private Integer deleted;
}
