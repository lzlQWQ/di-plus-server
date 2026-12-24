package com.diluxue.diplus.boot.module.system.role.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 角色的数据范围批量更新请求对象。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class RoleDataScopeUpdateDTO {

    /**
     * 目标角色主键标识。
     */
    @Schema(description = "角色id")
    @NotNull(message = "角色id不能为空")
    @SerializeAsString
    private Long roleId;

    /**
     * 打开配置页时的角色原数据范围配置列表，仅含真实配置过的业务项；允许空列表但不得缺省。
     */
    @Schema(description = "原数据范围配置列表")
    @NotNull(message = "缺少原数据范围配置，请刷新页面后重试")
    @Valid
    private List<RoleUpdateDataScopeListFormItem> beforeDataScopeItemList;

    /**
     * 角色在各经营业务类型下的完整数据范围设置列表；空列表表示清空全部经营授权。
     */
    @Schema(description = "设置信息")
    @NotNull(message = "数据范围配置不能为空")
    @Valid
    private List<RoleUpdateDataScopeListFormItem> dataScopeItemList;

    /**
     * 单项业务数据范围配置明细。
     *
     * @author lzl
     * @date 2026-08-19
     */
    @Data
    public static class RoleUpdateDataScopeListFormItem {

        /**
         * 数据范围业务类型编码。
         *
         * @see DataScopeTypeEnum
         */
        @Schema(description = "数据范围类型")
        @NotNull(message = "数据范围类型不能为空")
        private Integer dataScopeType;

        /**
         * 数据可见范围编码，限定本人、部门、指定仓库或全部。
         *
         * @see DataScopeViewTypeEnum
         */
        @Schema(description = "可见范围")
        @NotNull(message = "可见范围不能为空")
        private Integer viewType;

        /**
         * 指定部门范围的主键集合；仅当 {@code viewType} 为指定部门时生效。
         */
        @Schema(description = "指定部门ID列表")
        @SerializeElementsAsString
        private List<Long> departmentIds;

        /** 指定仓库主键，不与部门集合混用。 */
        @SerializeElementsAsString
        private List<Long> warehouseIds;
    }
}
