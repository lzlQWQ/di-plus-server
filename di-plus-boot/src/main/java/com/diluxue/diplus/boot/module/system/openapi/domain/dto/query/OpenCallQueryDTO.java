package com.diluxue.diplus.boot.module.system.openapi.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 后台调用日志的精确条件与可读表头，沿用开放平台调用记录的字段目录。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
@PageParam.Headers(resource = "openCall", value = {"created", "success", "route", "requestId", "appId",
        "actor", "delegated", "code", "status", "duration"})
public class OpenCallQueryDTO extends PageParam {
    /** 应用选择器提交的内部主键，仅限已授权应用查询的用户。 */
    @Positive
    private Long app;

    /** 网关接收的原始请求标识，精确匹配时复核格式。 */
    @Size(max = 64)
    private String requestId;

    /** 成功标志，false 包括待确认的调用，未指定时不筛选。 */
    private Boolean success;
}
