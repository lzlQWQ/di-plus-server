package com.diluxue.diplus.boot.module.business.basic.covenant.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantImportDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantAddDTO;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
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
public class BasicCovenantImporter extends AbstractExcelImporter<BasicCovenantImportDTO, BasicCovenantAddDTO> {
    private final BasicCovenantService service;
    private final FieldAccess fields;

    public BasicCovenantImporter(Validator validator, BasicCovenantService service, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.fields = fields;
    }

    /** 模板、文件与错误行重传均取主表查看权和新增权交集。 */
    private void requireColumn(String name) {
        if (!fields.canView("basicCovenant", name)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "导入列不可见，请重新下载模板");
        }
        fields.requireEdit("basicCovenantCreate", name);
    }

    @Override
    protected void checkAccess() {
        requireColumn("name");
        requireColumn("covenantType");
        requireColumn("covenant");
    }

    @Override
    protected Class<BasicCovenantImportDTO> inputType() {
        return BasicCovenantImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "合同条款档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        // 新增单据仅可填名称，旧版四种编号仍保留原有含义。
        return List.of("仅新增。必填：条款名称、适用单据、条款正文。", "每行填写一个适用单据，可选"
                + String.join("、", BasicCovenantService.DOCUMENT_TYPES) + "。旧版编号 1 至 4 仍可用。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        // 模板选项与表单校验共用类型目录，在副本上附加旧版兼容编号。
        var types = new ArrayList<>(BasicCovenantService.DOCUMENT_TYPES);
        // 不向前端表单暴露编号，只有 Excel 接受历史编号。
        types.addAll(List.of("1", "2", "3", "4"));
        // 按新增授权裁剪可导入的列。
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("条款名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("covenantType").title("适用单据")
                        .options(types).build(),
                ExcelImportTemplateColumnBO.builder().fieldName("payType").title("付款方式").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("defaultFlag").title("默认条款").options(List.of("是", "否")).build(),
                ExcelImportTemplateColumnBO.builder().fieldName("covenant").title("条款正文").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("covenantTw").title("繁体正文").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("covenantEn").title("英文正文").build()).stream()
                .filter(column -> fields.canView("basicCovenant", column.getFieldName())
                        && fields.canEdit("basicCovenantCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<BasicCovenantAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicCovenantImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicCovenantAddDTO>();
        var names = new HashSet<List<String>>();
        var defaults = new HashSet<List<String>>();
        service.list(Wrappers.lambdaQuery(BasicCovenantEntity.class)
                .select(BasicCovenantEntity::getName, BasicCovenantEntity::getCovenantType, BasicCovenantEntity::getPayType,
                        BasicCovenantEntity::getDisabledFlag, BasicCovenantEntity::getDefaultFlag)).forEach(c -> {
            names.add(List.of(c.getCovenantType(), c.getName()));
            if (Boolean.TRUE.equals(c.getDefaultFlag()) && !Boolean.TRUE.equals(c.getDisabledFlag())) {
                defaults.add(List.of(c.getCovenantType(), StringUtils.defaultIfEmpty(c.getPayType(), "")));
            }
        });
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicCovenantAddDTO();
            if (StringUtils.isNotEmpty(row.getName())) requireColumn("name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotEmpty(row.getCovenantType())) requireColumn("covenantType");
            input.setCovenantType(BasicCovenantService.importType(row.getCovenantType()));
            if (input.getCovenantType() == null) {
                // 将允许填写的名称直接显示在出错的单元格。
                errors.add(line, "covenantType", "请填写以下单据之一：" + String.join("、", BasicCovenantService.DOCUMENT_TYPES));
            }
            if (StringUtils.isNotEmpty(row.getPayType())) requireColumn("payType");
            input.setPayType(StringUtils.stripToNull(row.getPayType()));
            if (StringUtils.isNotEmpty(row.getDefaultFlag())) requireColumn("defaultFlag");
            input.setDefaultFlag(flag(StringUtils.stripToNull(row.getDefaultFlag()), line, errors));
            if (StringUtils.isNotEmpty(row.getCovenant())) requireColumn("covenant");
            input.setCovenant(StringUtils.stripToNull(row.getCovenant()));
            if (StringUtils.isNotEmpty(row.getCovenantTw())) requireColumn("covenantTw");
            input.setCovenantTw(StringUtils.stripToNull(row.getCovenantTw()));
            if (StringUtils.isNotEmpty(row.getCovenantEn())) requireColumn("covenantEn");
            input.setCovenantEn(StringUtils.stripToNull(row.getCovenantEn()));
            if (input.getCovenantType() != null) {
                if (input.getName() != null && !names.add(List.of(input.getCovenantType(), input.getName()))) {
                    errors.add(line, "name", "同一单据类型下条款名称已占用或批内重复");
                }
                if (Boolean.TRUE.equals(input.getDefaultFlag())
                        && !defaults.add(List.of(input.getCovenantType(), StringUtils.defaultIfEmpty(input.getPayType(), "")))) {
                    errors.add(line, "defaultFlag", "同一单据类型和付款方式已有默认条款");
                }
            }
            result.add(input);
        }
        return result;
    }

    private Boolean flag(String value, int line, ExcelImportErrors errors) {
        if (value == null) return null;
        if (List.of("是", "1", "true").contains(value)) return true;
        if (List.of("否", "0", "false").contains(value)) return false;
        errors.add(line, "defaultFlag", "请填写是或否");
        return null;
    }

    @Override
    protected void save(List<BasicCovenantAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
