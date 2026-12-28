package com.diluxue.diplus.base.handler;

import cn.dev33.satoken.exception.NotPermissionException;
import jakarta.annotation.Resource;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 全局异常拦截
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    /** 参数校验文案之间的协议分隔符，与管理端错误消息解析约定保持一致。 */
    private static final String VALIDATION_MESSAGE_SEPARATOR = "|#|";

    /** MySQL 未取得行锁时返回的锁等待超时错误号。 */
    private static final int MYSQL_LOCK_WAIT_TIMEOUT = 1205;

    /** MySQL 为解除死锁而中止事务时返回的错误号。 */
    private static final int MYSQL_DEADLOCK = 1213;

    @Resource
    private SystemEnvironment systemEnvironment;

    /**
     * json 格式错误 缺少请求体
     */
    @ResponseBody
    @ExceptionHandler({HttpMessageNotReadableException.class})
    public ResponseDTO<?> jsonFormatExceptionHandler(Exception e) {
        // 将请求体解析失败标记为参数错误，交由统一 HTTP Filter 生成唯一错误审计事件。
        AuditErrorMarker.markCurrent(AuditErrorMarker.PARAM_VALIDATION, AuditErrorMarker.WARN);
        if (!systemEnvironment.isProd()) {
            log.error("全局JSON格式错误异常,URL:{}", getCurrentRequestUrl(), e);
        }
        return ResponseDTO.error(UserErrorCode.PARAM_ERROR, "参数JSON格式错误");
    }

    /**
     * 处理请求参数类型转换与 Bean Validation 校验失败。
     *
     * 执行流程：标记参数校验审计类型 -> BindException 分支提取逐项校验文案 ->
     * 使用协议分隔符聚合全部文案 -> 非绑定异常返回原有参数错误响应。
     *
     * @param e 参数绑定或类型转换异常
     * @return 每条校验文案以协议分隔符连接的参数错误响应
     */
    @ResponseBody
    @ExceptionHandler({TypeMismatchException.class, BindException.class})
    public ResponseDTO<?> paramExceptionHandler(Exception e) {
        // 将类型转换和校验失败标记为参数错误，避免仅依赖最终 HTTP 状态判断分类。
        AuditErrorMarker.markCurrent(AuditErrorMarker.PARAM_VALIDATION, AuditErrorMarker.WARN);
        if (e instanceof BindException bindException) {
            // 读取 Spring 参数绑定结果中的全部字段错误，作为统一校验消息的来源。
            List<FieldError> fieldErrors = bindException.getFieldErrors();

            // 提取校验注解提供的用户可读文案，保持 Spring 返回的顺序和重复项。
            List<String> validationMessages = fieldErrors.stream().map(FieldError::getDefaultMessage).collect(Collectors.toList());

            // 使用专用协议分隔符连接文案，避免服务端把展示换行逻辑写入响应内容。
            String validationMessage = String.join(VALIDATION_MESSAGE_SEPARATOR, validationMessages);

            // 使用项目统一参数错误响应返回拼接后的校验消息。
            return ResponseDTO.error(UserErrorCode.PARAM_ERROR, validationMessage);
        }

        // 类型转换异常继续返回原有参数错误响应，不附加无法可靠提取的校验列表。
        return ResponseDTO.error(UserErrorCode.PARAM_ERROR);
    }

    /**
     * 处理 Spring 方法参数校验异常与 Bean Validation 约束违反异常。
     *
     * <p>执行流程：步骤一 -> 标记参数校验错误审计类型 -> 步骤二 -> 提取全部校验错误文案并按协议分隔符拼接 ->
     * 步骤三 -> 返回统一 PARAM_ERROR 参数错误响应。</p>
     *
     * @param e 方法参数校验异常或约束违反异常
     * @return 参数错误响应对象
     */
    @ResponseBody
    @ExceptionHandler({HandlerMethodValidationException.class, ConstraintViolationException.class})
    public ResponseDTO<?> methodValidationExceptionHandler(Exception e) {
        // 标记参数校验错误类型与告警级别，由统一 HTTP 审计链记录错误日志
        AuditErrorMarker.markCurrent(AuditErrorMarker.PARAM_VALIDATION, AuditErrorMarker.WARN);
        // 收集待拼接的校验失败文案列表
        List<String> validationMessages;
        if (e instanceof HandlerMethodValidationException methodValidationException) {
            // 读取 Spring 6 方法校验结果中的全部错误消息并过滤空文案
            validationMessages = methodValidationException.getAllErrors().stream()
                    .map(MessageSourceResolvable::getDefaultMessage)
                    .filter(msg -> msg != null && !msg.isBlank())
                    .collect(Collectors.toList());
        } else if (e instanceof ConstraintViolationException constraintViolationException) {
            // 读取约束违反集合中的错误提示并过滤空文案
            validationMessages = constraintViolationException.getConstraintViolations().stream()
                    .map(ConstraintViolation::getMessage)
                    .filter(msg -> msg != null && !msg.isBlank())
                    .collect(Collectors.toList());
        } else {
            validationMessages = List.of();
        }
        if (validationMessages.isEmpty()) {
            // 无具体消息时返回默认参数错误提示
            return ResponseDTO.error(UserErrorCode.PARAM_ERROR);
        }
        // 使用全局统一分隔符拼接参数校验消息返回前端
        return ResponseDTO.error(UserErrorCode.PARAM_ERROR, String.join(VALIDATION_MESSAGE_SEPARATOR, validationMessages));
    }

    /**
     * sa-token 权限异常处理
     *
     * @param e 权限异常
     * @return 错误结果
     */
    @ResponseBody
    @ExceptionHandler(NotPermissionException.class)
    public ResponseDTO<String> permissionException(NotPermissionException e) {
        // 将权限拒绝写入请求状态，由 Filter 与操作日志按 requestId 关联发布。
        AuditErrorMarker.markCurrent(AuditErrorMarker.AUTHORIZATION, AuditErrorMarker.WARN);
        // 开发环境 方便调试
        if (SystemEnvironmentEnum.PROD != systemEnvironment.getCurrentEnvironment()) {
            return ResponseDTO.error(UserErrorCode.NO_PERMISSION, e.getMessage());
        }
        return ResponseDTO.error(UserErrorCode.NO_PERMISSION);
    }


    /**
     * 执行流程：按业务码补充失败分类 -> 保持原错误码和允许的结构化返回 ->
     * 没有业务码时回退系统错误，既有错误标记优先。
     * @param e 被业务层拒绝的操作
     * @return 原业务失败响应
     */
    @ResponseBody
    @ExceptionHandler(BusinessException.class)
    public ResponseDTO<?> businessExceptionHandler(BusinessException e) {
        // 服务层也可能在写入前或撤权后拒绝操作，按业务码分类并尊重更早的错误标记。
        AuditErrorMarker.markCurrent(AuditErrorMarker.responseType(
                e.getErrorCode() == null ? null : e.getErrorCode().getCode(), AuditErrorMarker.BUSINESS_REJECTION), AuditErrorMarker.WARN);
        if (!systemEnvironment.isProd()) {
            log.error("全局业务异常,URL:{}", getCurrentRequestUrl(), e);
        }
        // 优先保留 Service 指定的业务错误码，未指定时按系统异常处理。
        if (e.getErrorCode() != null) {
            if (e.getData() != null) {
                // 仅当异常显式携带结构化业务数据（如最新报价）时透传 data，保持原有失败语义与错误审计不变。
                return new ResponseDTO<>(e.getErrorCode(), false, e.getMessage(), e.getData());
            }
            return ResponseDTO.error(e.getErrorCode(), e.getMessage());
        }
        return ResponseDTO.error(SystemErrorCode.SYSTEM_ERROR, e.getMessage());
    }

    /**
     * 未识别异常在所有环境只返回安全提示，避免泄露 SQL、路径及内部类名。
     *
     * 执行流程：标记系统异常 -> 写服务端错误日志 -> 锁冲突提示刷新后重试，其他异常返回统一系统文案。
     *
     * @param e 全局异常
     * @return 错误结果
     */
    @ResponseBody
    @ExceptionHandler(Throwable.class)
    public ResponseDTO<?> errorHandler(Throwable e) {
        // 未识别异常标记为系统错误，Filter 将按权限策略保存受限堆栈和指纹。
        AuditErrorMarker.markCurrent(AuditErrorMarker.SYSTEM_EXCEPTION, AuditErrorMarker.ERROR);
        // 保留服务端定位信息，禁止将异常文本拼入客户端响应或操作日志。
        log.error("全局异常 - 请求失败, path: {}", getCurrentRequestUrl(), e);
        // Spring、MyBatis 和 JDBC 的包装层可能不同，不依赖会随语言环境变化的异常文案。
        for (Throwable cause : ExceptionUtils.getThrowableList(e)) {
            // 已翻译的悲观锁冲突与底层驱动冲突使用相同提示，避免自动重放非幂等操作。
            if (cause instanceof PessimisticLockingFailureException
                    || cause instanceof SQLException sql
                    && (sql.getErrorCode() == MYSQL_LOCK_WAIT_TIMEOUT || sql.getErrorCode() == MYSQL_DEADLOCK)) {
                // 保留系统错误码和失败状态，先请用户核对最新记录。
                return ResponseDTO.error(SystemErrorCode.SYSTEM_ERROR, "数据正在被其他操作占用，请刷新确认最新状态后重试");
            }
        }
        // 对未识别的错误使用系统统一失败响应。
        return ResponseDTO.error(SystemErrorCode.SYSTEM_ERROR);
    }

    /**
     * 获取当前请求url
     */
    private String getCurrentRequestUrl() {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (null == request) {
            return null;
        }
        ServletRequestAttributes servletRequest = (ServletRequestAttributes) request;
        return servletRequest.getRequest().getRequestURI();
    }

}
