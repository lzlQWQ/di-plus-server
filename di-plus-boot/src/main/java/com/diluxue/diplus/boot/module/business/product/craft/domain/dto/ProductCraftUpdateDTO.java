package com.diluxue.diplus.boot.module.business.product.craft.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 工艺说明编辑请求参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_CRAFT, purpose = FieldResource.Purpose.UPDATE)
public class ProductCraftUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 工艺说明主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "工艺说明 ID 不能为空")
    @Positive(message = "工艺说明 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 所属工艺说明分类 ID。 */
    @Schema(description = "所属工艺说明分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class, message = "所属分类不能为空")
    @Positive(groups = FieldAccess.Update.class, message = "所属分类 ID 必须为正数")
    private Long categoryId;

    /** 工艺说明编码（按字段权限修改，不可清空）。 */
    @Schema(description = "工艺说明编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "工艺说明编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 50, message = "工艺说明编码最多 50 字符")
    private String code;

    /** 工艺说明名称。 */
    @Schema(description = "工艺说明名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "工艺说明名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "工艺说明名称最多 100 字符")
    private String name;

    /** 工艺描述。 */
    @Schema(description = "工艺描述")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 2000, message = "工艺描述最多 2000 字符")
    private String description;

    /** 受保护图片文件 ID 有序数组。 */
    @Schema(description = "图片文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 20, message = "单条工艺说明最多关联 20 张图片")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "图片文件 ID 不能为空") @Positive(groups = FieldAccess.Update.class, message = "图片文件 ID 必须为正数") Long> imageFileIds;

    /** 受保护附件文件 ID 有序数组。 */
    @Schema(description = "附件文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 20, message = "单条工艺说明最多关联 20 个附件")
    private List<@NotNull(groups = FieldAccess.Update.class, message = "附件文件 ID 不能为空") @Positive(groups = FieldAccess.Update.class, message = "附件文件 ID 必须为正数") Long> attachmentFileIds;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "备注最多 500 字符")
    private String remark;
}
