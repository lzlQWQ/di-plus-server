package com.diluxue.diplus.boot.module.business.partner.supplier.domain.dto;

import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 供应商普通 31 列 Excel 导入原始字符串输入模型。
 *
 * <p>保留旧模板的 30 列，在末尾追加凭证科目；所有列均保持 {@code String} 原文进入校验链，
 * 以便非法格式与冲突错误可按物理行号完整回显修正。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerSupplierImportDTO implements PartnerBasicReferences.ImportRow {

    /** 第 1 列：供货类型（面料->1、辅料->2、其余非空->3）。 */
    @NotBlank(message = "类型不能为空")
    @Size(max = 50, message = "类型长度不能超过 50 个字符")
    private String supplierType;

    /** 第 2 列：供应商名称。 */
    @NotBlank(message = "名称不能为空")
    @Size(max = 160, message = "名称长度不能超过 160 个字符")
    private String name;

    /** 第 3 列：供应商编码。 */
    @NotBlank(message = "编码不能为空")
    @Size(max = 64, message = "编码长度不能超过 64 个字符")
    private String code;

    /** 第 4 列：简称。 */
    @Size(max = 100, message = "简称长度不能超过 100 个字符")
    private String shortName;

    /** 第 5 列：开户银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "开户银行长度不能超过 160 个字符")
    private String bankName1;

    /** 第 6 列：银行账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "银行账号长度不能超过 100 个字符")
    private String bankAccount1;

    /** 第 7 列：收款人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "收款人长度不能超过 160 个字符")
    private String payee;

    /** 第 8 列：联系电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, message = "联系电话长度不能超过 64 个字符")
    private String contactPhone;

    /** 第 9 列：联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, message = "联系地址长度不能超过 500 个字符")
    private String address;

    /** 第 10 列：备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;

    /** 第 11 列：供应商分类（字典值）。 */
    @Size(max = 100, message = "供应商分类长度不能超过 100 个字符")
    private String supplierCategory;

    /** 第 12 列：一级分类名称。 */
    @Size(max = 160, message = "一级分类名称长度不能超过 160 个字符")
    private String firstCategoryName;

    /** 第 13 列：一级分类编码。 */
    @Size(max = 64, message = "一级分类编码长度不能超过 64 个字符")
    private String firstCategoryCode;

    /** 第 14 列：二级分类名称。 */
    @Size(max = 160, message = "二级分类名称长度不能超过 160 个字符")
    private String secondCategoryName;

    /** 第 15 列：二级分类编码。 */
    @Size(max = 64, message = "二级分类编码长度不能超过 64 个字符")
    private String secondCategoryCode;

    /** 第 16 列：三级分类名称。 */
    @Size(max = 160, message = "三级分类名称长度不能超过 160 个字符")
    private String thirdCategoryName;

    /** 第 17 列：三级分类编码。 */
    @Size(max = 64, message = "三级分类编码长度不能超过 64 个字符")
    private String thirdCategoryCode;

    /** 第 18 列：主联系人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "联系人长度不能超过 100 个字符")
    private String contactName;

    /** 第 19 列：税率百分数原文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, message = "税率长度不能超过 32 个字符")
    private String taxRate;

    /** 第 20 列：付款方式原文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "付款方式长度不能超过 100 个字符")
    private String payType;

    /** 第 21 列：票点百分数原文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, message = "票点长度不能超过 32 个字符")
    private String invoiceTax;

    /** 第 22 列：企业税号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "企业税号长度不能超过 100 个字符")
    private String enterpriseTaxNumber;

    /** 第 23 列：发票类型原文。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "发票类型长度不能超过 100 个字符")
    private String invoiceType;

    /** 第 24 列：备用字段 1。 */
    @Size(max = 255, message = "备用字段1长度不能超过 255 个字符")
    private String extendStr1;

    /** 第 25 列：交货方式。 */
    @Size(max = 100, message = "交货方式长度不能超过 100 个字符")
    private String deliveryType;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "国家地区过长")
    private String country;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "币种过长")
    private String currency;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 5000, message = "接单公司过长")
    private String orderCompanies;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "汇率过长")
    private String exchangeRate;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 300, message = "合同条款过长")
    private String covenantName;

    /** 供应商凭证科目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 300, message = "凭证科目过长")
    private String voucherSubjectName;
}
