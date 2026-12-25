package com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 尺码组新增参数。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productSizeGroup", purpose = FieldResource.Purpose.CREATE)
public class ProductSizeGroupAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 组编码。 */
    @Schema(description = "组编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "组编码最多 64 字符")
    private String code;

    /** 组名称。 */
    @Schema(description = "组名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "组名称不能为空")
    @Size(max = 160, message = "组名称最多 160 字符")
    private String name;

    /** 尺码组类型。 */
    @Schema(description = "尺码组类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 1, message = "尺码组类型无效")
    @Max(value = 5, message = "尺码组类型无效")
    private Integer groupType;

    /** 排序号。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "排序号不能小于零")
    private Integer sortOrder;
}
