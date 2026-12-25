package com.diluxue.diplus.boot.module.business.product.craft.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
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
 * 工艺说明列表与详情共用视图对象，定义 {@code productCraft} 字段权限目录。
 *
 * <p>仅 {@code id} 与 {@code version} 为 {@code PLAIN}；7 项业务字段支持查看与修改，4 项审计字段仅查看；
 * {@code categoryName} 跨资源映射 {@code productCraftCategory.name}；图片与附件元数据不含直链 URL，
 * 统一经业务受控流式接口读取。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_CRAFT, name = "工艺说明", purpose = FieldResource.Purpose.OUTPUT)
public class ProductCraftVO implements UserService.AuditRow {

    /** 工艺说明主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 所属工艺说明分类 ID。 */
    @Schema(description = "所属工艺说明分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属分类", editable = true, order = 1)
    private Long categoryId;

    /** 所属工艺说明分类名称（跨资源沿用 {@code productCraftCategory.name} 查看权）。 */
    @Schema(description = "所属分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProductArchiveEnums.RESOURCE_CRAFT_CATEGORY, value = "name")
    private String categoryName;

    /** 工艺说明编码（留空自动发 CR 码）。 */
    @Schema(description = "工艺说明编码")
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

    /** 工艺说明名称（必填）。 */
    @Schema(description = "工艺说明名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 3)
    private String name;

    /** 工艺描述（多行纯文本）。 */
    @Schema(description = "工艺描述")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺描述", editable = true, order = 4)
    private String description;

    /** 受保护图片文件 ID 有序数组。 */
    @Schema(description = "图片文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片", editable = true, order = 5)
    private List<Long> imageFileIds;

    /** 受保护图片元数据列表（沿用 {@code imageFileIds} 查看权，不含直链 URL）。 */
    @Schema(description = "图片元数据列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileIds")
    private List<FileItem> imageFiles;

    /** 受保护附件文件 ID 有序数组。 */
    @Schema(description = "附件文件 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件", editable = true, order = 6)
    private List<Long> attachmentFileIds;

    /** 受保护附件元数据列表（沿用 {@code attachmentFileIds} 查看权，不含直链 URL）。 */
    @Schema(description = "附件元数据列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentFileIds")
    private List<FileItem> attachmentFiles;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
    private String remark;

    /** 创建人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 8)
    private Long createBy;

    /** 创建人姓名（沿用 {@code createBy} 查看权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 9)
    private LocalDateTime createTime;

    /** 更新人用户 ID（普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 10)
    private Long updateBy;

    /** 更新人姓名（沿用 {@code updateBy} 查看权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 11)
    private LocalDateTime updateTime;

    /**
     * 受保护文件轻量元数据项（仅含展示用基础元信息，严禁暴露存储对象键与直链 URL）。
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
