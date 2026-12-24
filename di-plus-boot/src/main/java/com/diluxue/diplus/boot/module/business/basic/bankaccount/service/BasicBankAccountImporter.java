package com.diluxue.diplus.boot.module.business.basic.bankaccount.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountImportDTO;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.BasicBankAccountAddDTO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Component
public class BasicBankAccountImporter extends AbstractExcelImporter<BasicBankAccountImportDTO, BasicBankAccountAddDTO> {
    private final BasicBankAccountService service;
    private final FieldAccess fields;

    public BasicBankAccountImporter(Validator validator, BasicBankAccountService service, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.fields = fields;
    }

    /** 模板、文件与错误行重传均取主表查看权和新增权交集。 */
    private void requireColumn(String name) {
        if (!fields.canView("basicBankAccount", name)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "导入列不可见，请重新下载模板");
        }
        fields.requireEdit("basicBankAccountCreate", name);
    }

    @Override
    protected void checkAccess() {
        requireColumn("name");
        requireColumn("bankName");
        requireColumn("bankAccount");
    }

    @Override
    protected Class<BasicBankAccountImportDTO> inputType() {
        return BasicBankAccountImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "银行账号档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。必填：账户简称、开户银行、银行账号。", "银行账号请设为文本以保留前导零。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("账户简称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankName").title("开户银行").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bankAccount").title("银行账号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("accountOwner").title("账户户名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("creditLimit").title("授信额度").formatDescription("非负，至多 14 位整数、10 位小数").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("voucherSubjectName").title("凭证科目").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()).stream()
                .filter(column -> fields.canView("basicBankAccount", column.getFieldName())
                        && fields.canEdit("basicBankAccountCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<BasicBankAccountAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicBankAccountImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicBankAccountAddDTO>();
        var names = new HashSet<String>();
        var accounts = new HashSet<String>();
        service.list(Wrappers.lambdaQuery(BasicBankAccountEntity.class)
                .select(BasicBankAccountEntity::getName, BasicBankAccountEntity::getBankAccount)).forEach(c -> {
            names.add(c.getName());
            accounts.add(c.getBankAccount());
        });
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicBankAccountAddDTO();
            if (StringUtils.isNotEmpty(row.getName())) requireColumn("name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotEmpty(row.getBankName())) requireColumn("bankName");
            input.setBankName(StringUtils.stripToNull(row.getBankName()));
            if (StringUtils.isNotEmpty(row.getBankAccount())) requireColumn("bankAccount");
            input.setBankAccount(StringUtils.stripToNull(row.getBankAccount()));
            if (StringUtils.isNotEmpty(row.getAccountOwner())) requireColumn("accountOwner");
            input.setAccountOwner(StringUtils.stripToNull(row.getAccountOwner()));
            if (StringUtils.isNotEmpty(row.getCreditLimit())) requireColumn("creditLimit");
            if (StringUtils.stripToNull(row.getCreditLimit()) != null) {
                try {
                    var value = new java.math.BigDecimal(row.getCreditLimit().strip());
                    if (value.scale() > 10 || value.precision() - value.scale() > 14 || value.signum() < 0) throw new ArithmeticException();
                    input.setCreditLimit(value);
                } catch (NumberFormatException | ArithmeticException invalid) {
                    errors.add(line, "creditLimit", "请检查授信额度的范围和精度");
                }
            }
            if (StringUtils.isNotEmpty(row.getVoucherSubjectName())) requireColumn("voucherSubjectName");
            input.setVoucherSubjectName(StringUtils.stripToNull(row.getVoucherSubjectName()));
            if (StringUtils.isNotEmpty(row.getRemark())) requireColumn("remark");
            input.setRemark(StringUtils.stripToNull(row.getRemark()));
            if (!names.add(input.getName())) errors.add(line, "name", "名称已占用或批内重复");
            if (input.getBankAccount() != null && !accounts.add(input.getBankAccount())) {
                errors.add(line, "bankAccount", "银行账号已占用或批内重复");
            }
            result.add(input);
        }
        return result;
    }

    @Override
    protected void save(List<BasicBankAccountAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
