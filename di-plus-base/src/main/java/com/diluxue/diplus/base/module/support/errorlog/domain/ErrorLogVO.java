package com.diluxue.diplus.base.module.support.errorlog.domain;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogLevelEnum;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 错误审计日志查询与导出视图对象。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Data
public class ErrorLogVO {

    /** 日志主键标识。 */
    @SerializeAsString
    private Long id;

    /** 请求关联标识。 */
    private String requestId;

    /** 操作用户主键标识。 */
    @SerializeAsString
    @JsonIgnore
    private Long userId;

    /** 只在超级管理员单条详情中赋值，表格和导出均不携带。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    private Long detailUserId;

    /** 操作用户名称快照。 */
    private String userName;

    /** 事件发生时间。 */
    private LocalDateTime occurTime;

    /** 客户端真实 IP 地址。 */
    private String ip;

    /** 业务模块名称。 */
    private String module;

    /** 接口业务操作名称。 */
    private String operation;

    /** 实际请求地址。 */
    private String url;

    /** 业务错误响应码。 */
    private String responseCode;

    /** 对外错误提示消息。 */
    private String responseMessage;

    /** HTTP 响应状态码。 */
    private Integer httpStatus;

    /** 错误分类编码，语义见 {@link ErrorLogTypeEnum}。 */
    @SchemaEnum(ErrorLogTypeEnum.class)
    private Integer errorType;

    /** 错误级别编码，语义见 {@link ErrorLogLevelEnum}。 */
    @SchemaEnum(ErrorLogLevelEnum.class)
    private Integer errorLevel;

    /** 异常类名。 */
    private String exceptionClass;

    /** 脱敏后的异常消息，仅具备堆栈权限时填充。 */
    private String exceptionMessage;

    /** 异常指纹。 */
    private String exceptionFingerprint;

    /** 受限异常堆栈，仅具备堆栈权限时填充。 */
    private String stackTrace;

    /** 安全清洗后的请求参数摘要。 */
    private String param;

    /** 请求处理耗时毫秒数。 */
    private Long durationMs;

    /** 日志入库创建时间。 */
    private LocalDateTime createTime;
}
