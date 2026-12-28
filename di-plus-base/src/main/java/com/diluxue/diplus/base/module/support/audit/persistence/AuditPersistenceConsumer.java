package com.diluxue.diplus.base.module.support.audit.persistence;

import com.diluxue.diplus.base.module.support.audit.async.AuditEventConsumer;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.event.AuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.ErrorAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.LoginAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.OperateAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogDao;
import com.diluxue.diplus.base.module.support.errorlog.domain.ErrorLogEntity;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogDao;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.operatelog.OperateLogDao;
import com.diluxue.diplus.base.module.support.operatelog.domain.OperateLogEntity;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 四类审计事件的唯一数据库持久化适配器。
 *
 * <p>消费者运行在审计专用执行器中，并为每次写入开启独立事务；异常交给分发器限次重试，
 * 不会传播到已经完成的业务请求。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Component
@RequiredArgsConstructor
public class AuditPersistenceConsumer implements AuditEventConsumer {

    /** 请求号、跟踪号和异常指纹。 */
    private static final int IDENTIFIER_LENGTH = 64;
    /** 四类日志中的操作人姓名。 */
    private static final int USER_NAME_LENGTH = 100;
    /** 登录失败原因码和响应码。 */
    private static final int CODE_LENGTH = 100;
    /** 登录账号。 */
    private static final int LOGIN_NAME_LENGTH = 200;
    /** IPv4 或 IPv6 地址。 */
    private static final int IP_LENGTH = 45;
    /** 客户端地址的地区说明。 */
    private static final int REGION_LENGTH = 255;
    /** 经过代理验证的地址链。 */
    private static final int IP_CHAIN_LENGTH = 1_000;
    /** 客户端标识。 */
    private static final int AGENT_LENGTH = 2_000;
    /** 服务实例标识。 */
    private static final int INSTANCE_LENGTH = 128;
    /** 资源名称、接口说明、路径及处理器或异常类名。 */
    private static final int LABEL_LENGTH = 500;
    /** HTTP 方法名。 */
    private static final int METHOD_LENGTH = 16;
    /** 操作说明与变更摘要的保守字符上限，按 UTF-8 编码仍能放入 TEXT。 */
    private static final int TEXT_LENGTH = 20_000;
    /** 沿用错误日志 HTTP 入口的堆栈摘要上限。 */
    private static final int STACK_LENGTH = 16_000;

    private final AuditContentSanitizer sanitizer;

    @Resource
    private LoginLogDao loginLogDao;

    @Resource
    private OperateLogDao operateLogDao;

    @Resource
    private ErrorLogDao errorLogDao;

    @Resource
    private DataChangeLogDao dataChangeLogDao;

