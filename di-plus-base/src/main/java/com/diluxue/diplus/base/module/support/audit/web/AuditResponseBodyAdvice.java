package com.diluxue.diplus.base.module.support.audit.web;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.base.module.support.audit.security.SanitizedContent;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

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
     * 在序列化前复制业务状态和受限数据摘要。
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
        if (!(request instanceof org.springframework.http.server.ServletServerHttpRequest servletRequest)) {
            return body;
        }
        AuditRequestState state = (AuditRequestState) servletRequest.getServletRequest().getAttribute(AuditRequestState.ATTRIBUTE);
        if (state == null) {
            return body;
        }
        try {
            SanitizedContent dataSummary = sanitizer.sanitize(responseDto.getData(), AuditSanitizationMode.DEFAULT,
                    RESPONSE_SUMMARY_MAX_LENGTH);
            state.setResponseSummary(new AuditResponseSummary(responseDto.getOk(), responseDto.getCode(), responseDto.getMsg(),
                    dataSummary.value(), dataSummary.truncated()));
        } catch (RuntimeException ignored) {
            // 摘要提取失败不能改变业务响应，Filter 会继续记录 HTTP 状态。
        }
        return body;
    }
}
