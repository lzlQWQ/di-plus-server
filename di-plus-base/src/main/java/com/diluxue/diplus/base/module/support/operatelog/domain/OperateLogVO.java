package com.diluxue.diplus.base.module.support.operatelog.domain;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请求操作审计日志查询与导出视图对象。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class OperateLogVO {

    /** 日志主键标识。 */
    @Schema(description = "主键")
    @SerializeAsString
    private Long id;

    /** 操作人用户主键标识。 */
    @Schema(description = "用户id")
    @SerializeAsString
    @JsonIgnore
    private Long operateUserId;

    /** 只在超级管理员单条详情中赋值，表格和导出均不携带。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    private Long detailUserId;

    /** 请求关联标识。 */
    @Schema(description = "请求关联标识")
    private String requestId;

    /**
     * 来源应用编码，区分管理端、用户端、开放接口、系统任务与工作人员端请求。
     *
     * @see AuditSourceAppEnum
     */
    @Schema(description = "来源应用")
    private Integer sourceApp;

    /** 事件发生时间。 */
    @Schema(description = "发生时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime occurTime;

    /** 操作人用户类型编码，语义见 {@link UserTypeEnum}。 */
    @SchemaEnum(value = UserTypeEnum.class, desc = "用户类型")
    private Integer operateUserType;

    /** 操作人用户名称快照。 */
    @Schema(description = "用户名称")
    private String operateUserName;

    /** 业务模块名称。 */
    @Schema(description = "操作模块")
    private String module;

    /** 业务操作内容说明。 */
    @Schema(description = "操作内容")
    private String content;

    /** 实际请求路径。 */
    @Schema(description = "请求路径")
    private String url;

    /** HTTP 请求方法。 */
    @Schema(description = "请求方法")
    private String method;

    /** 脱敏清洗后的请求参数摘要。 */
    @Schema(description = "请求参数")
    private String param;

    /** 脱敏清洗后的返回值摘要。 */
    @Schema(description = "返回值")
    private String response;

    /** 客户端真实 IP 地址。 */
    @Schema(description = "客户ip")
    private String ip;

    /** 客户端 IP 归属地区。 */
    @Schema(description = "客户ip地区")
    private String ipRegion;

    /** 原始 User-Agent 请求头。 */
    @Schema(description = "user-agent")
    private String userAgent;

    /** 请求结果标记（false 失败，true 成功）。 */
    @Schema(description = "请求结果 0失败 1成功")
    private Boolean successFlag;

    /** 失败原因摘要。 */
    @Schema(description = "失败原因")
    private String failReason;

    /** HTTP 响应状态码。 */
    @Schema(description = "HTTP状态码")
    private Integer httpStatus;

    /** 请求耗时毫秒数。 */
    @Schema(description = "请求耗时毫秒")
    private Long durationMs;

    /** 记录更新时间。 */
    @Schema(description = "更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    /** 记录入库创建时间。 */
    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
