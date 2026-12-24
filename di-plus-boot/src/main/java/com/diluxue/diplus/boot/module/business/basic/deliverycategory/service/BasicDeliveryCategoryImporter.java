package com.diluxue.diplus.boot.module.business.basic.deliverycategory.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryImportDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.BasicDeliveryCategoryService;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Component
public class BasicDeliveryCategoryImporter extends AbstractExcelImporter<BasicDeliveryCategoryImportDTO, BasicDeliveryCategoryAddDTO> {
    private final BasicDeliveryCategoryService service;
    private final FieldAccess fields;

    public BasicDeliveryCategoryImporter(Validator validator, BasicDeliveryCategoryService service, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.fields = fields;
    }

    @Override
    protected void checkAccess() {
        fields.requireEdit("basicDeliveryCategoryCreate", "name");
    }

    @Override
    protected Class<BasicDeliveryCategoryImportDTO> inputType() {
        return BasicDeliveryCategoryImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "送货公司分类导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。必填：分类名称。", "编码、电话、账号请设为文本。编码留空自动生成。关联填唯一编码或名称。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("分类编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("分类名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("parentId").title("上级分类").build()).stream()
                .filter(column -> fields.canEdit("basicDeliveryCategoryCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<BasicDeliveryCategoryAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicDeliveryCategoryImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicDeliveryCategoryAddDTO>();
        var codes = new HashSet<String>();
        var names = new HashSet<String>();
        service.list().forEach(c -> {
            codes.add(c.getCode());
            names.add(c.getName());
        });
        var parentIdOptions = rows.stream().anyMatch(r -> StringUtils.isNotBlank(r.getData().getParentId()))
                ? service.queryOptions() : List.<SelectOptionVO>of();
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicDeliveryCategoryAddDTO();
            if (StringUtils.isNotBlank(row.getCode())) fields.requireEdit("basicDeliveryCategoryCreate", "code");
            input.setCode(StringUtils.stripToNull(row.getCode()));
            if (StringUtils.isNotBlank(row.getName())) fields.requireEdit("basicDeliveryCategoryCreate", "name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotBlank(row.getParentId())) fields.requireEdit("basicDeliveryCategoryCreate", "parentId");
            input.setParentId(match(parentIdOptions, StringUtils.stripToNull(row.getParentId()), line, "parentId", errors));
            if (input.getCode() != null && !codes.add(input.getCode())) errors.add(line, "code", "编码已占用或批内重复");
            if (!names.add(input.getName())) errors.add(line, "name", "名称已占用或批内重复");
            result.add(input);
        }
        return result;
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
    protected void save(List<BasicDeliveryCategoryAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
