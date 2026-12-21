package com.diluxue.diplus.base.module.support.operatelog.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * 请求操作审计日志持久化实体。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@TableName("operate_log")
public class OperateLogEntity extends BaseEntity {

    /** 日志主键标识。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 请求关联标识。 */
    private String requestId;

    /** 分布式追踪标识。 */
    private String traceId;

    /** 操作人用户主键标识。 */
    @SerializeAsString
    private Long operateUserId;

    /** 操作人用户类型编码。 */
    private Integer operateUserType;

    /** 操作人用户名称快照。 */
    private String operateUserName;

    /**
     * 来源应用编码，区分管理端、用户端、开放接口、系统任务与工作人员端请求。
     *
     * @see AuditSourceAppEnum
     */
    private Integer sourceApp;

    /** 事件发生时间。 */
    private LocalDateTime occurTime;

    /** 业务模块名称。 */
    private String module;

    /** 业务操作内容说明。 */
    private String content;

    /** 实际请求地址。 */
    private String url;

    /** 标准化路由模板。 */
    private String routePath;

    /** HTTP 请求方法。 */
    private String method;

    /** 控制器处理器签名。 */
    private String handler;

    /** 脱敏清洗后的请求参数摘要。 */
    private String param;

    /** 脱敏清洗后的响应摘要。 */
    private String response;

    /** 客户端真实 IP 地址。 */
    private String ip;

    /** 客户端 IP 归属地区。 */
    private String ipRegion;

    /** 可信代理解析后的转发地址链。 */
    private String ipChain;

    /** 客户端终端类型编码。 */
    private Integer clientType;

    /** 服务实例标识。 */
    private String serverInstance;

    /** 原始 User-Agent 请求头。 */
    private String userAgent;

    /** 请求执行结果标记（true 成功，false 失败）。 */
    private Boolean successFlag;

    /** 请求失败原因摘要。 */
    private String failReason;

    /** 业务响应状态码。 */
    private String responseCode;

    /** HTTP 响应状态码。 */
    private Integer httpStatus;

    /** 请求处理耗时毫秒数。 */
    private Long durationMs;

    /** 逻辑删除标记，0 表示有效，1 表示已删除。 */
    private Integer deleted;
}
