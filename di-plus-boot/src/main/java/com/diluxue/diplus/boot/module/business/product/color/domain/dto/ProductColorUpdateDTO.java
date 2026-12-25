package com.diluxue.diplus.boot.module.business.product.color.domain.dto;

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
 * 颜色档案编辑参数。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productColor", purpose = FieldResource.Purpose.UPDATE)
public class ProductColorUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "主键 ID不能为空")
    @Positive(message = "主键 ID必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "乐观锁版本号不能为空")
    @PositiveOrZero(message = "乐观锁版本号不能小于零")
    private Integer version;

    /** 颜色分类 ID。 */
    @Schema(description = "颜色分类 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "颜色分类 ID不能为空", groups = FieldAccess.Update.class)
    @Positive(message = "颜色分类 ID必须为正数", groups = FieldAccess.Update.class)
    private Long categoryId;

    /** 颜色编码。 */
    @Schema(description = "颜色编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "颜色编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 64, message = "颜色编码最多 64 字符", groups = FieldAccess.Update.class)
    private String code;

    /** 颜色名称。 */
    @Schema(description = "颜色名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "颜色名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "颜色名称最多 160 字符", groups = FieldAccess.Update.class)
    private String name;

    /** 英文名。 */
    @Schema(description = "英文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "英文名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 繁体中文名。 */
    @Schema(description = "繁体中文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "繁体中文名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameTw;

    /** 越南语名。 */
    @Schema(description = "越南语名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "越南语名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameVi;

    /** 日文名。 */
    @Schema(description = "日文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "日文名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameJa;

    /** 客户色号。 */
    @Schema(description = "客户色号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "客户色号最多 64 字符", groups = FieldAccess.Update.class)
    private String customerColorCode;

    /** 客户色名。 */
    @Schema(description = "客户色名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "客户色名最多 160 字符", groups = FieldAccess.Update.class)
    private String customerColorName;

    /** 色图文件 ID。 */
    @Schema(description = "色图文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "色图文件 ID必须为正数", groups = FieldAccess.Update.class)
    private Long imageFileId;

    /** 常用色标记。 */
    @Schema(description = "常用色标记")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "常用色标记不能为空", groups = FieldAccess.Update.class)
    private Boolean commonFlag;

    /** 排序号。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "排序号不能为空", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "排序号不能小于零", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /**
     * 颜色审核状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/22
     */
    @Data
    @Schema(name = "ProductColorApproval")
    public static class Approval {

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

        /** 颜色审核状态。 */
        @Schema(description = "颜色审核状态")
        @NotNull(message = "目标状态不能为空")
        private Boolean approvedFlag;
    }

    /**
     * 颜色档案停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/22
     */
    @Data
    @Schema(name = "ProductColorStatus")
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
