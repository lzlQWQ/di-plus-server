package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 款号品牌整组保存时的行数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductItemBrandUpdateDTO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 主键 ID。 */
    @Positive
    @SerializeAsString
    private Long id;

    /** 品牌 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @SerializeAsString
    private Long brandId;

    /** 主选标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean primaryFlag;

    /** 乐观锁版本号。 */
    @PositiveOrZero
    private Integer version;
}
