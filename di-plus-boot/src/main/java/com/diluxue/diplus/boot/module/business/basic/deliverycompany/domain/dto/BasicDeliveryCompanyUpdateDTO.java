package com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 送货公司档案编辑输入。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@FieldResource(value = "basicDeliveryCompany", purpose = FieldResource.Purpose.UPDATE)
public class BasicDeliveryCompanyUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 公司编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 48, message = "请检查公司编码", groups = FieldAccess.Update.class)
    private String code;

    /** 公司名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查公司名称", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "请检查公司名称", groups = FieldAccess.Update.class)
    private String name;

    /** 公司分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查公司分类", groups = FieldAccess.Update.class)
    private Long categoryId;

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查简称", groups = FieldAccess.Update.class)
    private String shortName;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查联系人", groups = FieldAccess.Update.class)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "请检查联系电话", groups = FieldAccess.Update.class)
    private String linkTel;

    /** 公司地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查公司地址", groups = FieldAccess.Update.class)
    private String address;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查英文名称", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 英文地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查英文地址", groups = FieldAccess.Update.class)
    private String addressEn;

    /** 商业识别号（BIM）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查商业识别号（BIM）", groups = FieldAccess.Update.class)
    private String bim;

    /** 税号（TIN）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查税号（TIN）", groups = FieldAccess.Update.class)
    private String tin;

    /** 公司印章。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查公司印章", groups = FieldAccess.Update.class)
    private Long sealFileId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /**
     * 送货公司档案停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/24
     */
    @Data
    @Schema(name = "BasicDeliveryCompanyStatus")
    public static class Status {

        /** 主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "主键 ID不能为空")
        @Positive(message = "主键 ID必须为正数")
        private Long id;

        /** 乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "乐观锁版本号不能为空")
        @PositiveOrZero(message = "乐观锁版本号不能小于零")
        private Integer version;

        /** 停用状态。 */
        @Schema(description = "停用状态")
        @NotNull(message = "目标状态不能为空")
        private Boolean disabledFlag;
    }
}
