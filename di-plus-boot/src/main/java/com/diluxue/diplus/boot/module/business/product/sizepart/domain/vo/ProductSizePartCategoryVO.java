package com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo;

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
 * 尺寸部位分类树与详情共用视图对象，定义 {@code productSizePartCategory} 字段权限目录。
 *
 * <p>仅 {@code id}、{@code version} 与 {@code children} 为 {@code PLAIN}；10 项业务字段支持查看与修改，
 * 4 项审计字段仅查看；{@code sizeGroupName} 跨资源映射 {@code productSizeGroup.name}，
 * {@code baseSizeCode}/{@code baseSizeName} 跨资源映射 {@code productSize.code}/{@code name}。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, name = "尺寸部位分类", purpose = FieldResource.Purpose.OUTPUT)
public class ProductSizePartCategoryVO implements UserService.AuditRow {

    /** 分类主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 上级分类 ID（0 表示顶级）。 */
    @Schema(description = "上级分类 ID（0 为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 1)
    private Long parentId;

    /** 上级分类名称（复用自身 {@code name} 查看权）。 */
    @Schema(description = "上级分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String parentName;

    /** 分类编码（留空自动发 ZC 码）。 */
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

    /** 关联尺码组 ID。 */
    @Schema(description = "关联尺码组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码组", editable = true, order = 4)
    private Long sizeGroupId;

    /** 关联尺码组名称（跨资源沿用 {@code productSizeGroup.name} 查看权）。 */
    @Schema(description = "关联尺码组名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productSizeGroup", value = "name")
    private String sizeGroupName;

    /** 基准尺码 ID。 */
    @Schema(description = "基准尺码 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基准尺码", editable = true, order = 5)
    private Long baseSizeId;

    /** 基准尺码编码（跨资源沿用 {@code productSize.code} 查看权）。 */
    @Schema(description = "基准尺码编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productSize", value = "code")
    private String baseSizeCode;

    /** 基准尺码名称（跨资源沿用 {@code productSize.name} 查看权）。 */
    @Schema(description = "基准尺码名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productSize", value = "name")
    private String baseSizeName;

    /**
     * 是否开启明细跳码（0 否、1 是）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    @Schema(description = "是否开启明细跳码：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否明细跳码", editable = true, order = 6)
    private Integer detailSkipFlag;

    /** 正面测量示意图受保护文件 ID。 */
    @Schema(description = "正面测量示意图文件 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正面测量示意图", editable = true, order = 7)
    private Long frontImageFileId;

    /** 正面测量示意图元数据（沿用 {@code frontImageFileId} 查看权）。 */
    @Schema(description = "正面测量示意图元数据")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "frontImageFileId")
    private FileItem frontImageFile;

    /** 背面测量示意图受保护文件 ID。 */
    @Schema(description = "背面测量示意图文件 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "背面测量示意图", editable = true, order = 8)
    private Long backImageFileId;

    /** 背面测量示意图元数据（沿用 {@code backImageFileId} 查看权）。 */
    @Schema(description = "背面测量示意图元数据")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "backImageFileId")
    private FileItem backImageFile;

    /** 同级排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 9)
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
    private String remark;

    /** 创建人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 11)
    private Long createBy;

    /** 创建人姓名（沿用 {@code createBy} 查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 12)
    private LocalDateTime createTime;

    /** 更新人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 13)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code updateBy} 查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 14)
    private LocalDateTime updateTime;

    /** 子分类节点列表（树结构容器）。 */
    @Schema(description = "子分类列表")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<ProductSizePartCategoryVO> children;

    /**
     * 受保护测量图轻量元数据项（严禁暴露存储对象键与直链 URL）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class FileItem {

        /** 公共文件主键 ID。 */
        @Schema(description = "文件 ID")
        @SerializeAsString
        private Long id;

        /** 原始文件名。 */
        @Schema(description = "文件名")
        private String fileName;

        /** 文件大小（字节）。 */
        @Schema(description = "文件大小（字节）")
        private Long fileSize;

        /** 文件扩展名或类型。 */
        @Schema(description = "文件类型")
        private String fileType;
    }
}
