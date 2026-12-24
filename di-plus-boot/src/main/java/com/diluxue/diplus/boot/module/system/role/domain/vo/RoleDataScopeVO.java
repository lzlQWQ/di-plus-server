package com.diluxue.diplus.boot.module.system.role.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 角色已配置的数据范围视图对象。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class RoleDataScopeVO {

    /**
     * 数据范围业务类型编码。
     *
     * @see DataScopeTypeEnum
     */
    @Schema(description = "数据范围id")
    private Integer dataScopeType;

    /**
     * 数据可见范围编码，表示本人、部门、指定仓库或全部。
     *
     * @see DataScopeViewTypeEnum
     */
    @Schema(description = "可见范围")
    private Integer viewType;

    /**
     * 指定部门范围下的部门主键集合。
     */
    @Schema(description = "指定部门ID列表")
    @SerializeElementsAsString
    private List<Long> departmentIds;

    /** 指定仓库主键，不与部门集合混用。 */
    @SerializeElementsAsString
    private List<Long> warehouseIds = List.of();

    /** 编辑原值超出操作者可授范围时整项锁定，不作为写入凭据。 */
    private Boolean warehouseLocked;

    /** 编辑时展示可撤销的失效授权，不复用新仓编码。 */
    @SerializeElementsAsString
    private List<Long> invalidWarehouseIds;
}
