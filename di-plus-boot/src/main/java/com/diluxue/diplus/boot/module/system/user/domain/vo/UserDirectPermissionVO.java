package com.diluxue.diplus.boot.module.system.user.domain.vo;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeAndViewTypeVO;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuSimpleTreeVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleDataScopeVO;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 用户个人直接授权与只读有效权限集合视图对象。
 * 查询接口返回三类配置目录与两组权限集合；保存接口仅回传 {@code userId} 及重算后的两组权限集合，不回传目录。
 *
 * @author lzl
 * @since 2026/12/21
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDirectPermissionVO {

    /**
     * 被授权目标员工主键标识。
     */
    @Schema(description = "目标用户ID")
    @SerializeAsString
    private Long userId;

    /**
     * 可选菜单与操作目录树，仅详情查询接口返回，保存响应省略该键。
     */
    @Schema(description = "菜单权限目录树")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<MenuSimpleTreeVO> menuTreeList;

    /**
     * 可选业务数据范围目录列表，仅详情查询接口返回，保存响应省略该键。
     */
    @Schema(description = "数据范围目录列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<DataScopeAndViewTypeVO> dataScopeList;

    /**
     * 可选业务字段定义目录分组（不含勾选值），仅详情查询接口返回，保存响应省略该键。
     */
    @Schema(description = "字段权限目录分组列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<FieldGroup> fieldGroups;

    /**
     * 目标员工当前可编辑的个人直接授权集合（含与角色重叠的个人授权项）。
     */
    @Schema(description = "个人直接授权集合")
    private PermissionGrantSet directPermissions;

    /**
     * 按目标员工全部有效角色与个人授权实时合并计算出的只读有效权限集合。
     */
    @Schema(description = "只读有效权限集合")
    private PermissionGrantSet effectivePermissions;

    /**
     * 字段权限目录分组，仅描述业务资源元数据及其受控字段定义，不携带个人勾选值。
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
         * 该业务资源下全部已登记受控字段定义列表。
         */
        @Schema(description = "字段定义列表")
        private List<FieldItem> fields;
    }

    /**
     * 字段权限目录单项定义，仅标明字段编码、名称及业务是否允许修改。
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
    }

    /**
     * 个人直接授权集合与只读有效权限集合共用的强类型权限结构。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PermissionGrantSet {

        /**
         * 已授予的页面与操作主键集合，无项时为空列表。
         */
        @Schema(description = "菜单与操作ID集合")
        @SerializeElementsAsString
        private List<Long> menuIdList;

        /**
         * 已配置或展开后的业务数据范围集合，无项时为空列表。
         */
        @Schema(description = "数据范围配置集合")
        private List<RoleDataScopeVO> dataScopeItemList;

        /**
         * 已授予的业务字段查看与修改授权集合，未列出字段默认均不可查看和修改。
         */
        @Schema(description = "字段权限授权集合")
        private List<UserPermission.FieldGrant> fieldPermissions;
    }
}
