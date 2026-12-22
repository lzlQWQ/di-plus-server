package com.diluxue.diplus.base.module.support.operatelog.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 请求操作审计日志分页与导出查询条件。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(value = {"operateUserName", "operateUserType", "module", "content", "url", "response", "ipRegion", "userAgent", "createTime", "successFlag"})
public class OperateLogQueryDTO extends PageParam {

    /** 操作人用户主键标识筛选。 */
    @Schema(description = "用户ID")
    @SerializeAsString
    private Long operateUserId;

    /** 操作人用户类型编码筛选。 */
    @Schema(description = "用户类型")
    private Integer operateUserType;

    /** 业务模块或操作内容模糊检索关键字。 */
    @Schema(description = "关键字：模块、操作内容")
    private String keywords;

    /** 请求地址、方法、参数或响应内容模糊检索关键字。 */
    @Schema(description = "请求关键字：请求地址、请求方法、请求参数")
    private String requestKeywords;

    /** 查询开始日期文本（含当日零点）。 */
    @Schema(description = "开始日期")
    private String startDate;

    /** 查询结束日期文本（含当日结束前）。 */
    @Schema(description = "结束日期")
    private String endDate;

    /** 操作人名称模糊检索词。 */
    @Schema(description = "用户名称")
    private String userName;

    /** 请求成功或失败结果筛选。 */
    @Schema(description = "请求结果 false失败 true成功")
    private Boolean successFlag;

    /** 请求关联标识精确筛选。 */
    @Schema(description = "请求关联标识")
    private String requestId;
}
