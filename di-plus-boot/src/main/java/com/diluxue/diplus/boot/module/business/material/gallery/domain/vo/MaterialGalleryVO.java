package com.diluxue.diplus.boot.module.business.material.gallery.domain.vo;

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
 * 材质图册分页、详情共用的授权输出。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "materialGallery", name = "材质图册", purpose = FieldResource.Purpose.OUTPUT)
public class MaterialGalleryVO implements PageDesignService.Row, UserService.ApprovedRow {

    /** 档案主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 所属分类的真实主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属分类", editable = true, order = 1)
    private Long categoryId;

    /** 所属分类的授权显示文字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryLabel;

    /** 材质名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材质名称", editable = true, order = 2)
    private String name;

    /** 只表示是否有已绑定私有附件，不包含原件或地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片", editable = true, order = 3)
    private Boolean picture;

    /** 当前原件的受控扩展名，取值见 {@link MaterialGalleryFormat}。不回显原始文件名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "picture")
    private String pictureType;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
    private String remark;

    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 5)
    private String status;

    /** 审核人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 6)
    private Long approvedBy;

    /** 审核人的授权显示文字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedBy")
    private String approvedByName;

    /** 审核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 7)
    private LocalDateTime approvedTime;

    /** 上传人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上传人", editable = false, order = 8)
    private String uploader;

    /** 上传时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上传时间", editable = false, order = 9)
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
    @FieldResource(value = "materialGalleryCreate", name = "材质图册·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 所属分类的真实主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属分类", editable = true, order = 101)
        private Boolean categoryId;

        /** 材质名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "材质名称", editable = true, order = 102)
        private Boolean name;

        /** 本次上传的受保护图片主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片", editable = true, order = 103)
        private Boolean picture;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 104)
        private Boolean remark;
    }
}
