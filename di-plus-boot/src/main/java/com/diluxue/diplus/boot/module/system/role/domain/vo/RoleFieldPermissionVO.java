package com.diluxue.diplus.boot.module.system.role.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 角色字段权限配置视图对象，按业务资源分组返回字段目录及该角色的勾选状态。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleFieldPermissionVO {

    /**
     * 目标角色主键标识。
     */
    @Schema(description = "角色ID")
    @SerializeAsString
    private Long roleId;

    /**
     * 按业务资源分组的字段权限目录与当前角色勾选状态列表。
     */
    @Schema(description = "字段权限分组列表")
    private List<FieldGroup> fieldGroups;

    /**
     * 单个业务资源下的字段权限配置分组。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldGroup {

        /**
         * 业务资源稳定标识。
         */
        @Schema(description = "资源标识")
        private String resourceCode;

        /**
         * 业务资源中文展示名称。
         */
        @Schema(description = "资源名称")
        private String resourceName;

        /**
         * 当前业务资源下的全部受控字段配置项列表。
         */
        @Schema(description = "字段配置列表")
        private List<FieldItem> fields;
    }

    /**
     * 单个业务字段的目录元数据及当前角色的查看、修改勾选状态。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldItem {

        /**
         * 业务字段稳定标识。
         */
        @Schema(description = "字段标识")
        private String fieldCode;

        /**
         * 业务字段中文展示名称。
         */
        @Schema(description = "字段名称")
        private String fieldName;

        /**
         * 业务声明是否允许为该字段授予修改权限。
         */
        @Schema(description = "业务是否允许修改")
        private Boolean editable;

        /**
         * 当前角色是否已获授该字段的查看权限。
         */
        @Schema(description = "本角色是否可查看")
        private Boolean canView;

        /**
         * 当前角色是否已获授该字段的修改权限。
         */
        @Schema(description = "本角色是否可修改")
        private Boolean canEdit;
    }
}