    /**
     * 在独立新事务中持久化单条类型化审计事件。
     *
     * 执行流程：按具体事件命令类型分支匹配 -> 登录事件转换并写入登录日志表 -> 操作事件转换并写入操作日志表 ->
     * 错误事件转换并写入错误日志表 -> 数据变更事件转换并写入数据变更日志表；未知命令类型直接忽略。
     *
     * @param event 待持久化的类型化审计事件命令
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void consume(AuditEventCommand event) {
        if (event instanceof LoginAuditEventCommand command) {
            // 将登录审计命令转换为持久化实体
            LoginLogEntity entity = toLoginEntity(command);
            // 写入登录审计日志表
            loginLogDao.insert(entity);
            return;
        }
        if (event instanceof OperateAuditEventCommand command) {
            // 单次事件的参数片段在同一事务内写入，失败时整体回滚并重试。
            for (String part : sanitizer.parameterParts(command.param())) {
                // 每片构建独立实体，由主键填充器分配新键，保持同一请求标识。
                operateLogDao.insert(toOperateEntity(command, part));
            }
            return;
        }
        if (event instanceof ErrorAuditEventCommand command) {
            // 单次事件的参数片段在同一事务内写入，失败时整体回滚并重试。
            for (String part : sanitizer.parameterParts(command.param())) {
                // 每片构建独立实体，由主键填充器分配新键，保持同一请求标识。
                errorLogDao.insert(toErrorEntity(command, part));
            }
            return;
        }
        if (event instanceof DataChangeAuditEventCommand command) {
            // 将数据变更审计命令转换为持久化实体
            DataChangeLogEntity entity = toDataChangeEntity(command);
            // 写入数据变更审计日志表
            dataChangeLogDao.insert(entity);
        }
    }

    /**
     * 将登录审计事件命令组装为登录日志实体。
     *
     * 执行流程：提取不可变审计上下文 -> 映射操作者身份、所属商户快照、来源终端与认证结果字段 -> 返回登录日志实体。
     *
     * @param command 登录审计事件命令
     * @return 待落库的登录日志实体
     */
    private LoginLogEntity toLoginEntity(LoginAuditEventCommand command) {
        // 读取事件携带的不可变审计上下文快照
        AuditContext context = command.context();
        // 构建包含商户归属快照与认证结果的登录日志实体
        return LoginLogEntity.builder()
                .requestId(sanitizer.sanitizeException(context.getRequestId(), IDENTIFIER_LENGTH).value())
                .traceId(sanitizer.sanitizeException(context.getTraceId(), IDENTIFIER_LENGTH).value())
                .userId(context.getUserId())
                .userType(context.getUserType())
                .userName(sanitizer.sanitizeException(context.getUserName(), USER_NAME_LENGTH).value())
                .loginName(sanitizer.sanitizeException(command.loginName(), LOGIN_NAME_LENGTH).value())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .loginIp(sanitizer.sanitizeException(context.getClientIp(), IP_LENGTH).value())
                .loginIpRegion(sanitizer.sanitizeException(context.getClientIpRegion(), REGION_LENGTH).value())
                .ipChain(sanitizer.sanitizeException(context.getIpChain(), IP_CHAIN_LENGTH).value())
                .clientType(clientType(context))
                .userAgent(sanitizer.sanitizeException(context.getUserAgent(), AGENT_LENGTH).value())
                .serverInstance(sanitizer.sanitizeException(context.getServerInstance(), INSTANCE_LENGTH).value())
                .loginResult(command.loginResult())
                .authType(command.authType())
                .failureCode(sanitizer.sanitizeException(command.failureCode(), CODE_LENGTH).value())
                .remark(AuditContentSanitizer.auditMessage(command.remark()).value())
                .build();
    }

    /**
     * 将操作审计事件命令组装为操作日志实体。
     *
     * 执行流程：提取不可变审计上下文 -> 映射操作者身份、所属商户快照、请求路由参数与响应耗时字段 -> 返回操作日志实体。
     *
     * @param command 操作审计事件命令
     * @param part 本记录对应的完整 JSON 参数或分片
     * @return 待落库的操作日志实体
     */
    private OperateLogEntity toOperateEntity(OperateAuditEventCommand command, String part) {
        // 读取事件携带的不可变审计上下文快照
        AuditContext context = command.context();
        // 构建包含商户归属快照与请求执行摘要的操作日志实体
        return OperateLogEntity.builder()
                .requestId(sanitizer.sanitizeException(context.getRequestId(), IDENTIFIER_LENGTH).value())
                .traceId(sanitizer.sanitizeException(context.getTraceId(), IDENTIFIER_LENGTH).value())
                .operateUserId(context.getUserId())
                .operateUserType(context.getUserType())
                .operateUserName(sanitizer.sanitizeException(context.getUserName(), USER_NAME_LENGTH).value())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .ip(sanitizer.sanitizeException(context.getClientIp(), IP_LENGTH).value())
                .ipRegion(sanitizer.sanitizeException(context.getClientIpRegion(), REGION_LENGTH).value())
                .ipChain(sanitizer.sanitizeException(context.getIpChain(), IP_CHAIN_LENGTH).value())
                .clientType(clientType(context))
                .userAgent(sanitizer.sanitizeException(context.getUserAgent(), AGENT_LENGTH).value())
                .serverInstance(sanitizer.sanitizeException(context.getServerInstance(), INSTANCE_LENGTH).value())
                .module(sanitizer.sanitizeException(command.module(), LABEL_LENGTH).value())
                .content(sanitizer.sanitizeException(command.content(), TEXT_LENGTH).value())
                .url(sanitizer.sanitizeException(command.url(), LABEL_LENGTH).value())
                .routePath(sanitizer.sanitizeException(command.routePath(), LABEL_LENGTH).value())
                .method(sanitizer.sanitizeException(command.method(), METHOD_LENGTH).value())
                .handler(sanitizer.sanitizeException(command.handler(), LABEL_LENGTH).value())
                .param(part)
                .response(sanitizer.storedJson(command.response(), AuditSanitizationMode.DEFAULT))
                .responseCode(sanitizer.sanitizeException(command.responseCode(), CODE_LENGTH).value())
                .httpStatus(command.httpStatus())
                .successFlag(command.successFlag())
                .failReason(AuditContentSanitizer.auditMessage(command.failReason()).value())
                .durationMs(command.durationMs())
                .build();
    }

