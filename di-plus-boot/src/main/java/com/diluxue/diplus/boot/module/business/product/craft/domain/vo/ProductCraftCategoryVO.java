package com.diluxue.diplus.boot.module.business.product.craft.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工艺说明分类树与详情共用视图对象，定义 {@code productCraftCategory} 字段权限目录。
 *
 * <p>仅 {@code id}、{@code version} 与 {@code children} 为 {@code PLAIN}，5 项业务字段可查看与修改，
 * 4 项审计字段仅支持查看；{@code parentName} 复用自身 {@code name} 查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, name = "工艺说明分类", purpose = FieldResource.Purpose.OUTPUT)
public class ProductCraftCategoryVO implements UserService.AuditRow {

    /** 分类主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 上级分类 ID（0 表示顶级无虚拟根）。 */
    @Schema(description = "上级分类 ID（0 为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 1)
    private Long parentId;

    /** 上级分类名称（复用自身 {@code name} 查看权）。 */
    @Schema(description = "上级分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String parentName;

    /** 分类编码（留空自动生成 CF 编号）。 */
    @Schema(description = "分类编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 2)
    private String code;

    /**
     * 是否系统自动编号（0 否、1 是；随 {@code code} 查看权返回）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 分类名称（同上级唯一必填）。 */
    @Schema(description = "分类名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 3)
    private String name;

    /** 同级排序号（非负整数）。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 4)
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
    private String remark;

    /** 创建人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 6)
    private Long createBy;

    /** 创建人姓名（沿用 {@code createBy} 审计查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 7)
    private LocalDateTime createTime;

    /** 更新人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 8)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code updateBy} 审计查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 9)
    private LocalDateTime updateTime;

    /** 子分类节点列表（树结构容器，不单独受字段权限控制）。 */
    @Schema(description = "子分类列表")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<ProductCraftCategoryVO> children;
}
