package com.diluxue.diplus.boot.module.business.partner.factory.domain.dto;

import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerBasicReferences;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 加工厂档案 26 列 Excel 导入原始字符串输入模型。
 *
 * <p>严格按已确认 26 列模板顺序声明全部直接 {@link String} 属性（不含 6 个分类列）；
 * 按 4a 规则仅名称与编码必填，允许缺少邮箱、联系人、电话与地址，空白单元格不覆盖已有档案原值。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class PartnerFactoryImportDTO implements PartnerBasicReferences.ImportRow {

    /** 第 1 列：加工厂名称（必填）。 */
    @NotBlank(message = "名称不能为空")
    @Size(max = 160, message = "名称最多 160 字符")
    private String name;

    /** 第 2 列：加工厂编码（必填，按编码新增或更新）。 */
    @NotBlank(message = "编码不能为空")
    @Size(max = 64, message = "编码最多 64 字符")
    private String code;

    /** 第 3 列：简称。 */
    @Size(max = 100, message = "简称最多 100 字符")
    private String shortName;

    /** 第 4 列：交接点文本（裁床→1、裁片加工→2、车缝→3、外发加工→4、尾部→5，洗水/成衣外购及其他非空值→1）。 */
    @Size(max = 50, message = "交接点最多 50 字符")
    private String handoverPoint;

    /** 第 5 列：加工类型名称（多项可用逗号或分号分隔）。 */
    @Size(max = 500, message = "类型最多 500 字符")
    private String factoryType;

    /** 第 6 列：开户银行（第一组）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "开户银行最多 160 字符")
    private String bankName1;

    /** 第 7 列：银行账号（第一组）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "银行账号最多 100 字符")
    private String bankAccount1;

    /** 第 8 列：开户银行 2（第二组）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "开户银行2 最多 160 字符")
    private String bankName2;

    /** 第 9 列：银行账号 2（第二组）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "银行账号2 最多 100 字符")
    private String bankAccount2;

    /** 第 10 列：档案收款人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "收款人最多 160 字符")
    private String payee;

    /** 第 11 列：主联系人电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, message = "联系电话最多 64 字符")
    private String contactPhone;

    /** 第 12 列：联系地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 500, message = "联系地址最多 500 字符")
    private String address;

    /** 第 13 列：主联系人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "联系人最多 100 字符")
    private String contactName;

    /** 第 14 列：税号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "税号最多 100 字符")
    private String taxNumber;

    /** 第 15 列：付款方式名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "付款方式最多 100 字符")
    private String payType;

    /** 第 16 列：税率数字文本（如 13）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, message = "税率格式长度超限")
    private String taxRate;

    /** 第 17 列：票点数字文本（如 13）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 32, message = "票点格式长度超限")
    private String invoiceTax;

    /** 第 18 列：发票类型名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "发票类型最多 100 字符")
    private String invoiceType;

    /** 第 19 列：备用字段 1。 */
    @Size(max = 255, message = "备用字段1 最多 255 字符")
    private String extendStr1;

    /** 第 26 列：备用字段 3。 */
    @Size(max = 255, message = "备用字段3 最多 255 字符")
    private String extendStr3;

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
    @Size(max = 200, message = "付款公司过长")
    private String payCompany;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 300, message = "合同条款过长")
    private String covenantName;
}
