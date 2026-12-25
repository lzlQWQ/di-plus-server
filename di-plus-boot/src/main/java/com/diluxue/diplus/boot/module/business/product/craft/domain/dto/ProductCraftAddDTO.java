package com.diluxue.diplus.boot.module.business.product.craft.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 工艺说明新增请求参数。
 *
 * <p>{@code categoryId} 与 {@code name} 为新建必填项（{@code requiredOnCreate = true}）；
 * {@code code} 留空自动发 {@code CR} 编号。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_CRAFT, purpose = FieldResource.Purpose.CREATE)
public class ProductCraftAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 所属工艺说明分类 ID（必填）。 */
    @Schema(description = "所属工艺说明分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "所属分类不能为空")
    @Positive(message = "所属分类 ID 必须为正数")
    private Long categoryId;

    /** 工艺说明编码（留空自动发 CR 码）。 */
    @Schema(description = "工艺说明编码（留空自动生成 CR 编号）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "工艺说明编码最多 50 字符")
    private String code;

    /** 工艺说明名称（必填）。 */
    @Schema(description = "工艺说明名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "工艺说明名称不能为空")
    @Size(max = 100, message = "工艺说明名称最多 100 字符")
    private String name;

    /** 工艺描述（多行纯文本，最长 2,000 字符）。 */
    @Schema(description = "工艺描述")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 2000, message = "工艺描述最多 2000 字符")
    private String description;

    /** 受保护图片文件 ID 有序数组（最多 20 张）。 */
    @Schema(description = "图片文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 20, message = "单条工艺说明最多关联 20 张图片")
    private List<@NotNull(message = "图片文件 ID 不能为空") @Positive(message = "图片文件 ID 必须为正数") Long> imageFileIds;

    /** 受保护附件文件 ID 有序数组（最多 20 个）。 */
    @Schema(description = "附件文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 20, message = "单条工艺说明最多关联 20 个附件")
    private List<@NotNull(message = "附件文件 ID 不能为空") @Positive(message = "附件文件 ID 必须为正数") Long> attachmentFileIds;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "备注最多 500 字符")
    private String remark;
}
