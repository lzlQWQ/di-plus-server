package com.diluxue.diplus.base.module.support.loginlog.domain;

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
 * 登录审计日志持久化实体。
 *
 * @author lzl
 * @date 2026-08-19
 */
@TableName("login_log")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder
public class LoginLogEntity extends BaseEntity {

    /** 日志主键标识。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 请求关联标识。 */
    private String requestId;

    /** 分布式追踪标识。 */
    private String traceId;

    /** 登录用户主键标识；未知账号登录失败时为空。 */
    @SerializeAsString
    private Long userId;

    /** 登录用户类型编码。 */
    private Integer userType;

    /** 登录用户名称快照。 */
    private String userName;

    /** 用户尝试提交的登录账号，未知账号登录失败时仍保留脱敏值。 */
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
    private String loginIp;

    /** 客户端登录 IP 归属地区。 */
    private String loginIpRegion;

    /** 可信代理解析后的转发地址链。 */
    private String ipChain;

    /** 客户端终端类型编码。 */
    private Integer clientType;

    /** 服务实例标识。 */
    private String serverInstance;

    /** 原始 User-Agent 请求头。 */
    private String userAgent;

    /** 登录事件附加备注信息。 */
    private String remark;

    /** 登录设备标识描述。 */
    private String loginDevice;

    /** 登录结果编码（成功、失败、退出、强制下线）。 */
    private Integer loginResult;

    /** 认证方式编码。 */
    private Integer authType;

    /** 登录失败时的业务错误码。 */
    private String failureCode;

    /** 逻辑删除标记，0 表示有效，1 表示已删除。 */
    private Integer deleted;
}
