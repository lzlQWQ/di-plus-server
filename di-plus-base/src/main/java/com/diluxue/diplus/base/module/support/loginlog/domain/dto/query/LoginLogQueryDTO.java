package com.diluxue.diplus.base.module.support.loginlog.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 登录审计日志分页与导出查询条件。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(value = {"userId", "userName", "userType", "loginIp", "loginIpRegion", "userAgent", "loginResult", "remark", "createTime"})
public class LoginLogQueryDTO extends PageParam {

    /** 登录用户主键标识筛选。 */
    @Schema(description = "用户ID")
    @SerializeAsString
    private Long userId;

    /** 登录用户类型编码筛选。 */
    @Schema(description = "用户类型")
    private Integer userType;

    /** 查询起始日期文本（含当日零点）。 */
    @Schema(description = "开始日期")
    private String startDate;

    /** 查询结束日期文本（含当日结束前）。 */
    @Schema(description = "结束日期")
    private String endDate;

    /** 用户名称或登录账号模糊检索词。 */
    @Schema(description = "用户名称")
    private String userName;

    /** 登录 IP 模糊检索词。 */
    @Schema(description = "ip")
    private String ip;

    /** 登录结果编码筛选。 */
    private Integer loginResult;

    /** 请求关联标识精确筛选。 */
    private String requestId;
}
