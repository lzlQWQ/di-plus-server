package com.diluxue.diplus.boot.module.system.role.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 角色字段权限按项变更保存请求对象，仅承载目标角色与本次修改的字段动作前后值。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = false)
public class RoleFieldPermissionUpdateDTO {

    /**
     * 目标角色主键标识。
     */
    @Schema(description = "角色ID")
    @NotNull(message = "角色ID不能为空")
    @SerializeAsString
    private Long roleId;

    /**
     * 本次待保存的字段权限变更项列表，至少包含一条变更记录。
     */
    @Schema(description = "字段权限变更项列表")
    @NotEmpty(message = "字段权限变更项不能为空")
    @Valid
    private List<@NotNull(message = "字段权限变更项不能为空") FieldChange> changes;

    /**
     * 单个业务字段的角色权限变更明细，同时携带打开配置时的原值与目标值。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class FieldChange {

        /**
         * 字段所属业务资源标识，区分大小写。
         */
        @Schema(description = "业务资源标识")
        @NotBlank(message = "资源标识不能为空")
        private String resourceCode;

        /**
         * 业务字段稳定标识，区分大小写。
         */
        @Schema(description = "字段标识")
        @NotBlank(message = "字段标识不能为空")
        private String fieldCode;

        /**
         * 打开配置页面时该角色针对此字段的原始查看与修改状态。
         */
        @Schema(description = "变更前字段权限")
        @NotNull(message = "变更前字段权限不能为空")
        @Valid
        private FieldActionState before;

        /**
         * 本次期望保存的该角色针对此字段的目标查看与修改状态。
         */
        @Schema(description = "变更后字段权限")
        @NotNull(message = "变更后字段权限不能为空")
        @Valid
        private FieldActionState after;
    }

    /**
     * 字段查看与修改动作的布尔状态组合。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = false)
    public static class FieldActionState {

        /**
         * 是否授予该字段的查看权限。
         */
        @Schema(description = "是否可查看")
        @NotNull(message = "查看权限状态不能为空")
        private Boolean canView;

        /**
         * 是否授予该字段的修改权限。
         */
        @Schema(description = "是否可修改")
        @NotNull(message = "修改权限状态不能为空")
        private Boolean canEdit;
    }
}
