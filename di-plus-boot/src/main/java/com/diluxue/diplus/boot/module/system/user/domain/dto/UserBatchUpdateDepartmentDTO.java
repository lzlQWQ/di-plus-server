package com.diluxue.diplus.boot.module.system.user.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 批量调整员工所属部门请求对象。
 *
 * @author lzl
 * @since 2026-12-18
 */
@Data
public class UserBatchUpdateDepartmentDTO {

    @Schema(description = "目标部门ID")
    @NotNull(message = "目标部门不能为空")
    @SerializeAsString
    private Long departmentId;

    @Schema(description = "待调整员工ID列表")
    @NotEmpty(message = "员工ID列表不能为空")
    @SerializeElementsAsString
    private List<Long> userIdList;
}
