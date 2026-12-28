package com.diluxue.diplus.boot.module.business.customer.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

import java.util.List;
import java.util.Map;

/** 客户可见范围内的收货地址。 */
@Data
@FieldResource(value = "customer", name = "客户档案", purpose = FieldResource.Purpose.OUTPUT)
public class CustomerAddressVO implements DetailColumn {
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, value = "shippingAddress", name = "收货地址·地址", editable = true, order = 98)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String shippingAddress;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, value = "shippingPreferred", name = "收货地址·默认", editable = true, order = 99)
    private Boolean preferred;

    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;
}
