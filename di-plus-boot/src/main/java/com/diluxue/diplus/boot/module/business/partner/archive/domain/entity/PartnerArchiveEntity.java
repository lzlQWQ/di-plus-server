package com.diluxue.diplus.boot.module.business.partner.archive.domain.entity;

import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/**
 * 往来单位档案主表持久化实体，映射 {@code partner_archive} 表。
 *
 * <p>加工厂与供应商共用本主表，一条记录仅代表一种身份，扩展表共享同一主键；
 * 敏感及受限字段在审计快照中声明忽略策略，防止敏感值写入审计详情。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_archive", autoResultMap = true)
public class PartnerArchiveEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    @DataChangeLogFieldLabel("主键ID")
    private Long id;

    /**
     * 档案身份类型编码，1 表示供应商，2 表示加工厂。
     *
     * @see PartnerArchiveEnum
     */
    @DataChangeLogFieldLabel("档案类型")
    private Integer archiveType;

    /** 档案编码，在同身份未删除记录中唯一。 */
    @DataChangeLogFieldLabel("编码")
    private String code;

    /** 外部编码，允许重名。 */
    @DataChangeLogFieldLabel("外部编码")
    private String externalCode;

    /** 外部系统 ID。 */
    @DataChangeLogFieldLabel("外部系统ID")
    private String erpId;

    /** 外部系统子公司标识。 */
    @DataChangeLogFieldLabel("外部系统子公司标识")
    private String erpSubsidiaryId;

    /** 来源企业标识，与来源档案标识成对记录跨企业来源。 */
    @DataChangeLogFieldLabel("来源企业标识")
    private String sourceTenantId;

    /** 来源档案标识，与来源企业标识成对记录跨企业来源。 */
    @DataChangeLogFieldLabel("来源档案标识")
    private String sourceId;

    /** 外部接入状态，见 {@link ExternalSupplierMode}，本地和历史下发均为空。 */
    @DataChangeLogFieldLabel("外部接入状态")
    private String externalMode;

    /** 仅留存来源状态依据，不进入请求或变更日志。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalBasis;

    /**
     * 外部供应商经本地停用或清退后保留此标记，防止后续来源同步自动启用。
     * 仅供启停及同步事务内部使用，有效状态仍取 {@link #status}。
     *
     * @see PartnerArchiveEnum#FLAG_YES
     * @see PartnerArchiveEnum#FLAG_NO
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer localDisabled;

    /** 档案名称。 */
    @DataChangeLogFieldLabel("名称")
    private String name;

    /** 档案简称。 */
    @DataChangeLogFieldLabel("简称")
    private String shortName;

    /** 档案邮箱地址，与主联系人邮箱分开保存。 */
    @DataChangeLogFieldLabel("邮箱地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String email;

    /** 主联系人姓名。 */
    @DataChangeLogFieldLabel("主联系人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactName;

    /** 主联系人电话。 */
    @DataChangeLogFieldLabel("主联系人电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactPhone;

    /** 主联系人邮箱。 */
    @DataChangeLogFieldLabel("主联系人邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactEmail;

    /** 主联系人职务。 */
    @DataChangeLogFieldLabel("主联系人职务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactPosition;

    /** 主联系人备注。 */
    @DataChangeLogFieldLabel("主联系人备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactRemark;

    /** 其他联系人 JSON 数组，按 slot 升序持久化且保留历史空位。 */
    @DataChangeLogFieldLabel("其他联系人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "other_contacts", typeHandler = JacksonTypeHandler.class)
    private List<PartnerContactBO> otherContacts;

    /** 联系地址。 */
    @DataChangeLogFieldLabel("联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String address;

    /** 其他地址。 */
    @DataChangeLogFieldLabel("其他地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String otherAddress;

    /** 微信号。 */
    @DataChangeLogFieldLabel("微信")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String wechat;

    /** QQ 号。 */
    @DataChangeLogFieldLabel("QQ")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String qq;

    /** 统一社会信用代码。 */
    @DataChangeLogFieldLabel("信用代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String creditCode;

    /** 传真号码。 */
    @DataChangeLogFieldLabel("传真")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String fax;

    /** 档案登记收款人，与收款账户表的收款方独立维护。 */
    @DataChangeLogFieldLabel("档案收款人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String payee;

    /** 未匹配字典的付款方式历史原名，与 {@code payTypeId} 互斥。 */
    @DataChangeLogFieldLabel("未匹配字典的付款方式原名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String payTypeName;

    /** 档案默认付款方式字典项 ID，与 {@code payTypeName} 互斥。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("档案默认付款方式")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long payTypeId;

    /** 折扣率百分数（13 表示 13%）。 */
    @DataChangeLogFieldLabel("折扣率")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal discountRate;

    /** 开户银行（加工厂第一组 / 供应商主开户银行）。 */
    @DataChangeLogFieldLabel("开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField("bank_name_1")
    private String bankName1;

    /** 银行账号一。 */
    @DataChangeLogFieldLabel("银行账号一")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField("bank_account_1")
    private String bankAccount1;

    /** 银行账号二。 */
    @DataChangeLogFieldLabel("银行账号二")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField("bank_account_2")
    private String bankAccount2;

    /** 发票类型字典项 ID。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("发票类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long invoiceTypeId;

    /** 票点百分数（13 表示 13%）。 */
    @DataChangeLogFieldLabel("票点")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal invoiceTax;

    /** 支付宝账号。 */
    @DataChangeLogFieldLabel("支付宝账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String alipayAccount;

    /** 合同条款 ID。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("合同条款ID")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long covenantId;

    /** 国家地区 ID。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("国家地区ID")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long countryId;

    /** 贸易条件。 */
    @DataChangeLogFieldLabel("贸易条件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String trade;

    /** 纳税类型。 */
    @DataChangeLogFieldLabel("纳税类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String payTaxType;

    /** 增值税登记号。 */
    @DataChangeLogFieldLabel("增值税登记号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String vatRegNumber;

    /**
     * 是否开票，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("是否开票")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer isInvoice;

    /** 币种 ID（后置模块保留列）。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("币种ID")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long currencyId;

    /** 登记币种名称（后置模块保留列）。 */
    @DataChangeLogFieldLabel("登记币种名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String currencyName;

    /** 税率百分数（13 表示 13%）。 */
    @DataChangeLogFieldLabel("税率")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal taxRate;

    /** 汇率（后置模块保留列）。 */
    @DataChangeLogFieldLabel("汇率")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal exchangeRate;

    /** 接单公司 ID 列表（JSON 数组，后置模块保留列）。 */
    @SerializeElementsAsString
    @DataChangeLogFieldLabel("接单公司")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "order_company_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> orderCompanyIds;

    /** 图片一文件 ID，逻辑关联 {@code file.id}。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("图片一")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField("image_file_id_1")
    private Long imageFileId1;

    /** 图片二文件 ID，逻辑关联 {@code file.id}。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("图片二")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField("image_file_id_2")
    private Long imageFileId2;

    /** 图片三文件 ID，逻辑关联 {@code file.id}。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("图片三")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField("image_file_id_3")
    private Long imageFileId3;

    /** PC 端角色 ID 列表（JSON 数组，按首次出现顺序去重保存）。 */
    @SerializeElementsAsString
    @DataChangeLogFieldLabel("PC角色")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "pc_role_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> pcRoleIds;

    /** 移动端角色 ID 列表（JSON 数组，后置模块保留列）。 */
    @SerializeElementsAsString
    @DataChangeLogFieldLabel("移动角色")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @TableField(value = "mobile_role_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> mobileRoleIds;

    /** 备用字段 1。 */
    @DataChangeLogFieldLabel("备用字段1")
    @TableField("extend_str1")
    private String extendStr1;

    /** 备用字段 2。 */
    @DataChangeLogFieldLabel("备用字段2")
    @TableField("extend_str2")
    private String extendStr2;

    /** 备用字段 3。 */
    @DataChangeLogFieldLabel("备用字段3")
    @TableField("extend_str3")
    private String extendStr3;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /**
     * 启停状态，0 表示停用，1 表示启用。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @DataChangeLogFieldLabel("启停状态")
    private Integer status;

    /** 数据库持久化生成列（{@code IF(deleted = 0, code, NULL)}），只读不插不改。 */
    @TableField(value = "active_code", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String activeCode;

    /** 乐观锁版本号，由 MyBatis-Plus 乐观锁拦截器自动校验并递增。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /**
     * 逻辑删除状态，0 表示有效，1 表示已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer deleted;
}
