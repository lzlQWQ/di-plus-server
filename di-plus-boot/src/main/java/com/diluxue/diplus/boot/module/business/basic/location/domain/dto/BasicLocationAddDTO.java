package com.diluxue.diplus.boot.module.business.basic.location.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;

/**
 * 库位新增资料。
 * @author lzl
 */
@Data
@FieldResource(value = "basicLocation", purpose = FieldResource.Purpose.CREATE)
public class BasicLocationAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 所属仓库。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(requiredOnCreate = true)
    @NotNull
    @Positive
    private Long warehouseId;

    /** 库位编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(max = 50)
    private String code;

    /** 库位名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(requiredOnCreate = true)
    @NotBlank(message = "库位名称不能为空")
    @Size(max = 100)
    private String name;

    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(requireEditWhen = false)
    private Boolean enabled;

    /** 是否空箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean isEmptyBox;

    /** 是否补空箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean replenishEmptyBox;

    /** 料箱回库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private Boolean boxBackToWarehouse;

    /** 容量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero
    private Integer capacityQty;

    /** 货架号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero
    private Integer shelfNo;

    /** 层号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero
    private Integer layerNo;

    /** 层高。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @PositiveOrZero
    private Integer layerHeight;

    /** 客户。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private List<@NotNull @Positive Long> customerIds;

    /** 物料。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    private List<@NotNull @Positive Long> accessoryIds;
}
