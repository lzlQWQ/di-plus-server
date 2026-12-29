package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.vo;

import java.math.BigDecimal;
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

    /** 申请时账户版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请时账户版本", editable = false, order = 23)
    private Integer sourceVersion;

    /** 原收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原收款银行", editable = false, order = 24)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeReceivingBank;

    /** 拟变更收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更收款银行", editable = true, order = 25)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receivingBank;

    /** 原开户行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原开户行", editable = false, order = 26)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeBankName;

    /** 拟变更开户行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开户行", editable = true, order = 27)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String bankName;

    /** 原银行代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原银行代码", editable = false, order = 28)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeBankCode;

    /** 拟变更银行代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更银行代码", editable = true, order = 29)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String bankCode;

    /** 原开户行行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原开户行行号", editable = false, order = 30)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeBankNumber;

    /** 拟变更开户行行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开户行行号", editable = true, order = 31)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String bankNumber;

    /** 原账户状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原账户状态", editable = false, order = 32)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer beforeStatus;

    /** 拟变更账户状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更账户状态", editable = true, order = 33)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer status;

    /** 原账户性质。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原账户性质", editable = false, order = 34)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer beforeAccountType;

    /** 拟变更账户性质。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更账户性质", editable = true, order = 35)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer accountType;

    /** 原国际交易代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原国际交易代码", editable = false, order = 36)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeSwiftCode;

    /** 拟变更国际交易代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更国际交易代码", editable = true, order = 37)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String swiftCode;

    /** 原纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原纳税人识别号", editable = false, order = 38)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeTaxpayerNumber;

    /** 拟变更纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更纳税人识别号", editable = true, order = 39)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String taxpayerNumber;

    /** 原开票地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原开票地址", editable = false, order = 40)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeAddress;

    /** 拟变更开票地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开票地址", editable = true, order = 41)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String address;

    /** 原开票电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原开票电话", editable = false, order = 42)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforePhone;

    /** 拟变更开票电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开票电话", editable = true, order = 43)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String phone;

    /** 原票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原票种", editable = false, order = 44)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String beforeInvoiceType;

    /** 拟变更票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更票种", editable = true, order = 45)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String invoiceType;

    /** 原票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原票面税率（%）", editable = false, order = 46)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal beforeInvoiceTaxRate;

    /** 拟变更票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更票面税率（%）", editable = true, order = 47)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal invoiceTaxRate;

    /** 原实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原实收税点（%）", editable = false, order = 48)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal beforeActualTaxRate;

    /** 拟变更实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更实收税点（%）", editable = true, order = 49)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private BigDecimal actualTaxRate;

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

        /** 申请新增可填写收款银行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更收款银行", editable = true, order = 110)
        private Boolean receivingBank;

        /** 申请新增可填写开户行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开户行", editable = true, order = 111)
        private Boolean bankName;

        /** 申请新增可填写银行代码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更银行代码", editable = true, order = 112)
        private Boolean bankCode;

        /** 申请新增可填写开户行行号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开户行行号", editable = true, order = 113)
        private Boolean bankNumber;

        /** 申请新增可填写账户状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更账户状态", editable = true, order = 114)
        private Boolean status;

        /** 申请新增可填写账户性质。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更账户性质", editable = true, order = 115)
        private Boolean accountType;

        /** 申请新增可填写国际交易代码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更国际交易代码", editable = true, order = 116)
        private Boolean swiftCode;

        /** 申请新增可填写纳税人识别号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更纳税人识别号", editable = true, order = 117)
        private Boolean taxpayerNumber;

        /** 申请新增可填写开票地址。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开票地址", editable = true, order = 118)
        private Boolean address;

        /** 申请新增可填写开票电话。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更开票电话", editable = true, order = 119)
        private Boolean phone;

        /** 申请新增可填写票种。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更票种", editable = true, order = 120)
        private Boolean invoiceType;

        /** 申请新增可填写票面税率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更票面税率（%）", editable = true, order = 121)
        private Boolean invoiceTaxRate;

        /** 申请新增可填写实收税点（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拟变更实收税点（%）", editable = true, order = 122)
        private Boolean actualTaxRate;
    }

    /** 审计历史只投影动作及时间，不返回受限字段与操作人标识。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