    /**
     * 将错误审计事件命令组装为错误日志实体。
     *
     * 执行流程：提取不可变审计上下文 -> 映射操作者身份、所属商户快照、错误分级及脱敏堆栈字段 -> 返回错误日志实体。
     *
     * @param command 错误审计事件命令
     * @param part 本记录对应的完整 JSON 参数或分片
     * @return 待落库的错误日志实体
     */
    private ErrorLogEntity toErrorEntity(ErrorAuditEventCommand command, String part) {
        // 读取事件携带的不可变审计上下文快照
        AuditContext context = command.context();
        // 构建包含商户归属快照与异常诊断信息的错误日志实体
        return ErrorLogEntity.builder()
                .requestId(sanitizer.sanitizeException(context.getRequestId(), IDENTIFIER_LENGTH).value())
                .traceId(sanitizer.sanitizeException(context.getTraceId(), IDENTIFIER_LENGTH).value())
                .userId(context.getUserId())
                .userType(context.getUserType())
                .userName(sanitizer.sanitizeException(context.getUserName(), USER_NAME_LENGTH).value())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .ip(sanitizer.sanitizeException(context.getClientIp(), IP_LENGTH).value())
                .ipRegion(sanitizer.sanitizeException(context.getClientIpRegion(), REGION_LENGTH).value())
                .ipChain(sanitizer.sanitizeException(context.getIpChain(), IP_CHAIN_LENGTH).value())
                .clientType(clientType(context))
                .userAgent(sanitizer.sanitizeException(context.getUserAgent(), AGENT_LENGTH).value())
                .serverInstance(sanitizer.sanitizeException(context.getServerInstance(), INSTANCE_LENGTH).value())
                .module(sanitizer.sanitizeException(command.module(), LABEL_LENGTH).value())
                .operation(sanitizer.sanitizeException(command.operation(), LABEL_LENGTH).value())
                .url(sanitizer.sanitizeException(command.url(), LABEL_LENGTH).value())
                .routePath(sanitizer.sanitizeException(command.routePath(), LABEL_LENGTH).value())
                .method(sanitizer.sanitizeException(command.method(), METHOD_LENGTH).value())
                .param(part)
                .responseCode(sanitizer.sanitizeException(command.responseCode(), CODE_LENGTH).value())
                .responseMessage(AuditContentSanitizer.auditMessage(command.responseMessage()).value())
                .httpStatus(command.httpStatus())
                .errorType(command.errorType())
                .errorLevel(command.errorLevel())
                .exceptionClass(sanitizer.sanitizeException(command.exceptionClass(), LABEL_LENGTH).value())
                .exceptionMessage(AuditContentSanitizer.auditMessage(command.exceptionMessage()).value())
                .exceptionFingerprint(sanitizer.sanitizeException(command.exceptionFingerprint(), IDENTIFIER_LENGTH).value())
                .stackTrace(sanitizer.sanitizeException(command.stackTrace(), STACK_LENGTH).value())
                .durationMs(command.durationMs())
                .build();
    }

