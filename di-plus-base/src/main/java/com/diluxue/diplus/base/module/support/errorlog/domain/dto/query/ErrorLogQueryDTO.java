package com.diluxue.diplus.base.module.support.errorlog.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 错误审计日志分页与导出筛选参数。
 *
 * @author Codex
 * @since 2026/08/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(value = {"occurTime", "userName", "module", "url", "errorType", "errorLevel", "responseCode", "responseMessage", "requestId"})
public class ErrorLogQueryDTO extends PageParam {

    /** 操作用户主键标识筛选。 */
    @SerializeAsString
    private Long userId;

    /** 错误分类编码筛选。 */
    private Integer errorType;

    /** 业务错误码精确筛选。 */
    private String responseCode;

    /** 模块、操作、接口地址或错误消息模糊检索词。 */
    private String keywords;

    /** 请求关联标识精确筛选。 */
    private String requestId;

    /** 查询开始日期文本（默认由服务端补最近七天）。 */
    @Schema(description = "开始时间")
    private String startDate;

    /** 查询结束日期文本（默认由服务端补次日边界）。 */
    @Schema(description = "结束时间")
    private String endDate;
}
