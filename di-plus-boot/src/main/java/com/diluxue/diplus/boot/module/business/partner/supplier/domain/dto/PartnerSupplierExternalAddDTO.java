package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 来源应用维护的基本资料及可选首次组合。来源归属取自鉴权上下文，不接受本地审核与评分字段。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "partnerSupplier", purpose = FieldResource.Purpose.CREATE)
public class PartnerSupplierExternalAddDTO {
    /** 供应商名称（新增必填且须具备修改权）。 */
    @Schema(description = "供应商名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "供应商名称不能为空")
    @Size(max = 160, message = "名称长度不能超过 160 个字符")
    private String name;

    /**
     * 供货类型编码：1 面料、2 辅料、3 全部（新增必填且须具备修改权）。
     *
     * @see PartnerSupplierEnum
     */
    @Schema(description = "供货类型：1面料、2辅料、3全部")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "供货类型不能为空")
    private Integer supplierType;

    /** 外部编码。 */
    @Schema(description = "外部编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "外部编码长度不能超过 100 个字符")
    private String externalCode;

    /** 供应商简称（可空）。 */
    @Schema(description = "供应商简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "简称长度不能超过 100 个字符")
    private String shortName;

    /** 主联系人姓名。 */
    @Schema(description = "主联系人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "主联系人姓名长度不能超过 100 个字符")
    private String contactName;

    /** 主联系人电话。 */
    @Schema(description = "主联系人电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "主联系人电话长度不能超过 64 个字符")
    private String contactPhone;

    /** 主联系人邮箱。 */
    @Schema(description = "主联系人邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "主联系人邮箱长度不能超过 255 个字符")
    private String contactEmail;

    /** 联系地址。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "联系地址长度不能超过 500 个字符")
    private String address;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;

    /** 来源状态，见 {@link ExternalSupplierMode}。 */
    @Schema(description = "外部接入状态", allowableValues = {"DISPLAY", "MATERIAL", "PURCHASE", "SUSPENDED", "REVOKED"})
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    @NotBlank(message = "请提供外部接入状态")
    private String externalMode;

    /** 来源状态依据，如外部流程单号，仅留存于主档。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "请提供外部状态依据")
    @Size(max = 240, message = "外部状态依据不能超过 240 个字符")
    private String externalBasis;

    /** 可选首次供货组合，使用本地供货分类主键。 */
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfileCreate")
    @Size(min = 1, max = 100, message = "首次供货分类需为 1 至 100 项")
    private List<@NotNull @Positive Long> categoryIds;

    /** 首个主要供货分类。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfileCreate")
    @Positive
    private Long primaryCategoryId;

    /** 首批组合的本地维护人。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfileCreate")
    @Positive
    private Long ownerId;
}
