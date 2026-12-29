package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelDetailCells;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.archive.dao.ArchiveImportDao;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductItemDictionaries;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import jakarta.annotation.Resource;
import jakarta.validation.Validator;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Component;

/** 款号整档列是显式的字段白名单，不从 Excel 接收属性路径或持久化对象。 */
@Component
public class ProductItemImporter extends AbstractExcelImporter<ProductItemImportDTO, ProductItemAddDTO> {
    private final UserService users;
    /** 与款号人员关联及历史模板列一一对应。 */
    private static final Set<String> STAFF = Set.of("technologistId", "markerMakerId", "patternMakerId", "draftsmanId");
    private final Validator validator;
    private final ProductItemService service;
    private final FieldAccess fields;
    private final DictDataDao dictionaries;
    @Resource
    private ArchiveImportDao conflicts;
    @Resource
    private ProductItemPolicyService policy;
    private static final Set<String> COLOR_EXTRAS = Set.of("embroideryColorCode", "embroideryColorName");
    private static final Set<String> SIZE_EXTRAS = Set.of("customerCode", "customerProductName", "pieceLength", "pieceWidth", "pieceHeight", "pieceVolume", "netWeight");
    private record Detail(Class<?> type, String[] keys) {}
    private static final Map<String, Detail> DETAILS = Map.ofEntries(
            Map.entry("brands", new Detail(ProductItemBrandUpdateDTO.class, "brandId primaryFlag".split(" "))),
            Map.entry("colors", new Detail(ProductItemColorUpdateDTO.class, "code name colorId nameEn nameTw nameVi nameJa customerColorCode customerColorName liningColorCode liningColorName imageFileId garmentFileId sortOrder embroideryColorCode embroideryColorName".split(" "))),
            Map.entry("sizes", new Detail(ProductItemSizeUpdateDTO.class, "code name sizeId sizeSpec cupModel pieceWeight cartonWeight piecesPerCarton outPrice sortOrder customerCode customerProductName pieceLength pieceWidth pieceHeight pieceVolume netWeight".split(" "))),
            Map.entry("images", new Detail(ProductItemImageUpdateDTO.class, "fileId imageType sortOrder".split(" "))),
            Map.entry("parts", new Detail(ProductSetPartUpdateDTO.class, "childItemId quantity primaryFlag sortOrder childCode childName".split(" "))),
            Map.entry("factories", new Detail(ProductItemFactoryUpdateDTO.class, "factoryId factoryItemCode".split(" "))),
            Map.entry("materials", new Detail(ProductMaterialDTO.class, "materialId sourceVersion primaryFlag usageName quantity remark specName colorNumber styleColor styleSize lossRate fromLineId alternateColor".split(" "))),
            Map.entry("measurements", new Detail(ProductTechDTO.Measurement.class, "position sizeCode length tolerance remark".split(" "))),
            Map.entry("crafts", new Detail(ProductTechDTO.Craft.class, "position instruction".split(" "))),
            Map.entry("operations", new Detail(ProductTechDTO.Operation.class, "name position quantity remark".split(" "))),
            Map.entry("attachments", new Detail(String.class, "value".split(" "))));

    /**
     * 执行流程：初始化模板校验 -> 复用建档、人员、字典和字段权限服务。
     * @param validator 校验模板字段和款号建档约束
     * @param service 创建或导出款号的原业务入口
     * @param fields 当前请求的字段权限
     * @param dictionaries 导入使用的字典选项
     * @param users 授权范围内的员工解析服务
     */
    public ProductItemImporter(Validator validator, ProductItemService service, FieldAccess fields,
            DictDataDao dictionaries, UserService users) {
        // 公共导入器统一处理模板、解析、错误回显及重传。
        super(validator);
        this.users = users;
        this.validator = validator;
        this.service = service;
        this.fields = fields;
        this.dictionaries = dictionaries;
    }

