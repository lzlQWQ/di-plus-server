package com.diluxue.diplus.boot.module.business.material.category.domain.vo;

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
 * 物料分类授权输出。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "materialCategory", purpose = FieldResource.Purpose.OUTPUT, name = "物料分类")
public class MaterialCategoryVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 分类编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 2)
    private String code;

    /** 当前编码是否由系统发放，手动改码后转为否。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

    /** 分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 3)
    private String name;

    /** 英文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名", editable = true, order = 30)
    private String nameEn;

    /** 繁体中文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体中文名", editable = true, order = 31)
    private String nameTw;

    /** 越南语名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名", editable = true, order = 32)
    private String nameVi;

    /** 日文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名", editable = true, order = 33)
    private String nameJa;

    /** 分类合格线。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类合格线", editable = true, order = 34)
    private Integer qualifiedLine;

    /** 织法类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "织法类型", editable = true, order = 35)
    private Integer weaveType;

    /** 检验时间（分钟）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验时间（分钟）", editable = true, order = 36)
    private Integer inspectionMinutes;

    /** 需要备料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需要备料", editable = true, order = 37)
    private Boolean readyMaterials;

    /** 按季度管理。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "按季度管理", editable = true, order = 38)
    private Boolean seasonal;

    /** 异型钻。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异型钻", editable = true, order = 39)
    private Boolean fancyShape;

    /** 分码规则。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分码规则", editable = true, order = 40)
    private Integer sizeRuleType;

    /** 上级分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 4)
    private Long parentId;

    /** 物料类型。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料类型", editable = true, order = 5)
    private Long kindId;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 6)
    private Integer sortOrder;

    /** 免检。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "免检", editable = true, order = 7)
    private Boolean inspectionFree;

    /** 保质期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "保质期（天）", editable = true, order = 8)
    private Integer shelfLife;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
    private String remark;

    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用", editable = true, order = 10)
    private Boolean disabledFlag;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 13)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 14)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 15)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 16)
    private LocalDateTime updateTime;
}
