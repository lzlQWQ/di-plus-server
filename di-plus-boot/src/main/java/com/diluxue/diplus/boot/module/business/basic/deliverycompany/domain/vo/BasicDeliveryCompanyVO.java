package com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.vo;

import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 送货公司档案授权输出。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicDeliveryCompany", purpose = FieldResource.Purpose.OUTPUT, name = "送货公司档案")
public class BasicDeliveryCompanyVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 公司编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司编码", editable = true, order = 2)
    private String code;

    /** 公司名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司名称", editable = true, order = 3)
    private String name;

    /** 公司分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司分类", editable = true, order = 4)
    private Long categoryId;

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 5)
    private String shortName;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 6)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 7)
    private String linkTel;

    /** 公司地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司地址", editable = true, order = 8)
    private String address;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 9)
    private String nameEn;

    /** 英文地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文地址", editable = true, order = 10)
    private String addressEn;

    /** 商业识别号（BIM）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "商业识别号（BIM）", editable = true, order = 11)
    private String bim;

    /** 税号（TIN）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税号（TIN）", editable = true, order = 12)
    private String tin;

    /** 公司印章。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司印章", editable = true, order = 13)
    private Long sealFileId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 14)
    private String remark;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 15)
    private Boolean disabledFlag;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String categoryName;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sealFileId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private FileVO seal;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 52)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 53)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 54)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 55)
    private LocalDateTime updateTime;

    /** 新增专用字段授权目录。查询与编辑使用主视图的字段，导入与复制走新增授权。 */
    @FieldResource(value = "basicDeliveryCompanyCreate", purpose = FieldResource.Purpose.OUTPUT, name = "送货公司档案·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司编码", editable = true, order = 101)
        private Boolean code;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司名称", editable = true, order = 102)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司分类", editable = true, order = 103)
        private Boolean categoryId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 104)
        private Boolean shortName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 105)
        private Boolean linkName;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 106)
        private Boolean linkTel;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司地址", editable = true, order = 107)
        private Boolean address;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 108)
        private Boolean nameEn;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文地址", editable = true, order = 109)
        private Boolean addressEn;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "商业识别号（BIM）", editable = true, order = 110)
        private Boolean bim;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税号（TIN）", editable = true, order = 111)
        private Boolean tin;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司印章", editable = true, order = 112)
        private Boolean sealFileId;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 113)
        private Boolean remark;
    }
}
