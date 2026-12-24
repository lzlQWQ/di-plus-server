package com.diluxue.diplus.boot.module.business.basic.deliverycompany.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto.BasicDeliveryCompanyImportDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto.BasicDeliveryCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.service.BasicDeliveryCategoryService;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Component
public class BasicDeliveryCompanyImporter extends AbstractExcelImporter<BasicDeliveryCompanyImportDTO, BasicDeliveryCompanyAddDTO> {
    private final BasicDeliveryCompanyService service;
    private final BasicDeliveryCategoryService categories;
    private final FieldAccess fields;

    public BasicDeliveryCompanyImporter(Validator validator, BasicDeliveryCompanyService service, BasicDeliveryCategoryService categories, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.categories = categories;
        this.fields = fields;
    }

    @Override
    protected void checkAccess() {
        fields.requireEdit("basicDeliveryCompanyCreate", "name");
    }

    @Override
    protected Class<BasicDeliveryCompanyImportDTO> inputType() {
        return BasicDeliveryCompanyImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "送货公司档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。必填：公司名称。", "编码、电话、账号请设为文本。编码留空自动生成。关联填唯一编码或名称。印章请在详情上传。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("公司编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("公司名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("categoryId").title("公司分类").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("shortName").title("简称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkName").title("联系人").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkTel").title("联系电话").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("address").title("公司地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英文名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("addressEn").title("英文地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bim").title("商业识别号（BIM）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("tin").title("税号（TIN）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()).stream()
                .filter(column -> fields.canEdit("basicDeliveryCompanyCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<BasicDeliveryCompanyAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicDeliveryCompanyImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicDeliveryCompanyAddDTO>();
        var codes = new HashSet<String>();
        var names = new HashSet<String>();
        service.list().forEach(c -> {
            codes.add(c.getCode());
            names.add(c.getName());
        });
        var categoryIdOptions = rows.stream().anyMatch(r -> StringUtils.isNotBlank(r.getData().getCategoryId()))
                ? can("basic:deliverycategory:query") ? categories.queryOptions() : List.<SelectOptionVO>of() : List.<SelectOptionVO>of();
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicDeliveryCompanyAddDTO();
            if (StringUtils.isNotBlank(row.getCode())) fields.requireEdit("basicDeliveryCompanyCreate", "code");
            input.setCode(StringUtils.stripToNull(row.getCode()));
            if (StringUtils.isNotBlank(row.getName())) fields.requireEdit("basicDeliveryCompanyCreate", "name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotBlank(row.getCategoryId())) fields.requireEdit("basicDeliveryCompanyCreate", "categoryId");
            input.setCategoryId(match(categoryIdOptions, StringUtils.stripToNull(row.getCategoryId()), line, "categoryId", errors));
            if (StringUtils.isNotBlank(row.getShortName())) fields.requireEdit("basicDeliveryCompanyCreate", "shortName");
            input.setShortName(StringUtils.stripToNull(row.getShortName()));
            if (StringUtils.isNotBlank(row.getLinkName())) fields.requireEdit("basicDeliveryCompanyCreate", "linkName");
            input.setLinkName(StringUtils.stripToNull(row.getLinkName()));
            if (StringUtils.isNotBlank(row.getLinkTel())) fields.requireEdit("basicDeliveryCompanyCreate", "linkTel");
            input.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
            if (StringUtils.isNotBlank(row.getAddress())) fields.requireEdit("basicDeliveryCompanyCreate", "address");
            input.setAddress(StringUtils.stripToNull(row.getAddress()));
            if (StringUtils.isNotBlank(row.getNameEn())) fields.requireEdit("basicDeliveryCompanyCreate", "nameEn");
            input.setNameEn(StringUtils.stripToNull(row.getNameEn()));
            if (StringUtils.isNotBlank(row.getAddressEn())) fields.requireEdit("basicDeliveryCompanyCreate", "addressEn");
            input.setAddressEn(StringUtils.stripToNull(row.getAddressEn()));
            if (StringUtils.isNotBlank(row.getBim())) fields.requireEdit("basicDeliveryCompanyCreate", "bim");
            input.setBim(StringUtils.stripToNull(row.getBim()));
            if (StringUtils.isNotBlank(row.getTin())) fields.requireEdit("basicDeliveryCompanyCreate", "tin");
            input.setTin(StringUtils.stripToNull(row.getTin()));
            if (StringUtils.isNotBlank(row.getRemark())) fields.requireEdit("basicDeliveryCompanyCreate", "remark");
            input.setRemark(StringUtils.stripToNull(row.getRemark()));
            if (input.getCode() != null && !codes.add(input.getCode())) errors.add(line, "code", "编码已占用或批内重复");
            if (!names.add(input.getName())) errors.add(line, "name", "名称已占用或批内重复");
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
    protected void save(List<BasicDeliveryCompanyAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
