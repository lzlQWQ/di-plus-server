package com.diluxue.diplus.boot.module.business.basic.transport.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.BasicTransportImportDTO;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.BasicTransportAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Component
public class BasicTransportImporter extends AbstractExcelImporter<BasicTransportImportDTO, BasicTransportAddDTO> {
    private final BasicTransportService service;
    private final FieldAccess fields;

    public BasicTransportImporter(Validator validator, BasicTransportService service, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.fields = fields;
    }

    @Override
    protected void checkAccess() {
        fields.requireEdit("basicTransportCreate", "name");
    }

    @Override
    protected Class<BasicTransportImportDTO> inputType() {
        return BasicTransportImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "运输方式档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。必填：运输方式。", "编码、电话、账号请设为文本。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("运输方式").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("arrivalDays").title("到货天数").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()).stream()
                .filter(column -> fields.canEdit("basicTransportCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<BasicTransportAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicTransportImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicTransportAddDTO>();
        var names = new HashSet<String>();
        service.list().forEach(c -> {
            names.add(c.getName());
        });
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicTransportAddDTO();
            if (StringUtils.isNotBlank(row.getName())) fields.requireEdit("basicTransportCreate", "name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotBlank(row.getArrivalDays())) fields.requireEdit("basicTransportCreate", "arrivalDays");
            if (StringUtils.stripToNull(row.getArrivalDays()) != null) {
                try {
                    var value = new java.math.BigDecimal(row.getArrivalDays().strip());
                    if (value.signum() < 0) throw new ArithmeticException();
                    input.setArrivalDays(value.intValueExact());
                } catch (NumberFormatException | ArithmeticException invalid) {
                    errors.add(line, "arrivalDays", "请检查到货天数的范围和精度");
                }
            }
            if (StringUtils.isNotBlank(row.getRemark())) fields.requireEdit("basicTransportCreate", "remark");
            input.setRemark(StringUtils.stripToNull(row.getRemark()));
            if (!names.add(input.getName())) errors.add(line, "name", "名称已占用或批内重复");
            result.add(input);
        }
        return result;
    }

    @Override
    protected void save(List<BasicTransportAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
