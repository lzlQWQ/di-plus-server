package com.diluxue.diplus.boot.module.business.basic.company.domain.vo;

import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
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
 * 公司档案授权输出。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "basicCompany", purpose = FieldResource.Purpose.OUTPUT, name = "公司档案")
public class BasicCompanyVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 公司编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司编码", editable = true, order = 2)
    private String code;

    /** 公司名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司名称", editable = true, order = 3)
    private String name;

    /** 简称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 4)
    private String shortName;

    /** 停用状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 5)
    private Boolean disabledFlag;

    /** 联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 6)
    private String linkName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 7)
    private String linkTel;

    /** 公司地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司地址", editable = true, order = 8)
    private String companyAddress;

    /** 本位币。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本位币", editable = true, order = 9)
    private Long currencyId;

    /** 委外结算币种。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "委外结算币种", editable = true, order = 10)
    private Long settleCurrencyId;

    /** 多张凭证。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "多张凭证", editable = true, order = 11)
    private Boolean multipleVouchers;

    /** 税号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税号", editable = true, order = 12)
    private String taxNo;

    /** 开户银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 13)
    private String bankName;

    /** 银行账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号", editable = true, order = 14)
    private String bankAccount;

    /** 开户地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户地址", editable = true, order = 15)
    private String bankAddress;

    /** 公司印章。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公司印章", editable = true, order = 16)
    private Long sealFileId;

    /** 英文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名", editable = true, order = 17)
    private String nameEn;

    /** 繁体中文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体中文名", editable = true, order = 18)
    private String nameTw;

    /** 日文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名", editable = true, order = 19)
    private String nameJa;

    /** 越南语名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名", editable = true, order = 20)
    private String nameVi;

    /** 系统生成编码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

    /** 本位币名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String currencyName;

    /** 委外结算币种名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "settleCurrencyId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String settleCurrencyName;

    /** 印章文件。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sealFileId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private FileVO seal;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 32)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 33)
    private LocalDateTime createTime;

    /** 更新人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 34)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名，沿用档案审计字段查看权。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 35)
    private LocalDateTime updateTime;
}
