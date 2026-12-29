package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.bo.PartnerContactBO;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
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
 * 加工厂档案编辑请求参数。
 *
 * <p>顶层 {@code id}、{@code version}、{@code extensionVersion} 在默认分组校验定位与两级版本；
 * 其余受控业务字段归属 {@link FieldAccess.Update} 校验组，在事务内锁行后经
 * {@code fieldAccess.merge(original, input)} 合并并校验本次实际提交且有权修改的属性。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = PartnerFactoryEnum.RESOURCE_FACTORY, purpose = FieldResource.Purpose.UPDATE)
public class PartnerFactoryUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 加工厂档案主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "加工厂主键 ID 不能为空")
    @Positive(message = "加工厂主键 ID 必须为正数")
    private Long id;

    /** 档案主表乐观锁版本号。 */
    @Schema(description = "主表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "主表版本号不能为空")
    @PositiveOrZero(message = "主表版本号不能小于 0")
    private Integer version;

    /** 加工厂扩展表乐观锁版本号。 */
    @Schema(description = "扩展表乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "扩展表版本号不能为空")
    @PositiveOrZero(message = "扩展表版本号不能小于 0")
    private Integer extensionVersion;

    /** 加工厂编码（编辑态显式提交时不可清空）。 */
    @Schema(description = "编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "加工厂编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 64, message = "编码最多 64 字符")
    private String code;

    /** 外部编码。 */
    @Schema(description = "外部编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "外部编码最多 100 字符")
    private String externalCode;

    /** 加工厂名称（实际变动时另验 {@code partner:factory:rename}）。 */
    @Schema(description = "名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "加工厂名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 160, message = "名称最多 160 字符")
    private String name;

    /** 加工厂简称（实际变动时另验 {@code partner:factory:rename}）。 */
    @Schema(description = "简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "加工厂简称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "简称最多 100 字符")
    private String shortName;

    /** 加工类型有序 ID 列表（传 {@code []} 清空，省略或 {@code null} 不改原关系）。 */
    @Schema(description = "加工类型 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "加工类型最多选择 100 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "加工类型 ID 必须为正数") Long> typeIds;

    /** 加工厂分类有序 ID 列表（传 {@code []} 清空，省略或 {@code null} 不改原关系）。 */
    @Schema(description = "加工厂分类 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "加工厂分类最多选择 100 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "分类 ID 必须为正数") Long> categoryIds;

    /** 档案邮箱地址。 */
    @Schema(description = "邮箱地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "邮箱地址不能为空")
    @Size(groups = FieldAccess.Update.class, max = 255, message = "邮箱地址最多 255 字符")
    private String email;

    /** 主联系人姓名。 */
    @Schema(description = "主联系人姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "主联系人姓名不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "主联系人姓名最多 100 字符")
    private String contactName;

    /** 主联系人电话。 */
    @Schema(description = "主联系人电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "主联系人电话不能为空")
    @Size(groups = FieldAccess.Update.class, max = 64, message = "主联系人电话最多 64 字符")
    private String contactPhone;

    /** 主联系人邮箱。 */
    @Schema(description = "主联系人邮箱")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "主联系人邮箱最多 255 字符")
    private String contactEmail;

    /** 主联系人职务。 */
    @Schema(description = "主联系人职务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "主联系人职务最多 100 字符")
    private String contactPosition;

    /** 主联系人备注。 */
    @Schema(description = "主联系人备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "主联系人备注最多 500 字符")
    private String contactRemark;

    /** 其他联系人列表（由服务层按槽位与子属性逐项校验字段权限并保留历史空位）。 */
    @Schema(description = "其他联系人列表")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 50, message = "其他联系人最多 50 条")
    private List<PartnerContactBO> otherContacts;

    /** 联系地址。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "联系地址不能为空")
    @Size(groups = FieldAccess.Update.class, max = 500, message = "联系地址最多 500 字符")
    private String address;

    /** 其他地址。 */
    @Schema(description = "其他地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "其他地址最多 255 字符")
    private String otherAddress;

    /** 国家地区（手填文本）。 */
    @Schema(description = "国家地区")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "国家地区最多 200 字符")
    private String countryRegion;

    /** 微信号。 */
    @Schema(description = "微信")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "微信最多 100 字符")
    private String wechat;

    /** QQ 号。 */
    @Schema(description = "QQ")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "QQ 最多 50 字符")
    private String qq;

    /** 信用代码。 */
    @Schema(description = "信用代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "信用代码最多 64 字符")
    private String creditCode;

    /** 传真。 */
    @Schema(description = "传真")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 64, message = "传真最多 64 字符")
    private String fax;

    /** 档案收款人。 */
    @Schema(description = "档案收款人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 160, message = "档案收款人最多 160 字符")
    private String payee;

    /** 档案默认付款方式字典项 ID。 */
    @Schema(description = "付款方式字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "付款方式 ID 必须为正数")
    private Long payTypeId;

    /** 折扣率百分数（13 表示 13%）。 */
    @Schema(description = "折扣率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "折扣率不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = PartnerFactoryEnum.MAX_RATE_INTEGER_DIGITS,
            fraction = PartnerFactoryEnum.SCALE_FOUR, message = "折扣率最多 6 位整数和 4 位小数")
    private BigDecimal discountRate;

    /** 开户银行（第一组）。 */
    @Schema(description = "开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 160, message = "开户银行最多 160 字符")
    private String bankName1;

    /** 银行账号（第一组）。 */
    @Schema(description = "银行账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "银行账号最多 100 字符")
    private String bankAccount1;

    /** 开户银行 2（第二组）。 */
    @Schema(description = "开户银行2")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 160, message = "开户银行2 最多 160 字符")
    private String bankName2;

    /** 银行账号 2（第二组）。 */
    @Schema(description = "银行账号2")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "银行账号2 最多 100 字符")
    private String bankAccount2;

    /** 支付宝账号。 */
    @Schema(description = "支付宝账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "支付宝账号最多 100 字符")
    private String alipayAccount;

    /** 税号。 */
    @Schema(description = "税号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "税号最多 100 字符")
    private String taxNumber;

    /** 发票类型字典项 ID。 */
    @Schema(description = "发票类型字典项 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "发票类型 ID 必须为正数")
    private Long invoiceTypeId;

    /** 票点百分数（13 表示 13%）。 */
    @Schema(description = "票点（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "票点不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = PartnerFactoryEnum.MAX_RATE_INTEGER_DIGITS,
            fraction = PartnerFactoryEnum.SCALE_FOUR, message = "票点最多 6 位整数和 4 位小数")
    private BigDecimal invoiceTax;

    /** 税率百分数（13 表示 13%）。 */
    @Schema(description = "税率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "税率不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = PartnerFactoryEnum.MAX_RATE_INTEGER_DIGITS,
            fraction = PartnerFactoryEnum.SCALE_FOUR, message = "税率最多 6 位整数和 4 位小数")
    private BigDecimal taxRate;

    /**
     * 是否开票，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否开票：0否、1是")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否开票取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否开票取值不合法")
    private Integer isInvoice;

    /** 增值税登记号。 */
    @Schema(description = "增值税登记号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "增值税登记号最多 50 字符")
    private String vatRegNumber;

    /** 贸易条件。 */
    @Schema(description = "贸易条件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "贸易条件最多 200 字符")
    private String trade;

    /** 纳税类型。 */
    @Schema(description = "纳税类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "纳税类型最多 50 字符")
    private String payTaxType;

    /**
     * 交接点编码（手工修改新值仅限 2、4、7、8；未改动时保留历史 1/3/5）。
     *
     * @see PartnerFactoryEnum.HandoverPoint
     */
    @Schema(description = "交接点")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Integer handoverPoint;

    /** 生产效率（有值时须大于 0 且不超过 2，最多 2 位小数）。 */
    @Schema(description = "生产效率")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", inclusive = false, message = "生产效率必须大于 0")
    @DecimalMax(groups = FieldAccess.Update.class, value = "2", message = "生产效率不能超过 2")
    @Digits(groups = FieldAccess.Update.class, integer = 6, fraction = PartnerFactoryEnum.SCALE_TWO,
            message = "生产效率最多保留 2 位小数")
    private BigDecimal produceEfficiency;

    /** 排产人数。 */
    @Schema(description = "排产人数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "排产人数不能小于 0")
    private Integer scheduleCount;

    /** 排产顺序。 */
    @Schema(description = "排产顺序")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "排产顺序不能小于 0")
    private Integer apsIdx;

    /**
     * 参与自动排产，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "参与自动排产：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "参与自动排产取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "参与自动排产取值不合法")
    private Integer isAutoAps;

    /**
     * 发出超期拒收，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "发出超期拒收：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "发出超期拒收取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "发出超期拒收取值不合法")
    private Integer sendRefuse;

    /**
     * 返工超期拒收，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "返工超期拒收：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "返工超期拒收取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "返工超期拒收取值不合法")
    private Integer returnRefuse;

    /**
     * 是否集团排产工厂，0 表示否，1 表示是（未提交时保留存量 NULL 不改写）。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "集团排产：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "集团排产取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "集团排产取值不合法")
    private Integer isGroupSchedule;

    /**
     * 是否工厂排产，0 表示否，1 表示是（未提交时保留存量 NULL 不改写）。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "工厂排产：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "工厂排产取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "工厂排产取值不合法")
    private Integer isFactorySchedule;

    /** 日产量。 */
    @Schema(description = "日产量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "日产量不能小于 0")
    private Integer dailyQty;

    /** 生产单位（字典显示文字）。 */
    @Schema(description = "生产单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "生产单位最多 50 字符")
    private String produceUnit;

    /** CPM 指标。 */
    @Schema(description = "CPM")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @DecimalMin(groups = FieldAccess.Update.class, value = "0", message = "CPM 不能小于 0")
    @Digits(groups = FieldAccess.Update.class, integer = PartnerFactoryEnum.MAX_CPM_INTEGER_DIGITS,
            fraction = PartnerFactoryEnum.SCALE_FOUR, message = "CPM 最多 12 位整数和 4 位小数")
    private BigDecimal cpm;

    /**
     * 外发模式，0 表示 CMT，1 表示 FOB。
     *
     * @see PartnerFactoryEnum.OutsourceType
     */
    @Schema(description = "外发模式：0 CMT、1 FOB")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "外发模式取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "外发模式取值不合法")
    private Integer outsourceType;

    /**
     * 是否向总部买料，0 表示否，1 表示是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否向总部买料：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否向总部买料取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否向总部买料取值不合法")
    private Integer isMaterial;

    /** 认证要求文字列表（传 {@code []} 清空，省略或 {@code null} 不改原值）。 */
    @Schema(description = "认证要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "认证要求最多选择 50 项")
    private List<@Size(groups = FieldAccess.Update.class, max = 100, message = "认证要求单项最多 100 字符") String> certificationRequire;

    /** 品质情况文字列表（传 {@code []} 清空，省略或 {@code null} 不改原值）。 */
    @Schema(description = "品质情况")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 50, message = "品质情况最多选择 50 项")
    private List<@Size(groups = FieldAccess.Update.class, max = 100, message = "品质情况单项最多 100 字符") String> qualityRequirement;

    /** 手填生产线数量。 */
    @Schema(description = "生产线数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "生产线数量不能小于 0")
    private Integer workLineQty;

    /** 车工人数。 */
    @Schema(description = "车工人数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "车工人数不能小于 0")
    private Integer latheOperatorQty;

    /** 其他人员数量。 */
    @Schema(description = "其他人员数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "其他人员数量不能小于 0")
    private Integer otherStaffQty;

    /** 总人数。 */
    @Schema(description = "总人数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "总人数不能小于 0")
    private Integer totalStaffQty;

    /** PC 端角色 ID 列表（传 {@code []} 清空，省略或 {@code null} 不改原值）。 */
    @Schema(description = "PC 角色 ID 列表")
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 100, message = "PC 角色最多选择 100 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "角色 ID 必须为正数") Long> pcRoleIds;

    /** 图片一文件 ID。 */
    @Schema(description = "图片一文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "图片一文件 ID 必须为正数")
    private Long imageFileId1;

    /** 图片二文件 ID。 */
    @Schema(description = "图片二文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "图片二文件 ID 必须为正数")
    private Long imageFileId2;

    /** 图片三文件 ID。 */
    @Schema(description = "图片三文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "图片三文件 ID 必须为正数")
    private Long imageFileId3;

    /** 备用字段 1。 */
    @Schema(description = "备用字段1")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备用字段1 最多 255 字符")
    private String extendStr1;

    /** 备用字段 2。 */
    @Schema(description = "备用字段2")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备用字段2 最多 255 字符")
    private String extendStr2;

    /** 备用字段 3。 */
    @Schema(description = "备用字段3")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 255, message = "备用字段3 最多 255 字符")
    private String extendStr3;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "备注最多 500 字符")
    private String remark;

    /**
     * 是否生成客户标志，0 表示否，1 表示是（开启或取消时另验 {@code partner:factory:genCustomer}）。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否生成客户：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否生成客户取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否生成客户取值不合法")
    private Integer isGenCustomer;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryRegion")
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
    private Long payCompanyId;

    /** 关联外发工序有序 ID 列表（省略保留原值，传 {@code []} 清空；新选限启用态外发工序）。 */
    @Schema(description = "外发工序 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 200, message = "外发工序最多选择 200 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "外发工序 ID 必须为正数") Long> processIds;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive(message = "合同条款 ID 必须为正数")
    private Long covenantId;

    /** 本次新增关联的生产节点 ID 列表（与 {@code removedNodeIds} 互斥，拒绝重复、无效或无权节点；映射 {@code partnerFactory.nodeIds}）。 */
    @Schema(description = "新增生产节点 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeIds")
    @Size(groups = FieldAccess.Update.class, max = 200, message = "新增生产节点最多选择 200 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "新增生产节点 ID 必须为正数") Long> addedNodeIds;

    /** 本次明确移除的生产节点 ID 列表（与 {@code addedNodeIds} 互斥，拒绝重复、无效或无权节点；未列及受限既有关系原样保留；映射 {@code partnerFactory.nodeIds}）。 */
    @Schema(description = "移除生产节点 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nodeIds")
    @Size(groups = FieldAccess.Update.class, max = 200, message = "移除生产节点最多选择 200 项")
    private List<@Positive(groups = FieldAccess.Update.class, message = "移除生产节点 ID 必须为正数") Long> removedNodeIds;
}
