package com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo;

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
 * 送货公司分类授权输出。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicDeliveryCategory", purpose = FieldResource.Purpose.OUTPUT, name = "送货公司分类")
public class BasicDeliveryCategoryVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 分类编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 2)
    private String code;

    /** 分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 3)
    private String name;

    /** 上级分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 4)
    private Long parentId;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 5)
    private Boolean disabledFlag;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String parentName;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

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
    @FieldResource(value = "basicDeliveryCategoryCreate", purpose = FieldResource.Purpose.OUTPUT, name = "送货公司分类·新增")
    public static class Creation {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 101)
        private Boolean code;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 102)
        private Boolean name;

        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 103)
        private Boolean parentId;
    }
}
