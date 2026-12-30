package com.diluxue.diplus.boot.module.business.material.item.service;

import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.archive.dao.ArchiveImportDao;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemImportDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;

import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemExcelVO;
import com.diluxue.diplus.base.common.util.BeanUtil;
import java.math.BigDecimal;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 面辅料导入与导出共用同一列序和明细转义方式。 */
@Component
public class MaterialItemImporter extends AbstractExcelImporter<MaterialItemImportDTO, MaterialItemAddDTO> {
    /**
     * 步骤一 -> 保留既有导出列序 -> 步骤二 -> 只有来源与当前物料均可见时追加货位。
     * @return 交由 ExcelUtil 再按各字段权限裁剪的有序列
     */
    public List<String> exportColumns() {
        // 复用原始整档列，不把货位纳入导入协议。
        List<String> keys = columns().stream().map(ExcelImportTemplateColumnBO::getFieldName)
                .collect(Collectors.toCollection(ArrayList::new));
        if (MaterialItemDetails.canListLocations(fields, MaterialArchive.current())) {
            keys.add("locationNames");
        }
        return keys;
    }

    @jakarta.annotation.Resource
    private MaterialItemLinks links;
    private final Validator validator;
    private final MaterialItemService service;
    private final FieldAccess fields;
    private final MaterialCategoryDao categories;
    private final ArchiveImportDao conflicts;
    private final DictDataDao dictionary;

    public MaterialItemImporter(Validator validator, MaterialItemService service, FieldAccess fields,
            MaterialCategoryDao categories, ArchiveImportDao conflicts, DictDataDao dictionary) {
        super(validator);
        this.validator = validator;
        this.service = service;
        this.fields = fields;
        this.categories = categories;
        this.conflicts = conflicts;
        this.dictionary = dictionary;
    }

    @Override
    protected java.util.Set<Integer> legacyColumnCounts() { return java.util.Set.of(4, 30, 31); }

    @Override
    protected Class<MaterialItemImportDTO> inputType() { return MaterialItemImportDTO.class; }

    @Override
    protected String templateFileName() { return MaterialArchive.current().accessory() ? "辅料整档导入.xlsx" : "面料整档导入.xlsx"; }

