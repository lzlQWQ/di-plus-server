package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

/**
 * 款号客户展示模型，逐列接入子资源 {@code productItemCustomer} 字段权限并跨资源映射客户码名。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "productItemCustomer", name = "款号客户", purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemCustomerVO implements DetailColumn {
    /** 明细动态列，空数组表示显式清空，未提交的键保留原值。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY)
    @lombok.EqualsAndHashCode.Exclude
    @lombok.ToString.Exclude
    private java.util.Map<String,java.util.List<String>> rowExtensions;


    /** 款号客户关系主键 ID，仅用于行定位。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;

    /** 所属款号 ID，仅用于归属定位。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemId;

    /** 关联客户档案 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long customerId;

    /** 关联客户编码，跨资源沿用客户档案编码查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "customer", value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String customerCode;

    /** 关联客户名称，跨资源沿用客户档案名称查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "customer", value = "name")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String customerName;

    /** 该客户使用的客户款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户款号", editable = true, order = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String customerItemCode;

    /** 该客户使用的客户款名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户款名", editable = true, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String customerItemName;

    /** 是否为主客户标记。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主客户标记", editable = true, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean primaryFlag;

    /** 乐观锁版本号，仅用于并发编辑校验。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
}
