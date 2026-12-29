package com.diluxue.diplus.boot.module.business.partner.category.domain.vo;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 往来单位分类公共展示属性基类（未注册至字段权限注册表）。
 *
 * <p>仅承载加工厂分类与供应商分类共享的字段声明；具体字段资源由各自注册子类
 * {@link PartnerFactoryCategoryVO} 与 {@link PartnerSupplierCategoryVO} 静态绑定，避免两树串权。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerCategoryVO implements UserService.AuditRow {

    /** 分类主键 ID。 */
    @Schema(description = "分类主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /**
     * 分类身份类型，1 表示供应商分类，2 表示加工厂分类，系统只读。
     *
     * @see PartnerArchiveEnum
     */
    @Schema(description = "分类类型（1 供应商分类、2 加工厂分类）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类类型", editable = false, order = 1)
    private Integer categoryType;

    /** 上级分类 ID，一级分类为空。 */
    @Schema(description = "上级分类 ID，一级分类为空")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级分类", editable = true, order = 2)
    private Long parentId;

    /** 分类编码，新增时可手填或自动生成，后续按分类身份及编码权限修改。 */
    @Schema(description = "分类编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类编码", editable = true, order = 3)
    private String code;

    /** 分类名称。 */
    @Schema(description = "分类名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类名称", editable = true, order = 4)
    private String name;

    /** 繁体中文名。 */
    @Schema(description = "繁体中文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体中文名", editable = true, order = 5)
    private String nameTw;

    /** 英文名。 */
    @Schema(description = "英文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名", editable = true, order = 6)
    private String nameEn;

    /** 越南语名。 */
    @Schema(description = "越南语名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名", editable = true, order = 7)
    private String nameVi;

    /** 日文名。 */
    @Schema(description = "日文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名", editable = true, order = 8)
    private String nameJa;

    /** 外部 ERP 系统的分类标识。 */
    @Schema(description = "ERP 分类标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "ERP 分类标识", editable = true, order = 9)
    private String erpMappingId;

    /** 是否定制。 */
    @Schema(description = "是否定制")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否定制", editable = true, order = 20)
    private Boolean customized;

    /** 行业编码。 */
    @Schema(description = "行业编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行业编码", editable = true, order = 21)
    private String industryCode;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 22)
    private String remark;

    /** 同级排序号，数值越小越靠前。 */
    @Schema(description = "同级排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "同级排序号", editable = true, order = 10)
    private Integer sortOrder;

    /** 来源企业标识，系统同步写入只读。 */
    @Schema(description = "来源企业标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源企业标识", editable = false, order = 11)
    private String sourceTenantId;

    /** 来源分类标识，系统同步写入只读。 */
    @Schema(description = "来源分类标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源分类标识", editable = false, order = 12)
    private String sourceId;

    /** 创建人主键 ID。 */
    @Schema(description = "创建人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 13)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 14)
    private LocalDateTime createTime;

    /** 更新人主键 ID。 */
    @Schema(description = "更新人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 15)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间。 */
    @Schema(description = "更新时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 16)
    private LocalDateTime updateTime;
}
