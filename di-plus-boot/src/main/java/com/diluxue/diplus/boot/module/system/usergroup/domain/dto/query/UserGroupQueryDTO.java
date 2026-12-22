package com.diluxue.diplus.boot.module.system.usergroup.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统用户分组分页查询参数。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "系统用户分组分页查询参数")
@PageParam.Headers(value = {"groupName", "status", "memberCount", "sortOrder", "remark", "createTime"})
public class UserGroupQueryDTO extends PageParam {

    /**
     * 分组名称模糊筛选关键词，可选，最多 50 个字符。
     */
    @Schema(description = "分组名称关键词")
    @Size(max = 50, message = "分组名称筛选最多50个字符")
    private String groupName;

    /**
     * 分组启用状态精确筛选：0 停用，1 启用，可选。
     *
     * @see EnableStatusEnum
     */
    @Schema(description = "启用状态：0 停用，1 启用")
    @CheckEnum(value = EnableStatusEnum.class, message = "启用状态值不合法")
    private Integer status;
}
