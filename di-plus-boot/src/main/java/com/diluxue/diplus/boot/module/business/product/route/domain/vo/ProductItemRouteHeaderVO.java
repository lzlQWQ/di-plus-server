package com.diluxue.diplus.boot.module.business.product.route.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 款工艺路线聚合审核头视图对象，在 {@code productItemRoute} 资源下定义 3 项只读审核字段。
 *
 * <p>{@code itemId} 与 {@code version} 为 {@code PLAIN}；{@code checkState}、{@code checkBy}（含姓名）
 * 与 {@code checkTime} 仅可授予查看，严格遵守人员信息输出规范（普通详情清空审核人主键，仅超管详情保留）。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_ITEM_ROUTE, purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemRouteHeaderVO {

    /** 所属款号 ID（不单独受字段权限控制）。 */
    @Schema(description = "所属款号 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long itemId;

    /**
     * 工艺路线审核状态（0 未审核、1 已审核；仅可查看）。
     *
     * @see ProductArchiveEnums.RouteCheckState
     */
    @Schema(description = "审核状态：0未审核、1已审核")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 20)
    private Integer checkState;

    /** 审核人用户 ID（仅可查看；普通详情置空，仅超管且有查看权时保留）。 */
    @Schema(description = "审核人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 21)
    private Long checkBy;

    /** 审核人姓名（沿用 {@code productItemRoute.checkBy} 查看权）。 */
    @Schema(description = "审核人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 审核时间（仅可查看）。 */
    @Schema(description = "审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 22)
    private LocalDateTime checkTime;

    /** 审核头乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "审核头乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
}
