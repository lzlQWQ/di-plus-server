package com.diluxue.diplus.boot.module.business.basic.location.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;

/**
 * 库位修改资料与专用动作。
 * @author lzl
 */
@Data
@FieldResource(value = "basicLocation", purpose = FieldResource.Purpose.UPDATE)
public class BasicLocationUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Edit.class)
    @Positive(groups = Edit.class)
    private Long id;

    /** 并发校验版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Edit.class)
    @PositiveOrZero(groups = Edit.class)
    private Integer version;

    /** 库位编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotBlank(message = "库位编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String code;

    /** 库位名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotBlank(message = "库位名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 100, groups = FieldAccess.Update.class)
    private String name;

    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean enabled;

    /** 是否空箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean isEmptyBox;

    /** 是否补空箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean replenishEmptyBox;

    /** 料箱回库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean boxBackToWarehouse;

    /** 容量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer capacityQty;

    /** 货架号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer shelfNo;

    /** 层号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer layerNo;

    /** 层高。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer layerHeight;

    /** 客户。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private List<@NotNull @Positive Long> customerIds;

    /** 物料。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @NotNull(groups = FieldAccess.Update.class)
    private List<@NotNull @Positive Long> accessoryIds;

    /** 批量操作的原仓。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Batch.class)
    @Positive
    private Long warehouseId;

    /** 逐项定位及版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotEmpty(groups = Batch.class)
    private List<@NotNull @Valid Row> rows;

    /** 移仓目标。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = Move.class)
    @Positive
    private Long targetWarehouseId;

    /** 批量空箱标志。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(groups = EmptyBox.class)
    private Boolean emptyBox;

    /** 单笔修改。 */
    public interface Edit {}

    /** 所有批量动作。 */
    public interface Batch {}

    /** 跨仓移动。 */
    public interface Move extends Batch {}

    /** 批量空箱设置。 */
    public interface EmptyBox extends Batch {}

    /** 一个待操作的库位及其原版本。 */
    public record Row(@SerializeAsString @NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version) {}
}
