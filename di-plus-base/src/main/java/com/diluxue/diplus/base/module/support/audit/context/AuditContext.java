package com.diluxue.diplus.base.module.support.audit.context;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * 跨日志共享的不可变审计上下文快照。
 *
 * <p>上下文必须在线程切换前创建完成，异步消费者只读取本对象，不访问 Servlet、Sa-Token
 * 或业务实体等请求线程状态。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Value
@Builder
public class AuditContext {

    /** 当前请求或系统事件的关联标识。 */
    String requestId;
    /** 分布式追踪标识，未接入追踪系统时允许为空。 */
    String traceId;
    /** 操作者用户标识，匿名和未知账号允许为空。 */
    Long userId;
    /** 操作者类型的持久化值。 */
    Integer userType;
    /** 操作者名称快照。 */
    String userName;
    /** 来源应用。 */
    AuditSourceAppEnum sourceApp;
    /** 事件实际发生时间，不使用异步落库时间替代。 */
    LocalDateTime occurTime;
    /** 可信代理解析后的客户端 IP。 */
    String clientIp;
    /** 客户端 IP 地区。 */
    String clientIpRegion;
    /** 经校验的代理地址链。 */
    String ipChain;
    /** 客户端类型。 */
    AuditClientTypeEnum clientType;
    /** 原始 User-Agent。 */
    String userAgent;
    /** 服务实例标识。 */
    String serverInstance;
}
