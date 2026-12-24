package com.diluxue.diplus.boot.module.business.basic.company.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 公司档案持久化记录。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_company", autoResultMap = true)
public class BasicCompanyEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 公司编码。 */
    @DataChangeLogFieldLabel("公司编码")
    private String code;

    /** 公司名称。 */
    @DataChangeLogFieldLabel("公司名称")
    private String name;

    /** 简称。 */
    @DataChangeLogFieldLabel("简称")
    private String shortName;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 联系人。 */
    @DataChangeLogFieldLabel("联系人")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkName;

    /** 联系电话。 */
    @DataChangeLogFieldLabel("联系电话")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String linkTel;

    /** 公司地址。 */
    @DataChangeLogFieldLabel("公司地址")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String companyAddress;

    /** 本位币。 */
    @DataChangeLogFieldLabel("本位币")
    @SerializeAsString
    private Long currencyId;

    /** 委外结算币种。 */
    @DataChangeLogFieldLabel("委外结算币种")
    @SerializeAsString
    private Long settleCurrencyId;

    /** 多张凭证。 */
    @DataChangeLogFieldLabel("多张凭证")
    private Boolean multipleVouchers;

    /** 税号。 */
    @DataChangeLogFieldLabel("税号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String taxNo;

    /** 开户银行。 */
    @DataChangeLogFieldLabel("开户银行")
    private String bankName;

    /** 银行账号。 */
    @DataChangeLogFieldLabel("银行账号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankAccount;

    /** 开户地址。 */
    @DataChangeLogFieldLabel("开户地址")
    private String bankAddress;

    /** 公司印章。 */
    @DataChangeLogFieldLabel("公司印章")
    @SerializeAsString
    private Long sealFileId;

    /** 英文名。 */
    @DataChangeLogFieldLabel("英文名")
    private String nameEn;

    /** 繁体中文名。 */
    @DataChangeLogFieldLabel("繁体中文名")
    private String nameTw;

    /** 日文名。 */
    @DataChangeLogFieldLabel("日文名")
    private String nameJa;

    /** 越南语名。 */
    @DataChangeLogFieldLabel("越南语名")
    private String nameVi;

    /** 系统生成编码。 */
    private Boolean autoCode;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
