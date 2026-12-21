package com.diluxue.diplus.boot.module.system.usergroup.domain.dto;

import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改系统用户分组请求参数。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@Schema(description = "修改系统用户分组请求参数")
public class UserGroupUpdateDTO {

    /**
     * 待修改的用户分组主键。
     */
    @Schema(description = "用户分组主键")
    @NotNull(message = "用户分组主键不能为空")
    @SerializeAsString
    private Long id;

    /**
     * 分组名称，去除首尾空白后必填且在全部分组中唯一，最多 50 个字符。
     */
    @Schema(description = "分组名称")
    @NotBlank(message = "分组名称不能为空")
    @Size(max = 50, message = "分组名称最多50个字符")
    private String groupName;

    /**
     * 分组备注说明，可选，最多 200 个字符。
     */
    @Schema(description = "分组备注说明")
    @Size(max = 200, message = "分组备注最多200个字符")
    private String remark;

    /**
     * 展示顺序，可选，非负整数，数值越小越靠前。
     */
    @Schema(description = "展示顺序，数值越小越靠前")
    @Min(value = 0, message = "展示顺序不能小于0")
    private Integer sortOrder;

    /**
     * 分组启用状态：0 停用，1 启用。
     *
     * @see EnableStatusEnum
     */
    @Schema(description = "启用状态：0 停用，1 启用")
    @CheckEnum(value = EnableStatusEnum.class, message = "启用状态值不合法")
    private Integer status;
}
