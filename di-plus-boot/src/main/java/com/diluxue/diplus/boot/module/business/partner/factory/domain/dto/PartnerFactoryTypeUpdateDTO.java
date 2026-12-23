package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 加工类型编辑与删除请求参数，静态绑定 {@code partnerFactoryType} 字段资源。
 *
 * <p>由于底层 {@code dict_data} 表不含乐观锁版本号列，编辑与删除均须通过
 * {@code originalName}、{@code originalSortOrder}、{@code originalRemark} 提交当前账号可见字段的原值，
 * 服务端锁行后逐项比对防并发覆写，同时禁止提交无查看权字段的原值进行探测。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerFactoryType", purpose = FieldResource.Purpose.UPDATE)
public class PartnerFactoryTypeUpdateDTO {

    /** 加工类型主键 ID。 */
    @Schema(description = "加工类型主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "加工类型 ID 不能为空")
    @Positive(message = "加工类型 ID 必须为正数")
    private Long id;

    /** 原加工类型名称（并发原值核对，仅当操作人有 name 查看权时提交）。 */
    @Schema(description = "原加工类型名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 100, message = "原加工类型名称最多 100 个字符")
    private String originalName;

    /** 原排序号（并发原值核对，仅当操作人有 sortOrder 查看权时提交）。 */
    @Schema(description = "原排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @PositiveOrZero(message = "原排序号不能小于 0")
    private Integer originalSortOrder;

    /** 原备注（并发原值核对，仅当操作人有 remark 查看权时提交）。 */
    @Schema(description = "原备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 500, message = "原备注最多 500 个字符")
    private String originalRemark;

    /** 目标加工类型名称（仅编辑端点允许）。 */
    @Schema(description = "加工类型名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "加工类型名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "加工类型名称最多 100 个字符", groups = FieldAccess.Update.class)
    private String name;

    /** 目标排序号（仅编辑端点允许）。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "排序号不能为空", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "排序号不能小于 0", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 目标备注（仅编辑端点允许）。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "备注最多 500 个字符", groups = FieldAccess.Update.class)
    private String remark;
}
