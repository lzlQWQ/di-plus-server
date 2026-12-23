package com.diluxue.diplus.base.module.support.loginlog.domain;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogResultEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录审计日志查询与导出视图对象。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class LoginLogVO {

    /** 日志主键标识。 */
    @SerializeAsString
    private Long id;

    /** 请求关联标识。 */
    private String requestId;

    /** 分布式追踪标识。 */
    private String traceId;

    /** 登录用户主键标识。 */
    @Schema(description = "用户id")
    @SerializeAsString
    @JsonIgnore
    private Long userId;

    /** 只在超级管理员单条详情中赋值，表格和导出均不携带。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @SerializeAsString
    private Long detailUserId;

    /** 登录用户类型编码，语义见 {@link UserTypeEnum}。 */
    @SchemaEnum(value = UserTypeEnum.class, desc = "用户类型")
    private Integer userType;

    /** 登录用户名称快照。 */
    @Schema(description = "用户名")
    private String userName;

    /** 尝试登录的账号名称。 */
    private String loginName;

    /**
     * 来源应用编码，区分管理端、用户端、开放接口、系统任务与工作人员端请求。
     *
     * @see AuditSourceAppEnum
     */
    private Integer sourceApp;

    /** 事件发生时间。 */
    private LocalDateTime occurTime;

    /** 客户端登录 IP 地址。 */
    @Schema(description = "登录ip")
    private String loginIp;

    /** 客户端登录 IP 归属地区。 */
    @Schema(description = "登录ip地区")
    private String loginIpRegion;

    /** 可信代理转发地址链。 */
    private String ipChain;

    /** 客户端终端类型编码。 */
    private Integer clientType;

    /** 服务实例标识。 */
    private String serverInstance;

    /** 原始 User-Agent 请求头。 */
    @Schema(description = "user-agent")
    private String userAgent;

    /** 登录备注说明。 */
    @Schema(description = "remark")
    private String remark;

    /** 登录结果编码，语义见 {@link LoginLogResultEnum}。 */
    @SchemaEnum(LoginLogResultEnum.class)
    private Integer loginResult;

    /** 认证方式编码。 */
    private Integer authType;

    /** 登录失败错误码。 */
    private String failureCode;

    /** 登录设备标识描述。 */
    private String loginDevice;

    /** 日志入库创建时间。 */
    private LocalDateTime createTime;
}
