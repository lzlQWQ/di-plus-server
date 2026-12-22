package com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;

/**
 * 查阅记录 查询
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(value = {"userName", "pageViewCount", "firstIp", "createTime", "lastIp", "updateTime"})
public class HelpDocViewRecordQueryDTO extends PageParam {

    @Schema(description = "帮助文档id")
    @NotNull(message = "帮助文档id不能为空")
    @SerializeAsString
    private Long helpDocId;

    @Schema(description = "用户id")
    @SerializeAsString
    private Long userId;

    @Schema(description = "关键字")
    private String keywords;


}
