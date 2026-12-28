package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.Map;
import java.util.List;
import lombok.Data;

/**
 * 套装规格对照展示模型。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productSetSku", name = "套装规格对照", purpose = FieldResource.Purpose.OUTPUT)
public class ProductSetSkuVO implements DetailColumn {

    /** 套装规格对照动态列，按对照行主键存取。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;

    /** 主键 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long id;

    /** 套装 SKU 的 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long setSkuId;

    /** 套装组成行 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long partId;

    /** 实际子 SKU 的 ID。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long childSkuId;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
}
