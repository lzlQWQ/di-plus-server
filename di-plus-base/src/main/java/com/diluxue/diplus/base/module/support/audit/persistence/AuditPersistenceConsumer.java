package com.diluxue.diplus.base.module.support.audit.persistence;

import com.diluxue.diplus.base.module.support.audit.async.AuditEventConsumer;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.event.AuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.ErrorAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.LoginAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.OperateAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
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
public class AuditPersistenceConsumer implements AuditEventConsumer {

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
            // 将操作审计命令转换为持久化实体
            OperateLogEntity entity = toOperateEntity(command);
            // 写入请求操作日志表
            operateLogDao.insert(entity);
            return;
        }
        if (event instanceof ErrorAuditEventCommand command) {
            // 将错误审计命令转换为持久化实体
            ErrorLogEntity entity = toErrorEntity(command);
            // 写入系统错误日志表
            errorLogDao.insert(entity);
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
                .requestId(context.getRequestId())
                .traceId(context.getTraceId())
                .userId(context.getUserId())
                .userType(context.getUserType())
                .userName(context.getUserName())
                .loginName(command.loginName())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .loginIp(context.getClientIp())
                .loginIpRegion(context.getClientIpRegion())
                .ipChain(context.getIpChain())
                .clientType(clientType(context))
                .userAgent(context.getUserAgent())
                .serverInstance(context.getServerInstance())
                .loginResult(command.loginResult())
                .authType(command.authType())
                .failureCode(command.failureCode())
                .remark(command.remark())
                .build();
    }

    /**
     * 将操作审计事件命令组装为操作日志实体。
     *
     * 执行流程：提取不可变审计上下文 -> 映射操作者身份、所属商户快照、请求路由参数与响应耗时字段 -> 返回操作日志实体。
     *
     * @param command 操作审计事件命令
     * @return 待落库的操作日志实体
     */
    private OperateLogEntity toOperateEntity(OperateAuditEventCommand command) {
        // 读取事件携带的不可变审计上下文快照
        AuditContext context = command.context();
        // 构建包含商户归属快照与请求执行摘要的操作日志实体
        return OperateLogEntity.builder()
                .requestId(context.getRequestId())
                .traceId(context.getTraceId())
                .operateUserId(context.getUserId())
                .operateUserType(context.getUserType())
                .operateUserName(context.getUserName())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .ip(context.getClientIp())
                .ipRegion(context.getClientIpRegion())
                .ipChain(context.getIpChain())
                .clientType(clientType(context))
                .userAgent(context.getUserAgent())
                .serverInstance(context.getServerInstance())
                .module(command.module())
                .content(command.content())
                .url(command.url())
                .routePath(command.routePath())
                .method(command.method())
                .handler(command.handler())
                .param(command.param())
                .response(command.response())
                .responseCode(command.responseCode())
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
     * @return 待落库的错误日志实体
     */
    private ErrorLogEntity toErrorEntity(ErrorAuditEventCommand command) {
        // 读取事件携带的不可变审计上下文快照
        AuditContext context = command.context();
        // 构建包含商户归属快照与异常诊断信息的错误日志实体
        return ErrorLogEntity.builder()
                .requestId(context.getRequestId())
                .traceId(context.getTraceId())
                .userId(context.getUserId())
                .userType(context.getUserType())
                .userName(context.getUserName())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .ip(context.getClientIp())
                .ipRegion(context.getClientIpRegion())
                .ipChain(context.getIpChain())
                .clientType(clientType(context))
                .userAgent(context.getUserAgent())
                .serverInstance(context.getServerInstance())
                .module(command.module())
                .operation(command.operation())
                .url(command.url())
                .routePath(command.routePath())
                .method(command.method())
                .param(command.param())
                .responseCode(command.responseCode())
                .responseMessage(AuditContentSanitizer.auditMessage(command.responseMessage()).value())
                .httpStatus(command.httpStatus())
                .errorType(command.errorType())
                .errorLevel(command.errorLevel())
                .exceptionClass(command.exceptionClass())
                .exceptionMessage(AuditContentSanitizer.auditMessage(command.exceptionMessage()).value())
                .exceptionFingerprint(command.exceptionFingerprint())
                .stackTrace(command.stackTrace())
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
                        .before(field.getBefore())
                        .after(field.getAfter())
                        .masked(field.isMasked())
                        .build())
                .toList();
        // 封装结构化字段差异容器对象
        DataChangeLogDetail detail = DataChangeLogDetail.builder()
                .fields(fieldChanges)
                .build();
        // 构建包含商户归属快照与数据差异快照的数据变更日志实体
        return DataChangeLogEntity.builder()
                .requestId(context.getRequestId())
                .traceId(context.getTraceId())
                .operatorUserId(context.getUserId())
                .operatorUserType(context.getUserType())
                .operatorUserName(context.getUserName())
                .sourceApp(value(context))
                .occurTime(context.getOccurTime())
                .clientIp(context.getClientIp())
                .clientIpRegion(context.getClientIpRegion())
                .ipChain(context.getIpChain())
                .clientType(clientType(context))
                .userAgent(context.getUserAgent())
                .serverInstance(context.getServerInstance())
                .targetDataId(command.targetDataId())
                .businessType(command.businessType())
                .changeAction(command.changeAction())
                .sourceType(command.sourceType())
                .targetDataName(command.targetDataName())
                .operation(command.operation())
                .url(command.url())
                .routePath(command.routePath())
                .method(command.method())
                .handler(command.handler())
                .changeSummary(command.changeSummary())
                .beforeData(command.beforeData())
                .afterData(command.afterData())
                .extensionData(command.extensionData())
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
