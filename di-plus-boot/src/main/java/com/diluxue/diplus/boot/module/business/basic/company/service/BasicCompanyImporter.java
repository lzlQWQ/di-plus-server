package com.diluxue.diplus.boot.module.business.basic.company.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyImportDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。禁止覆盖既有公司和导入外部印章地址。 */
@Component
public class BasicCompanyImporter extends AbstractExcelImporter<BasicCompanyImportDTO, BasicCompanyAddDTO> {
    private final BasicCompanyService service;
    private final BasicCurrencyService currencies;
    private final FieldAccess fields;

    public BasicCompanyImporter(Validator validator, BasicCompanyService service, BasicCurrencyService currencies, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.currencies = currencies;
        this.fields = fields;
    }

    @Override
    protected void checkAccess() {
        fields.requireEdit("basicCompany", "name");
    }

    @Override
    protected Class<BasicCompanyImportDTO> inputType() {
        return BasicCompanyImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "公司档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。名称必填，编码留空自动生成。旧编码和银行账号请用文本格式。",
                "币种填有效的唯一编码或名称，多张凭证填是或否。印章在详情上传。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("公司编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("公司名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("shortName").title("简称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkName").title("联系人").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkTel").title("联系电话").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("companyAddress").title("公司地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("currency").title("本位币").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("settleCurrency").title("委外结算币种").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("multipleVouchers").title("多张凭证").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("taxNo").title("税号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankName").title("开户银行").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankAccount").title("银行账号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankAddress").title("开户地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英文名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameTw").title("繁体中文名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameJa").title("日文名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameVi").title("越南语名").build());
    }

    @Override
    protected List<BasicCompanyAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicCompanyImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicCompanyAddDTO>();
        var codes = new HashSet<String>();
        var names = new HashSet<String>();
        service.list().forEach(c -> {
            codes.add(c.getCode());
            names.add(c.getName());
        });
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicCompanyAddDTO();
            if (StringUtils.isNotBlank(row.getCode())) fields.requireEdit("basicCompany", "code");
            input.setCode(StringUtils.stripToNull(row.getCode()));
            if (StringUtils.isNotBlank(row.getName())) fields.requireEdit("basicCompany", "name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotBlank(row.getShortName())) fields.requireEdit("basicCompany", "shortName");
            input.setShortName(StringUtils.stripToNull(row.getShortName()));
            if (StringUtils.isNotBlank(row.getLinkName())) fields.requireEdit("basicCompany", "linkName");
            input.setLinkName(StringUtils.stripToNull(row.getLinkName()));
            if (StringUtils.isNotBlank(row.getLinkTel())) fields.requireEdit("basicCompany", "linkTel");
            input.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
            if (StringUtils.isNotBlank(row.getCompanyAddress())) fields.requireEdit("basicCompany", "companyAddress");
            input.setCompanyAddress(StringUtils.stripToNull(row.getCompanyAddress()));
            if (StringUtils.isNotBlank(row.getCurrency())) fields.requireEdit("basicCompany", "currencyId");
            input.setCurrencyId(currency(StringUtils.stripToNull(row.getCurrency()), line, "currency", errors));
            if (StringUtils.isNotBlank(row.getSettleCurrency())) fields.requireEdit("basicCompany", "settleCurrencyId");
            input.setSettleCurrencyId(currency(StringUtils.stripToNull(row.getSettleCurrency()), line, "settleCurrency", errors));
            if (StringUtils.isNotBlank(row.getMultipleVouchers())) fields.requireEdit("basicCompany", "multipleVouchers");
            input.setMultipleVouchers(flag(StringUtils.stripToNull(row.getMultipleVouchers()), line, errors));
            if (StringUtils.isNotBlank(row.getTaxNo())) fields.requireEdit("basicCompany", "taxNo");
            input.setTaxNo(StringUtils.stripToNull(row.getTaxNo()));
            if (StringUtils.isNotBlank(row.getBankName())) fields.requireEdit("basicCompany", "bankName");
            input.setBankName(StringUtils.stripToNull(row.getBankName()));
            if (StringUtils.isNotBlank(row.getBankAccount())) fields.requireEdit("basicCompany", "bankAccount");
            input.setBankAccount(StringUtils.stripToNull(row.getBankAccount()));
            if (StringUtils.isNotBlank(row.getBankAddress())) fields.requireEdit("basicCompany", "bankAddress");
            input.setBankAddress(StringUtils.stripToNull(row.getBankAddress()));
            if (StringUtils.isNotBlank(row.getNameEn())) fields.requireEdit("basicCompany", "nameEn");
            input.setNameEn(StringUtils.stripToNull(row.getNameEn()));
            if (StringUtils.isNotBlank(row.getNameTw())) fields.requireEdit("basicCompany", "nameTw");
            input.setNameTw(StringUtils.stripToNull(row.getNameTw()));
            if (StringUtils.isNotBlank(row.getNameJa())) fields.requireEdit("basicCompany", "nameJa");
            input.setNameJa(StringUtils.stripToNull(row.getNameJa()));
            if (StringUtils.isNotBlank(row.getNameVi())) fields.requireEdit("basicCompany", "nameVi");
            input.setNameVi(StringUtils.stripToNull(row.getNameVi()));
            if (input.getCode() != null && !codes.add(input.getCode())) errors.add(line, "code", "编码已占用或批内重复");
            if (!names.add(input.getName())) errors.add(line, "name", "名称已占用或批内重复");
            result.add(input);
        }
        return result;
    }

    private Boolean flag(String value, int line, ExcelImportErrors errors) {
        if (value == null) return null;
        if (List.of("是", "1", "true").contains(value)) return true;
        if (List.of("否", "0", "false").contains(value)) return false;
        errors.add(line, "multipleVouchers", "请填写是或否");
        return null;
    }

    private Long currency(String value, int line, String key, ExcelImportErrors errors) {
        if (value == null) return null;
        var matches = currencies.importOptions().stream().filter(v -> v.getLabel().equals(value)
                || v.getLabel().startsWith(value + " · ") || v.getLabel().endsWith(" · " + value)).toList();
        if (matches.size() == 1) return matches.get(0).getValue();
        errors.add(line, key, "币种不可用或重名，请检查有效期与权限并填唯一编码");
        return null;
    }

    @Override
    protected void save(List<BasicCompanyAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
