package com.diluxue.diplus.boot.module.business.customer.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 客户档案普通 29 列 Excel 导入原始字符串输入模型。
 *
 * <p>严格对齐固定 29 列表头顺序（兼容旧版 22、24、26 列），所有列均保留文本原文由
 * {@code CustomerArchiveImporter} 执行整批无写入校验与错误汇总。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class CustomerImportDTO {

    /** 第 1 列：客户编号（留空新增时事务内自动生成 CU 编号）。 */
    @Size(max = 255, message = "客户编号最多 255 字符")
    private String code;

    /** 第 2 列：客户简称。 */
    @Size(max = 100, message = "客户简称最多 100 字符")
    private String shortName;

    /** 第 3 列：业务员姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "业务员最多 100 字符")
    private String salesmanName;

    /** 第 4 列：客户全称（唯一必填）。 */
    @NotBlank(message = "客户全称不能为空")
    @Size(max = 160, message = "客户全称最多 160 字符")
    private String name;

    /** 第 5 列：联系人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "联系人最多 100 字符")
    private String contactName;

    /** 第 6 列：交期延后（天）。 */
    @Size(max = 32, message = "交期延后天数长度不合法")
    private String delayDays;

    /** 第 7 列：联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, message = "联系电话最多 64 字符")
    private String contactPhone;

    /** 第 8 列：联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, message = "联系地址最多 500 字符")
    private String address;

    /** 第 9 列：总公司名称或编码。 */
    @Size(max = 160, message = "总公司最多 160 字符")
    private String parentCompanyName;

    /** 第 10 列：授信额度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, message = "授信额度长度不合法")
    private String creditLimit;

    /** 第 11 列：品牌（多选，逗号或分号分隔）。 */
    @Size(max = 500, message = "品牌文本最多 500 字符")
    private String brandNames;

    /** 第 12 列：客户等级。 */
    @Size(max = 100, message = "客户等级最多 100 字符")
    private String customerGrade;

    /** 第 13 列：付款方式。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "付款方式最多 100 字符")
    private String payType;

    /** 第 14 列：邮箱地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 255, message = "邮箱地址最多 255 字符")
    private String email;

    /** 第 15 列：英文联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, message = "英文联系地址最多 500 字符")
    private String englishAddress;

    /** 第 16 列：备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, message = "备注最多 500 字符")
    private String remark;

    /** 第 17 列：税率%。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, message = "税率长度不合法")
    private String taxRate;

    /** 第 18 列：面料损耗率%。 */
    @Size(max = 32, message = "面料损耗率长度不合法")
    private String fabricWasteRate;

    /** 第 19 列：辅料损耗率%。 */
    @Size(max = 32, message = "辅料损耗率长度不合法")
    private String accessoryWasteRate;

    /** 第 20 列：预收比例%。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, message = "预收比例长度不合法")
    private String receivableRate;

    /** 第 21 列：预收天数（允许负整数）。 */
    @Size(max = 32, message = "预收天数长度不合法")
    private String receivableDays;

    /** 第 22 列：按子款生成制单（是/否）。 */
    @Size(max = 16, message = "按子款生成制单长度不合法")
    private String isSubGenMps;

    @Size(max = 200, message = "所属国家地区最多 200 字符")
    private String countryName;

    @Size(max = 200, message = "默认币种最多 200 字符")
    private String defaultCurrencyName;

    @Size(max = 200, message = "默认仓库最多 200 字符")
    private String warehouseName;

    @Size(max = 200, message = "凭证科目最多 200 字符")
    private String voucherSubjectName;

    /** 第 27 列：主营分类，按系列字典名称或值解析。 */
    @Size(max = 32767, message = "主营分类文本超出 Excel 单元格长度")
    private String mainCategories;

    /** 第 28 列：换行分隔的收货地址，不写入请求审计。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 25100, message = "收货地址最多 50 行，每行最多 500 字符")
    private String shippingAddress;

    /** 第 29 列：收货地址单元格内的行号，从 1 开始。 */
    @Size(max = 2, message = "默认收货行号最多两位")
    private String shippingPreferred;
}
