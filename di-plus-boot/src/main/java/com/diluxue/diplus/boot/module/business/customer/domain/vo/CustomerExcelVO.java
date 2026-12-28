package com.diluxue.diplus.boot.module.business.customer.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

/**
 * 客户档案全量筛选普通导出受控模型。
 *
 * <p>全部列通过 {@link FieldProperty.Kind#MAP} 追溯至 {@code customer}（及跨资源姓名/加工厂码名）字段权限定义，
 * 由 {@code ExcelUtil} 在开流前同步裁剪无查看权表头与单元格。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = CustomerStatusEnum.RESOURCE_CUSTOMER, purpose = FieldResource.Purpose.EXPORT)
public class CustomerExcelVO {

    /** 客户编码。 */
    @ExcelProperty(value = "客户编码", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 客户名称。 */
    @ExcelProperty(value = "客户名称", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 历史客户全称。 */
    @ExcelProperty(value = "历史客户全称", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String historicalName;

    /** 客户简称。 */
    @ExcelProperty(value = "客户简称", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String shortName;

    /** 序号。 */
    @ExcelProperty(value = "序号", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sortOrder;

    /** 是否母公司。 */
    @ExcelProperty(value = "是否母公司", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isParentCompany;

    /** 总公司名称。 */
    @ExcelProperty(value = "总公司", index = 6)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentCompanyId")
    private String parentCompanyName;

    /** 业务员姓名（跨资源映射 {@code systemUser.realName}）。 */
    @ExcelProperty(value = "业务员", index = 7)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_SYSTEM_USER, value = "realName")
    private String salesmanName;

    /** 业务部门名称。 */
    @ExcelProperty(value = "业务部门", index = 8)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "salesmanDepartmentId")
    private String salesmanDepartmentName;

    /** 所属业务团队名称。 */
    @ExcelProperty(value = "所属业务团队", index = 9)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "teamDepartmentId")
    private String teamDepartmentName;

    /** 品牌名称拼接串。 */
    @ExcelProperty(value = "品牌", index = 10)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brandIds")
    private String brandNames;

    /** 客户等级。 */
    @ExcelProperty(value = "客户等级", index = 11)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String customerGrade;

    /** 付款方式。 */
    @ExcelProperty(value = "付款方式", index = 12)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String payType;

    /** 授信额度。 */
    @ExcelProperty(value = "授信额度", index = 13)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String creditLimit;

    /** 交期延后（天）。 */
    @ExcelProperty(value = "交期延后（天）", index = 14)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String delayDays;

    /** 联系人。 */
    @ExcelProperty(value = "联系人", index = 15)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactName;

    /** 联系电话。 */
    @ExcelProperty(value = "联系电话", index = 16)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactPhone;

    /** 邮箱地址。 */
    @ExcelProperty(value = "邮箱地址", index = 17)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String email;

    /** 联系地址。 */
    @ExcelProperty(value = "联系地址", index = 18)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String address;

    /** 英文联系地址。 */
    @ExcelProperty(value = "英文联系地址", index = 19)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String englishAddress;

    /** 收货地址。 */
    @ExcelProperty(value = "收货地址", index = 20)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String deliveryAddress;

    /** 税率（%）。 */
    @ExcelProperty(value = "税率%", index = 21)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String taxRate;

    /** 面料损耗率（%）。 */
    @ExcelProperty(value = "面料损耗率%", index = 22)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String fabricWasteRate;

    /** 辅料损耗率（%）。 */
    @ExcelProperty(value = "辅料损耗率%", index = 23)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String accessoryWasteRate;

    /** 预收比例（%）。 */
    @ExcelProperty(value = "预收比例%", index = 24)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String receivableRate;

    /** 预收天数。 */
    @ExcelProperty(value = "预收天数", index = 25)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String receivableDays;

    /** 折扣率（%）。 */
    @ExcelProperty(value = "折扣率%", index = 26)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String discountRate;

    /** 按子款生成制单。 */
    @ExcelProperty(value = "按子款生成制单", index = 27)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isSubGenMps;

    /** 客户类型。 */
    @ExcelProperty(value = "客户类型", index = 28)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String customerType;

    /** 交货方式。 */
    @ExcelProperty(value = "交货方式", index = 29)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String deliveryType;

    /** 贸易方式。 */
    @ExcelProperty(value = "贸易方式", index = 30)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String tradeMode;

    /** 启停状态。 */
    @ExcelProperty(value = "启停状态", index = 31)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 业务审核状态。 */
    @ExcelProperty(value = "业务审核状态", index = 32)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkState;

    /** 业务审核人姓名。 */
    @ExcelProperty(value = "业务审核人", index = 33)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "checkBy")
    private String checkByName;

    /** 业务审核时间。 */
    @ExcelProperty(value = "业务审核时间", index = 34)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String checkTime;

    /** 财务审核状态。 */
    @ExcelProperty(value = "财务审核状态", index = 35)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String financeState;

    /** 财务审核人姓名。 */
    @ExcelProperty(value = "财务审核人", index = 36)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "financeBy")
    private String financeName;

    /** 财务审核时间。 */
    @ExcelProperty(value = "财务审核时间", index = 37)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String financeTime;

    /** 关联加工厂编码（跨资源映射 {@code partnerFactory.code}）。 */
    @ExcelProperty(value = "关联加工厂编码", index = 38)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_PARTNER_FACTORY, value = "code")
    private String factoryCode;

    /** 关联加工厂名称（跨资源映射 {@code partnerFactory.name}）。 */
    @ExcelProperty(value = "关联加工厂名称", index = 39)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_PARTNER_FACTORY, value = "name")
    private String factoryName;

    /** 备注。 */
    @ExcelProperty(value = "备注", index = 40)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名。 */
    @ExcelProperty(value = "创建人", index = 41)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @ExcelProperty(value = "创建时间", index = 42)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名。 */
    @ExcelProperty(value = "更新人", index = 43)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间。 */
    @ExcelProperty(value = "更新时间", index = 44)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;

    /** 授权范围内的默认仓编码。 */
    @ExcelProperty(value = "仓库编码", index = 45)
    @FieldProperty(value = "warehouseId")
    private String warehouseCode;

    /** 授权范围内的默认仓名称。 */
    @ExcelProperty(value = "仓库名称", index = 46)
    @FieldProperty(value = "warehouseId")
    private String warehouseName;

    @ExcelProperty(value = "所属国家地区", index = 47)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "countryId")
    private String countryName;

    @ExcelProperty(value = "默认币种", index = 48)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "defaultCurrencyId")
    private String defaultCurrencyName;

    @ExcelProperty(value = "凭证科目", index = 49)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectId")
    private String voucherSubjectName;

    /** 按保存顺序输出主营分类的系列字典名称。 */
    @ExcelProperty(value = "主营分类", index = 50)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String mainCategories;

    /** 客户收货地址，一行一个；另受地址组查看权约束。 */
    @ExcelProperty(value = "收货地址明细", index = 51)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String shippingAddress;

    /** 默认收货地址在当前客户地址列表中的行号。 */
    @ExcelProperty(value = "默认收货行号", index = 52)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String shippingPreferred;
}
