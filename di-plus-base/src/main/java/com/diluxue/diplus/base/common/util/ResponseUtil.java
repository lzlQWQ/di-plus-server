package com.diluxue.diplus.base.common.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static cn.hutool.core.util.CharsetUtil.UTF_8;

/**
 * 返回工具栏
 *
 * @author lzl
 * @date 2026-08-19
 */

@Slf4j
@Component
public class ResponseUtil {

    private final ObjectMapper objectMapper;

    public ResponseUtil(@Qualifier("legacyJsonMapper") ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 执行流程：直接输出失败且未登记摘要时补录安全业务码 -> 设置原 JSON 响应头 ->
     * 写入并刷新，写出失败时继续向上传播。
     * @param response 当前 HTTP 响应
     * @param responseDTO 下载失败或拦截器直接写出的业务结果
     */
    public void write(HttpServletResponse response, ResponseDTO<?> responseDTO) {
        // 下载接口直接写错误 JSON，未经过响应增强器；鉴权拦截器已明确登记的拒绝保持原分类。
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                && attributes.getRequest().getAttribute(AuditRequestState.ATTRIBUTE) instanceof AuditRequestState state
                && state.getResponseSummary() == null) {
            // 失败时只记录安全摘要，禁止记录下载数据。
            AuditErrorMarker.recordRejection(attributes.getRequest(), responseDTO, AuditErrorMarker.BUSINESS_REJECTION);
        }
        // 重置response
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(UTF_8);

        try {
            response.getWriter().write(objectMapper.writeValueAsString(responseDTO));
            response.flushBuffer();
        } catch (IOException ex) {
            log.error(ex.getMessage(), ex);
            throw new RuntimeException(ex);
        }
    }

    public static void setDownloadFileHeader(HttpServletResponse response, String fileName) {
        setDownloadFileHeader(response, fileName, null);
    }

    public static void setDownloadFileHeader(HttpServletResponse response, String fileName, Long fileSize) {
        response.setCharacterEncoding(UTF_8);
        if (fileSize != null) {
            response.setHeader(HttpHeaders.CONTENT_LENGTH, String.valueOf(fileSize));
        }

        if (StringUtil.isNotEmpty(fileName)) {
            response.setHeader(HttpHeaders.CONTENT_TYPE, MediaTypeFactory.getMediaType(fileName).orElse(MediaType.APPLICATION_OCTET_STREAM) + ";charset=utf-8");
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20"));
            response.setHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION);
        }
    }


}
