package com.diluxue.diplus.boot.module.business.customer.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerAuditStateEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 客户档案列表与详情共用视图对象，统一定义 {@code customer} 字段权限目录。
 *
 * <p>完整覆盖本期开放的表单字段（含关联品牌有序列表）及状态、加工厂绑定、来源与两级审计只读字段；
 * 凭证科目预留外键列不在此模型中定义或暴露。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = CustomerStatusEnum.RESOURCE_CUSTOMER, name = "客户档案", purpose = FieldResource.Purpose.OUTPUT)
public class CustomerArchiveVO implements UserService.AuditRow, com.diluxue.diplus.boot.module.system.design.PageDesignService.Row {

    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, List<String>> extensions;


    /** 主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（不单独受字段权限控制）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 客户编码（留空自动生成 CU 编号，按字段权限和客户状态编辑）。 */
    @Schema(description = "客户编码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户编码", editable = true, order = 1)
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成；随 {@code customer.code} 查看权返回）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否系统自动编号：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Integer autoCode;

    /** 客户名称（唯一必填）。 */
    @Schema(description = "客户名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户名称", editable = true, order = 2)
    private String name;

    /** 历史客户全称（新建时等于初始客户名称，后续永不修改，系统只读）。 */
    @Schema(description = "历史客户全称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "历史客户全称", editable = false, order = 3)
    private String historicalName;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名称", editable = true, order = 4)
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体名称", editable = true, order = 5)
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南名称", editable = true, order = 6)
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日本名称", editable = true, order = 7)
    private String nameJa;

    /** 客户简称。 */
    @Schema(description = "客户简称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户简称", editable = true, order = 8)
    private String shortName;

    /** 列表排序序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 9)
    private Integer sortOrder;

    /**
     * 是否母公司（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否母公司：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否母公司", editable = true, order = 10)
    private Integer isParentCompany;

    /** 总公司客户 ID。 */
    @Schema(description = "总公司客户 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "总公司", editable = true, order = 11)
    private Long parentCompanyId;

    /** 总公司客户编码（与 {@code parentCompanyId} 共用字段权且服务层复核 {@code customer.code} 查看权）。 */
    @Schema(description = "总公司编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentCompanyId")
    private String parentCompanyCode;

    /** 总公司客户名称（与 {@code parentCompanyId} 共用字段权且服务层复核 {@code customer.name} 查看权）。 */
    @Schema(description = "总公司名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentCompanyId")
    private String parentCompanyName;

    /** 默认仓库，仅输出可见仓库的主键。 */
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 93)
    private Long warehouseId;

    /** 可查看的仓库原始编码。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(value = "warehouseId")
    private String warehouseCode;

    /** 可查看的仓库名称。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(value = "warehouseId")
    private String warehouseName;

    /** 仅在来源状态可见时标识停用历史项。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(value = "warehouseId")
    private Boolean warehouseEnabled;

    /** 仅供登记提交动作权限，不作为历史值输出。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "自动创建成品仓", editable = true, order = 94)
    private Boolean createWarehouse;

    /** 交期延后（天）。 */
    @Schema(description = "交期延后（天）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交期延后（天）", editable = true, order = 12)
    private Integer delayDays;

    /** 业务员用户 ID。 */
    @Schema(description = "业务员用户 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务员", editable = true, order = 13)
    private Long salesmanUserId;

    /** 业务员姓名（跨资源复用 {@code systemUser.realName} 查看权，且服务层复核 {@code USER} 数据范围）。 */
    @Schema(description = "业务员姓名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_SYSTEM_USER, value = "realName")
    private String salesmanName;

    /** 业务部门 ID（随业务员带出，系统只读）。 */
    @Schema(description = "业务部门 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务部门", editable = false, order = 14)
    private Long salesmanDepartmentId;

    /** 业务部门名称（与 {@code salesmanDepartmentId} 共用字段权限）。 */
    @Schema(description = "业务部门名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "salesmanDepartmentId")
    private String salesmanDepartmentName;

    /** 所属业务团队部门 ID。 */
    @Schema(description = "所属业务团队 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属业务团队", editable = true, order = 15)
    private Long teamDepartmentId;

    /** 所属业务团队名称（与 {@code teamDepartmentId} 共用字段权限）。 */
    @Schema(description = "所属业务团队名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "teamDepartmentId")
    private String teamDepartmentName;

    /** 授信额度。 */
    @Schema(description = "授信额度")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "授信额度", editable = true, order = 16)
    private BigDecimal creditLimit;

    /** 客户等级。 */
    @Schema(description = "客户等级")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户等级", editable = true, order = 17)
    private String customerGrade;

    /** 付款方式。 */
    @Schema(description = "付款方式")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式", editable = true, order = 18)
    private String payType;

    /** 联系人姓名。 */
    @Schema(description = "联系人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系人", editable = true, order = 19)
    private String contactName;

    /** 联系电话。 */
    @Schema(description = "联系电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系电话", editable = true, order = 20)
    private String contactPhone;

    /** 邮箱地址。 */
    @Schema(description = "邮箱地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "邮箱地址", editable = true, order = 21)
    private String email;

    /** 联系地址。 */
    @Schema(description = "联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "联系地址", editable = true, order = 22)
    private String address;

    /** 英文联系地址。 */
    @Schema(description = "英文联系地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文联系地址", editable = true, order = 23)
    private String englishAddress;

    /** 收货地址。 */
    @Schema(description = "收货地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地址", editable = true, order = 24)
    private String deliveryAddress;

    /** 正式订单颜色。 */
    @Schema(description = "正式订单颜色")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正式订单颜色", editable = true, order = 25)
    private String orderColor;

    /** 预订单颜色。 */
    @Schema(description = "预订单颜色")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预订单颜色", editable = true, order = 26)
    private String preOrderColor;

    /** 税率百分数（13 表示 13%）。 */
    @Schema(description = "税率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税率", editable = true, order = 27)
    private BigDecimal taxRate;

    /** 面料损耗率百分数。 */
    @Schema(description = "面料损耗率（%）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料损耗率", editable = true, order = 28)
    private BigDecimal fabricWasteRate;

    /** 辅料损耗率百分数。 */
    @Schema(description = "辅料损耗率（%）")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料损耗率", editable = true, order = 29)
    private BigDecimal accessoryWasteRate;

    /** 预收比例百分数。 */
    @Schema(description = "预收比例（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预收比例", editable = true, order = 30)
    private BigDecimal receivableRate;

    /** 预收天数（允许负整数表示提前天数）。 */
    @Schema(description = "预收天数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预收天数", editable = true, order = 31)
    private Integer receivableDays;

    /** 折扣率百分数。 */
    @Schema(description = "折扣率（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "折扣率", editable = true, order = 32)
    private BigDecimal discountRate;

    /**
     * 是否单件码（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否单件码：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否单件码", editable = true, order = 33)
    private Integer isSingleCode;

    /** 银行代码。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行代码", editable = true, order = 34)
    private String bankCode;

    /** 箱长。 */
    @Schema(description = "箱长")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱长", editable = true, order = 35)
    private BigDecimal boxLength;

    /** 箱宽。 */
    @Schema(description = "箱宽")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱宽", editable = true, order = 36)
    private BigDecimal boxWidth;

    /** 箱高。 */
    @Schema(description = "箱高")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱高", editable = true, order = 37)
    private BigDecimal boxHeight;

    /** 开票名称。 */
    @Schema(description = "开票名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票名称", editable = true, order = 38)
    private String invoiceName;

    /** 纳税人识别号。 */
    @Schema(description = "纳税人识别号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纳税人识别号", editable = true, order = 39)
    private String taxpayerIdNo;

    /** 开户银行。 */
    @Schema(description = "开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 40)
    private String invoiceBank;

    /** 开户账号。 */
    @Schema(description = "开户账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户账号", editable = true, order = 41)
    private String invoiceAccount;

    /** 客户类型。 */
    @Schema(description = "客户类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户类型", editable = true, order = 42)
    private String customerType;

    /** 运费承担方式。 */
    @Schema(description = "运费承担方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "运费承担方式", editable = true, order = 43)
    private String freightPaymentType;

    /** 收款方式。 */
    @Schema(description = "收款方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款方式", editable = true, order = 44)
    private String receiveType;

    /**
     * 按子款生成制单（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "按子款生成制单：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "按子款生成制单", editable = true, order = 45)
    private Integer isSubGenMps;

    /** 价格类型。 */
    @Schema(description = "价格类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格类型", editable = true, order = 46)
    private String priceType;

    /** 贸易方式。 */
    @Schema(description = "贸易方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "贸易方式", editable = true, order = 47)
    private String tradeMode;

    /** 主要订单类型偏好。 */
    @Schema(description = "主要订单类型偏好")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主要订单类型偏好", editable = true, order = 48)
    private String orderTypePreference;

    /** 恩特客户代码。 */
    @Schema(description = "恩特客户代码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "恩特客户代码", editable = true, order = 49)
    private String entCustomerCode;

    /** 税号。 */
    @Schema(description = "税号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税号", editable = true, order = 50)
    private String taxNumber;

    /** 注册登记号。 */
    @Schema(description = "注册登记号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "注册登记号", editable = true, order = 51)
    private String registrationNumber;

    /**
     * 是否验厂（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否验厂：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否验厂", editable = true, order = 52)
    private Integer isFactoryAudit;

    /** 注册地址。 */
    @Schema(description = "注册地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "注册地址", editable = true, order = 53)
    private String registrationAddress;

    /** 信保客户名称。 */
    @Schema(description = "信保客户名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信保客户名称", editable = true, order = 54)
    private String creditInsuranceName;

    /** 信用灯评判备注。 */
    @Schema(description = "信用灯评判备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信用灯评判备注", editable = true, order = 55)
    private String creditRatingRemark;

    /**
     * 是否启用 RFID（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否启用RFID：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否启用RFID", editable = true, order = 56)
    private Integer isUseRfid;

    /**
     * 是否自营工厂（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否自营工厂：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否自营工厂", editable = true, order = 57)
    private Integer isSelfFactory;

    /** 主要销售渠道。 */
    @Schema(description = "主要销售渠道")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主要销售渠道", editable = true, order = 58)
    private String mainSalesChannels;

    /** 海关注册识别号。 */
    @Schema(description = "海关注册识别号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "海关注册识别号", editable = true, order = 59)
    private String customsRegistrationNo;

    /** 测试要求。 */
    @Schema(description = "测试要求")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "测试要求", editable = true, order = 60)
    private String testRequirements;

    /** 交货方式。 */
    @Schema(description = "交货方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货方式", editable = true, order = 61)
    private String deliveryType;

    /** 客户价格档次。 */
    @Schema(description = "客户价格档次")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户价格档次", editable = true, order = 62)
    private String priceTier;

    /** 客户数量档次。 */
    @Schema(description = "客户数量档次")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户数量档次", editable = true, order = 63)
    private String quantityTier;

    /** 客户画像代码（系统只读）。 */
    @Schema(description = "客户画像代码")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户画像代码", editable = false, order = 64)
    private String profileCode;

    /** 工厂认证要求多选列表。 */
    @Schema(description = "工厂认证要求")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工厂认证要求", editable = true, order = 65)
    private List<String> factoryCertificationRequire;

    /** 信保情况。 */
    @Schema(description = "信保情况")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信保情况", editable = true, order = 66)
    private String creditInsuranceStatus;

    /** 国际贸易付款方式。 */
    @Schema(description = "国际贸易付款方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国际贸易付款方式", editable = true, order = 67)
    private String intlTradePayMethod;

    /** 验货要求。 */
    @Schema(description = "验货要求")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验货要求", editable = true, order = 68)
    private String inspectionRequirements;

    /** 利润率上限百分数。 */
    @Schema(description = "利润率上限（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "利润率上限", editable = true, order = 69)
    private BigDecimal profitUp;

    /** 利润率下限百分数。 */
    @Schema(description = "利润率下限（%）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "利润率下限", editable = true, order = 70)
    private BigDecimal profitDown;

    /**
     * 不计算车间下线期（0 否，1 是）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "不计算车间下线期：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不计算车间下线期", editable = true, order = 71)
    private Integer workshopOffline;

    /** 图片 1 文件 ID。 */
    @Schema(description = "图片 1 文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片1", editable = true, order = 72)
    private Long imageFileId1;

    /** 图片 1 预览文件信息（与 {@code imageFileId1} 共用字段权限）。 */
    @Schema(description = "图片 1 预览文件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId1")
    private FileVO imageFile1;

    /** 图片 2 文件 ID。 */
    @Schema(description = "图片 2 文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片2", editable = true, order = 73)
    private Long imageFileId2;

    /** 图片 2 预览文件信息（与 {@code imageFileId2} 共用字段权限）。 */
    @Schema(description = "图片 2 预览文件")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId2")
    private FileVO imageFile2;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 74)
    private String remark;

    /** 关联品牌有序 ID 列表（按选择顺序排列）。 */
    @Schema(description = "品牌 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = true, order = 75)
    private List<Long> brandIds;

    /** 关联品牌有序名称列表（与 {@code brandIds} 共用字段权限，服务层按 {@code PRODUCT_BRAND} 范围与品牌名称权过滤）。 */
    @Schema(description = "品牌名称列表")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandIds")
    private List<String> brandNames;

    /** 当前可见范围内已停用的历史品牌有序 ID 列表（与 {@code brandIds} 共用字段权限，供前端标注停用并允许移除）。 */
    @Schema(description = "已停用历史品牌 ID 列表")
    @SerializeElementsAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandIds")
    private List<Long> disabledBrandIds;

    /**
     * 启停状态（0 停用，1 启用；仅经专用启停端点写入）。
     *
     * @see CustomerStatusEnum
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启停状态", editable = true, order = 76)
    private Integer status;

    /**
     * 是否加工厂生成（0 否，1 是；系统只读）。
     *
     * @see CustomerStatusEnum#FLAG_NO
     * @see CustomerStatusEnum#FLAG_YES
     */
    @Schema(description = "是否加工厂生成：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否加工厂生成", editable = false, order = 77)
    private Integer isFactoryGenCustomer;

    /** 关联加工厂 ID（系统只读）。 */
    @Schema(description = "关联加工厂 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联加工厂", editable = false, order = 78)
    private Long factoryId;

    /** 关联加工厂编码（跨资源复用 {@code partnerFactory.code} 查看权，服务层另校 {@code partner:factory:query}）。 */
    @Schema(description = "关联加工厂编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_PARTNER_FACTORY, value = "code")
    private String factoryCode;

    /** 关联加工厂名称（跨资源复用 {@code partnerFactory.name} 查看权，服务层另校 {@code partner:factory:query}）。 */
    @Schema(description = "关联加工厂名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_PARTNER_FACTORY, value = "name")
    private String factoryName;

    /** 来源企业标识（系统只读）。 */
    @Schema(description = "来源企业标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源企业", editable = false, order = 79)
    private String sourceTenantId;

    /** 来源客户标识（系统只读）。 */
    @Schema(description = "来源客户标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源客户ID", editable = false, order = 80)
    private String sourceId;

    /**
     * 业务审核状态（0 未审，1 已审；系统只读）。
     *
     * @see CustomerAuditStateEnum
     */
    @Schema(description = "业务审核状态：0未审、1已审")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务审核状态", editable = false, order = 81)
    private Integer checkState;

    /** 业务审核人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "业务审核人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务审核人", editable = false, order = 82)
    private Long checkBy;

    /** 业务审核人姓名（按 {@code customer.checkBy} 审计字段授权）。 */
    @Schema(description = "业务审核人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 业务审核时间（系统只读）。 */
    @Schema(description = "业务审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务审核时间", editable = false, order = 83)
    private LocalDateTime checkTime;

    /**
     * 财务审核状态（0 未财审，1 已财审；系统只读）。
     *
     * @see CustomerAuditStateEnum
     */
    @Schema(description = "财务审核状态：0未财审、1已财审")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务审核状态", editable = false, order = 84)
    private Integer financeState;

    /** 财务审核人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "财务审核人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务审核人", editable = false, order = 85)
    private Long financeBy;

    /** 财务审核人姓名（按 {@code customer.financeBy} 审计字段授权）。 */
    @Schema(description = "财务审核人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "financeBy")
    private String financeName;

    /** 财务审核时间（系统只读）。 */
    @Schema(description = "财务审核时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务审核时间", editable = false, order = 86)
    private LocalDateTime financeTime;

    /** 创建人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 87)
    private Long createBy;

    /** 创建人姓名（按 {@code customer.createBy} 审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 88)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读；普通列表与详情置空，仅管理员详情保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 89)
    private Long updateBy;

    /** 更新人姓名（按 {@code customer.updateBy} 审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 90)
    private LocalDateTime updateTime;

    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属国家地区", editable = true, order = 91)
    private Long countryId;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryId")
    private String countryName;

    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认币种", editable = true, order = 92)
    private Long defaultCurrencyId;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "defaultCurrencyId")
    private String defaultCurrencyName;

    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 95)
    private Long voucherSubjectId;

    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectId")
    private String voucherSubjectName;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主营分类", editable = true, order = 96)
    private List<String> mainCategories;

    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地址明细", editable = true, order = 97)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<CustomerAddressVO> addresses;

    /** 仅用于新增关联字段授权，详情和修改沿用客户档案字段目录。 */
    @FieldResource(value = "customerCreate", name = "客户档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CreateFields {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属国家地区", editable = true, order = 1)
        private Boolean countryId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认币种", editable = true, order = 2)
        private Boolean defaultCurrencyId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 3)
        private Boolean voucherSubjectId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主营分类", editable = true, order = 4)
        private Boolean mainCategories;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地址明细", editable = true, order = 5)
        private Boolean addresses;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地址·地址", editable = true, order = 6)
        private Boolean shippingAddress;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货地址·默认", editable = true, order = 7)
        private Boolean shippingPreferred;
    }
}
