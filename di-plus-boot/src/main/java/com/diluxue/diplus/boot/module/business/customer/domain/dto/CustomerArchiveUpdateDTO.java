package com.diluxue.diplus.boot.module.business.customer.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 客户档案编辑请求参数。
 *
 * <p>{@code id} 与 {@code version} 属定位字段在默认分组校验；其余 72 项可改业务属性归属
 * {@link FieldAccess.Update} 校验组，在锁行后经 {@code fieldAccess.merge(original, input)} 按实际提交且有权修改列合并。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = CustomerStatusEnum.RESOURCE_CUSTOMER, purpose = FieldResource.Purpose.UPDATE)
public class CustomerArchiveUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 客户档案主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "客户主键 ID 不能为空")
    @Positive(message = "客户主键 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 客户编码（显式提交时不可清空；加工厂生成客户从加工厂档案同步改码）。 */
    @Schema(description = "客户编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "客户编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 255, message = "客户编码最多 255 字符")
    private String code;

    /** 客户名称（显式提交时不可清空；加工厂生成客户禁止改名）。 */
    @Schema(description = "客户名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "客户名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 160, message = "客户名称最多 160 字符")
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "英文名称最多 500 字符")
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "繁体名称最多 500 字符")
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "越南名称最多 500 字符")
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "日本名称最多 500 字符")
    private String nameJa;

    /** 客户简称。 */
    @Schema(description = "客户简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "客户简称最多 100 字符")
    private String shortName;

    /** 列表排序序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "序号不能小于 0")
    private Integer sortOrder;

    /**
     * 是否母公司（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否母公司：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否母公司取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否母公司取值不合法")
    private Integer isParentCompany;

    /** 总公司客户 ID。 */
    @Schema(description = "总公司客户 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "总公司客户 ID 必须为正数")
    private Long parentCompanyId;

    /** 默认仓库，清空时不解除仓库关联客户。 */
    @SerializeAsString
    @FieldProperty
    @Positive(groups = FieldAccess.Update.class, message = "默认仓库 ID 必须为正数")
    private Long warehouseId;

    /** 仅本次保存使用，显式建仓时拒绝越权请求。 */
    @FieldProperty(requireEditWhen = true)
    private Boolean createWarehouse;

    /** 交期延后（天）。 */
    @Schema(description = "交期延后（天）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "交期延后天数不能小于 0")
    private Integer delayDays;

    /** 业务员用户 ID。 */
    @Schema(description = "业务员用户 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "业务员用户 ID 必须为正数")
    private Long salesmanUserId;

    /** 所属业务团队部门 ID。 */
    @Schema(description = "所属业务团队 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "所属业务团队 ID 必须为正数")
    private Long teamDepartmentId;

    /** 授信额度。 */
    @Schema(description = "授信额度")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "授信额度不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 12, fraction = 2, message = "授信额度最多 12 位整数且 2 位小数")
    private BigDecimal creditLimit;

    /** 客户等级。 */
    @Schema(description = "客户等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "客户等级最多 100 字符")
    private String customerGrade;

    /** 付款方式。 */
    @Schema(description = "付款方式")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "付款方式最多 100 字符")
    private String payType;

    /** 联系人姓名。 */
    @Schema(description = "联系人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "联系人最多 100 字符")
    private String contactName;

    /** 联系电话。 */
    @Schema(description = "联系电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "联系电话最多 64 字符")
    private String contactPhone;

    /** 邮箱地址。 */
    @Schema(description = "邮箱地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "邮箱地址最多 255 字符")
    private String email;

    /** 联系地址。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "联系地址最多 500 字符")
    private String address;

    /** 英文联系地址。 */
    @Schema(description = "英文联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "英文联系地址最多 500 字符")
    private String englishAddress;

    /** 收货地址。 */
    @Schema(description = "收货地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "收货地址最多 500 字符")
    private String deliveryAddress;

    /** 正式订单颜色。 */
    @Schema(description = "正式订单颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 32, message = "正式订单颜色最多 32 字符")
    private String orderColor;

    /** 预订单颜色。 */
    @Schema(description = "预订单颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 32, message = "预订单颜色最多 32 字符")
    private String preOrderColor;

    /** 税率百分数（0~100）。 */
    @Schema(description = "税率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "税率不能小于 0")
    @DecimalMax(groups = FieldAccess.Update.class, value = "100", message = "税率不能大于 100")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "税率最多 6 位整数且 4 位小数")
    private BigDecimal taxRate;

    /** 面料损耗率百分数。 */
    @Schema(description = "面料损耗率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "面料损耗率不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "面料损耗率最多 6 位整数且 4 位小数")
    private BigDecimal fabricWasteRate;

    /** 辅料损耗率百分数。 */
    @Schema(description = "辅料损耗率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "辅料损耗率不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "辅料损耗率最多 6 位整数且 4 位小数")
    private BigDecimal accessoryWasteRate;

    /** 预收比例百分数。 */
    @Schema(description = "预收比例（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "预收比例不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "预收比例最多 6 位整数且 4 位小数")
    private BigDecimal receivableRate;

    /** 预收天数（允许负整数表示提前天数）。 */
    @Schema(description = "预收天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer receivableDays;

    /** 折扣率百分数。 */
    @Schema(description = "折扣率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "折扣率不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "折扣率最多 6 位整数且 4 位小数")
    private BigDecimal discountRate;

    /**
     * 是否单件码（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否单件码：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否单件码取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否单件码取值不合法")
    private Integer isSingleCode;

    /** 银行代码。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "银行代码最多 64 字符")
    private String bankCode;

    /** 箱长。 */
    @Schema(description = "箱长")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "箱长不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "箱长最多 6 位整数且 4 位小数")
    private BigDecimal boxLength;

    /** 箱宽。 */
    @Schema(description = "箱宽")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "箱宽不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "箱宽最多 6 位整数且 4 位小数")
    private BigDecimal boxWidth;

    /** 箱高。 */
    @Schema(description = "箱高")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "箱高不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "箱高最多 6 位整数且 4 位小数")
    private BigDecimal boxHeight;

    /** 开票名称。 */
    @Schema(description = "开票名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 160, message = "开票名称最多 160 字符")
    private String invoiceName;

    /** 纳税人识别号。 */
    @Schema(description = "纳税人识别号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "纳税人识别号最多 64 字符")
    private String taxpayerIdNo;

    /** 开户银行。 */
    @Schema(description = "开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 160, message = "开户银行最多 160 字符")
    private String invoiceBank;

    /** 开户账号。 */
    @Schema(description = "开户账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "开户账号最多 100 字符")
    private String invoiceAccount;

    /** 客户类型。 */
    @Schema(description = "客户类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "客户类型最多 64 字符")
    private String customerType;

    /** 运费承担方式。 */
    @Schema(description = "运费承担方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "运费承担方式最多 64 字符")
    private String freightPaymentType;

    /** 收款方式。 */
    @Schema(description = "收款方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "收款方式最多 64 字符")
    private String receiveType;

    /**
     * 按子款生成制单（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "按子款生成制单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "按子款生成制单取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "按子款生成制单取值不合法")
    private Integer isSubGenMps;

    /** 价格类型。 */
    @Schema(description = "价格类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "价格类型最多 64 字符")
    private String priceType;

    /** 贸易方式。 */
    @Schema(description = "贸易方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "贸易方式最多 64 字符")
    private String tradeMode;

    /** 主要订单类型偏好。 */
    @Schema(description = "主要订单类型偏好")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "主要订单类型偏好最多 64 字符")
    private String orderTypePreference;

    /** 恩特客户代码。 */
    @Schema(description = "恩特客户代码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "恩特客户代码最多 64 字符")
    private String entCustomerCode;

    /** 税号。 */
    @Schema(description = "税号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "税号最多 64 字符")
    private String taxNumber;

    /** 注册登记号。 */
    @Schema(description = "注册登记号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "注册登记号最多 64 字符")
    private String registrationNumber;

    /**
     * 是否验厂（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否验厂：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否验厂取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否验厂取值不合法")
    private Integer isFactoryAudit;

    /** 注册地址。 */
    @Schema(description = "注册地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "注册地址最多 255 字符")
    private String registrationAddress;

    /** 信保客户名称。 */
    @Schema(description = "信保客户名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 160, message = "信保客户名称最多 160 字符")
    private String creditInsuranceName;

    /** 信用灯评判备注。 */
    @Schema(description = "信用灯评判备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "信用灯评判备注最多 500 字符")
    private String creditRatingRemark;

    /**
     * 是否启用 RFID（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否启用RFID：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否启用RFID取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否启用RFID取值不合法")
    private Integer isUseRfid;

    /**
     * 是否自营工厂（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否自营工厂：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否自营工厂取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否自营工厂取值不合法")
    private Integer isSelfFactory;

    /** 主要销售渠道。 */
    @Schema(description = "主要销售渠道")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "主要销售渠道最多 64 字符")
    private String mainSalesChannels;

    /** 海关注册识别号。 */
    @Schema(description = "海关注册识别号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "海关注册识别号最多 100 字符")
    private String customsRegistrationNo;

    /** 测试要求。 */
    @Schema(description = "测试要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "测试要求最多 500 字符")
    private String testRequirements;

    /** 交货方式。 */
    @Schema(description = "交货方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "交货方式最多 64 字符")
    private String deliveryType;

    /** 客户价格档次。 */
    @Schema(description = "客户价格档次")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "客户价格档次最多 64 字符")
    private String priceTier;

    /** 客户数量档次。 */
    @Schema(description = "客户数量档次")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "客户数量档次最多 64 字符")
    private String quantityTier;

    /** 工厂认证要求多选列表。 */
    @Schema(description = "工厂认证要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "工厂认证要求最多 100 项")
    private List<@Size(groups = FieldAccess.Update.class, max = 100, message = "工厂认证要求单项最多 100 字符") String> factoryCertificationRequire;

    /** 信保情况。 */
    @Schema(description = "信保情况")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "信保情况最多 64 字符")
    private String creditInsuranceStatus;

    /** 国际贸易付款方式。 */
    @Schema(description = "国际贸易付款方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "国际贸易付款方式最多 64 字符")
    private String intlTradePayMethod;

    /** 验货要求。 */
    @Schema(description = "验货要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "验货要求最多 64 字符")
    private String inspectionRequirements;

    /** 利润率上限百分数。 */
    @Schema(description = "利润率上限（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "利润率上限不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "利润率上限最多 6 位整数且 4 位小数")
    private BigDecimal profitUp;

    /** 利润率下限百分数。 */
    @Schema(description = "利润率下限（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "利润率下限不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = 4, message = "利润率下限最多 6 位整数且 4 位小数")
    private BigDecimal profitDown;

    /**
     * 不计算车间下线期（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "不计算车间下线期：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "不计算车间下线期取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "不计算车间下线期取值不合法")
    private Integer workshopOffline;

    /** 图片 1 文件 ID。 */
    @Schema(description = "图片 1 文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "图片 1 文件 ID 必须为正数")
    private Long imageFileId1;

    /** 图片 2 文件 ID。 */
    @Schema(description = "图片 2 文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "图片 2 文件 ID 必须为正数")
    private Long imageFileId2;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "备注最多 500 字符")
    private String remark;

    /** 关联品牌有序 ID 列表（传空数组清空，省略不改）。 */
    @Schema(description = "品牌 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "品牌最多选择 100 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "品牌 ID 必须为正数") Long> brandIds;

    @Schema(description = "所属国家地区")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "所属国家地区 ID 必须为正数")
    private Long countryId;

    @Schema(description = "默认币种")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "默认币种 ID 必须为正数")
    private Long defaultCurrencyId;

    @Schema(description = "凭证科目")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "凭证科目 ID 必须为正数")
    private Long voucherSubjectId;

    @Schema(description = "主营分类，系列字典值有序列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<String> mainCategories;

    @Schema(description = "有序收货地址。编辑时缺省保留，空数组清空，原行带主键")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<CustomerAddressUpdateDTO> addresses;
}
