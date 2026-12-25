package com.diluxue.diplus.boot.module.business.product.standard.domain.dto;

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
 * 执行标准档案编辑输入。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "productStandard", purpose = FieldResource.Purpose.UPDATE)
public class ProductStandardUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 标准名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查标准名称", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "请检查标准名称", groups = FieldAccess.Update.class)
    private String name;

    /** 执行标准。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查执行标准", groups = FieldAccess.Update.class)
    @Size(max = 300, message = "请检查执行标准", groups = FieldAccess.Update.class)
    private String standard;

    /** 安全类别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查安全类别", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "请检查安全类别", groups = FieldAccess.Update.class)
    private String safe;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /**
     * 执行标准档案停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/24
     */
    @Data
    @Schema(name = "ProductStandardStatus")
    public static class Status {

        /** 主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "主键 ID不能为空")
        @Positive(message = "主键 ID必须为正数")
        private Long id;

        /** 乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "乐观锁版本号不能为空")
        @PositiveOrZero(message = "乐观锁版本号不能小于零")
        private Integer version;

        /** 停用状态。 */
        @Schema(description = "停用状态")
        @NotNull(message = "目标状态不能为空")
        private Boolean disabledFlag;
    }
}
