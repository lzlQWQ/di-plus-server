package com.diluxue.diplus.boot.module.business.basic.transport.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 运输方式档案新增输入。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicTransportCreate", purpose = FieldResource.Purpose.CREATE)
public class BasicTransportAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 运输方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查运输方式")
    @Size(max = 100, message = "请检查运输方式")
    private String name;

    /** 到货天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.PositiveOrZero(message = "请检查到货天数")
    private Integer arrivalDays;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注")
    private String remark;

}
