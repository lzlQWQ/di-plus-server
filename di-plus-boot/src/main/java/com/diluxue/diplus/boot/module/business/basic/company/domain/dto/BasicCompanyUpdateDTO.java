package com.diluxue.diplus.boot.module.business.basic.company.domain.dto;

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
 * 公司档案编辑输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "basicCompany", purpose = FieldResource.Purpose.UPDATE)
public class BasicCompanyUpdateDTO {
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

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查简称", groups = FieldAccess.Update.class)
    private String shortName;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 60, message = "请检查联系人", groups = FieldAccess.Update.class)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 48, message = "请检查联系电话", groups = FieldAccess.Update.class)
    private String linkTel;

    /** 公司地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 320, message = "请检查公司地址", groups = FieldAccess.Update.class)
    private String companyAddress;

    /** 本位币。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查本位币", groups = FieldAccess.Update.class)
    private Long currencyId;

    /** 委外结算币种。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查委外结算币种", groups = FieldAccess.Update.class)
    private Long settleCurrencyId;

    /** 多张凭证。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean multipleVouchers;

    /** 税号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "请检查税号", groups = FieldAccess.Update.class)
    private String taxNo;

    /** 开户银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查开户银行", groups = FieldAccess.Update.class)
    private String bankName;

    /** 银行账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查银行账号", groups = FieldAccess.Update.class)
    private String bankAccount;

    /** 开户地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 320, message = "请检查开户地址", groups = FieldAccess.Update.class)
    private String bankAddress;

    /** 公司印章。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查公司印章", groups = FieldAccess.Update.class)
    private Long sealFileId;

    /** 英文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查英文名", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 繁体中文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查繁体中文名", groups = FieldAccess.Update.class)
    private String nameTw;

    /** 日文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查日文名", groups = FieldAccess.Update.class)
    private String nameJa;

    /** 越南语名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查越南语名", groups = FieldAccess.Update.class)
    private String nameVi;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /**
     * 公司档案停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/23
     */
    @Data
    @Schema(name = "BasicCompanyStatus")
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
