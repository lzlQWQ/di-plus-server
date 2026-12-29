package com.diluxue.diplus.boot.module.business.process.category.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 工序分类编辑请求参数。
 *
 * <p>{@code id} 与 {@code version} 归属默认校验组；其余 10 项业务属性归属 {@link FieldAccess.Update} 校验组。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_CATEGORY, purpose = FieldResource.Purpose.UPDATE)
public class ProcessCategoryUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 工序分类主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "工序分类 ID 不能为空")
    @Positive(message = "工序分类 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 上级分类 ID（0 或 null 表示移至顶级，变更时执行防环校验）。 */
    @Schema(description = "上级分类 ID（0 表示顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(groups = FieldAccess.Update.class, message = "上级分类 ID 不能为负数")
    private Long parentId;

    /** 分类编码（按修改权编辑，改码后标记为手填）。 */
    @Schema(description = "分类编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "分类编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 64, message = "分类编码最多 64 字符")
    private String code;

    /** 分类名称（同上级唯一）。 */
    @Schema(description = "分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "分类名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "分类名称最多 100 字符")
    private String name;

    /** 同级排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /**
     * 是否样衣工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否样衣工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否样衣工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否样衣工序取值不合法")
    private Integer isSampleIe;

    /**
     * 是否样衣额外工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否样衣额外工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否样衣额外工序取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否样衣额外工序取值不合法")
    private Integer isSampleAddIe;

    /** 关联部门 ID 有序集合。 */
    @Schema(description = "关联部门 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(groups = FieldAccess.Update.class, message = "部门 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "部门 ID 必须为正数") Long> departmentIds;

    /** 关联款号 ID 有序集合。 */
    @Schema(description = "关联款号 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(groups = FieldAccess.Update.class, message = "款号 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "款号 ID 必须为正数") Long> itemIds;

    /** 关联款号分类 ID 有序集合。 */
    @Schema(description = "关联款号分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(groups = FieldAccess.Update.class, message = "款号分类 ID 不能为空")
            @Positive(groups = FieldAccess.Update.class, message = "款号分类 ID 必须为正数") Long> itemCategoryIds;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备注最多 255 字符")
    private String remark;
}
