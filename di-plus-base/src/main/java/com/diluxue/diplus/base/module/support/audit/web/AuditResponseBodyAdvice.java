package com.diluxue.diplus.base.module.support.audit.web;

import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.base.module.support.audit.security.SanitizedContent;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.lang.reflect.Method;

/**
 * 在响应加密前采集类型化 {@link ResponseDTO} 摘要。
 *
 * <p>Advice 只写入当前请求状态并原样返回响应正文；摘要提取失败时保留原响应，由 Filter 以 HTTP
 * 状态完成降级记录。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class AuditResponseBodyAdvice implements ResponseBodyAdvice<Object> {

    private static final int RESPONSE_SUMMARY_MAX_LENGTH = 4000;

    private final AuditContentSanitizer sanitizer;

    /**
     * 创建响应审计 Advice。
     *
     * @param sanitizer 审计内容清洗器
     */
    public AuditResponseBodyAdvice(AuditContentSanitizer sanitizer) {
        this.sanitizer = sanitizer;
    }

    /**
     * 仅匹配 JSON 转换器和 ResponseDTO 返回类型。
     *
     * @param returnType 控制器返回类型
     * @param converterType 消息转换器类型
     * @return 是否支持采集
     */
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return converterType != null && ResponseDTO.class.isAssignableFrom(returnType.getParameterType())
                && MappingJackson2HttpMessageConverter.class.isAssignableFrom(converterType);
    }

    /**
     * 在序列化前复制业务状态和受限数据摘要；当接口通过 {@link OperateLog#recordResponseData()} 显式关闭数据采集时跳过整个 data 摘要。
     *
     * 执行流程：步骤一 -> 校验响应体为 ResponseDTO 且请求存在 AuditRequestState ->
     * 步骤二 -> 判断当前方法或类级 @OperateLog 是否关闭 recordResponseData ->
     * 步骤三 -> 关闭时仅记录 ok/code/msg 并置空 data 摘要；开启时清洗并截断 data 后写入状态 ->
     * 步骤四 -> 原样返回响应正文。
     *
     * @param body 待返回响应
     * @param returnType 控制器返回类型
     * @param selectedContentType 响应媒体类型
     * @param selectedConverterType 选中的消息转换器
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @return 原始响应正文
     */
    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        if (!(body instanceof ResponseDTO<?> responseDto)) {
            return body;
        }
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            return body;
        }
        // 读取当前请求的审计状态容器，未挂载时直接透传原响应
        AuditRequestState state = (AuditRequestState) servletRequest.getServletRequest().getAttribute(AuditRequestState.ATTRIBUTE);
        if (state == null) {
            return body;
        }
        try {
            // 导入校验失败保留供用户修正的正常响应，仅把状态枚举交给开放网关，不采集行数据。
            if (servletRequest.getServletRequest().getHeader("X-App-Id") != null
                    && Boolean.TRUE.equals(responseDto.getOk())
                    && responseDto.getData() instanceof ExcelImportResultVO<?> result
                    && result.getStatus() == ExcelImportStatusEnum.VALIDATION_FAILED) {
                servletRequest.getServletRequest().setAttribute(ExcelImportStatusEnum.class.getName(),result.getStatus());
                state.setResponseSummary(new AuditResponseSummary(false,responseDto.getCode(),"导入校验未通过",null,false));
                return body;
            }
            // 判断当前端点是否允许采集响应体 data 摘要，防止顶层密码字符串写入任何日志
            if (servletRequest.getServletRequest().getHeader("X-App-Id") != null || !shouldRecordResponseData(returnType)) {
                // 仅保留安全的状态码与提示文案，彻底跳过对 responseDto.getData() 的采集
                state.setResponseSummary(new AuditResponseSummary(
                        responseDto.getOk(), responseDto.getCode(), responseDto.getMsg(), null, false));
                return body;
            }
            // 对允许采集的响应数据执行统一脱敏与长度截断
            SanitizedContent dataSummary = sanitizer.sanitize(responseDto.getData(), AuditSanitizationMode.DEFAULT,
                    RESPONSE_SUMMARY_MAX_LENGTH);
            // 写入完整响应摘要供过滤器在请求结束时发布操作或错误审计事件
            state.setResponseSummary(new AuditResponseSummary(responseDto.getOk(), responseDto.getCode(), responseDto.getMsg(),
                    dataSummary.value(), dataSummary.truncated()));
        } catch (RuntimeException ignored) {
            // 摘要提取失败不能改变业务响应，Filter 会继续记录 HTTP 状态。
        }
        return body;
    }

    /**
     * 解析当前控制器端点是否允许在审计摘要中记录响应 data，方法级注解优先于类级注解。
     *
     * 执行流程：步骤一 -> 返回类型元数据为空时默认允许采集 ->
     * 步骤二 -> 优先读取方法上的 @OperateLog，存在则返回其 recordResponseData 配置 ->
     * 步骤三 -> 方法未声明时回退读取所属控制器类上的 @OperateLog，仍不存在则默认返回 true。
     *
     * @param returnType 控制器方法返回类型元数据，可为空
     * @return {@code true} 表示允许采集响应 data，{@code false} 表示必须跳过整个 data
     */
    private boolean shouldRecordResponseData(MethodParameter returnType) {
        if (returnType == null) {
            return true;
        }
        // 优先查找控制器方法级 @OperateLog，允许单个敏感端点覆写类级默认采集策略
        Method method = returnType.getMethod();
        if (method != null) {
            OperateLog methodAnnotation = AnnotatedElementUtils.findMergedAnnotation(method, OperateLog.class);
            if (methodAnnotation != null) {
                return methodAnnotation.recordResponseData();
            }
        }
        // 方法未显式标注时检查控制器类级 @OperateLog
        Class<?> containingClass = returnType.getContainingClass();
        if (containingClass != null) {
            OperateLog classAnnotation = AnnotatedElementUtils.findMergedAnnotation(containingClass, OperateLog.class);
            if (classAnnotation != null) {
                return classAnnotation.recordResponseData();
            }
        }
        return true;
    }
}
