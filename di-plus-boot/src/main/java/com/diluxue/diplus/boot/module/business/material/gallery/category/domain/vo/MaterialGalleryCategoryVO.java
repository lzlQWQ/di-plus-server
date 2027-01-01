package com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.business.material.gallery.constant.MaterialGalleryFormat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 材质分类分页、详情共用的授权输出。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "materialGalleryCategory", name = "材质分类", purpose = FieldResource.Purpose.OUTPUT)
public class MaterialGalleryCategoryVO implements PageDesignService.Row, UserService.AuditRow {

    /** 档案主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 上级分类的真实主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 1)
    private Long parentId;

    /** 上级分类的授权显示文字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentLabel;

    /** 分类编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 2)
    private String code;

    /** 分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 3)
    private String name;

    /** 排序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序", editable = true, order = 4)
    private Integer sortOrder;

    /** 只表示是否有已绑定私有附件，不包含原件或地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片", editable = true, order = 5)
    private Boolean picture;

    /** 当前原件的受控扩展名，取值见 {@link MaterialGalleryFormat}。不回显原始文件名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "picture")
    private String pictureType;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
    private String remark;

    /** 上传人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上传人", editable = false, order = 7)
    private String uploader;

    /** 上传时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上传时间", editable = false, order = 8)
    private LocalDateTime uploadedAt;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 31)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 32)
    private LocalDateTime updateTime;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 41)
    private Long createBy;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 42)
    private Long updateBy;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 新增填写权与编辑权独立，移类另受移类权限约束。
     * @author Codex
     * @since 2026/12/31
     */
    @FieldResource(value = "materialGalleryCategoryCreate", name = "材质分类·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 上级分类的真实主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 101)
        private Boolean parentId;

        /** 分类编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 102)
        private Boolean code;

        /** 分类名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 103)
        private Boolean name;

        /** 排序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序", editable = true, order = 104)
        private Boolean sortOrder;

        /** 本次上传的受保护图片主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片", editable = true, order = 105)
        private Boolean picture;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 106)
        private Boolean remark;
    }
}
