package com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo;

import com.diluxue.diplus.boot.module.business.partner.supplier.constant.ExternalSupplierMode;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 往来单位供应商档案主输出视图对象，同时承载 {@code partnerSupplier} 资源的完整字段权限定义。
 *
 * <p>分页列表与详情查询统一复用本视图；仅开放本期确认的标准页字段与主表备用字段 1–3，
 * 绝不暴露证书、跟单人、备用 4–15/数字/日期及后置模块保留字段。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerSupplier", name = "供应商档案", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerSupplierVO implements UserService.AuditRow, PartnerBasicReferences.View {

    /** 往来单位档案主键 ID（技术定位字段，不受字段权限裁剪）。 */
    @Schema(description = "供应商档案主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 列表、详情按准入查看权展示，未获权时不披露状态。 */
    @Schema(description = "供方是否已准入")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    private Boolean admitted;

    /** 仅向有相应操作及字段修改权的详情调用者返回本次可办性。 */
    @Schema(description = "详情基本资料当前是否可编辑，仍须按各字段权限操作")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean basicWritable;

    /** 是否可以直接改码，与档案编码共用可见范围。 */
    @Schema(description = "详情能否直接修改档案编码")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean codeWritable;

    /** 是否可以直接更改供货类型，不代替资料变更申请权限。 */
    @Schema(description = "详情能否直接修改供货类型")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierType")
    private Boolean supplierTypeWritable;

    /** 对已准入供方，单独核对供货类型的资料变更申请能否发起，不披露受限原因。 */
    @Schema(description = "当前能否通过本地资料变更办理供货类型调整")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierType")
    private Boolean supplierTypeChangeAllowed;

    /** 付款方式由独立的子表操作和字段权限控制。 */
    @Schema(description = "详情付款方式当前是否可编辑")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean payTypeWritable;

    /** 附件使用独立审核状态，仅返回当前可办性。 */
    @Schema(description = "详情附件当前是否可编辑")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean attachmentWritable;

    /** 主表乐观锁版本号（并发定位字段，不受字段权限裁剪）。 */
    @Schema(description = "主表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 供应商扩展表乐观锁版本号（并发定位字段，不受字段权限裁剪）。 */
    @Schema(description = "扩展表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer extensionVersion;

    /**
     * 档案业务身份编码，供应商固定为 1。
     *
     * @see PartnerArchiveEnum#SUPPLIER
     */
    @Schema(description = "档案类型：1供应商")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "档案类型", editable = false, order = 1)
    private Integer archiveType;

    /** 供应商编码，人工填写可授权修改，留空由平台自动发号（PS 前缀）。 */
    @Schema(description = "供应商编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 2)
    private String code;

    /** 外部编码。 */
    @Schema(description = "外部编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部编码", editable = true, order = 3)
    private String externalCode;

    /** 供应商名称。 */
    @Schema(description = "供应商名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 4)
    private String name;

    /** 供应商简称。 */
    @Schema(description = "供应商简称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "简称", editable = true, order = 5)
    private String shortName;

    /**
     * 供货类型编码：1 面料、2 辅料、3 全部。
     *
     * @see PartnerSupplierEnum
     */
    @Schema(description = "供货类型：1面料、2辅料、3全部")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货类型", editable = true, order = 6)
    private Integer supplierType;

    /** 供应商分类字典值，对应字典 {@code partner_supplier_category}。 */
    @Schema(description = "供应商分类字典值")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商分类", editable = true, order = 7)
    private String supplierCategory;

    /** 多选供应商分类树节点 ID 列表（按选择顺序升序）。 */
    @Schema(description = "所属分类树 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类树", editable = true, order = 8)
    private List<Long> categoryIds;

    /** 多选供应商分类树名称列表，与 {@code categoryIds} 共用同一字段查看权。 */
    @Schema(description = "所属分类树名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    private List<String> categoryNames;

    /** 档案排序号。 */
    @Schema(description = "档案排序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 9)
    private Integer sortOrder;

    /** 繁体中文名（仅启用多语言时开放维护）。 */
    @Schema(description = "繁体中文名")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体中文名", editable = true, order = 10)
    private String nameTw;

    /** 英文名（仅启用多语言时开放维护）。 */
    @Schema(description = "英文名")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名", editable = true, order = 11)
    private String nameEn;

    /** 越南语名（仅启用多语言时开放维护）。 */
    @Schema(description = "越南语名")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名", editable = true, order = 12)
    private String nameVi;

    /** 日文名（仅启用多语言时开放维护）。 */
    @Schema(description = "日文名")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名", editable = true, order = 13)
    private String nameJa;

    /** 档案邮箱地址。 */
    @Schema(description = "邮箱地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮箱地址", editable = true, order = 14)
    private String email;

    /** 主联系人姓名。 */
    @Schema(description = "主联系人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人姓名", editable = true, order = 15)
    private String contactName;

    /** 主联系人电话。 */
    @Schema(description = "主联系人电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人电话", editable = true, order = 16)
    private String contactPhone;

    /** 主联系人邮箱。 */
    @Schema(description = "主联系人邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人邮箱", editable = true, order = 17)
    private String contactEmail;

    /** 主联系人职务。 */
    @Schema(description = "主联系人职务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人职务", editable = true, order = 18)
    private String contactPosition;

    /** 主联系人备注。 */
    @Schema(description = "主联系人备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主联系人备注", editable = true, order = 19)
    private String contactRemark;

    /** 其他联系人列表（按 slot 升序并保留历史空位），受 {@code otherContactSlot} 查看权及子项权限控制。 */
    @Schema(description = "其他联系人列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, value = "otherContactSlot", name = "其他联系人位置", editable = true, order = 20)
    private List<PartnerContactBO> otherContacts;

    /** 仅用于向字段权限目录登记其他联系人姓名子属性，不参与 JSON 序列化。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人姓名", editable = true, order = 21)
    private String otherContactName;

    /** 仅用于向字段权限目录登记其他联系人电话子属性，不参与 JSON 序列化。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人电话", editable = true, order = 22)
    private String otherContactPhone;

    /** 仅用于向字段权限目录登记其他联系人邮箱子属性，不参与 JSON 序列化。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人邮箱", editable = true, order = 23)
    private String otherContactEmail;

    /** 仅用于向字段权限目录登记其他联系人职务子属性，不参与 JSON 序列化。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人职务", editable = true, order = 24)
    private String otherContactPosition;

    /** 仅用于向字段权限目录登记其他联系人备注子属性，不参与 JSON 序列化。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他联系人备注", editable = true, order = 25)
    private String otherContactRemark;

    /** 联系地址。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系地址", editable = true, order = 26)
    private String address;

    /** 其他地址。 */
    @Schema(description = "其他地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他地址", editable = true, order = 27)
    private String otherAddress;

    /** 微信。 */
    @Schema(description = "微信")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "微信", editable = true, order = 28)
    private String wechat;

    /** QQ。 */
    @Schema(description = "QQ")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "QQ", editable = true, order = 29)
    private String qq;

    /** 统一社会信用代码。 */
    @Schema(description = "信用代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信用代码", editable = true, order = 30)
    private String creditCode;

    /** 传真。 */
    @Schema(description = "传真")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "传真", editable = true, order = 31)
    private String fax;

    /** 购置期。 */
    @Schema(description = "购置期")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "购置期", editable = true, order = 32)
    private BigDecimal purchasePeriod;

    /** 交货方式，对应字典 {@code partner_delivery_type}。 */
    @Schema(description = "交货方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货方式", editable = true, order = 33)
    private String deliveryType;

    /** 交货周期。 */
    @Schema(description = "交货周期")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货周期", editable = true, order = 34)
    private String deliveryCycle;

    /** 起订量。 */
    @Schema(description = "起订量")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "起订量", editable = true, order = 35)
    private String minimumOrderQuantity;

    /** 产地。 */
    @Schema(description = "产地")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "产地", editable = true, order = 36)
    private String placeOrigin;

    /**
     * 指定供应商开关标志：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否指定供应商：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "指定供应商", editable = true, order = 37)
    private Integer isSpecified;

    /**
     * 是否开启供应商条码绑定：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否绑定供应商条码：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码绑定", editable = true, order = 38)
    private Integer isProviderBarcode;

    /**
     * 条码绑定方向：1 入库、2 出库。
     *
     * @see PartnerSupplierEnum#BIND_TYPE_INBOUND
     * @see PartnerSupplierEnum#BIND_TYPE_OUTBOUND
     */
    @Schema(description = "条码绑定方向：1入库、2出库")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码绑定方向", editable = true, order = 39)
    private Integer bindType;

    /** 档案收款人（与收款账户独立）。 */
    @Schema(description = "档案收款人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款人", editable = true, order = 40)
    private String payee;

    /** 基本资料开户银行名称。 */
    @Schema(description = "开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 41)
    private String bankName1;

    /** 银行代码（保留前导零）。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行代码", editable = true, order = 42)
    private String bankCode;

    /** 开户行行号（保留前导零）。 */
    @Schema(description = "开户行行号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户行行号", editable = true, order = 43)
    private String bankNumber;

    /** 银行账号一。 */
    @Schema(description = "银行账号一")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号一", editable = true, order = 44)
    private String bankAccount1;

    /** 银行账号二。 */
    @Schema(description = "银行账号二")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号二", editable = true, order = 45)
    private String bankAccount2;

    /** 支付宝账号。 */
    @Schema(description = "支付宝账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "支付宝账号", editable = true, order = 46)
    private String alipayAccount;

    /** 付款方名称。 */
    @Schema(description = "付款方")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方", editable = true, order = 47)
    private String payUnit;

    /** 档案默认付款方式字典项 ID。 */
    @Schema(description = "默认付款方式字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 48)
    private Long payTypeId;

    /** 付款方式展示名（匹配字典时展示字典名称，否则展示未匹配原名），与 {@code payTypeId} 共用同一字段权。 */
    @Schema(description = "付款方式名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payTypeId")
    private String payTypeName;

    /** 折扣率百分数（13 表示 13%）。 */
    @Schema(description = "折扣率百分数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "折扣率", editable = true, order = 49)
    private BigDecimal discountRate;

    /** 发票类型字典项 ID。 */
    @Schema(description = "发票类型字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发票类型", editable = true, order = 50)
    private Long invoiceTypeId;

    /** 发票类型名称，与 {@code invoiceTypeId} 共用同一字段权。 */
    @Schema(description = "发票类型名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "invoiceTypeId")
    private String invoiceTypeName;

    /** 票点百分数（13 表示 13%）。 */
    @Schema(description = "票点百分数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票点", editable = true, order = 51)
    private BigDecimal invoiceTax;

    /**
     * 是否开票：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否开票：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否开票", editable = true, order = 52)
    private Integer isInvoice;

    /** 税率百分数（13 表示 13%）。 */
    @Schema(description = "税率百分数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税率", editable = true, order = 53)
    private BigDecimal taxRate;

    /** 企业税号（去首尾空白后唯一）。 */
    @Schema(description = "企业税号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企业税号", editable = true, order = 54)
    private String enterpriseTaxNumber;

    /** 纳税人识别号。 */
    @Schema(description = "纳税人识别号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纳税人识别号", editable = true, order = 55)
    private String taxpayerNumber;

    /** 增值税登记号。 */
    @Schema(description = "增值税登记号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增值税登记号", editable = true, order = 56)
    private String vatRegNumber;

    /** 贸易条件字典值，对应字典 {@code partner_trade}。 */
    @Schema(description = "贸易条件")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "贸易条件", editable = true, order = 57)
    private String trade;

    /** 纳税类型字典值，对应字典 {@code partner_pay_tax_type}。 */
    @Schema(description = "纳税类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纳税类型", editable = true, order = 58)
    private String payTaxType;

    /**
     * 纳税信用评估等级代码（A、B、C、D、E、M）。
     *
     * @see PartnerSupplierEnum#TAX_CREDIT_LEVELS
     */
    @Schema(description = "纳税信用评估等级")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纳税信用评估", editable = true, order = 59)
    private String taxCreditEvaluation;

    /**
     * 合同签约主体与生产场地是否一致：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "合同签约主体与生产场地是否一致：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "签约主体与场地一致", editable = true, order = 60)
    private Integer cspVsPsConsistency;

    /** 是否指定评估字典值，对应字典 {@code partner_supplier_is_specify}。 */
    @Schema(description = "是否指定评估字典值")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否指定评估", editable = true, order = 61)
    private String isSpecify;

    /** 开发能力字典值，对应字典 {@code partner_supplier_dev_cap}。 */
    @Schema(description = "开发能力")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发能力", editable = true, order = 62)
    private String developmentCapability;

    /** 配合度字典值，对应字典 {@code partner_supplier_coop_degree}。 */
    @Schema(description = "配合度")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配合度", editable = true, order = 63)
    private String cooperationDegree;

    /** 品质等级选项列表，对应字典 {@code partner_supplier_quality_grade}。 */
    @Schema(description = "品质等级")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品质等级", editable = true, order = 64)
    private List<String> qualityGrade;

    /** 价格档位选项列表，对应字典 {@code partner_supplier_price_tier}。 */
    @Schema(description = "价格档位")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格档位", editable = true, order = 65)
    private List<String> priceTier;

    /** 评估评分。 */
    @Schema(description = "评分")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分", editable = true, order = 66)
    private BigDecimal score;

    /** 等级字典值，对应字典 {@code partner_supplier_grade}。 */
    @Schema(description = "等级")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级", editable = true, order = 67)
    private String grade;

    /** 图片一文件 ID。 */
    @Schema(description = "图片一文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片一", editable = true, order = 68)
    private Long imageFileId1;

    /** 图片一对象键，与 {@code imageFileId1} 共用字段权限。 */
    @Schema(description = "图片一对象键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId1")
    private String imageFileKey1;

    /** 图片一原始文件名，与 {@code imageFileId1} 共用字段权限。 */
    @Schema(description = "图片一文件名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId1")
    private String imageFileName1;

    /** 图片二文件 ID。 */
    @Schema(description = "图片二文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片二", editable = true, order = 69)
    private Long imageFileId2;

    /** 图片二对象键，与 {@code imageFileId2} 共用字段权限。 */
    @Schema(description = "图片二对象键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId2")
    private String imageFileKey2;

    /** 图片二原始文件名，与 {@code imageFileId2} 共用字段权限。 */
    @Schema(description = "图片二文件名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId2")
    private String imageFileName2;

    /** 图片三文件 ID。 */
    @Schema(description = "图片三文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片三", editable = true, order = 70)
    private Long imageFileId3;

    /** 图片三对象键，与 {@code imageFileId3} 共用字段权限。 */
    @Schema(description = "图片三对象键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId3")
    private String imageFileKey3;

    /** 图片三原始文件名，与 {@code imageFileId3} 共用字段权限。 */
    @Schema(description = "图片三文件名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId3")
    private String imageFileName3;

    /** 基本信息主附件文件 ID（与附件列表独立）。 */
    @Schema(description = "基本信息主附件文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "基本信息附件", editable = true, order = 71)
    private Long attachmentFileId;

    /** 基本信息主附件对象键，与 {@code attachmentFileId} 共用字段权限。 */
    @Schema(description = "基本信息主附件对象键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentFileId")
    private String attachmentFileKey;

    /** 基本信息主附件原始文件名，与 {@code attachmentFileId} 共用字段权限。 */
    @Schema(description = "基本信息主附件文件名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentFileId")
    private String attachmentFileName;

    /** PC 端角色 ID 列表（仅维护角色选择，不直接授权员工）。 */
    @Schema(description = "PC 端角色 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "电脑端角色", editable = true, order = 72)
    private List<Long> pcRoleIds;

    /** PC 端角色名称列表，与 {@code pcRoleIds} 共用字段权限。 */
    @Schema(description = "PC 端角色名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "pcRoleIds")
    private List<String> pcRoleNames;

    /** 备用字段 1（支持快捷修改入口独立维护）。 */
    @Schema(description = "备用字段1")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备用字段1", editable = true, order = 73)
    private String extendStr1;

    /** 备用字段 2。 */
    @Schema(description = "备用字段2")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备用字段2", editable = true, order = 74)
    private String extendStr2;

    /** 备用字段 3。 */
    @Schema(description = "备用字段3")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备用字段3", editable = true, order = 75)
    private String extendStr3;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 76)
    private String remark;

    /**
     * 启停状态：0 停用、1 启用（仅通过专用启停端点修改，不映射普通编辑）。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启停状态", editable = true, order = 77)
    private Integer status;

    /** 标记专用接口同步的外部来源，业务资料按当前主体权限和审核状态维护。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean externalManaged;

    /** 外部接入状态，见 {@link ExternalSupplierMode}。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "status")
    private String externalMode;

    /** 外部系统 ID（只读）。 */
    @Schema(description = "外部系统 ID")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部系统ID", editable = false, order = 78)
    private String erpId;

    /** 外部系统子公司标识（只读）。 */
    @Schema(description = "外部系统子公司标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部系统子公司标识", editable = false, order = 79)
    private String erpSubsidiaryId;

    /** 来源企业标识（只读）。 */
    @Schema(description = "来源企业标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源企业标识", editable = false, order = 80)
    private String sourceTenantId;

    /** 来源档案标识（只读）。 */
    @Schema(description = "来源档案标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源档案标识", editable = false, order = 81)
    private String sourceId;

    /**
     * 普通审核状态：0 未审核、1 已审核（只读）。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    @Schema(description = "审核状态：0未审核、1已审核")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 82)
    private Integer checkState;

    /** 普通审核人用户 ID（只读）。 */
    @Schema(description = "审核人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人", editable = false, order = 83)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long checkBy;

    /** 普通审核人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "审核人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 普通审核时间（只读）。 */
    @Schema(description = "审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 84)
    private LocalDateTime checkTime;

    /**
     * 财务审核状态：0 未审核、1 已审核（只读）。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    @Schema(description = "财务审核状态：0未审核、1已审核")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务审核状态", editable = false, order = 85)
    private Integer financeState;

    /** 财务审核人姓名（只读）。 */
    @Schema(description = "财务审核人")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务审核人", editable = false, order = 86)
    private String financeName;

    /** 财务审核时间（只读）。 */
    @Schema(description = "财务审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务审核时间", editable = false, order = 87)
    private LocalDateTime financeTime;

    /**
     * 附件列表审核状态：0 未审核、1 已审核（只读）。
     *
     * @see PartnerSupplierEnum#AUDIT_UNCHECKED
     * @see PartnerSupplierEnum#AUDIT_CHECKED
     */
    @Schema(description = "附件审核状态：0未审核、1已审核")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件审核状态", editable = false, order = 88)
    private Integer filesState;

    /** 附件列表审核人姓名（只读）。 */
    @Schema(description = "附件审核人")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件审核人", editable = false, order = 89)
    private String filesName;

    /** 附件列表审核时间（只读）。 */
    @Schema(description = "附件审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件审核时间", editable = false, order = 90)
    private LocalDateTime filesTime;

    /** 创建人用户 ID（只读）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 91)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 92)
    private LocalDateTime createTime;

    /** 更新人用户 ID（只读）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 93)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 94)
    private LocalDateTime updateTime;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 120)
    @SerializeAsString
    private Long countryId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 121)
    @SerializeAsString
    private Long currencyId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇率", editable = true, order = 122)
    private BigDecimal exchangeRate;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接单公司", editable = true, order = 123)
    @SerializeElementsAsString
    private List<Long> orderCompanyIds;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryId")
    private String countryName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderCompanyIds")
    private String orderCompanyNames;

    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 126)
    private Long covenantId;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantId")
    private String covenantName;

    /** 科目 ID 与标签共用同一业务字段授权，另验来源查询及字段权限。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 127)
    private Long voucherSubjectId;

    /** 编码与名称组成的可读科目标签。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectId")
    private String voucherSubjectName;

    @FieldResource(value = "partnerSupplierCreate", name = "供应商档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CreateFields {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 1)
        private Boolean covenantId;

        /** 新增与编辑分开授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 2)
        private Boolean voucherSubjectId;
    }
}
