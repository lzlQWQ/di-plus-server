package com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import java.util.Map;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 新增托盘，编码留空时发号。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicPalletCreate", purpose = FieldResource.Purpose.CREATE)
public class PalletAddDTO {


    /** 托盘编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50)
    private String code;

    /** 托盘名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive
    private Long warehouseId;

    /** 库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive
    private Long locationId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;

    /** 主档动态值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

}
