package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 合同主体编辑输入。 */
@Data
@FieldResource(value = "basicContractParty", purpose = FieldResource.Purpose.UPDATE)
public class BasicContractPartyUpdateDTO {
    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请填写主键")
    @Positive
    @SerializeAsString
    private Long id;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请填写版本")
    @PositiveOrZero
    private Integer version;

    /** 所属公司。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写所属公司", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @SerializeAsString
    private Long companyId;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请填写名称", groups = FieldAccess.Update.class)
    @Size(max = 160, groups = FieldAccess.Update.class)
    private String name;

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String shortName;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180, groups = FieldAccess.Update.class)
    private String nameEn;

    /** 繁体名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180, groups = FieldAccess.Update.class)
    private String nameTw;

    /** 越南语名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180, groups = FieldAccess.Update.class)
    private String nameVi;

    /** 日文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 180, groups = FieldAccess.Update.class)
    private String nameJa;

    /** 法定代表人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String legalRepresentative;

    /** 公司地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 240, groups = FieldAccess.Update.class)
    private String companyAddress;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String linkTel;

    /** 停用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean disabledFlag;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 与主档同一事务校验动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 仅接受定位版本及本动作允许写入的内容。 */
    @Data
    public static class Action {
        /** 目标。 */
        @NotNull @Positive @SerializeAsString private Long id;
        /** 期望版本。 */
        @NotNull @PositiveOrZero private Integer version;
        /** 共享目标仅接收已存在的公司档案键。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull @Size(max = 100) private List<@NotNull @Pattern(regexp = "[1-9][0-9]{0,17}|[1-8][0-9]{18}") String> sharedIds;
    }
}
