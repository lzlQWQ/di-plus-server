package com.diluxue.diplus.boot.module.business.process.category.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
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
 * 工序分类新增请求参数。
 *
 * <p>仅 {@code name} 为新建必填项（{@code requiredOnCreate = true}）；{@code parentId} 留空或 0 表示顶级分类；
 * {@code code} 留空自动发 18 位 {@code PC} 编号并锁定。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProcessEnums.RESOURCE_PROCESS_CATEGORY, purpose = FieldResource.Purpose.CREATE)
public class ProcessCategoryAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 上级分类 ID（留空或 0 表示顶级分类）。 */
    @Schema(description = "上级分类 ID（0 或留空表示顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "上级分类 ID 不能为负数")
    private Long parentId;

    /** 分类编码（留空自动发 PC 码，手填按原文去首尾空白保存）。 */
    @Schema(description = "分类编码（留空自动发 PC 码）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "分类编码最多 64 字符")
    private String code;

    /** 分类名称（新建唯一必填项）。 */
    @Schema(description = "分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 100, message = "分类名称最多 100 字符")
    private String name;

    /** 同级排序号（留空取同级最大排序号加 1）。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /**
     * 是否样衣工序（0 否、1 是；默认 0）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否样衣工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "是否样衣工序取值不合法")
    @Max(value = 1, message = "是否样衣工序取值不合法")
    private Integer isSampleIe;

    /**
     * 是否样衣额外工序（0 否、1 是；默认 0）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    @Schema(description = "是否样衣额外工序：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "是否样衣额外工序取值不合法")
    @Max(value = 1, message = "是否样衣额外工序取值不合法")
    private Integer isSampleAddIe;

    /** 关联部门 ID 有序集合。 */
    @Schema(description = "关联部门 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(message = "部门 ID 不能为空") @Positive(message = "部门 ID 必须为正数") Long> departmentIds;

    /** 关联款号 ID 有序集合（同一有效款号全局独占）。 */
    @Schema(description = "关联款号 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(message = "款号 ID 不能为空") @Positive(message = "款号 ID 必须为正数") Long> itemIds;

    /** 关联款号分类 ID 有序集合。 */
    @Schema(description = "关联款号分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(message = "款号分类 ID 不能为空") @Positive(message = "款号分类 ID 必须为正数") Long> itemCategoryIds;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "备注最多 255 字符")
    private String remark;
}
