package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 套装组成整组保存时的行数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductSetPartUpdateDTO implements DetailColumn {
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

    /** 子款款号 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @SerializeAsString
    private Long childItemId;

    /** 每套用量（子款计量单位）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    private Integer quantity;

    /** 主件标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean primaryFlag;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @PositiveOrZero
    private Integer version;

    /** 内建子款款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64)
    private String childCode;

    /** 内建子款款名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String childName;
}
