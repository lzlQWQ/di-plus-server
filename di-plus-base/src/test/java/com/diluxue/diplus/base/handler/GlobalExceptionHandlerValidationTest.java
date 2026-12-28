package com.diluxue.diplus.base.handler;

import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 全局参数校验异常的响应契约测试。
 *
 * @author Codex
 * @since 2026/09/03
 */
class GlobalExceptionHandlerValidationTest {

    /**
     * 被测全局异常处理器，用于验证参数校验响应而不启动完整 Web 上下文。
     */
    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    /**
     * 执行流程：模拟库存查询的 JDBC 异常 -> 通过全局处理器 -> 校验仅返回统一系统文案并标记审计错误。
     */
    @Test
    void hidesQueryDetailsAndMarksSystemError() {
        // 创建与 HTTP 过滤器相同的审计请求状态，避免依赖真实服务。
        var state = new AuditRequestState("test", null, null, false, null, null, null, "test");
        // 使用模拟请求复核管理端路径。
        var request = new MockHttpServletRequest("GET", "/admin/stock/finished/page");
        // 提供错误标记的目标容器并绑定当前请求线程。
        request.setAttribute(AuditRequestState.ATTRIBUTE, state);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            // SQL 文本只用于确认响应不会包含死锁代码样式的无关文字。
            var result = exceptionHandler.errorHandler(new UncategorizedSQLException("query",
                    "SELECT 1213", new SQLException("Illegal mix of collations", "HY000", 1271)));
            // 确认不同环境均只返回安全文案和原错误码。
            assertFalse(result.getOk());
            assertEquals(SystemErrorCode.SYSTEM_ERROR.getCode(), result.getCode());
            assertEquals(SystemErrorCode.SYSTEM_ERROR.getMsg(), result.getMsg());
            // 过滤器仍能区分系统错误与业务拒绝。
            assertEquals(AuditErrorMarker.SYSTEM_EXCEPTION, state.getErrorType());
            assertEquals(AuditErrorMarker.ERROR, state.getErrorLevel());
        } finally {
            // 清理线程请求状态，防止影响其他测试。
            RequestContextHolder.resetRequestAttributes();
        }
    }

    /**
     * 执行流程：覆盖驱动原生错误、框架包装和翻译后异常 -> 检查不重放操作且提示用户刷新确认。
     */
    @Test
    void suggestsRefreshForLockConflicts() {
        // 验证错误号及异常类型而非根据异常文案进行判断。
        for (Throwable conflict : List.of(new SQLException("test", "HY000", 1205),
                new IllegalStateException(new SQLException("test", "40001", 1213)),
                new CannotAcquireLockException("test"))) {
            // 业务结果保持失败，避免用户误以为已提交。
            var response = exceptionHandler.errorHandler(conflict);
            // 只检查可操作的提示与失败状态。
            assertFalse(response.getOk());
            assertTrue(response.getMsg().contains("刷新") && response.getMsg().contains("重试"));
            assertFalse(response.getMsg().contains("test"));
        }
    }

    /**
     * 验证 JSON 请求体出现多条校验错误时使用协议分隔符聚合消息。
     *
     * 执行流程：创建两条字段错误 -> 构造请求体校验异常 -> 调用统一异常处理器 ->
     * 校验 msg 中的错误顺序和协议分隔符。
     *
     * @throws Exception 反射构造方法参数失败
     */
    @Test
    void returnsDelimitedMessageForRequestBodyValidation() throws Exception {
        // 第一条校验错误用于验证换行消息的首行内容。
        FieldError requiredError = new FieldError("request", "name", null, false, null, null, "姓名不能为空");

        // 第二条校验错误用于验证换行消息的次序和分隔符。
        FieldError formatError = new FieldError("request", "code", "invalid", false, null, null, "编码不符合规则");

        // 构造 Spring 请求体参数校验异常，模拟 Controller 的 @Valid @RequestBody 失败。
        MethodArgumentNotValidException exception = createRequestBodyValidationException(List.of(requiredError, formatError));

        // 通过统一异常处理 interface 获取真实响应契约。
        ResponseDTO<?> response = exceptionHandler.paramExceptionHandler(exception);

        // 校验两条文案按照 Spring 提供的顺序和协议分隔符写入统一 msg。
        assertEquals("姓名不能为空|#|编码不符合规则", response.getMsg());
    }

    /**
     * 验证 GET 或表单绑定出现多条校验错误时同样使用默认文案逐行展示。
     *
     * 执行流程：创建普通 BindException -> 加入两条字段错误 -> 调用统一异常处理器 ->
     * 校验统一 msg 使用协议分隔符连接默认校验文案。
     */
    @Test
    void returnsDelimitedMessageForModelAttributeValidation() {
        // 创建普通参数绑定异常，模拟 @Valid @ModelAttribute 校验失败。
        BindException exception = new BindException(new Object(), "query");

        // 加入空值错误，用于验证首行采用校验注解的默认文案。
        exception.addError(new FieldError("query", "name", "", false, null, null, "名称不能为空"));

        // 加入格式错误，用于验证多条默认文案按绑定顺序输出。
        exception.addError(new FieldError("query", "code", "invalid", false, null, null, "编码不符合规则"));

        // 通过统一异常处理 interface 获取真实响应契约。
        ResponseDTO<?> response = exceptionHandler.paramExceptionHandler(exception);

        // 校验普通绑定异常也使用协议分隔符连接逐项默认文案。
        assertEquals("名称不能为空|#|编码不符合规则", response.getMsg());
    }

    /**
     * 验证单条参数校验错误不会引入额外空行或分隔符。
     *
     * 执行流程：创建单条字段错误 -> 构造请求体校验异常 -> 调用统一异常处理器 ->
     * 校验 msg 只包含一条内容且不产生额外分隔符。
     *
     * @throws Exception 反射构造方法参数失败
     */
    @Test
    void returnsSingleValidationMessageWithoutSeparator() throws Exception {
        // 创建唯一校验错误，验证单条场景的精确响应内容。
        FieldError requiredError = new FieldError("request", "name", null, false, null, null, "姓名不能为空");

        // 构造仅包含一条字段错误的请求体校验异常。
        MethodArgumentNotValidException exception = createRequestBodyValidationException(List.of(requiredError));

        // 通过统一异常处理 interface 获取真实响应契约。
        ResponseDTO<?> response = exceptionHandler.paramExceptionHandler(exception);

        // 校验单条消息不增加协议分隔符或空白内容。
        assertEquals("姓名不能为空", response.getMsg());
    }

    /**
     * 构造包含指定字段错误的请求体参数校验异常。
     *
     * 执行流程：创建绑定结果 -> 按传入顺序加入字段错误 -> 获取稳定的反射方法参数 ->
     * 构造 MethodArgumentNotValidException 并返回。
     *
     * @param fieldErrors 需要写入绑定结果的字段错误
     * @return 可交给全局异常处理器处理的请求体参数校验异常
     * @throws NoSuchMethodException JDK String 方法签名不可用
     */
    private MethodArgumentNotValidException createRequestBodyValidationException(List<FieldError> fieldErrors) throws NoSuchMethodException {
        // 创建与请求体对象对应的绑定结果，用于承载测试需要的字段错误。
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");

        // 按测试定义的顺序加入错误，验证异常处理器不会排序或去重。
        fieldErrors.forEach(bindingResult::addError);

        // 获取带单个参数的稳定 JDK 方法，仅用于满足 Spring 异常构造器的 MethodParameter 契约。
        Method targetMethod = String.class.getDeclaredMethod("startsWith", String.class);

        // 指向反射方法的第一个参数，模拟发生校验失败的 Controller 方法参数。
        MethodParameter methodParameter = new MethodParameter(targetMethod, 0);

        // 使用完整绑定结果构造 Spring 请求体参数校验异常。
        return new MethodArgumentNotValidException(methodParameter, bindingResult);
    }
}