    @Override
    protected List<String> templateInstructions() {
        return List.of("仅新增。一行一档，按文本填写编码与文件管理 ID。多项明细在同一单元格内换行。",
                "明细内部按竖线分隔，空列保留分隔符。反斜杠可转义竖线、反斜杠和换行符 n。",
                "示例：成分填写 外层|棉|Cotton|100。辅助单位填写 卷|50|1，表示 50 个采购单位等于 1 卷。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码").formatDescription("文本，留空自动发号，手填保留旧编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称").formatDescription("必填").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("parentCode").title("分类编码").formatDescription("已启用的分类编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("unit").title("计量单位").formatDescription("采购单位名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("processUnit").title("工艺单位").formatDescription("空白同采购单位").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("specs").title("规格明细").formatDescription("规格名称|规格编码|说明|默认规格|规格单价|规格克重|长|宽|高|直径|厚度|内径|孔径|织带孔|规格日文名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("colors").title("颜色色号").formatDescription("每行：色号|颜色名称；可只填色号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("units").title("辅助单位").formatDescription("单位名称|采购基数|辅助基数|用途|默认辅助单位|整布重量|空差|纸筒").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("seasons").title("年份季节").formatDescription("年份|季节").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("composition").title("成分摘要").formatDescription("无成分明细时生效").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("elements").title("成分明细").formatDescription("层次|名称|英文名|占比数值|备注").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("gramWeight").title("克重（g/㎡）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("fabricWidth").title("幅宽（cm）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("shrinkWarp").title("经缩率（%）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("shrinkWeft").title("纬缩率（%）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("lossRate").title("损耗率（%）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("supplierName").title("供应商").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("supplierCode").title("供应商料号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("costPrice").title("成本价").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("purchasePrice").title("含税采购价").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("netPrice").title("未税采购价").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("minOrder").title("起订量").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("leadDays").title("采购周期（天）").formatDescription("非负整数").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("safetyStock").title("安全库存").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("attributes").title("扩展属性").formatDescription("名称|值").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("risks").title("风险评估").formatDescription("类型|内容|应对方案|备注").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("imageIds").title("物料图片").formatDescription("文件管理ID|显示名称|说明|标注|竖版（是或否）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("attachmentIds").title("附件").formatDescription("文件管理ID|显示名称|说明|标注|竖版（是或否）").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("disabledFlag").title("状态").formatDescription("默认启用，停用需启停授权").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("supplierId").title("供应商档案ID").formatDescription("启用选商后必须用档案ID关联，需确认的供方请在表单选择").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("voucherSubjectCode").title("凭证科目编码").formatDescription("已审核科目编号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bindItemCode").title("绑定款号编码").formatDescription("启用的款号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("clothingCategoryCode").title("成衣分类编码").formatDescription("款号分类编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("customerCodes").title("适用客户编码").formatDescription("每行一个启用客户编码，最多 200 个").build());
    }

    @Override
    protected void checkAccess() {
        if (!StpAdminUtil.hasPermission(MaterialArchive.current().permission + "add") || !StpAdminUtil.hasPermission("material:category:query")
                || !fields.canView("materialCategory", "code")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        for (String key : List.of("name", "categoryId", "purchaseUnitId", "processUnitId")) fields.requireEdit("materialItem", key);
    }

    @Override
    protected void save(List<MaterialItemAddDTO> prepared) {
        service.saveImported(prepared);
    }

    private static String trim(String value) {
        return StringUtils.stripToNull(value);
    }

    private static BigDecimal number(String value) {
        if (trim(value) == null) return null;
        if (!value.strip().matches("[0-9]{1,14}([.][0-9]{1,8})?")) throw new IllegalArgumentException("请填写非负十进制数");
        return new BigDecimal(value.strip());
    }

    /** 先收集本批全部分类和编码，保留原行号，所有行通过后才开启保存事务。 */
    @Override
    protected List<MaterialItemAddDTO> validateAndConvert(List<ExcelImportRowDTO<MaterialItemImportDTO>> rows, ExcelImportErrors errors) {
        Map<Integer, List<String>> customers = new HashMap<>();
        Set<String> subjectCodes = new HashSet<>(), itemCodes = new HashSet<>(), clothingCodes = new HashSet<>();
        Set<String> codes = new HashSet<>();
        Map<String, List<Integer>> lines = new HashMap<>();
        for (var source : rows) {
            var row = source.getData();
            if (trim(row.getVoucherSubjectCode()) != null) subjectCodes.add(trim(row.getVoucherSubjectCode()));
            if (trim(row.getBindItemCode()) != null) itemCodes.add(trim(row.getBindItemCode()));
            if (trim(row.getClothingCategoryCode()) != null) clothingCodes.add(trim(row.getClothingCategoryCode()));
            if (trim(row.getCustomerCodes()) != null) {
                try {
                    var selected = parse(row.getCustomerCodes(), 1).stream().map(c -> trim(c.getFirst())).toList();
                    if (selected.isEmpty() || selected.size() > 200 || selected.stream().anyMatch(java.util.Objects::isNull)
                            || new HashSet<>(selected).size() != selected.size()) {
                        throw new IllegalArgumentException("客户编码无效或重复，每行一个，最多 200 个");
                    }
                    customers.put(source.getRowNumber(), selected);
                } catch (IllegalArgumentException ex) {
                    errors.add(source.getRowNumber(), "customerCodes", ex.getMessage());
                }
            }
            if (trim(row.getParentCode()) != null) codes.add(trim(row.getParentCode()));
            if (trim(row.getCode()) != null) lines.computeIfAbsent(trim(row.getCode()), k -> new ArrayList<>()).add(source.getRowNumber());
        }
        if (!lines.isEmpty()) {
            var used = new HashSet<>(conflicts.occupied(BizOrderTypeEnum.MATERIAL_ITEM, lines.keySet()));
            lines.forEach((code, indexes) -> {
                if (indexes.size() > 1 || used.contains(code)) indexes.forEach(n -> errors.add(n, "code", "批内重复或编码已占用"));
            });
        }
        Map<String, Long> owners = new HashMap<>();
        if (!codes.isEmpty()) categories.selectList(Wrappers.lambdaQuery(MaterialCategoryEntity.class)
                .in(MaterialCategoryEntity::getCode, codes).eq(MaterialCategoryEntity::getDisabledFlag, false))
                .forEach(row -> owners.put(row.getCode(), row.getId()));
        Map<String, Long> options = new HashMap<>();
        for (var value : dictionary.getAll()) {
            if (!value.getDisabledFlag() && !value.getDictDisabledFlag()) {
                options.merge(value.getDictCode() + "/" + value.getDataLabel(), value.getId(), (a, b) -> -1L);
            }
        }
        var subjects = links.importCodes(MaterialItemLinks.SUBJECT, subjectCodes);
        var items = links.importCodes(MaterialItemLinks.ITEM, itemCodes);
        var clothing = links.importCodes(MaterialItemLinks.CATEGORY, clothingCodes);
        var customerMap = links.importCodes(MaterialItemLinks.CUSTOMERS, customers.values().stream().flatMap(List::stream).toList());
        List<MaterialItemAddDTO> result = new ArrayList<>();
        for (var source : rows) {
            int line = source.getRowNumber();
            var r = source.getData();
            var input = new Prepared();
            if (r instanceof LinkedRow linked) input.link = linked;
            result.add(input);
            String field = "name";
            try {
                if (trim(r.getCode()) != null) fields.requireEdit("materialItem", "code");
                if (trim(r.getSpecs()) != null) fields.requireEdit("materialItem", "specifications");
                if (trim(r.getColors()) != null) fields.requireEdit("materialItem", "colors");
                if (trim(r.getUnits()) != null) fields.requireEdit("materialItem", "units");
                if (trim(r.getSeasons()) != null) fields.requireEdit("materialItem", "seasons");
                if (trim(r.getComposition()) != null) fields.requireEdit("materialItem", "composition");
                if (trim(r.getElements()) != null) fields.requireEdit("materialItem", "composition");
                if (trim(r.getGramWeight()) != null) fields.requireEdit("materialItem", "gramWeight");
                if (trim(r.getFabricWidth()) != null) fields.requireEdit("materialItem", "fabricWidth");
                if (trim(r.getShrinkWarp()) != null) fields.requireEdit("materialItem", "shrinkWarp");
                if (trim(r.getShrinkWeft()) != null) fields.requireEdit("materialItem", "shrinkWeft");
                if (trim(r.getLossRate()) != null) fields.requireEdit("materialItem", "lossRate");
                if (trim(r.getSupplierName()) != null) fields.requireEdit("materialItem", "supplierName");
                if (trim(r.getSupplierCode()) != null) fields.requireEdit("materialItem", "supplierCode");
                if (trim(r.getCostPrice()) != null) fields.requireEdit("materialItem", "costPrice");
                if (trim(r.getPurchasePrice()) != null) fields.requireEdit("materialItem", "purchasePrice");
                if (trim(r.getNetPrice()) != null) fields.requireEdit("materialItem", "netPrice");
                if (trim(r.getMinOrder()) != null) fields.requireEdit("materialItem", "minOrder");
                if (trim(r.getLeadDays()) != null) fields.requireEdit("materialItem", "leadDays");
                if (trim(r.getSafetyStock()) != null) fields.requireEdit("materialItem", "safetyStock");
                if (trim(r.getAttributes()) != null) fields.requireEdit("materialItem", "attributes");
                if (trim(r.getRisks()) != null) fields.requireEdit("materialItem", "risks");
                if (trim(r.getImageIds()) != null) fields.requireEdit("materialItem", "imageIds");
                if (trim(r.getAttachmentIds()) != null) fields.requireEdit("materialItem", "attachmentIds");
                if (trim(r.getRemark()) != null) fields.requireEdit("materialItem", "remark");
                field = "voucherSubjectCode";
                input.setVoucherSubjectId(sourceId(subjects, r.getVoucherSubjectCode()));
                field = "bindItemCode";
                input.setBindItemId(sourceId(items, r.getBindItemCode()));
                field = "clothingCategoryCode";
                input.setClothingCategoryId(sourceId(clothing, r.getClothingCategoryCode()));
                field = "customerCodes";
                if (customers.containsKey(line)) {
                    input.setCustomerIds(customers.get(line).stream().map(code -> sourceId(customerMap, code).toString()).toList());
                }
                field = "name";
                input.setName(trim(r.getName()));
                input.setCode(trim(r.getCode()));
                input.setCategoryId(owners.get(trim(r.getParentCode())));
                field = "unit";
                input.setPurchaseUnitId(option(options, "product_unit", r.getUnit()));
                field = "processUnit";
                input.setProcessUnitId(trim(r.getProcessUnit()) == null ? input.getPurchaseUnitId() : option(options, "product_unit", r.getProcessUnit()));
                input.setComposition(trim(r.getComposition()));
                input.setSupplierName(trim(r.getSupplierName()));
                field = "supplierId";
                if (trim(r.getSupplierId()) != null) {
                    fields.requireEdit("materialItem", "supplierName");
                    input.setSupplierId(Long.valueOf(trim(r.getSupplierId())));
                }
                input.setSupplierCode(trim(r.getSupplierCode()));
                input.setRemark(trim(r.getRemark()));
                field = "leadDays";
                if (trim(r.getLeadDays()) != null) input.setLeadDays(Integer.valueOf(trim(r.getLeadDays())));
                field = "disabledFlag";
                if (trim(r.getDisabledFlag()) != null && !"启用".equals(trim(r.getDisabledFlag()))) {
                    if (!"停用".equals(trim(r.getDisabledFlag()))) throw new IllegalArgumentException("状态须为启用或停用");
                    if (!StpAdminUtil.hasPermission(MaterialArchive.current().permission + "disabled")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
                    fields.requireEdit("materialItem", "disabledFlag");
                    input.importedDisabled = true;
                }
                field = "gramWeight";
                input.setGramWeight(number(r.getGramWeight()));
                field = "fabricWidth";
                input.setFabricWidth(number(r.getFabricWidth()));
                field = "shrinkWarp";
                input.setShrinkWarp(number(r.getShrinkWarp()));
                field = "shrinkWeft";
                input.setShrinkWeft(number(r.getShrinkWeft()));
                field = "lossRate";
                input.setLossRate(number(r.getLossRate()));
                field = "costPrice";
                input.setCostPrice(number(r.getCostPrice()));
                field = "purchasePrice";
                input.setPurchasePrice(number(r.getPurchasePrice()));
                field = "netPrice";
                input.setNetPrice(number(r.getNetPrice()));
                field = "minOrder";
                input.setMinOrder(number(r.getMinOrder()));
                field = "safetyStock";
                input.setSafetyStock(number(r.getSafetyStock()));
                field = "colors";
                input.setColors(parseColors(r.getColors()));
                field = "specs";
                input.setSpecs(new ArrayList<>());
                for (var cell : parse(r.getSpecs(), 15)) {
                    var item = new MaterialItemParts.Spec();
                    item.setName(cell.get(0));
                    item.setCode(cell.get(1));
                    item.setRemark(cell.get(2));
                    if (cell.get(3) != null) {
                        fields.requireEdit("materialItem", "defaultSpec");
                        item.setDefaultSpec(yesNo(cell.get(3)));
                    }
                    if (cell.get(4) != null) {
                        fields.requireEdit("materialItem", "specPrice");
                        item.setSpecPrice(number(cell.get(4)));
                    }
                    if (cell.get(5) != null) {
                        fields.requireEdit("materialItem", "specWeight");
                        item.setSpecWeight(number(cell.get(5)));
                    }
                    if (cell.get(6) != null) {
                        fields.requireEdit("materialItem", "specLength");
                        item.setSpecLength(cell.get(6));
                    }
                    if (cell.get(7) != null) {
                        fields.requireEdit("materialItem", "specWidth");
                        item.setSpecWidth(cell.get(7));
                    }
                    if (cell.get(8) != null) {
                        fields.requireEdit("materialItem", "specHeight");
                        item.setSpecHeight(cell.get(8));
                    }
                    if (cell.get(9) != null) {
                        fields.requireEdit("materialItem", "specDiameter");
                        item.setSpecDiameter(cell.get(9));
                    }
                    if (cell.get(10) != null) {
                        fields.requireEdit("materialItem", "specThickness");
                        item.setSpecThickness(cell.get(10));
                    }
                    if (cell.get(11) != null) {
                        fields.requireEdit("materialItem", "innerDiameter");
                        item.setInnerDiameter(cell.get(11));
                    }
                    if (cell.get(12) != null) {
                        fields.requireEdit("materialItem", "holeDiameter");
                        item.setHoleDiameter(cell.get(12));
                    }
                    if (cell.get(13) != null) {
                        fields.requireEdit("materialItem", "webbingHole");
                        item.setWebbingHole(cell.get(13));
                    }
                    if (cell.get(14) != null) {
                        fields.requireEdit("materialItem", "specNameJa");
                        item.setSpecNameJa(cell.get(14));
                    }
                    input.getSpecs().add(item);
                }
                field = "units";
                input.setUnits(new ArrayList<>());
                for (var cell : parse(r.getUnits(), 8)) {
                    var item = new MaterialItemParts.Unit();
                    item.setUnitId(option(options, "product_unit", cell.get(0)));
                    item.setPurchaseQty(number(cell.get(1)));
                    item.setUnitQty(number(cell.get(2)));
                    item.setRemark(cell.get(3));
                    if (cell.get(4) != null) {
                        fields.requireEdit("materialItem", "defaultUnit");
                        item.setDefaultUnit(yesNo(cell.get(4)));
                    }
                    if (cell.get(5) != null) {
                        fields.requireEdit("materialItem", "clothWeight");
                        item.setClothWeight(number(cell.get(5)));
                    }
                    if (cell.get(6) != null) {
                        fields.requireEdit("materialItem", "spaceDiff");
                        item.setSpaceDiff(number(cell.get(6)));
                    }
                    if (cell.get(7) != null) {
                        fields.requireEdit("materialItem", "paperPot");
                        item.setPaperPot(number(cell.get(7)));
                    }
                    input.getUnits().add(item);
                }
                field = "seasons";
                input.setSeasons(new ArrayList<>());
                for (var cell : parse(r.getSeasons(), 2)) {
                    var item = new MaterialItemParts.Season();
                    item.setYearId(option(options, "material_year", cell.get(0)));
                    item.setSeasonId(option(options, "product_season", cell.get(1)));
                    input.getSeasons().add(item);
                }
                field = "elements";
                input.setElements(new ArrayList<>());
                for (var cell : parse(r.getElements(), 5)) {
                    var item = new MaterialItemParts.Element();
                    item.setLevelName(cell.get(0));
                    item.setName(cell.get(1));
                    item.setNameEn(cell.get(2));
                    item.setRatio(number(cell.get(3)));
                    item.setRemark(cell.get(4));
                    input.getElements().add(item);
                }
                field = "attributes";
                input.setAttributes(new ArrayList<>());
                for (var cell : parse(r.getAttributes(), 2)) {
                    var item = new MaterialItemParts.Attribute();
                    item.setName(cell.get(0));
                    item.setValueText(cell.get(1));
                    input.getAttributes().add(item);
                }
                field = "risks";
                input.setRisks(new ArrayList<>());
                for (var cell : parse(r.getRisks(), 4)) {
                    var item = new MaterialItemParts.Risk();
                    item.setRiskType(cell.get(0));
                    item.setContent(cell.get(1));
                    item.setAdvice(cell.get(2));
                    item.setRemark(cell.get(3));
                    input.getRisks().add(item);
                }
                field = "imageIds";
                input.setImageNotes(new ArrayList<>());
                for (var cell : parse(r.getImageIds(), 5)) {
                    var item = new MaterialItemParts.FileNote();
                    item.setFileId(Long.valueOf(cell.get(0)));
                    item.setName(cell.get(1));
                    item.setRemark(cell.get(2));
                    item.setNote(cell.get(3));
                    item.setPortrait(portrait(cell.get(4)));
                    input.getImageNotes().add(item);
                }
                input.setImageIds(input.getImageNotes().stream().map(v -> v.getFileId().toString()).toList());
                field = "attachmentIds";
                input.setAttachmentNotes(new ArrayList<>());
                for (var cell : parse(r.getAttachmentIds(), 5)) {
                    var item = new MaterialItemParts.FileNote();
                    item.setFileId(Long.valueOf(cell.get(0)));
                    item.setName(cell.get(1));
                    item.setRemark(cell.get(2));
                    item.setNote(cell.get(3));
                    item.setPortrait(portrait(cell.get(4)));
                    input.getAttachmentNotes().add(item);
                }
                input.setAttachmentIds(input.getAttachmentNotes().stream().map(v -> v.getFileId().toString()).toList());
                for (var issue : validator.validate(input)) {
                    String path = issue.getPropertyPath().iterator().next().getName();
                    errors.add(line, switch (path) {
                        case "categoryId" -> "parentCode";
                        case "purchaseUnitId" -> "unit";
                        case "processUnitId" -> "processUnit";
                        default -> path;
                    }, issue.getMessage());
                }
                if (errors.invalidFields(line).isEmpty()) {
                    field = "specs";
                    service.validateImport(input);
                }
            } catch (NumberFormatException e) {
                errors.add(line, field, "请填写有效的数字或文件管理 ID");
            } catch (IllegalArgumentException e) {
                errors.add(line, field, e.getMessage());
            } catch (BusinessException e) {
                if (e.getErrorCode() == UserErrorCode.NO_PERMISSION) throw e;
                errors.add(line, errorColumn(field, e.getMessage()), e.getMessage());

            }
        }
        return result;
    }

    /** 仅校验器产生，普通建档请求不能传入启停状态。 */
    public static final class Prepared extends MaterialItemAddDTO {
        private LinkedRow link;
        /** 仅内部调用的关联行接收真实建档主键，普通导入不返回。 */
        public void inserted(String id) {
            if (link != null) link.archiveId = Long.valueOf(id);
        }
        private boolean importedDisabled;
        public boolean disabled() { return importedDisabled; }
    }

    /** 内部业务导入专用，导入接口的请求类型始终为 MaterialItemImportDTO。 */
    public static final class LinkedRow extends MaterialItemImportDTO {
        private Long archiveId;
        public Long archiveId() { return archiveId; }
    }

    /** 关联校验来自建档服务，按业务列定位回传错误。 */
    private static String errorColumn(String field, String message) {
        // 低等级与限制必须从有权表单人工确认，原导入模板不接收代确认值。
        if (message.contains("供应商") || message.contains("供方") || message.contains("选商")
                || message.contains("限制合作") || message.contains("选用理由")) return "supplierId";
        if (message.contains("分类")) return "parentCode";
        if (message.contains("成分")) return "elements";
        if (message.contains("辅助单位") || message.contains("基数")) return "units";
        if (message.contains("颜色") || message.contains("色号")) return "colors";
        if (message.contains("年份") || message.contains("季节")) return "seasons";
        if (message.contains("属性")) return "attributes";
        if (message.contains("风险")) return "risks";
        if (message.contains("换算") || message.contains("工艺单位")) return "processUnit";
        if (message.contains("文件") || message.contains("图片")) return "imageIds";
        return field;
    }

    private static boolean yesNo(String value) {
        if ("是".equals(value) || "1".equals(value)) return true;
        if ("否".equals(value) || "0".equals(value)) return false;
        throw new IllegalArgumentException("默认标记仅支持是或否");
    }

    private static boolean portrait(String value) {
        if (value == null || "否".equals(value)) return false;
        if ("是".equals(value)) return true;
        throw new IllegalArgumentException("竖版仅支持是或否");
    }

    /** 只接受当前用户可选的唯一来源编码。 */
    static Long sourceId(Map<String, Long> indexed, String code) {
        if (trim(code) == null) return null;
        Long id = indexed.get(trim(code));
        if (id == null || id <= 0) throw new IllegalArgumentException("来源编码不存在、不可用、重复或无权查看");
        return id;
    }

    private static Long option(Map<String, Long> options, String code, String label) {
        Long id = options.get(code + "/" + trim(label));
        if (id == null || id <= 0) throw new IllegalArgumentException("请填写启用且唯一的字典名称");
        return id;
    }

    /** 原单列色号继续有效。保留首尾空格，不能把两个原始色号压成一个。 */
    static List<MaterialItemParts.Color> parseColors(String text) {
        if (text == null || text.isBlank()) return List.of();
        var result = new ArrayList<MaterialItemParts.Color>();
        for (var line : text.split("\\R")) {
            if (line.isBlank()) continue;
            var color = new MaterialItemParts.Color();
            var value = new StringBuilder();
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '|') {
                    if (color.getCode() != null) throw new IllegalArgumentException("颜色列过多，请检查竖线分隔符");
                    color.setCode(value.toString());
                    value.setLength(0);
                } else if (c == '\\' && i + 1 < line.length()) {
                    char escaped = line.charAt(++i);
                    if (escaped == 'n') value.append('\n');
                    else if (escaped == '|' || escaped == '\\') value.append(escaped);
                    else value.append('\\').append(escaped);
                } else value.append(c);
            }
            if (color.getCode() == null) {
                color.setCode(value.toString());
                color.setName("");
            } else color.setName(value.toString());
            result.add(color);
        }
        return result;
    }

    static List<List<String>> parse(String text, int width) {
        return ExcelDetailCells.parse(text, width);
    }

    static String line(Object... values) {
        return ExcelDetailCells.line(values);
    }

    private static String files(List<String> ids, List<MaterialItemParts.FileNote> notes) {
        if (ids == null) return null;
        return ids.stream().map(id -> notes.stream().filter(n -> id.equals(n.getFileId().toString())).findFirst()
                .map(n -> line(id, n.getName(), n.getRemark(), n.getNote(), Boolean.TRUE.equals(n.getPortrait()) ? "是" : "否"))
                .orElse(id)).collect(Collectors.joining("\n"));
    }

    /** 按主档同一筛选与范围批量取数，ExcelUtil 再按字段权限过滤表头和内容。 */
    public List<MaterialItemExcelVO> exportRows(MaterialItemQueryDTO query) {
        if (!StpAdminUtil.hasPermission(MaterialArchive.current().permission + "query")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        var rows = service.exportRows(query);
        Map<Long, String> names = new HashMap<>();
        dictionary.getAll().forEach(entry -> names.put(entry.getId(), entry.getDataLabel()));
        Map<Long, String> codes = new HashMap<>();
        if (fields.canView("materialItem", "categoryId") && fields.canView("materialCategory", "code")
                && StpAdminUtil.hasPermission("material:category:query")) {
            var ids = rows.stream().map(r -> r.getCategoryId()).distinct().toList();
            if (!ids.isEmpty()) categories.selectByIds(ids).forEach(r -> codes.put(r.getId(), r.getCode()));
        }
        List<MaterialItemExcelVO> result = new ArrayList<>();
        for (var row : rows) {
            var out = new MaterialItemExcelVO();
            out.setName(row.getName());
            out.setCode(row.getCode());
            out.setParentCode(codes.get(row.getCategoryId()));
            // exportRows 对来源逐项复核后，归还可重新导入的纯编码。
            out.setVoucherSubjectCode(row.getVoucherSubjectName());
            out.setBindItemCode(row.getBindItemName());
            out.setClothingCategoryCode(row.getClothingCategoryName());
            if (row.getCustomerNames() != null) {
                out.setCustomerCodes(row.getCustomerNames().stream().map(code -> line(code)).collect(Collectors.joining("\n")));
            }
            out.setUnit(names.get(row.getPurchaseUnitId()));
            out.setProcessUnit(names.get(row.getProcessUnitId()));
            out.setComposition(row.getComposition());
            out.setRemark(row.getRemark());
            // 汇总由主档服务按仓库范围裁剪。
            out.setLocationNames(row.getLocationNames());
            out.setSupplierName(row.getSupplierName());
            if (row.getSupplierId() != null) out.setSupplierId(row.getSupplierId().toString());
            out.setSupplierCode(row.getSupplierCode());
            out.setDisabledFlag(Boolean.TRUE.equals(row.getDisabledFlag()) ? "停用" : "启用");
            if (row.getColors() != null) out.setColors(row.getColors().stream()
                    .map(v -> line(v.getCode(), v.getName())).collect(Collectors.joining("\n")));
            out.setGramWeight(line(row.getGramWeight()));
            out.setFabricWidth(line(row.getFabricWidth()));
            out.setShrinkWarp(line(row.getShrinkWarp()));
            out.setShrinkWeft(line(row.getShrinkWeft()));
            out.setLossRate(line(row.getLossRate()));
            out.setCostPrice(line(row.getCostPrice()));
            out.setPurchasePrice(line(row.getPurchasePrice()));
            out.setNetPrice(line(row.getNetPrice()));
            out.setMinOrder(line(row.getMinOrder()));
            out.setSafetyStock(line(row.getSafetyStock()));
            out.setLeadDays(line(row.getLeadDays()));
            out.setSpecs(row.getSpecs().stream().map(v -> line(v.getName(), v.getCode(), v.getRemark(),
                    fields.canView("materialItem", "defaultSpec") ? (v.getDefaultSpec() == null ? null : v.getDefaultSpec() ? "是" : "否") : null,
                    fields.canView("materialItem", "specPrice") ? v.getSpecPrice() : null,
                    fields.canView("materialItem", "specWeight") ? v.getSpecWeight() : null,
                    fields.canView("materialItem", "specLength") ? v.getSpecLength() : null,
                    fields.canView("materialItem", "specWidth") ? v.getSpecWidth() : null,
                    fields.canView("materialItem", "specHeight") ? v.getSpecHeight() : null,
                    fields.canView("materialItem", "specDiameter") ? v.getSpecDiameter() : null,
                    fields.canView("materialItem", "specThickness") ? v.getSpecThickness() : null,
                    fields.canView("materialItem", "innerDiameter") ? v.getInnerDiameter() : null,
                    fields.canView("materialItem", "holeDiameter") ? v.getHoleDiameter() : null,
                    fields.canView("materialItem", "webbingHole") ? v.getWebbingHole() : null,
                    fields.canView("materialItem", "specNameJa") ? v.getSpecNameJa() : null))
                    .collect(Collectors.joining("\n")));
            out.setUnits(row.getUnits().stream().map(v -> line(names.get(v.getUnitId()), v.getPurchaseQty(), v.getUnitQty(), v.getRemark(),
                    fields.canView("materialItem", "defaultUnit") ? (v.getDefaultUnit() == null ? null : v.getDefaultUnit() ? "是" : "否") : null,
                    fields.canView("materialItem", "clothWeight") ? v.getClothWeight() : null,
                    fields.canView("materialItem", "spaceDiff") ? v.getSpaceDiff() : null,
                    fields.canView("materialItem", "paperPot") ? v.getPaperPot() : null))
                    .collect(Collectors.joining("\n")));
            out.setSeasons(row.getSeasons().stream().map(v -> line(names.get(v.getYearId()), names.get(v.getSeasonId())))
                    .collect(Collectors.joining("\n")));
            out.setElements(row.getElements().stream().map(v -> line(v.getLevelName(), v.getName(), v.getNameEn(), v.getRatio(), v.getRemark()))
                    .collect(Collectors.joining("\n")));
            out.setAttributes(row.getAttributes().stream().map(v -> line(v.getName(), v.getValueText()))
                    .collect(Collectors.joining("\n")));
            out.setRisks(row.getRisks().stream().map(v -> line(v.getRiskType(), v.getContent(), v.getAdvice(), v.getRemark()))
                    .collect(Collectors.joining("\n")));
            out.setImageIds(files(row.getImageIds(), row.getImageNotes()));
            out.setAttachmentIds(files(row.getAttachmentIds(), row.getAttachmentNotes()));
            result.add(out);
        }
        return result;
    }
}
