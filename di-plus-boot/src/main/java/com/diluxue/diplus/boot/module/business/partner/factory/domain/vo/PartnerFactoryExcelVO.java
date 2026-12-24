package com.diluxue.diplus.boot.module.business.partner.factory.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import lombok.Data;

/**
 * 加工厂档案当前页受控导出模型。
 *
 * <p>所有单元格值均在服务端服务层转换为可读文字后填入，字段名与列表页列键完全一致，
 * 由 {@code FieldAccess.prepareExport} 按当前账号查看权与请求列顺序动态裁列生成工作簿。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = PartnerFactoryEnum.RESOURCE_FACTORY, purpose = FieldResource.Purpose.EXPORT)
public class PartnerFactoryExcelVO {

    /** 加工厂编码。 */
    @ExcelProperty("编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 外部编码。 */
    @ExcelProperty("外部编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String externalCode;

    /** 加工厂名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 加工厂简称。 */
    @ExcelProperty("简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String shortName;

    /** 加工类型名称拼接文本。 */
    @ExcelProperty("加工类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "typeIds")
    private String typeNames;

    /** 加工厂分类名称拼接文本。 */
    @ExcelProperty("加工厂分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryIds")
    private String categoryNames;

    /** 交接点中文描述。 */
    @ExcelProperty("交接点")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String handoverPoint;

    /** 启停状态中文描述（启用 / 停用）。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 档案邮箱地址。 */
    @ExcelProperty("邮箱地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String email;

    /** 主联系人姓名。 */
    @ExcelProperty("主联系人")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactName;

    /** 主联系人电话。 */
    @ExcelProperty("联系电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactPhone;

    /** 主联系人邮箱。 */
    @ExcelProperty("联系人邮箱")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactEmail;

    /** 主联系人职务。 */
    @ExcelProperty("联系人职务")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactPosition;

    /** 主联系人备注。 */
    @ExcelProperty("联系人备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String contactRemark;

    /** 联系地址。 */
    @ExcelProperty("联系地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String address;

    /** 其他地址。 */
    @ExcelProperty("其他地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String otherAddress;

    /** 国家地区。 */
    @ExcelProperty("国家地区")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String countryRegion;

    /** 微信号。 */
    @ExcelProperty("微信")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String wechat;

    /** QQ 号。 */
    @ExcelProperty("QQ")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String qq;

    /** 信用代码。 */
    @ExcelProperty("信用代码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String creditCode;

    /** 传真。 */
    @ExcelProperty("传真")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String fax;

    /** 档案收款人。 */
    @ExcelProperty("档案收款人")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String payee;

    /** 开户银行（第一组）。 */
    @ExcelProperty("开户银行")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankName1;

    /** 银行账号（第一组）。 */
    @ExcelProperty("银行账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankAccount1;

    /** 开户银行 2（第二组）。 */
    @ExcelProperty("开户银行2")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankName2;

    /** 银行账号 2（第二组）。 */
    @ExcelProperty("银行账号2")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String bankAccount2;

    /** 支付宝账号。 */
    @ExcelProperty("支付宝账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String alipayAccount;

    /** 付款方式名称。 */
    @ExcelProperty("付款方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payTypeId")
    private String payTypeName;

    /** 折扣率（百分数文本）。 */
    @ExcelProperty("折扣率(%)")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String discountRate;

    /** 税号。 */
    @ExcelProperty("税号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String taxNumber;

    /** 发票类型名称。 */
    @ExcelProperty("发票类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "invoiceTypeId")
    private String invoiceTypeName;

    /** 票点（百分数文本）。 */
    @ExcelProperty("票点(%)")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String invoiceTax;

    /** 税率（百分数文本）。 */
    @ExcelProperty("税率(%)")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String taxRate;

    /** 是否开票中文描述（是 / 否）。 */
    @ExcelProperty("是否开票")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isInvoice;

    /** 增值税登记号。 */
    @ExcelProperty("增值税登记号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String vatRegNumber;

    /** 贸易条件。 */
    @ExcelProperty("贸易条件")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String trade;

    /** 纳税类型。 */
    @ExcelProperty("纳税类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String payTaxType;

    /** 生产效率文本。 */
    @ExcelProperty("生产效率")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String produceEfficiency;

    /** 日产量文本。 */
    @ExcelProperty("日产量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String dailyQty;

    /** 生产单位文字。 */
    @ExcelProperty("生产单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String produceUnit;

    /** CPM 文本。 */
    @ExcelProperty("CPM")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String cpm;

    /** 外发模式描述（CMT / FOB）。 */
    @ExcelProperty("外发模式")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String outsourceType;

    /** 是否向总部买料描述（是 / 否）。 */
    @ExcelProperty("是否向总部买料")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isMaterial;

    /** 认证要求拼接文本。 */
    @ExcelProperty("认证要求")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String certificationRequire;

    /** 品质情况拼接文本。 */
    @ExcelProperty("品质情况")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String qualityRequirement;

    /** 生产线数量文本。 */
    @ExcelProperty("生产线数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String workLineQty;

    /** 车工人数文本。 */
    @ExcelProperty("车工人数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String latheOperatorQty;

    /** 其他人员数量文本。 */
    @ExcelProperty("其他人员数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String otherStaffQty;

    /** 总人数文本。 */
    @ExcelProperty("总人数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String totalStaffQty;

    /** 排产人数文本。 */
    @ExcelProperty("排产人数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String scheduleCount;

    /** 排产顺序文本。 */
    @ExcelProperty("排产顺序")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String apsIdx;

    /** 参与自动排产描述（是 / 否）。 */
    @ExcelProperty("参与自动排产")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isAutoAps;

    /** 发出超期拒收描述（是 / 否）。 */
    @ExcelProperty("发出超期拒收")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sendRefuse;

    /** 返工超期拒收描述（是 / 否）。 */
    @ExcelProperty("返工超期拒收")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String returnRefuse;

    /** 集团排产描述（是 / 否 / 空）。 */
    @ExcelProperty("集团排产")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isGroupSchedule;

    /** 工厂排产描述（是 / 否 / 空）。 */
    @ExcelProperty("工厂排产")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isFactorySchedule;

    /** PC 角色名称拼接文本。 */
    @ExcelProperty("PC角色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "pcRoleIds")
    private String pcRoleNames;

    /** 备用字段 1。 */
    @ExcelProperty("备用字段1")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String extendStr1;

    /** 备用字段 2。 */
    @ExcelProperty("备用字段2")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String extendStr2;

    /** 备用字段 3。 */
    @ExcelProperty("备用字段3")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String extendStr3;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 创建人姓名（按所属业务审计字段授权）。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间文本。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String createTime;

    /** 更新人姓名（按所属业务审计字段授权）。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间文本。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String updateTime;

    /** 是否生成客户描述（是 / 否）。 */
    @ExcelProperty("是否生成客户")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String isGenCustomer;

    /** 关联客户编码（跨资源复用 {@code customer.code} 查看权，服务层另校 {@code customer:archive:query}）。 */
    @ExcelProperty("客户编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_CUSTOMER, value = "code")
    private String customerCode;

    /** 关联客户名称（跨资源复用 {@code customer.name} 查看权，服务层另校 {@code customer:archive:query}）。 */
    @ExcelProperty("客户名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = CustomerStatusEnum.RESOURCE_CUSTOMER, value = "name")
    private String customerName;

    @ExcelProperty("币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    @ExcelProperty("接单公司")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderCompanyIds")
    private String orderCompanyNames;

    @ExcelProperty("汇率")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "exchangeRate")
    private String exchangeRate;

    @ExcelProperty("付款公司")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "payCompanyId")
    private String payCompanyName;

    /** 外发工序名称拼接文本（随 {@code partnerFactory.processIds} 授权，服务层另校外发工序查询与名称查看权）。 */
    @ExcelProperty("外发工序")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processIds")
    private String processNames;

    @ExcelProperty("合同条款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "covenantId")
    private String covenantName;
}