    /**
     * 将数据变更审计事件命令组装为数据变更日志实体。
     *
     * 执行流程：提取不可变审计上下文 -> 将字段级变更项列表复制为结构化差异明细 ->
     * 映射操作者身份、所属商户快照、业务目标及前后快照字段 -> 返回数据变更日志实体。
     *
     * @param command 数据变更审计事件命令
     * @return 待落库的数据变更日志实体
     */
    private DataChangeLogEntity toDataChangeEntity(DataChangeAuditEventCommand command) {
        // 读取事件携带的不可变审计上下文快照
        AuditContext context = command.context();
        // 将事件中的字段级变更明细转换为持久化 JSON 值对象列表
        List<DataChangeLogFieldChange> fieldChanges = command.fields().stream()
                .map(field -> DataChangeLogFieldChange.builder()
                        .field(field.getField())
                        .label(field.getLabel())
                        .before(sanitizer.auditDifference(field.getField(), field.getBefore()))
                        .after(sanitizer.auditDifference(field.getField(), field.getAfter()))
                        .masked(field.isMasked())
                        .build())
                .toList();
        // 封装结构化字段差异容器对象
        DataChangeLogDetail detail = DataChangeLogDetail.builder()
                .fields(fieldChanges)
                .build();
        // 构建包含商户归属快照与数据差异快照的数据变更日志实体
        return DataChangeLogEntity.builder()
                .requestId(sanitizer.sanitizeException(context.getRequestId(), IDENTIFIER_LENGTH).value())
                .traceId(sanitizer.sanitizeException(context.getTraceId(), IDENTIFIER_LENGTH).value())
                .operatorUserId(context.getUserId())
                .operatorUserType(context.getUserType())
                .operatorUserName(sanitizer.sanitizeException(context.getUserName(), USER_NAME_LENGTH).value())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .clientIp(sanitizer.sanitizeException(context.getClientIp(), IP_LENGTH).value())
                .clientIpRegion(sanitizer.sanitizeException(context.getClientIpRegion(), REGION_LENGTH).value())
                .ipChain(sanitizer.sanitizeException(context.getIpChain(), IP_CHAIN_LENGTH).value())
                .clientType(clientType(context))
                .userAgent(sanitizer.sanitizeException(context.getUserAgent(), AGENT_LENGTH).value())
                .serverInstance(sanitizer.sanitizeException(context.getServerInstance(), INSTANCE_LENGTH).value())
                .targetDataId(command.targetDataId())
                .businessType(command.businessType())
                .changeAction(command.changeAction())
                .sourceType(command.sourceType())
                .targetDataName(sanitizer.sanitizeException(command.targetDataName(), LABEL_LENGTH).value())
                .operation(sanitizer.sanitizeException(command.operation(), LABEL_LENGTH).value())
                .url(sanitizer.sanitizeException(command.url(), LABEL_LENGTH).value())
                .routePath(sanitizer.sanitizeException(command.routePath(), LABEL_LENGTH).value())
                .method(sanitizer.sanitizeException(command.method(), METHOD_LENGTH).value())
                .handler(sanitizer.sanitizeException(command.handler(), LABEL_LENGTH).value())
                .changeSummary(sanitizer.sanitizeException(command.changeSummary(), TEXT_LENGTH).value())
                .beforeData(sanitizer.storedJson(command.beforeData(), AuditSanitizationMode.DATA_CHANGE))
                .afterData(sanitizer.storedJson(command.afterData(), AuditSanitizationMode.DATA_CHANGE))
                .extensionData(sanitizer.storedJson(command.extensionData(), AuditSanitizationMode.DATA_CHANGE))
                .changeDetail(detail)
                .build();
    }

    /**
     * 提取审计上下文中来源应用枚举的持久化整数编码。
     *
     * 执行流程：判断来源应用枚举是否为空 -> 为空返回 null，非空返回对应持久化值。
     *
     * @param context 不可变审计上下文
     * @return 来源应用编码；未设置时返回 {@code null}
     */
    private Integer value(AuditContext context) {
        // 读取来源应用枚举并在非空时提取持久化编码
        return context.getSourceApp() == null ? null : context.getSourceApp().getValue();
    }

    /**
     * 提取审计上下文中客户端类型枚举的持久化整数编码。
     *
     * 执行流程：判断客户端类型枚举是否为空 -> 为空返回 null，非空返回对应持久化值。
     *
     * @param context 不可变审计上下文
     * @return 客户端类型编码；未设置时返回 {@code null}
     */
    private Integer clientType(AuditContext context) {
        // 读取客户端类型枚举并在非空时提取持久化编码
        return context.getClientType() == null ? null : context.getClientType().getValue();
    }
}
