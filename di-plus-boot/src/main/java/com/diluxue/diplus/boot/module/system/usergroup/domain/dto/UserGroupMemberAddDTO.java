package com.diluxue.diplus.boot.module.system.usergroup.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Data;

/**
 * 批量向用户分组添加成员请求参数。
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@Schema(description = "批量添加用户分组成员请求参数")
public class UserGroupMemberAddDTO {

    /**
     * 待加入当前分组的顾客账号主键列表，必填非空，仅允许未删除且启用的 {@code USER} 域账号。
     */
    @Schema(description = "待添加的顾客账号主键列表")
    @NotEmpty(message = "请选择要添加的用户")
    private List<@NotNull(message = "用户主键不能为空") Long> userIds;
}
