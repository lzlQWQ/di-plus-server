package com.diluxue.diplus.boot.module.business.product.route.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 款工艺路线整款原子保存请求参数（{@code PUT /admin/product/item-route}）。
 *
 * <p>在同一事务内承载指定款号的审核头版本核对、待新增/差异编辑的路线行集合以及带版本号的待删除路线项。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductItemRouteSaveDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 所属款号主键 ID。 */
    @Schema(description = "所属款号 ID")
    @SerializeAsString
    @NotNull(message = "所属款号 ID 不能为空")
    @Positive(message = "所属款号 ID 必须为正数")
    private Long itemId;

    /** 期望的审核头乐观锁版本号（尚未建头时为 0）。 */
    @Schema(description = "审核头乐观锁版本号")
    @NotNull(message = "审核头版本号不能为空")
    @PositiveOrZero(message = "审核头版本号不能小于 0")
    private Integer headerVersion;

    /** 本次提交的新增或修改路线行列表。 */
    @Schema(description = "新增或修改路线行列表")
    @Valid
    @Size(max = 500, message = "单次保存最多提交 500 条工艺路线")
    private List<ProductItemRouteRowDTO> rows;

    /** 本次随保存原子逻辑删除的路线定位项列表（含每行期望版本号）。 */
    @Schema(description = "待删除路线项列表")
    @Valid
    @Size(max = 200, message = "单次最多删除 200 条工艺路线")
    private List<DeleteItem> deleteItems;

    /**
     * 待删除工艺路线乐观锁定位项。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class DeleteItem {

        /** 待删除路线主键 ID。 */
        @Schema(description = "路线主键 ID")
        @SerializeAsString
        @NotNull(message = "待删除路线 ID 不能为空")
        @Positive(message = "待删除路线 ID 必须为正数")
        private Long id;

        /** 待删除路线期望版本号。 */
        @Schema(description = "路线乐观锁版本号")
        @NotNull(message = "待删除路线版本号不能为空")
        @PositiveOrZero(message = "待删除路线版本号不能小于 0")
        private Integer version;
    }
}
