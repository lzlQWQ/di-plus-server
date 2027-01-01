package com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto;

import com.diluxue.diplus.base.common.permission.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import com.diluxue.diplus.base.module.support.audit.security.*;
import lombok.Data;
import jakarta.validation.constraints.*;

/**
 * 草稿变更，只允许经字段合并的差异。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "stockIncoming", purpose = FieldResource.Purpose.UPDATE)
public class IncomingUpdateDTO {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    private Long id;
    /** 乐观锁版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 客户。 */
    @SerializeAsString
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    private Long customerId;
    /** 保管仓库。 */
    @SerializeAsString
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    private Long warehouseId;
    /** 本厂外发工序。 */
    @SerializeAsString
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = FieldAccess.Update.class)
    private Long processId;
    /** 专用来料加工工序，按主键和选择顺序传入，不可用本厂工序或客户说明替代。 */
    @SerializeElementsAsString
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private List<@NotNull @Positive Long> incomingProcessIds;
    /** 客户款号。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String customerItem;
    /** 单位。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 20, groups = FieldAccess.Update.class)
    private String unit;
    /** 合同号。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String contractNo;
    /** 工艺说明。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String processRemark;
    /** 部位。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 60, groups = FieldAccess.Update.class)
    private String part;
    /** 加工单价。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    @Digits(integer = 12, fraction = 6, groups = FieldAccess.Update.class)
    private BigDecimal price;
    /** 业务日期。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class)
    private LocalDate date;
    /** 单据数量。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @Digits(integer = 12, fraction = 6, groups = FieldAccess.Update.class)
    private BigDecimal quantity;
    /** 备注。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;
    /** 收货条码。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, groups = FieldAccess.Update.class)
    private String barcode;
    /** 色号。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 60, groups = FieldAccess.Update.class)
    private String colorCode;
    /** 尺码。 */
    @FieldProperty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 60, groups = FieldAccess.Update.class)
    private String sizeCode;
    /** 自定义字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 流转不开放业务字段写入。 */
    public record Transition(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}
}
