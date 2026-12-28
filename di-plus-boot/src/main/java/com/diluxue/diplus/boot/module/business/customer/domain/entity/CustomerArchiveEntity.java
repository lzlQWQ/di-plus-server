package com.diluxue.diplus.boot.module.business.customer.domain.entity;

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
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerAuditStateEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 客户档案主表持久化实体，映射 {@code customer_archive} 表。
 *
 * <p>承载客户档案表内开放字段（品牌关系由 {@link CustomerBrandEntity} 承载，加工厂关联由
 * {@code partner_factory.active_customer_id} 单一事实源派生）、凭证科目预留列（本期不开放任何读写与字段权限注册）、
 * 两级审核字段及 2 个数据库生成列。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "customer_archive", autoResultMap = true)
public class CustomerArchiveEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    @DataChangeLogFieldLabel("主键ID")
    private Long id;

    /** 客户编码（留空自动生成 CU 编号，手填保留原码，企业内未删除记录唯一）。 */
    @DataChangeLogFieldLabel("客户编码")
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("自动编号标记")
    private Integer autoCode;

    /** 客户名称（唯一必填，企业内未删除记录唯一）。 */
    @DataChangeLogFieldLabel("客户名称")
    private String name;

    /** 历史客户全称（新建时等于初始名称，后续永不修改）。 */
    @DataChangeLogFieldLabel("历史客户全称")
    private String historicalName;

    /** 英文名称。 */
    @DataChangeLogFieldLabel("英文名称")
    private String nameEn;

    /** 繁体名称。 */
    @DataChangeLogFieldLabel("繁体名称")
    private String nameTw;

    /** 越南名称。 */
    @DataChangeLogFieldLabel("越南名称")
    private String nameVi;

    /** 日本名称。 */
    @DataChangeLogFieldLabel("日本名称")
    private String nameJa;

    /** 客户简称。 */
    @DataChangeLogFieldLabel("客户简称")
    private String shortName;

    /** 列表排序序号（越小越靠前，留空新建时自动取当前最大序号加 1）。 */
    @DataChangeLogFieldLabel("序号")
    private Integer sortOrder;

    /**
     * 是否母公司（0 否，1 是；母公司禁止再选总公司）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("是否母公司")
    private Integer isParentCompany;

    /** 总公司客户 ID（仅非母公司可选当前企业启用态母公司）。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("总公司ID")
    private Long parentCompanyId;

    /** 交期延后（天）。 */
    @DataChangeLogFieldLabel("交期延后（天）")
    private Integer delayDays;

    /** 业务员用户 ID（关联 {@code user.id}）。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("业务员ID")
    private Long salesmanUserId;

    /** 业务部门 ID（随业务员带出，只读）。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("业务部门ID")
    private Long salesmanDepartmentId;

    /** 所属业务团队部门 ID（关联 {@code department.id}）。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("所属业务团队ID")
    private Long teamDepartmentId;

    /** 默认仓库 ID，独立于仓库自身的客户关联。 */
    @DataChangeLogFieldLabel("默认仓库")
    @SerializeAsString
    private Long warehouseId;

    /** 所属国家地区。 */
    @DataChangeLogFieldLabel("所属国家地区")
    @SerializeAsString
    private Long countryId;

    /** 凭证科目。 */
    @DataChangeLogFieldLabel("凭证科目")
    @SerializeAsString
    private Long voucherSubjectId;

    /** 默认币种。 */
    @DataChangeLogFieldLabel("默认币种")
    @SerializeAsString
    private Long defaultCurrencyId;

    /** 授信额度（十进制精度 14,2，非负）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("授信额度")
    private BigDecimal creditLimit;

    /** 客户等级（字典 {@code customer_grade}）。 */
    @DataChangeLogFieldLabel("客户等级")
    private String customerGrade;

    /** 付款方式（复用字典 {@code partner_pay_type}）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("付款方式")
    private String payType;

    /** 联系人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("联系人")
    private String contactName;

    /** 联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("联系电话")
    private String contactPhone;

    /** 邮箱地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("邮箱地址")
    private String email;

    /** 联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("联系地址")
    private String address;

    /** 英文联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("英文联系地址")
    private String englishAddress;

    /** 收货地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("收货地址")
    private String deliveryAddress;

    /** 正式订单颜色标识。 */
    @DataChangeLogFieldLabel("正式订单颜色")
    private String orderColor;

    /** 预订单颜色标识。 */
    @DataChangeLogFieldLabel("预订单颜色")
    private String preOrderColor;

    /** 税率百分数（13 表示 13%，复用字典 {@code partner_tax_rate}）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("税率")
    private BigDecimal taxRate;

    /** 面料损耗率百分数。 */
    @DataChangeLogFieldLabel("面料损耗率")
    private BigDecimal fabricWasteRate;

    /** 辅料损耗率百分数。 */
    @DataChangeLogFieldLabel("辅料损耗率")
    private BigDecimal accessoryWasteRate;

    /** 预收比例百分数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("预收比例")
    private BigDecimal receivableRate;

    /** 预收天数（允许负整数表示提前天数）。 */
    @DataChangeLogFieldLabel("预收天数")
    private Integer receivableDays;

    /** 折扣率百分数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("折扣率")
    private BigDecimal discountRate;

    /**
     * 是否单件码（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("是否单件码")
    private Integer isSingleCode;

    /** 银行代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("银行代码")
    private String bankCode;

    /** 箱长。 */
    @DataChangeLogFieldLabel("箱长")
    private BigDecimal boxLength;

    /** 箱宽。 */
    @DataChangeLogFieldLabel("箱宽")
    private BigDecimal boxWidth;

    /** 箱高。 */
    @DataChangeLogFieldLabel("箱高")
    private BigDecimal boxHeight;

    /** 开票名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("开票名称")
    private String invoiceName;

    /** 纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("纳税人识别号")
    private String taxpayerIdNo;

    /** 开户银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("开户银行")
    private String invoiceBank;

    /** 开户账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("开户账号")
    private String invoiceAccount;

    /** 客户类型（字典 {@code customer_type}）。 */
    @DataChangeLogFieldLabel("客户类型")
    private String customerType;

    /** 运费承担方式（字典 {@code customer_freight_pay_type}）。 */
    @DataChangeLogFieldLabel("运费承担方式")
    private String freightPaymentType;

    /** 收款方式（字典 {@code customer_receive_type}）。 */
    @DataChangeLogFieldLabel("收款方式")
    private String receiveType;

    /**
     * 按子款生成制单（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("按子款生成制单")
    private Integer isSubGenMps;

    /** 价格类型（字典 {@code customer_price_type}）。 */
    @DataChangeLogFieldLabel("价格类型")
    private String priceType;

    /** 贸易方式（字典 {@code customer_trade_mode}）。 */
    @DataChangeLogFieldLabel("贸易方式")
    private String tradeMode;

    /** 主要订单类型偏好（字典 {@code customer_order_preference}）。 */
    @DataChangeLogFieldLabel("主要订单类型偏好")
    private String orderTypePreference;

    /** 恩特客户代码。 */
    @DataChangeLogFieldLabel("恩特客户代码")
    private String entCustomerCode;

    /** 税号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("税号")
    private String taxNumber;

    /** 注册登记号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("注册登记号")
    private String registrationNumber;

    /**
     * 是否验厂（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("是否验厂")
    private Integer isFactoryAudit;

    /** 注册地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("注册地址")
    private String registrationAddress;

    /** 信保客户名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("信保客户名称")
    private String creditInsuranceName;

    /** 信用灯评判备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("信用灯评判备注")
    private String creditRatingRemark;

    /**
     * 是否启用 RFID（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("是否启用RFID")
    private Integer isUseRfid;

    /**
     * 是否自营工厂（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("是否自营工厂")
    private Integer isSelfFactory;

    /** 主要销售渠道（字典 {@code customer_sales_channel}）。 */
    @DataChangeLogFieldLabel("主要销售渠道")
    private String mainSalesChannels;

    /** 海关注册识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("海关注册识别号")
    private String customsRegistrationNo;

    /** 测试要求。 */
    @DataChangeLogFieldLabel("测试要求")
    private String testRequirements;

    /** 交货方式（复用字典 {@code partner_delivery_type}）。 */
    @DataChangeLogFieldLabel("交货方式")
    private String deliveryType;

    /** 客户价格档次（字典 {@code customer_price_tier}）。 */
    @DataChangeLogFieldLabel("客户价格档次")
    private String priceTier;

    /** 客户数量档次（字典 {@code customer_quantity_tier}）。 */
    @DataChangeLogFieldLabel("客户数量档次")
    private String quantityTier;

    /** 客户画像代码（系统只读）。 */
    @DataChangeLogFieldLabel("客户画像代码")
    private String profileCode;

    /** 工厂认证要求多选列表（数据库 JSON 数组，复用字典 {@code partner_factory_cert_require}）。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @DataChangeLogFieldLabel("工厂认证要求")
    private List<String> factoryCertificationRequire;

    /** 主营分类，按选取顺序保存系列字典值，不绑定展示名。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> mainCategories;

    /** 信保情况（字典 {@code customer_credit_ins_status}）。 */
    @DataChangeLogFieldLabel("信保情况")
    private String creditInsuranceStatus;

    /** 国际贸易付款方式（字典 {@code customer_intl_pay_method}）。 */
    @DataChangeLogFieldLabel("国际贸易付款方式")
    private String intlTradePayMethod;

    /** 验货要求（字典 {@code customer_inspection_req}）。 */
    @DataChangeLogFieldLabel("验货要求")
    private String inspectionRequirements;

    /** 利润率上限百分数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("利润率上限")
    private BigDecimal profitUp;

    /** 利润率下限百分数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("利润率下限")
    private BigDecimal profitDown;

    /**
     * 不计算车间下线期（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @DataChangeLogFieldLabel("不计算车间下线期")
    private Integer workshopOffline;

    /** 图片 1 文件 ID（显式映射含下划线数字列名）。 */
    @SerializeAsString
    @TableField("image_file_id_1")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("图片1")
    private Long imageFileId1;

    /** 图片 2 文件 ID（显式映射含下划线数字列名）。 */
    @SerializeAsString
    @TableField("image_file_id_2")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("图片2")
    private Long imageFileId2;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 来源企业标识（跨企业下发预留，非空时本地禁止普通编辑/启停/调序/审核/导入/B02）。 */
    @DataChangeLogFieldLabel("来源企业")
    private String sourceTenantId;

    /** 来源客户标识（跨企业下发预留）。 */
    @DataChangeLogFieldLabel("来源客户ID")
    private String sourceId;

    /**
     * 启停状态（0 停用，1 启用）。
     *
     * @see CustomerStatusEnum
     */
    @DataChangeLogFieldLabel("启停状态")
    private Integer status;

    /**
     * 业务审核状态（0 未审，1 已审）。
     *
     * @see CustomerAuditStateEnum
     */
    @DataChangeLogFieldLabel("业务审核状态")
    private Integer checkState;

    /** 业务审核人用户 ID。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("业务审核人")
    private Long checkBy;

    /** 业务审核时间。 */
    @DataChangeLogFieldLabel("业务审核时间")
    private LocalDateTime checkTime;

    /**
     * 财务审核状态（0 未财审，1 已财审）。
     *
     * @see CustomerAuditStateEnum
     */
    @DataChangeLogFieldLabel("财务审核状态")
    private Integer financeState;

    /** 财务审核人用户 ID。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("财务审核人")
    private Long financeBy;

    /** 财务审核人姓名（财审时写入当前操作人姓名）。 */
    @DataChangeLogFieldLabel("财务审核人姓名")
    private String financeName;

    /** 财务审核时间。 */
    @DataChangeLogFieldLabel("财务审核时间")
    private LocalDateTime financeTime;

    /** 数据库生成列：有效编码（禁止插入与更新写入）。 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeCode;

    /** 数据库生成列：有效名称（禁止插入与更新写入）。 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private String activeName;

    /** 乐观锁版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /**
     * 逻辑删除状态（0 有效，1 已删除）。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}
