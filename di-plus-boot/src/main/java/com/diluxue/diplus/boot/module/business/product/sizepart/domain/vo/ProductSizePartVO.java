package com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 尺寸部位档案汇总列表与矩阵行共用视图对象，定义 {@code productSizePart} 字段权限目录。
 *
 * <p>仅 {@code id} 与 {@code version} 为 {@code PLAIN}；16 项业务字段支持查看与修改，4 项审计字段仅查看；
 * {@code categoryName} 跨资源映射 {@code productSizePartCategory.name}。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_SIZE_PART, name = "尺寸部位档案", purpose = FieldResource.Purpose.OUTPUT)
public class ProductSizePartVO implements UserService.AuditRow {

    /** 尺寸部位主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 所属尺寸部位分类 ID。 */
    @Schema(description = "所属尺寸部位分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属分类", editable = true, order = 1)
    private Long categoryId;

    /** 所属尺寸部位分类名称（跨资源沿用 {@code productSizePartCategory.name} 查看权）。 */
    @Schema(description = "所属分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, value = "name")
    private String categoryName;

    /** 尺寸部位编码（留空自动发 ZP 码，分类内唯一）。 */
    @Schema(description = "尺寸部位编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 2)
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

    /** 尺寸部位名称（必填）。 */
    @Schema(description = "尺寸部位名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 3)
    private String name;

    /** 计量单位（默认 cm）。 */
    @Schema(description = "单位")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = true, order = 4)
    private String unit;

    /** 测量方法。 */
    @Schema(description = "测量方法")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "测量方法", editable = true, order = 5)
    private String measureMethod;

    /** 正误差（允许负值）。 */
    @Schema(description = "正误差")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正误差", editable = true, order = 6)
    private BigDecimal positiveError;

    /** 负误差（允许负值）。 */
    @Schema(description = "负误差")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "负误差", editable = true, order = 7)
    private BigDecimal negativeError;

    /** 误差文本。 */
    @Schema(description = "误差文本")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "误差文本", editable = true, order = 8)
    private String errorText;

    /** 允许公差。 */
    @Schema(description = "允许公差")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许公差", editable = true, order = 9)
    private String permissibleTolerance;

    /** 前跳规则（允许负值）。 */
    @Schema(description = "前跳规则")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "前跳规则", editable = true, order = 10)
    private BigDecimal preSkipRule;

    /** 后跳规则（允许负值）。 */
    @Schema(description = "后跳规则")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "后跳规则", editable = true, order = 11)
    private BigDecimal nextSkipRule;

    /** 位置备注。 */
    @Schema(description = "位置备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "位置备注", editable = true, order = 12)
    private String locationRemark;

    /** 测量图受保护文件 ID。 */
    @Schema(description = "测量图文件 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "测量图", editable = true, order = 13)
    private Long measureImageFileId;

    /** 测量图元数据（沿用 {@code measureImageFileId} 查看权）。 */
    @Schema(description = "测量图元数据")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "measureImageFileId")
    private ProductSizePartCategoryVO.FileItem measureImageFile;

    /**
     * 启用状态（0 停用、1 启用）。
     *
     * @see ProductArchiveEnums.EnableStatus
     */
    @Schema(description = "启用状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用状态", editable = true, order = 14)
    private Integer status;

    /** 分类内排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 15)
    private Integer sortOrder;

    /** 尺码明细列表（包含各尺码尺寸值与明细跳码值）。 */
    @Schema(description = "尺码明细列表")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码明细", editable = true, order = 16)
    private List<ProductSizePartValueItemVO> sizeValues;

    /** 创建人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 17)
    private Long createBy;

    /** 创建人姓名（沿用 {@code createBy} 查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 18)
    private LocalDateTime createTime;

    /** 更新人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 19)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code updateBy} 查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 20)
    private LocalDateTime updateTime;
}
