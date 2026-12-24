package com.diluxue.diplus.boot.module.business.product.standard.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.ProductStandardImportDTO;
import com.diluxue.diplus.boot.module.business.product.standard.domain.dto.ProductStandardAddDTO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.product.standard.domain.entity.ProductStandardEntity;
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
public class ProductStandardImporter extends AbstractExcelImporter<ProductStandardImportDTO, ProductStandardAddDTO> {
    private final ProductStandardService service;
    private final FieldAccess fields;

    public ProductStandardImporter(Validator validator, ProductStandardService service, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.fields = fields;
    }

    /** 模板、文件与错误行重传均取主表查看权和新增权交集。 */
    private void requireColumn(String name) {
        if (!fields.canView("productStandard", name)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "导入列不可见，请重新下载模板");
        }
        fields.requireEdit("productStandardCreate", name);
    }

    @Override
    protected void checkAccess() {
        requireColumn("name");
        requireColumn("standard");
        requireColumn("safe");
    }

    @Override
    protected Class<ProductStandardImportDTO> inputType() {
        return ProductStandardImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "执行标准档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。必填：标准名称、执行标准、安全类别。", "款号可带入最多 200 字的执行标准、100 字的安全类别。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("标准名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("standard").title("执行标准").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("safe").title("安全类别").build()).stream()
                .filter(column -> fields.canView("productStandard", column.getFieldName())
                        && fields.canEdit("productStandardCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<ProductStandardAddDTO> validateAndConvert(List<ExcelImportRowDTO<ProductStandardImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<ProductStandardAddDTO>();
        var names = new HashSet<String>();
        service.list(Wrappers.lambdaQuery(ProductStandardEntity.class).select(ProductStandardEntity::getName))
                .forEach(c -> names.add(c.getName()));
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new ProductStandardAddDTO();
            if (StringUtils.isNotEmpty(row.getName())) requireColumn("name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotEmpty(row.getStandard())) requireColumn("standard");
            input.setStandard(StringUtils.stripToNull(row.getStandard()));
            if (StringUtils.isNotEmpty(row.getSafe())) requireColumn("safe");
            input.setSafe(StringUtils.stripToNull(row.getSafe()));
            if (!names.add(input.getName())) errors.add(line, "name", "名称已占用或批内重复");
            result.add(input);
        }
        return result;
    }

    @Override
    protected void save(List<ProductStandardAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
