package com.diluxue.diplus.boot.module.business.partner.supplieraddress.service;

import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;
import jakarta.annotation.Resource;
import java.util.Map;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressImportDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressAddDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Component
public class PartnerSupplierAddressImporter extends AbstractExcelImporter<PartnerSupplierAddressImportDTO, PartnerSupplierAddressAddDTO> {
    private final PartnerSupplierAddressService service;
    private final BasicCurrencyService currencies;
    private final BasicCountryService countries;
    private final FieldAccess fields;

    /** 仅在模板包含显式关联时读取科目档案。 */
    @Resource
    private SupplyReferences supply;

    /** 合同名称允许按单据类型重名。 */
    @Resource
    private BasicCovenantService covenants;

    public PartnerSupplierAddressImporter(Validator validator, PartnerSupplierAddressService service, BasicCurrencyService currencies, BasicCountryService countries, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.currencies = currencies;
        this.countries = countries;
        this.fields = fields;
    }

    @Override
    protected void checkAccess() {
        fields.requireEdit("partnerSupplierAddressCreate", "supplierId");
    }

    @Override
    protected Class<PartnerSupplierAddressImportDTO> inputType() {
        return PartnerSupplierAddressImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "供应商地址档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。必填：供应商。", "编码、电话、账号请设为文本。关联填唯一编码或名称。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("supplierId").title("供应商").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("地址名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkAddress").title("联系地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkName").title("联系人").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkTel").title("联系电话").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("email").title("邮箱").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("faxNumber").title("传真").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("otherAddress").title("其他地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("countryId").title("国家地区").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("placeOrigin").title("产地").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("purchasePeriod").title("采购周期（天）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("deliveryType").title("交付方式").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("payType").title("付款方式").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("invoiceType").title("开票类型").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("taxRate").title("税率（%）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("currencyId").title("币种").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("exchangeRate").title("汇率").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("standardMoney").title("本位币").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("payee").title("收款人").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankName").title("开户银行").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankAccount").title("银行账号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankAccountTwo").title("银行账号二").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("alipayAccount").title("支付宝账号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("creditCode").title("信用代码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("enterpriseTaxNumber").title("企业税号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("voucherSubjectName").title("凭证科目").formatDescription("关联填档案:完整标签，手填原文可加文字:前缀").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("covenantName").title("合同约定").formatDescription("关联填档案:完整标签，手填原文可加文字:前缀").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()).stream()
                .filter(column -> fields.canEdit("partnerSupplierAddressCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<PartnerSupplierAddressAddDTO> validateAndConvert(List<ExcelImportRowDTO<PartnerSupplierAddressImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<PartnerSupplierAddressAddDTO>();
        var supplierIdOptions = rows.stream().anyMatch(r -> StringUtils.isNotBlank(r.getData().getSupplierId()))
                ? service.supplierOptions() : List.<SelectOptionVO>of();
        var countryIdOptions = rows.stream().anyMatch(r -> StringUtils.isNotBlank(r.getData().getCountryId()))
                ? can("basic:country:query") ? countries.queryOptions() : List.<SelectOptionVO>of() : List.<SelectOptionVO>of();
        var currencyIdOptions = rows.stream().anyMatch(r -> StringUtils.isNotBlank(r.getData().getCurrencyId()))
                ? currencies.importOptions() : List.<SelectOptionVO>of();
        Map<String, Long> subjects = rows.stream().anyMatch(r -> SupplyReferences.linked(r.getData().getVoucherSubjectName()))
                ? supply.subjectIndex(true) : Map.of();
        Map<String, Long> contracts = rows.stream().anyMatch(r -> SupplyReferences.linked(r.getData().getCovenantName()))
                && can("basic:covenant:query") && fields.canView("basicCovenant", "name")
                && fields.canView("basicCovenant", "covenantType")
                ? SupplyReferences.optionIndex(covenants.queryOptions()) : Map.of();
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new PartnerSupplierAddressAddDTO();
            if (StringUtils.isNotBlank(row.getSupplierId())) fields.requireEdit("partnerSupplierAddressCreate", "supplierId");
            input.setSupplierId(match(supplierIdOptions, StringUtils.stripToNull(row.getSupplierId()), line, "supplierId", errors));
            if (StringUtils.isNotBlank(row.getName())) fields.requireEdit("partnerSupplierAddressCreate", "name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotBlank(row.getLinkAddress())) fields.requireEdit("partnerSupplierAddressCreate", "linkAddress");
            input.setLinkAddress(StringUtils.stripToNull(row.getLinkAddress()));
            if (StringUtils.isNotBlank(row.getLinkName())) fields.requireEdit("partnerSupplierAddressCreate", "linkName");
            input.setLinkName(StringUtils.stripToNull(row.getLinkName()));
            if (StringUtils.isNotBlank(row.getLinkTel())) fields.requireEdit("partnerSupplierAddressCreate", "linkTel");
            input.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
            if (StringUtils.isNotBlank(row.getEmail())) fields.requireEdit("partnerSupplierAddressCreate", "email");
            input.setEmail(StringUtils.stripToNull(row.getEmail()));
            if (StringUtils.isNotBlank(row.getFaxNumber())) fields.requireEdit("partnerSupplierAddressCreate", "faxNumber");
            input.setFaxNumber(StringUtils.stripToNull(row.getFaxNumber()));
            if (StringUtils.isNotBlank(row.getOtherAddress())) fields.requireEdit("partnerSupplierAddressCreate", "otherAddress");
            input.setOtherAddress(StringUtils.stripToNull(row.getOtherAddress()));
            if (StringUtils.isNotBlank(row.getCountryId())) fields.requireEdit("partnerSupplierAddressCreate", "countryId");
            input.setCountryId(match(countryIdOptions, StringUtils.stripToNull(row.getCountryId()), line, "countryId", errors));
            if (StringUtils.isNotBlank(row.getPlaceOrigin())) fields.requireEdit("partnerSupplierAddressCreate", "placeOrigin");
            input.setPlaceOrigin(StringUtils.stripToNull(row.getPlaceOrigin()));
            if (StringUtils.isNotBlank(row.getPurchasePeriod())) fields.requireEdit("partnerSupplierAddressCreate", "purchasePeriod");
            if (StringUtils.stripToNull(row.getPurchasePeriod()) != null) {
                try {
                    var value = new java.math.BigDecimal(row.getPurchasePeriod().strip());
                    if (value.signum() < 0) throw new ArithmeticException();
                    input.setPurchasePeriod(value.intValueExact());
                } catch (NumberFormatException | ArithmeticException invalid) {
                    errors.add(line, "purchasePeriod", "请检查采购周期（天）的范围和精度");
                }
            }
            if (StringUtils.isNotBlank(row.getDeliveryType())) fields.requireEdit("partnerSupplierAddressCreate", "deliveryType");
            input.setDeliveryType(StringUtils.stripToNull(row.getDeliveryType()));
            if (StringUtils.isNotBlank(row.getPayType())) fields.requireEdit("partnerSupplierAddressCreate", "payType");
            input.setPayType(StringUtils.stripToNull(row.getPayType()));
            if (StringUtils.isNotBlank(row.getInvoiceType())) fields.requireEdit("partnerSupplierAddressCreate", "invoiceType");
            input.setInvoiceType(StringUtils.stripToNull(row.getInvoiceType()));
            if (StringUtils.isNotBlank(row.getTaxRate())) fields.requireEdit("partnerSupplierAddressCreate", "taxRate");
            if (StringUtils.stripToNull(row.getTaxRate()) != null) {
                try {
                    var value = new java.math.BigDecimal(row.getTaxRate().strip());
                    if (value.scale() > 6 || value.precision() - value.scale() > 3 || value.signum() < 0 || value.compareTo(java.math.BigDecimal.valueOf(100)) > 0) throw new ArithmeticException();
                    input.setTaxRate(value);
                } catch (NumberFormatException | ArithmeticException invalid) {
                    errors.add(line, "taxRate", "请检查税率（%）的范围和精度");
                }
            }
            if (StringUtils.isNotBlank(row.getCurrencyId())) fields.requireEdit("partnerSupplierAddressCreate", "currencyId");
            input.setCurrencyId(match(currencyIdOptions, StringUtils.stripToNull(row.getCurrencyId()), line, "currencyId", errors));
            if (StringUtils.isNotBlank(row.getExchangeRate())) fields.requireEdit("partnerSupplierAddressCreate", "exchangeRate");
            if (StringUtils.stripToNull(row.getExchangeRate()) != null) {
                try {
                    var value = new java.math.BigDecimal(row.getExchangeRate().strip());
                    if (value.scale() > 10 || value.precision() - value.scale() > 14 || value.signum() <= 0) throw new ArithmeticException();
                    input.setExchangeRate(value);
                } catch (NumberFormatException | ArithmeticException invalid) {
                    errors.add(line, "exchangeRate", "请检查汇率的范围和精度");
                }
            }
            if (StringUtils.isNotBlank(row.getStandardMoney())) fields.requireEdit("partnerSupplierAddressCreate", "standardMoney");
            input.setStandardMoney(StringUtils.stripToNull(row.getStandardMoney()));
            if (StringUtils.isNotBlank(row.getPayee())) fields.requireEdit("partnerSupplierAddressCreate", "payee");
            input.setPayee(StringUtils.stripToNull(row.getPayee()));
            if (StringUtils.isNotBlank(row.getBankName())) fields.requireEdit("partnerSupplierAddressCreate", "bankName");
            input.setBankName(StringUtils.stripToNull(row.getBankName()));
            if (StringUtils.isNotBlank(row.getBankAccount())) fields.requireEdit("partnerSupplierAddressCreate", "bankAccount");
            input.setBankAccount(StringUtils.stripToNull(row.getBankAccount()));
            if (StringUtils.isNotBlank(row.getBankAccountTwo())) fields.requireEdit("partnerSupplierAddressCreate", "bankAccountTwo");
            input.setBankAccountTwo(StringUtils.stripToNull(row.getBankAccountTwo()));
            if (StringUtils.isNotBlank(row.getAlipayAccount())) fields.requireEdit("partnerSupplierAddressCreate", "alipayAccount");
            input.setAlipayAccount(StringUtils.stripToNull(row.getAlipayAccount()));
            if (StringUtils.isNotBlank(row.getCreditCode())) fields.requireEdit("partnerSupplierAddressCreate", "creditCode");
            input.setCreditCode(StringUtils.stripToNull(row.getCreditCode()));
            if (StringUtils.isNotBlank(row.getEnterpriseTaxNumber())) fields.requireEdit("partnerSupplierAddressCreate", "enterpriseTaxNumber");
            input.setEnterpriseTaxNumber(StringUtils.stripToNull(row.getEnterpriseTaxNumber()));
            if (StringUtils.isNotBlank(row.getVoucherSubjectName())) fields.requireEdit("partnerSupplierAddressCreate", "voucherSubjectName");
            input.setVoucherSubjectId(SupplyReferences.resolve(subjects, row.getVoucherSubjectName(), true));
            input.setVoucherSubjectName(SupplyReferences.legacyText(row.getVoucherSubjectName()));
            if (SupplyReferences.linked(row.getVoucherSubjectName()) && input.getVoucherSubjectId() == null) {
                errors.add(line, "voucherSubjectName", "未找到有权使用的唯一档案，请检查完整标签");
            }
            if (StringUtils.length(input.getVoucherSubjectName()) > 128) errors.add(line, "voucherSubjectName", "历史文字过长");
            if (StringUtils.isNotBlank(row.getCovenantName())) fields.requireEdit("partnerSupplierAddressCreate", "covenantName");
            input.setCovenantId(SupplyReferences.resolve(contracts, row.getCovenantName(), true));
            input.setCovenantName(SupplyReferences.legacyText(row.getCovenantName()));
            if (SupplyReferences.linked(row.getCovenantName()) && input.getCovenantId() == null) {
                errors.add(line, "covenantName", "未找到有权使用的唯一档案，请检查完整标签");
            }
            if (StringUtils.length(input.getCovenantName()) > 160) errors.add(line, "covenantName", "历史文字过长");
            if (StringUtils.isNotBlank(row.getRemark())) fields.requireEdit("partnerSupplierAddressCreate", "remark");
            input.setRemark(StringUtils.stripToNull(row.getRemark()));
            result.add(input);
        }
        return result;
    }

    private boolean can(String permission) {
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    private Long match(List<SelectOptionVO> options, String value, int line, String key, ExcelImportErrors errors) {
        if (value == null) return null;
        var matches = options.stream().filter(v -> v.getLabel().equals(value)
                || v.getLabel().startsWith(value + " · ") || v.getLabel().endsWith(" · " + value)).toList();
        if (matches.size() == 1) return matches.get(0).getValue();
        errors.add(line, key, "关联不存在、重名或无权使用，请填写唯一选项");
        return null;
    }

    @Override
    protected void save(List<PartnerSupplierAddressAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
