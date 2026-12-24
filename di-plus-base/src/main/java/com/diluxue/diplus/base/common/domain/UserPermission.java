package com.diluxue.diplus.base.common.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 账号有效权限快照，统一承载角色编码、接口权限码、菜单、数据范围规则与字段授权。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class UserPermission implements Serializable {

    /**
     * 合并去重后的接口权限码集合。
     */
    private List<String> permissionList;

    /**
     * 当前生效的角色编码集合。
     */
    private List<String> roleList;

    /**
     * 当前生效的菜单与操作主键集合。
     */
    @SerializeElementsAsString
    private List<Long> menuIdList;

    /**
     * 当前生效的数据范围规则集合，仅保存配置规则而不展开部门树。
     */
    private List<ScopeRule> dataScopeItemList;

    /**
     * 当前生效的字段查看与修改授权集合。
     */
    private List<FieldGrant> fieldPermissions;

    /**
     * 业务数据范围授权规则，可随有效权限缓存序列化往返。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScopeRule implements Serializable {

        /**
         * 数据范围所属业务类型编码。
         */
        private Integer dataScopeType;

        /**
         * 数据可见范围编码，对应仅本人、本部门、本部门及以下、指定部门、指定仓库或全部。
         */
        private Integer viewType;

        /**
         * 指定部门范围下的部门主键集合，非指定部门范围为空集合。
         */
        @SerializeElementsAsString
        private List<Long> departmentIds;

        /** 指定仓库主键，不与部门集合混用。 */
        @SerializeElementsAsString
        private List<Long> warehouseIds = new ArrayList<>();

        /** 部门规则保持三参用法。执行流程：沿用原字段 -> 仓库集合置空。 */
        public ScopeRule(Integer dataScopeType, Integer viewType, List<Long> departmentIds) {
            this(dataScopeType, viewType, departmentIds, new ArrayList<>());
        }
    }

    /**
     * 单个业务字段的有效查看与修改授权项，可同时用于缓存及登录返回。
     *
     * @author lzl
     * @since 2026/12/21
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldGrant implements Serializable {

        /**
         * 字段所属业务资源标识。
         */
        @Schema(description = "资源标识")
        private String resourceCode;

        /**
         * 业务字段稳定标识。
         */
        @Schema(description = "字段标识")
        private String fieldCode;

        /**
         * 是否具备该字段查看权限。
         */
        @Schema(description = "是否可查看")
        private Boolean canView;

        /**
         * 是否具备该字段修改权限。
         */
        @Schema(description = "是否可修改")
        private Boolean canEdit;
    }
}
