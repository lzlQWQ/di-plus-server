package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.Map;
import java.util.List;
import lombok.Data;

/**
 * 收款账户变更列表与详情投影。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "partnerAccountChange", purpose = FieldResource.Purpose.OUTPUT, name = "收款账户变更")
public class PartnerAccountChangeVO implements UserService.AuditRow, PageDesignService.Row {

    /** 服务按当前记录与已授权动态字段批量投影。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 变更单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更单号", editable = false, order = 2)
    private String number;

    /** 供应商身份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商身份", editable = false, order = 3)
    private Boolean supplier;

    /** 往来单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 4)
    private Long archiveId;

    /** 原收款账户。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原收款账户", editable = false, order = 5)
    private Long accountId;

    /** 来源版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer accountVersion;

    /** 原户名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原户名", editable = false, order = 7)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforePayee;

    /** 原账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原账号", editable = false, order = 8)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeBankAccount;

    /** 拟变更户名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更户名", editable = true, order = 9)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String payee;

    /** 拟变更账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更账号", editable = true, order = 10)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String bankAccount;

    /** 变更凭据。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更凭据", editable = true, order = 11)
    private Long imageId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
    private String remark;

    /** 已审核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审核", editable = false, order = 13)
    private Boolean approved;

    /** 审核人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 14)
    private String approvedName;

    /** 审核时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 15)
    private LocalDateTime approvedTime;

    /** 往来单位名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "archiveId")
    private String archiveName;

    /** 凭据预览。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageId")
    private FileVO image;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 19)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 20)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 21)
    private Long updateBy;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 22)
    private LocalDateTime updateTime;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 独立新增字段目录。 */
    @FieldResource(value = "partnerAccountChangeCreate", purpose = FieldResource.Purpose.OUTPUT, name = "收款账户变更·新增")
    public static class Creation {
        /** 供应商身份。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商身份", editable = true, order = 101)
        private Boolean supplier;

        /** 往来单位。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = true, order = 102)
        private Boolean archiveId;

        /** 原收款账户。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原收款账户", editable = true, order = 103)
        private Boolean accountId;

        /** 拟变更户名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更户名", editable = true, order = 104)
        private Boolean payee;

        /** 拟变更账号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更账号", editable = true, order = 105)
        private Boolean bankAccount;

        /** 变更凭据。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更凭据", editable = true, order = 106)
        private Boolean imageId;

        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 107)
        private Boolean remark;
    }

    /** 审计历史只投影动作及时间，不返回受限字段与操作人标识。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
