package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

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
 * 加工类型新增请求参数，静态绑定 {@code partnerFactoryType} 字段资源。
 *
 * <p>固定写入专管字典目录 {@code partner_factory_type}，不接受调用方指定字典目录。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerFactoryType", purpose = FieldResource.Purpose.CREATE)
public class PartnerFactoryTypeAddDTO {

    /** 加工类型名称，新建时必填。 */
    @Schema(description = "加工类型名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "加工类型名称不能为空")
    @Size(max = 100, message = "加工类型名称最多 100 个字符")
    private String name;

    /** 排序号，数值越小越靠前，未传时默认 0。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "排序号不能小于 0")
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "备注最多 500 个字符")
    private String remark;
}
