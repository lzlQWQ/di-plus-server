package com.diluxue.diplus.boot.module.business.partner.category.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 往来单位分类公共新增请求基类（未注册至字段权限注册表）。
 *
 * <p>加工厂分类与供应商分类分别通过静态注册子类 {@link PartnerFactoryCategoryAddDTO} 和
 * {@link PartnerSupplierCategoryAddDTO} 绑定各自字段资源，杜绝跨树串权。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerCategoryAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 上级分类 ID，一级分类请留空。 */
    @Schema(description = "上级分类 ID，一级分类请留空")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "上级分类 ID 必须为正数，一级分类请留空")
    private Long parentId;

    /** 分类编码，同树内唯一，新建时必填、建成后只读。 */
    @Schema(description = "分类编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "分类编码不能为空")
    @Size(max = 64, message = "分类编码最多 64 个字符")
    private String code;

    /** 分类名称，新建时必填。 */
    @Schema(description = "分类名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 160, message = "分类名称最多 160 个字符")
    private String name;

    /** 繁体中文名，仅启用多语言时允许维护。 */
    @Schema(description = "繁体中文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "繁体中文名最多 500 个字符")
    private String nameTw;

    /** 英文名，仅启用多语言时允许维护。 */
    @Schema(description = "英文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "英文名最多 500 个字符")
    private String nameEn;

    /** 越南语名，仅启用多语言时允许维护。 */
    @Schema(description = "越南语名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "越南语名最多 500 个字符")
    private String nameVi;

    /** 日文名，仅启用多语言时允许维护。 */
    @Schema(description = "日文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "日文名最多 500 个字符")
    private String nameJa;

    /** 外部 ERP 系统的分类标识。 */
    @Schema(description = "ERP 分类标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "ERP 分类标识最多 50 个字符")
    private String erpMappingId;

    /** 是否定制。 */
    @Schema(description = "是否定制")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean customized;

    /** 行业编码。 */
    @Schema(description = "行业编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 20, message = "行业编码最多 20 个字符")
    private String industryCode;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "备注最多 255 个字符")
    private String remark;

    /** 同级排序号，数值越小越靠前，未传时默认 0。 */
    @Schema(description = "同级排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "排序号不能小于 0")
    private Integer sortOrder;
}