    @Override protected java.util.Set<Integer> legacyColumnCounts() { return java.util.Set.of(2, 54); }
    @Override protected Class<ProductItemImportDTO> inputType() { return ProductItemImportDTO.class; }
    @Override protected String templateFileName() { return "款号整档导入.xlsx"; }
    @Override protected List<String> templateInstructions() {
        return List.of("每行一款，只新增，编码留空自动生成。是非列填是或否。字典填写名称。ID 为本系统已有资料编号。",
                "明细每行一项，按竖线分隔。内建子款由名称新建，独立子款填写原编号。SKU、条码及审批不随档案复制。");
    }

    @Override protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("code").title("编码").formatDescription("文本，留空自动编号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("名称").formatDescription("必填，启用自动生成款名时可留空").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameEn").title("英文名").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameTw").title("繁体中文名").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameVi").title("越南语名").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("nameJa").title("日文名").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("setFlag").title("套装标记").formatDescription("是或否").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("splitBrandFlag").title("品牌分规格标记").formatDescription("是或否").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("categoryId").title("款号分类ID").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("styleId").title("风格ID").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("designNo").title("设计款号").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("designer").title("设计师").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("designDescription").title("设计说明").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("unitId").title("计量单位").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("productYear").title("产品年份").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("seasonId").title("季节").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("seriesId").title("系列").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("waveId").title("波段").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("genderId").title("适用性别").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("theme").title("主题").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("sampleStageId").title("样衣阶段").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("sizeGroupId").title("尺码组ID").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("productionType").title("生产类型").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("technologistId").title("工艺师").legacyTitle("工艺师员工 ID").formatDescription("填写可见范围内唯一的员工姓名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("markerMakerId").title("排版师").legacyTitle("排版师员工 ID").formatDescription("填写可见范围内唯一的员工姓名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("patternMakerId").title("打版师").legacyTitle("打版师员工 ID").formatDescription("填写可见范围内唯一的员工姓名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("draftsmanId").title("绘图师").legacyTitle("绘图师员工 ID").formatDescription("填写可见范围内唯一的员工姓名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("productionMinutes").title("生产工时（分钟/计量单位）").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("fabricSeriesId").title("面料系列").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("composition1").title("成分说明 1").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("composition2").title("成分说明 2").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("composition3").title("成分说明 3").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("washing").title("洗涤说明").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("executionStandard").title("执行标准").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("safetyCategory").title("安全类别").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("description").title("款号说明").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("referenceUrl").title("参考链接").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("tagPrice").title("吊牌价（元）").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("outPrice").title("出货价（元）").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("costPrice").title("成本价（元）").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("processingPrice").title("指定加工单价（元）").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("developmentPrice").title("开发核价（元，手填）").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("bulkPrice").title("大货核价（元，手填）").formatDescription("可选").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("brands").title("款号品牌明细").formatDescription("品牌ID|主品牌").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("colors").title("款色明细").formatDescription("款色编码|名称|颜色ID|英文|繁体|越南文|日文|客户色号|客户色名|里色号|里色名|色图ID|成衣图ID|顺序|印绣花色号|印绣花色名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("sizes").title("款码明细").formatDescription("款码编码|名称|尺码ID|规格|杯型|件重|箱重|装箱数|出货价|排序|客户编码|客户产品名称|单件长|单件宽|单件高|单件体积|净重").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("images").title("款号图片明细").formatDescription("文件ID|用途(1正面2背面3其他)|顺序").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("parts").title("套装组成明细").formatDescription("独立子款ID|件数|主件|顺序|内建款号|内建款名").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("materials").title("面辅料用量").formatDescription("物料ID|来源版本|主面料|部位|工艺用量|备注|规格名|颜色 (色号)|款色编码|款码编码|损耗百分比|原用料行ID(选填，保留原快照)|替代色号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("measurements").title("尺寸表").formatDescription("部位|款码编码|尺寸cm|公差cm|备注").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("crafts").title("工艺说明").formatDescription("部位|工艺说明").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("operations").title("二次工艺").formatDescription("工序|部位|数量|说明").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("attachments").title("技术附件").formatDescription("已有文件管理ID，每行一个").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("factories").title("指定加工厂").formatDescription("加工厂ID|工厂款号，每行一家").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("volume").title("款号体积").formatDescription("非负数字，最多四位小数").build());
    }

    @Override protected void checkAccess() {
        if (!StpAdminUtil.hasPermission("product:item:add")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        fields.requireEdit("productItem", "name");
    }

    @Override protected void save(List<ProductItemAddDTO> prepared) { service.saveImported(prepared); }

    private static void set(BeanWrapperImpl row, String key, String text) {
        if (text == null) return;
        if (row.getPropertyType(key) == Boolean.class) {
            row.setPropertyValue(key, switch (text) {
                case "是", "true", "1" -> true;
                case "否", "false", "0" -> false;
                default -> throw new IllegalArgumentException("布尔值无效");
            });
        } else row.setPropertyValue(key, text);
    }

    private List<?> decode(String group, Detail detail, String text) {
        var result = new ArrayList<>();
        for (var cells : ExcelDetailCells.parse(text, detail.keys().length)) {
            if (detail.type() == String.class) {
                result.add(cells.get(0));
                continue;
            }
            var child = new BeanWrapperImpl(detail.type());
            for (int n = 0; n < cells.size(); n++) {
                if (cells.get(n) == null) continue;
                var key = detail.keys()[n];
                if ("sizes".equals(group) && "outPrice".equals(key)) fields.requireEdit("productItemSize", key);
                if ("materials".equals(group) && "alternateColor".equals(key)) fields.requireEdit("productMaterialConfirmation", key);
                if ("colors".equals(group) && COLOR_EXTRAS.contains(key)) fields.requireEdit("productItemColor", key);
                if ("sizes".equals(group) && SIZE_EXTRAS.contains(key)) fields.requireEdit("productItemSize", key);
                set(child, key, cells.get(n));
            }
            result.add(child.getWrappedInstance());
        }
        return result;
    }

    @Override
    protected List<ProductItemAddDTO> validateAndConvert(List<ExcelImportRowDTO<ProductItemImportDTO>> rows, ExcelImportErrors errors) {
        var labels = new HashMap<String, String>();
        for (var d : dictionaries.getAll()) {
            if (d.getDisabledFlag() || d.getDictDisabledFlag()) continue;
            labels.merge(d.getDictCode() + "/" + d.getDataLabel(),
                    "product_theme".equals(d.getDictCode()) ? d.getDataValue() : d.getId().toString(), (a,b) -> "");
        }
        // 以整批唯一姓名查询一次，数字形式的历史关联仍交给原有范围校验。
        var names = new HashSet<String>();
        for (var row : rows) {
            // 仅读取有编辑权的员工列，后续逐行复核修改权。
            var source = new BeanWrapperImpl(row.getData());
            for (String key : STAFF) {
                String text = StringUtils.stripToNull((String) source.getPropertyValue(key));
                if (text != null && !StringUtils.isNumeric(text)) {
                    fields.requireEdit("productItem", key);
                    names.add(text);
                }
            }
        }
        // 重名、无姓名权和超范围统一提示，避免泄露员工是否存在。
        var people = users.uniqueEmployeeIds(names);
        var codes = new HashMap<String, List<Integer>>();
        var result = new ArrayList<ProductItemAddDTO>();
        var columns = columns();
        for (var row : rows) {
            int line = row.getRowNumber();
            var input = new ProductItemAddDTO();
            var target = new BeanWrapperImpl(input);
            var source = new BeanWrapperImpl(row.getData());
            result.add(input);
            for (var col : columns) {
                var key = col.getFieldName();
                String cell = StringUtils.stripToNull((String) source.getPropertyValue(key));
                if (cell == null) continue;
                fields.requireEdit("productItem", key);
                try {
                    if (STAFF.contains(key) && !StringUtils.isNumeric(cell)) {
                        if (!people.containsKey(cell)) {
                            errors.add(line, key, col.getTitle() + "姓名不可用或重名，请核对可见范围内唯一的员工姓名");
                            continue;
                        }
                        target.setPropertyValue(key, people.get(cell));
                        continue;
                    }
                    String dict = ProductItemDictionaries.DICTIONARIES.get(key);
                    if (dict != null) {
                        cell = labels.get(dict + "/" + cell);
                        if (StringUtils.isBlank(cell)) throw new IllegalArgumentException("无效字典值");
                    }
                    if (DETAILS.containsKey(key)) target.setPropertyValue(key, decode(key, DETAILS.get(key), cell));
                    else set(target, key, cell);
                } catch (org.springframework.beans.BeansException | IllegalArgumentException bad) {
                    errors.add(line, key, col.getTitle() + "格式或选项无效，请按模板说明填写");
                }
            }
            if (input.getCode() != null) codes.computeIfAbsent(input.getCode(), k -> new ArrayList<>()).add(line);
            for (var violation : validator.validate(input)) {
                errors.add(line, violation.getPropertyPath().iterator().next().getName(), violation.getMessage());
            }
        }
        // 校验与表单共用的公司规则，重传沿用原行号，不按导入顺序另起编号。
        policy.validateImport(result, rows.stream().map(ExcelImportRowDTO::getRowNumber).toList(), errors);
        if (!codes.isEmpty()) {
            var used = new HashSet<>(conflicts.occupied(BizOrderTypeEnum.PRODUCT_ITEM, codes.keySet()));
            codes.forEach((code, indexes) -> {
                if (indexes.size() > 1 || used.contains(code)) indexes.forEach(n -> errors.add(n, "code", "批内重复或编码已占用"));
            });
        }
        return result;
    }

    private static Object value(Object v) {
        if (v instanceof Boolean flag) return flag ? "是" : "否";
        if (v instanceof java.math.BigDecimal number) return number.toPlainString();
        return v;
    }

    private String encode(Object item, Detail detail) {
        if (item instanceof String id) return id;
        var source = new BeanWrapperImpl(item);
        Object[] cells = Arrays.stream(detail.keys()).map(key -> {
            if (item instanceof ProductSetPartVO part) {
                if ("childCode".equals(key) || (part.getOwnerSetId() != null && "childItemId".equals(key))
                        || (part.getOwnerSetId() == null && "childName".equals(key))) return null;
            }
            if ("outPrice".equals(key) && !fields.canView("productItemSize", key)) return null;
            if (detail.type() == ProductItemColorUpdateDTO.class && COLOR_EXTRAS.contains(key) && !fields.canView("productItemColor", key)) return null;
            if (detail.type() == ProductItemSizeUpdateDTO.class && SIZE_EXTRAS.contains(key) && !fields.canView("productItemSize", key)) return null;
            return value(source.getPropertyValue(key));
        }).toArray();
        return ExcelDetailCells.line(cells);
    }

    public List<ProductItemExcelVO> exportRows(ProductItemQueryDTO query) {
        var labels = new HashMap<String,String>();
        for (var d : dictionaries.getAll()) labels.put(d.getDictCode() + "/" +
                ("product_theme".equals(d.getDictCode()) ? d.getDataValue() : d.getId()), d.getDataLabel());
        var columns = columns();
        var rows = new ArrayList<ProductItemExcelVO>();
        for (var item : service.exportDetails(query)) {
            var output = new ProductItemExcelVO();
            var target = new BeanWrapperImpl(output);
            var source = new BeanWrapperImpl(item);
            for (var col : columns) {
                var key = col.getFieldName();
                if (!fields.canView("productItem", key)) continue;
                // 关联主键只用于写入，导出仅使用经员工姓名权和数据范围裁剪的值。
                var v = switch (key) {
                    case "technologistId" -> item.getTechnologistName();
                    case "markerMakerId" -> item.getMarkerMakerName();
                    case "patternMakerId" -> item.getPatternMakerName();
                    case "draftsmanId" -> item.getDraftsmanName();
                    default -> source.getPropertyValue(key);
                };
                if (v == null) continue;
                var dict = ProductItemDictionaries.DICTIONARIES.get(key);
                String text = v instanceof List<?> list
                        ? list.stream().map(row -> encode(row, DETAILS.get(key))).collect(Collectors.joining("\n"))
                        : dict != null ? labels.get(dict + "/" + v) : value(v).toString();
                if (text != null && text.length() > 32767) throw new BusinessException(UserErrorCode.PARAM_ERROR, col.getTitle() + "超过 Excel 单元格长度上限");
                target.setPropertyValue(key, text);
            }
            rows.add(output);
        }
        return rows;
    }
}
