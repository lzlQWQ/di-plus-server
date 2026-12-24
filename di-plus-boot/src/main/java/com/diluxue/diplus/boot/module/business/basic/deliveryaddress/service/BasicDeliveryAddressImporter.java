package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressImportDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Component
public class BasicDeliveryAddressImporter extends AbstractExcelImporter<BasicDeliveryAddressImportDTO, BasicDeliveryAddressAddDTO> {
    private final BasicDeliveryAddressService service;
    private final FieldAccess fields;

    public BasicDeliveryAddressImporter(Validator validator, BasicDeliveryAddressService service, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.fields = fields;
    }

    @Override
    protected void checkAccess() {
        fields.requireEdit("basicDeliveryAddressCreate", "name");
        fields.requireEdit("basicDeliveryAddressCreate", "address");
    }

    @Override
    protected Class<BasicDeliveryAddressImportDTO> inputType() {
        return BasicDeliveryAddressImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "送货地址档案导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。必填：地址名称、送货地址。", "编码、电话、账号请设为文本。编码留空自动生成。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("地址编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("地址名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("shortName").title("简称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("address").title("送货地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkName").title("联系人").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("linkTel").title("联系电话").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("fax").title("传真").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("postalCode").title("邮编").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("factoryDeliveryAddress").title("工厂送货地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英文名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("addressEn").title("英文地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameJa").title("日文名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("addressJa").title("日文地址").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build()).stream()
                .filter(column -> fields.canEdit("basicDeliveryAddressCreate", column.getFieldName()))
                .toList();
    }

    @Override
    protected List<BasicDeliveryAddressAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicDeliveryAddressImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicDeliveryAddressAddDTO>();
        var codes = new HashSet<String>();
        var names = new HashSet<String>();
        service.list().forEach(c -> {
            codes.add(c.getCode());
            names.add(c.getName());
        });
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicDeliveryAddressAddDTO();
            if (StringUtils.isNotBlank(row.getCode())) fields.requireEdit("basicDeliveryAddressCreate", "code");
            input.setCode(StringUtils.stripToNull(row.getCode()));
            if (StringUtils.isNotBlank(row.getName())) fields.requireEdit("basicDeliveryAddressCreate", "name");
            input.setName(StringUtils.stripToNull(row.getName()));
            if (StringUtils.isNotBlank(row.getShortName())) fields.requireEdit("basicDeliveryAddressCreate", "shortName");
            input.setShortName(StringUtils.stripToNull(row.getShortName()));
            if (StringUtils.isNotBlank(row.getAddress())) fields.requireEdit("basicDeliveryAddressCreate", "address");
            input.setAddress(StringUtils.stripToNull(row.getAddress()));
            if (StringUtils.isNotBlank(row.getLinkName())) fields.requireEdit("basicDeliveryAddressCreate", "linkName");
            input.setLinkName(StringUtils.stripToNull(row.getLinkName()));
            if (StringUtils.isNotBlank(row.getLinkTel())) fields.requireEdit("basicDeliveryAddressCreate", "linkTel");
            input.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
            if (StringUtils.isNotBlank(row.getFax())) fields.requireEdit("basicDeliveryAddressCreate", "fax");
            input.setFax(StringUtils.stripToNull(row.getFax()));
            if (StringUtils.isNotBlank(row.getPostalCode())) fields.requireEdit("basicDeliveryAddressCreate", "postalCode");
            input.setPostalCode(StringUtils.stripToNull(row.getPostalCode()));
            if (StringUtils.isNotBlank(row.getFactoryDeliveryAddress())) fields.requireEdit("basicDeliveryAddressCreate", "factoryDeliveryAddress");
            input.setFactoryDeliveryAddress(flag(StringUtils.stripToNull(row.getFactoryDeliveryAddress()), line, errors));
            if (StringUtils.isNotBlank(row.getNameEn())) fields.requireEdit("basicDeliveryAddressCreate", "nameEn");
            input.setNameEn(StringUtils.stripToNull(row.getNameEn()));
            if (StringUtils.isNotBlank(row.getAddressEn())) fields.requireEdit("basicDeliveryAddressCreate", "addressEn");
            input.setAddressEn(StringUtils.stripToNull(row.getAddressEn()));
            if (StringUtils.isNotBlank(row.getNameJa())) fields.requireEdit("basicDeliveryAddressCreate", "nameJa");
            input.setNameJa(StringUtils.stripToNull(row.getNameJa()));
            if (StringUtils.isNotBlank(row.getAddressJa())) fields.requireEdit("basicDeliveryAddressCreate", "addressJa");
            input.setAddressJa(StringUtils.stripToNull(row.getAddressJa()));
            if (StringUtils.isNotBlank(row.getRemark())) fields.requireEdit("basicDeliveryAddressCreate", "remark");
            input.setRemark(StringUtils.stripToNull(row.getRemark()));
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
        errors.add(line, "factoryDeliveryAddress", "请填写是或否");
        return null;
    }

    @Override
    protected void save(List<BasicDeliveryAddressAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
