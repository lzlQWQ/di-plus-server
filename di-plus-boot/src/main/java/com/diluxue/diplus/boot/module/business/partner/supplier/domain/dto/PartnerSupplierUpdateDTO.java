package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 往来单位供应商档案普通编辑请求参数。
 *
 * <p>定位参数 {@code id}、{@code version} 与 {@code extensionVersion} 在入口直接校验；
 * 所有业务属性归入 {@link FieldAccess.Update} 校验组，经 {@code fieldAccess.merge} 仅校验本次合法提交项。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerSupplier", purpose = FieldResource.Purpose.UPDATE)
public class PartnerSupplierUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 供应商档案主键 ID。 */
    @Schema(description = "供应商档案主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "供应商 ID 不能为空")
    @Positive(message = "供应商 ID 必须为正数")
    private Long id;

    /** 主表乐观锁版本号。 */
    @Schema(description = "主表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "主表版本号不能为空")
    @PositiveOrZero(message = "主表版本号不能小于 0")
    private Integer version;

    /** 供应商扩展表乐观锁版本号。 */
    @Schema(description = "扩展表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "扩展表版本号不能为空")
    @PositiveOrZero(message = "扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 供应商编码（编辑时若提交不能为空）。 */
    @Schema(description = "供应商编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "供应商编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 64, message = "编码长度不能超过 64 个字符", groups = FieldAccess.Update.class)
    private String code;

    /** 外部编码。 */
    @Schema(description = "外部编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "外部编码长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String externalCode;

    /** 供应商名称（实际修改时另验改名操作权）。 */
    @Schema(description = "供应商名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "供应商名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "名称长度不能超过 160 个字符", groups = FieldAccess.Update.class)
    private String name;

    /** 供应商简称（实际修改时另验改名操作权）。 */
    @Schema(description = "供应商简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "简称长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String shortName;

    /**
     * 供货类型编码：1 面料、2 辅料、3 全部。
     *
     * @see PartnerSupplierEnum
     */
    @Schema(description = "供货类型：1面料、2辅料、3全部")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "供货类型不能为空", groups = FieldAccess.Update.class)
    private Integer supplierType;

    /** 供应商分类字典值。 */
    @Schema(description = "供应商分类字典值")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "供应商分类长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String supplierCategory;

    /** 多选供应商分类树节点 ID 列表（省略保留，传空列表清空）。 */
    @Schema(description = "所属分类树 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(message = "分类 ID 不能为空", groups = FieldAccess.Update.class) @Positive(message = "分类 ID 必须为正数", groups = FieldAccess.Update.class) Long> categoryIds;

    /** 档案排序号。 */
    @Schema(description = "档案排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "排序号不能小于 0", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 繁体中文名（仅启用多语言时允许改写且另验改名权）。 */
    @Schema(description = "繁体中文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "繁体中文名长度不能超过 500 个字符", groups = FieldAccess.Update.class)
    private String nameTw;

    /** 英文名（仅启用多语言时允许改写且另验改名权）。 */
    @Schema(description = "英文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "英文名长度不能超过 500 个字符", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 越南语名（仅启用多语言时允许改写且另验改名权）。 */
    @Schema(description = "越南语名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "越南语名长度不能超过 500 个字符", groups = FieldAccess.Update.class)
    private String nameVi;

    /** 日文名（仅启用多语言时允许改写且另验改名权）。 */
    @Schema(description = "日文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "日文名长度不能超过 500 个字符", groups = FieldAccess.Update.class)
    private String nameJa;

    /** 档案邮箱地址。 */
    @Schema(description = "邮箱地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "邮箱地址长度不能超过 255 个字符", groups = FieldAccess.Update.class)
    private String email;

    /** 主联系人姓名。 */
    @Schema(description = "主联系人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "主联系人姓名长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String contactName;

    /** 主联系人电话。 */
    @Schema(description = "主联系人电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "主联系人电话长度不能超过 64 个字符", groups = FieldAccess.Update.class)
    private String contactPhone;

    /** 主联系人邮箱。 */
    @Schema(description = "主联系人邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "主联系人邮箱长度不能超过 255 个字符", groups = FieldAccess.Update.class)
    private String contactEmail;

    /** 主联系人职务。 */
    @Schema(description = "主联系人职务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "主联系人职务长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String contactPosition;

    /** 主联系人备注。 */
    @Schema(description = "主联系人备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "主联系人备注长度不能超过 500 个字符", groups = FieldAccess.Update.class)
    private String contactRemark;

    /** 其他联系人列表（由服务端按槽位与子属性权限逐项合并）。 */
    @Schema(description = "其他联系人列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<PartnerContactBO> otherContacts;

    /** 联系地址。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "联系地址长度不能超过 500 个字符", groups = FieldAccess.Update.class)
    private String address;

    /** 其他地址。 */
    @Schema(description = "其他地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "其他地址长度不能超过 255 个字符", groups = FieldAccess.Update.class)
    private String otherAddress;

    /** 微信。 */
    @Schema(description = "微信")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "微信长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String wechat;

    /** QQ。 */
    @Schema(description = "QQ")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "QQ 长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String qq;

    /** 信用代码。 */
    @Schema(description = "信用代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "信用代码长度不能超过 64 个字符", groups = FieldAccess.Update.class)
    private String creditCode;

    /** 传真。 */
    @Schema(description = "传真")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "传真长度不能超过 64 个字符", groups = FieldAccess.Update.class)
    private String fax;

    /** 购置期。 */
    @Schema(description = "购置期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "购置期不能小于 0", groups = FieldAccess.Update.class)
    @Digits(integer = 6, fraction = 2, message = "购置期最多 6 位整数和 2 位小数", groups = FieldAccess.Update.class)
    private BigDecimal purchasePeriod;

    /** 交货方式。 */
    @Schema(description = "交货方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "交货方式长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String deliveryType;

    /** 交货周期。 */
    @Schema(description = "交货周期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "交货周期长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String deliveryCycle;

    /** 起订量。 */
    @Schema(description = "起订量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "起订量长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String minimumOrderQuantity;

    /** 产地。 */
    @Schema(description = "产地")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 150, message = "产地长度不能超过 150 个字符", groups = FieldAccess.Update.class)
    private String placeOrigin;

    /**
     * 指定供应商开关标志：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否指定供应商：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer isSpecified;

    /**
     * 供应商条码绑定开关标志：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否绑定供应商条码：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer isProviderBarcode;

    /**
     * 条码绑定方向：1 入库、2 出库。
     *
     * @see PartnerSupplierEnum#BIND_TYPE_INBOUND
     * @see PartnerSupplierEnum#BIND_TYPE_OUTBOUND
     */
    @Schema(description = "条码绑定方向：1入库、2出库")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer bindType;

    /** 档案收款人。 */
    @Schema(description = "档案收款人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "收款人长度不能超过 160 个字符", groups = FieldAccess.Update.class)
    private String payee;

    /** 开户银行名称。 */
    @Schema(description = "开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "开户银行长度不能超过 160 个字符", groups = FieldAccess.Update.class)
    private String bankName1;

    /** 银行代码。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "银行代码长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String bankCode;

    /** 开户行行号。 */
    @Schema(description = "开户行行号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "开户行行号长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String bankNumber;

    /** 银行账号一。 */
    @Schema(description = "银行账号一")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "银行账号一长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String bankAccount1;

    /** 银行账号二。 */
    @Schema(description = "银行账号二")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "银行账号二长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String bankAccount2;

    /** 支付宝账号。 */
    @Schema(description = "支付宝账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "支付宝账号长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String alipayAccount;

    /** 付款方名称。 */
    @Schema(description = "付款方")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "付款方长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String payUnit;

    /** 档案默认付款方式字典项 ID。 */
    @Schema(description = "默认付款方式字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "付款方式 ID 必须为正数", groups = FieldAccess.Update.class)
    private Long payTypeId;

    /** 折扣率百分数。 */
    @Schema(description = "折扣率百分数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "折扣率不能小于 0", groups = FieldAccess.Update.class)
    @Digits(integer = 6, fraction = 4, message = "折扣率最多 6 位整数和 4 位小数", groups = FieldAccess.Update.class)
    private BigDecimal discountRate;

    /** 发票类型字典项 ID。 */
    @Schema(description = "发票类型字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "发票类型 ID 必须为正数", groups = FieldAccess.Update.class)
    private Long invoiceTypeId;

    /** 票点百分数。 */
    @Schema(description = "票点百分数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "票点不能小于 0", groups = FieldAccess.Update.class)
    @Digits(integer = 6, fraction = 4, message = "票点最多 6 位整数和 4 位小数", groups = FieldAccess.Update.class)
    private BigDecimal invoiceTax;

    /**
     * 是否开票：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否开票：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer isInvoice;

    /** 税率百分数。 */
    @Schema(description = "税率百分数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "税率不能小于 0", groups = FieldAccess.Update.class)
    @Digits(integer = 6, fraction = 4, message = "税率最多 6 位整数和 4 位小数", groups = FieldAccess.Update.class)
    private BigDecimal taxRate;

    /** 企业税号。 */
    @Schema(description = "企业税号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "企业税号长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String enterpriseTaxNumber;

    /** 纳税人识别号。 */
    @Schema(description = "纳税人识别号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "纳税人识别号长度不能超过 100 个字符", groups = FieldAccess.Update.class)
    private String taxpayerNumber;

    /** 增值税登记号。 */
    @Schema(description = "增值税登记号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "增值税登记号长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String vatRegNumber;

    /** 贸易条件。 */
    @Schema(description = "贸易条件")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "贸易条件长度不能超过 200 个字符", groups = FieldAccess.Update.class)
    private String trade;

    /** 纳税类型。 */
    @Schema(description = "纳税类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "纳税类型长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String payTaxType;

    /**
     * 纳税信用评估等级代码（A、B、C、D、E、M）。
     *
     * @see PartnerSupplierEnum#TAX_CREDIT_LEVELS
     */
    @Schema(description = "纳税信用评估等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 2, message = "纳税信用评估长度不能超过 2 个字符", groups = FieldAccess.Update.class)
    private String taxCreditEvaluation;

    /**
     * 合同签约主体与生产场地是否一致：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "合同签约主体与生产场地是否一致：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer cspVsPsConsistency;

    /** 是否指定评估字典值。 */
    @Schema(description = "是否指定评估字典值")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "是否指定评估长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String isSpecify;

    /** 开发能力。 */
    @Schema(description = "开发能力")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "开发能力长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String developmentCapability;

    /** 配合度。 */
    @Schema(description = "配合度")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "配合度长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String cooperationDegree;

    /** 品质等级选项列表。 */
    @Schema(description = "品质等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotBlank(message = "品质等级项不能为空", groups = FieldAccess.Update.class) @Size(max = 100, message = "品质等级项过长", groups = FieldAccess.Update.class) String> qualityGrade;

    /** 价格档位选项列表。 */
    @Schema(description = "价格档位")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotBlank(message = "价格档位项不能为空", groups = FieldAccess.Update.class) @Size(max = 100, message = "价格档位项过长", groups = FieldAccess.Update.class) String> priceTier;

    /** 评估评分。 */
    @Schema(description = "评分")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(value = "0", message = "评分不能小于 0", groups = FieldAccess.Update.class)
    @Digits(integer = 8, fraction = 2, message = "评分最多 8 位整数和 2 位小数", groups = FieldAccess.Update.class)
    private BigDecimal score;

    /** 等级。 */
    @Schema(description = "等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "等级长度不能超过 50 个字符", groups = FieldAccess.Update.class)
    private String grade;

    /** 图片一文件 ID。 */
    @Schema(description = "图片一文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "图片一文件 ID 必须为正数", groups = FieldAccess.Update.class)
    private Long imageFileId1;

    /** 图片二文件 ID。 */
    @Schema(description = "图片二文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "图片二文件 ID 必须为正数", groups = FieldAccess.Update.class)
    private Long imageFileId2;

    /** 图片三文件 ID。 */
    @Schema(description = "图片三文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "图片三文件 ID 必须为正数", groups = FieldAccess.Update.class)
    private Long imageFileId3;

    /** 基本信息主附件文件 ID。 */
    @Schema(description = "基本信息主附件文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "基本信息主附件文件 ID 必须为正数", groups = FieldAccess.Update.class)
    private Long attachmentFileId;

    /** PC 端角色 ID 列表（省略保留，传空列表清空）。 */
    @Schema(description = "PC 端角色 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<@NotNull(message = "角色 ID 不能为空", groups = FieldAccess.Update.class) @Positive(message = "角色 ID 必须为正数", groups = FieldAccess.Update.class) Long> pcRoleIds;

    /** 备用字段 1。 */
    @Schema(description = "备用字段1")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "备用字段1长度不能超过 255 个字符", groups = FieldAccess.Update.class)
    private String extendStr1;

    /** 备用字段 2。 */
    @Schema(description = "备用字段2")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "备用字段2长度不能超过 255 个字符", groups = FieldAccess.Update.class)
    private String extendStr2;

    /** 备用字段 3。 */
    @Schema(description = "备用字段3")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 255, message = "备用字段3长度不能超过 255 个字符", groups = FieldAccess.Update.class)
    private String extendStr3;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "备注长度不能超过 500 个字符", groups = FieldAccess.Update.class)
    private String remark;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long countryId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long currencyId;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @jakarta.validation.constraints.Positive(message = "汇率必须大于零", groups = FieldAccess.Update.class)
    @jakarta.validation.constraints.Digits(integer = 14, fraction = 10, message = "汇率精度超限", groups = FieldAccess.Update.class)
    private BigDecimal exchangeRate;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeElementsAsString
    private List<Long> orderCompanyIds;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive(message = "合同条款 ID 必须为正数")
    private Long covenantId;

    /** 供应商凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive(message = "凭证科目 ID 必须为正数")
    private Long voucherSubjectId;
}
