package com.diluxue.diplus.boot.module.business.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomImportDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.impl.ProductionMaterialImport;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 每份文件只追加到一张已保存的生产草稿，按原行号反馈，任何一行失败整单不写。 */
@Component
public class ProductionBomImporter extends AbstractExcelImporter<ProductionBomImportDTO, ProductionMaterialImport.Batch> {
    @jakarta.annotation.Resource
    private ProductionMaterialImport newMaterials;
    private final TradeOrderService service;
    private final TradeOrderDao orders;
    private final DataScopeOperations scopes;
    private final OrderReferences refs;
    private final FieldAccess fields;

    /** 复用生产单原有锁、范围、来源、动态列和变更审计。 */
    public ProductionBomImporter(Validator validator, TradeOrderService service, TradeOrderDao orders,
                                 DataScopeOperations scopes, OrderReferences refs, FieldAccess fields) {
        super(validator);
        this.service = service;
        this.orders = orders;
        this.scopes = scopes;
        this.refs = refs;
        this.fields = fields;
    }

    private static final String BOM = "productionOrderBom";
    private static final List<String> MATCH = List.of("usageName", "po", "styleColor", "styleSize", "specName", "colorNumber");
    private static final List<String> OPTIONAL = List.of("unitName", "lossRate", "price", "remark", "mateSource", "spareFlag");
    private static final List<ExcelImportTemplateColumnBO> COLUMNS = List.of(
            ExcelImportTemplateColumnBO.builder().fieldName("orderNo").title("生产单号").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("version").title("单据版本").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("itemCode").title("款号").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("kind").title("物料类型").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("materialCode").title("物料编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("quantity").title("单耗").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("usageName").title("部位").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("po").title("适用 PO").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("styleColor").title("款色").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("styleSize").title("款码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("specName").title("物料规格").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("colorNumber").title("物料颜色").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("unitName").title("用量单位").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("lossRate").title("损耗率（%）").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("price").title("单价").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("mateSource").title("物料来源")
                    .options(List.of("采购", "加工", "客供", "厂供", "库存", "代购", "包料")).build(),
            ExcelImportTemplateColumnBO.builder().fieldName("spareFlag").title("是否备料").options(List.of("是", "否")).build(),
            ExcelImportTemplateColumnBO.builder().fieldName("newMaterialName").title("新料名称").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("newCategoryCode").title("新料分类编码").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("newPurchaseUnit").title("新料采购单位").build(),
            ExcelImportTemplateColumnBO.builder().fieldName("newProcessUnit").title("新料工艺单位").build());

    @Override
    protected Class<ProductionBomImportDTO> inputType() {
        return ProductionBomImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "生产订单BOM导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("每个文件只填写一张生产草稿。生产单号与单据版本以导入按钮旁的提示为准，逐行重复填写。",
                "物料类型填面料或辅料。款号、物料编码须对应已启用且可见的档案。单耗填正数，损耗率直接填百分数值。",
                "按款号、物料、部位、PO、款色、款码、物料规格与颜色判重。只追加新行，不覆盖历史或重挂子款。",
                "补建缺料须已开启公司开关，并填齐新料名称、分类编码及两项单位。已有料的四列必须留空。",
                "新料编码填 [自动编码] 时按系统规则发号。同类同分类同名新料只建一次，单位须一致。");
    }

    private boolean writable(String key) {
        return fields.canView(BOM, key) && fields.canEdit(BOM + "Create", key);
    }

    @Override
    protected void checkAccess() {
        check(OrderKind.current() == OrderKind.PRODUCTION_ORDER
                && List.of("orderNo", "status", "lines", "productionBom").stream().allMatch(k -> fields.canView("fabricPurchase", k))
                && fields.canEdit("fabricPurchase", "productionBom") && fields.canView("fabricPurchaseLine", "itemId")
                && List.of("itemCode", "materialCode", "accessoryFlag").stream().allMatch(k -> fields.canView(BOM, k))
                && List.of("itemId", "materialId", "quantity").stream().allMatch(this::writable)
                && MATCH.stream().allMatch(k -> fields.canView(BOM, k)), "请核对生产单、用料及匹配字段的查看和新增权限");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        boolean create = newMaterials != null && (newMaterials.canCreate(false) || newMaterials.canCreate(true));
        return COLUMNS.stream().filter(c -> !c.getFieldName().startsWith("new") || create)
                .filter(c -> !MATCH.contains(c.getFieldName()) && !OPTIONAL.contains(c.getFieldName())
                || writable(c.getFieldName())).toList();
    }

    /** 只锁定单号对应的唯一目标，保存阶段由订单服务复核状态和版本。 */
    private TradeOrderEntity target(String number) {
        if (StringUtils.isBlank(number) || number.length() > 100) return null;
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getVersion, TradeOrderEntity::getOrderNo)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                .eq(TradeOrderEntity::getOrderNo, number).eq(TradeOrderEntity::getStatus, "DRAFT");
        var matches = orders.selectList(scopes.query(query, OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId));
        return matches.size() == 1 && number.equals(matches.getFirst().getOrderNo()) ? matches.getFirst() : null;
    }

    /** 单耗、损耗率和单价的精度与整单 DTO 一致。 */
    static BigDecimal decimal(String raw, String key, int row, ExcelImportErrors errors) {
        String value = StringUtils.stripToNull(raw);
        if (value == null) return null;
        if (value.matches("[0-9]{1,12}([.][0-9]{1,8})?")) {
            var result = new BigDecimal(value);
            if (!"quantity".equals(key) || result.signum() > 0) return result;
        }
        errors.add(row, key, ("quantity".equals(key) ? "请填写正数" : "请填写非负数") + "，整数最多12位，小数最多8位");
        return null;
    }

    private static List<String> identity(Long item, Long material, String usage, String po, String color, String size,
                                         String spec, String number) {
        return List.of(String.valueOf(item), String.valueOf(material), StringUtils.stripToEmpty(usage), StringUtils.stripToEmpty(po),
                StringUtils.stripToEmpty(color), StringUtils.stripToEmpty(size), StringUtils.stripToEmpty(spec), StringUtils.stripToEmpty(number));
    }

    /** 先解析整批唯一的档案编码，再按源行校验，避免逐行查档。 */
    @Override
    protected List<ProductionMaterialImport.Batch> validateAndConvert(List<ExcelImportRowDTO<ProductionBomImportDTO>> rows,
                                                          ExcelImportErrors errors) {
        check(rows.size() <= 1000, "生产订单 BOM 最多 1000 行");
        var styles = new HashSet<String>();
        var fabrics = new HashSet<String>();
        var accessories = new HashSet<String>();
        for (var row : rows) {
            var value = row.getData();
            if (StringUtils.isNotBlank(value.getItemCode())) styles.add(value.getItemCode().strip());
            String material = StringUtils.stripToNull(value.getMaterialCode());
            if (material != null && "面料".equals(value.getKind())) fabrics.add(material);
            if (material != null && "辅料".equals(value.getKind())) accessories.add(material);
        }
        var styleIds = refs.importItems(styles);
        var fabricIds = OrderKind.FABRIC_PURCHASE.withTarget(() -> refs.importItems(fabrics));
        var accessoryIds = OrderKind.ACCESSORY_PURCHASE.withTarget(() -> refs.importItems(accessories));
        var target = target(StringUtils.stripToEmpty(rows.getFirst().getData().getOrderNo()));
        var input = new TradeOrderUpdateDTO();
        var pending = new java.util.LinkedHashMap<ProductionMaterialImport.Key, ProductionMaterialImport.Missing>();
        var links = new java.util.LinkedHashMap<Integer, ProductionMaterialImport.Key>();
        var list = new ArrayList<ProductionBomUpdateDTO>();
        var seen = new HashSet<List<String>>();
        var members = new HashSet<Long>();
        if (target != null) {
            var detail = service.queryDetail(target.getId());
            check(detail.getLines() != null && detail.getProductionBom() != null, "请核对生产单明细和用料权限");
            detail.getLines().forEach(l -> members.add(l.getItemId()));
            for (var original : detail.getProductionBom()) {
                check(original.getItemId() != null && original.getMaterialId() != null, "原订单用料存在不可见档案，无法安全判重");
                var retained = new ProductionBomUpdateDTO();
                retained.setId(original.getId());
                list.add(retained);
                seen.add(identity(original.getItemId(), original.getMaterialId(), original.getUsageName(), original.getPo(),
                        original.getStyleColor(), original.getStyleSize(), original.getSpecName(), original.getColorNumber()));
            }
            check(list.size() + rows.size() <= 1000, "追加后订单 BOM 超过 1000 行");
            input.setId(target.getId());
            input.setVersion(target.getVersion());
        }
        var keys = columns().stream().map(ExcelImportTemplateColumnBO::getFieldName).toList();
        for (var row : rows) {
            var value = row.getData();
            int n = row.getRowNumber();
            if (target == null || !target.getOrderNo().equals(StringUtils.stripToEmpty(value.getOrderNo())))
                errors.add(n, "orderNo", "请填写同一张可修改的生产草稿单号");
            else if (!String.valueOf(target.getVersion()).equals(value.getVersion()))
                errors.add(n, "version", "单据版本不一致，请刷新生产订单后核对");
            var source = new BeanWrapperImpl(value);
            for (var column : COLUMNS) {
                var key = column.getFieldName();
                check(keys.contains(key) || StringUtils.isBlank((String) source.getPropertyValue(key)), "含未授权的用料字段，请重新下载模板");
            }
            var item = styleIds.get(StringUtils.stripToEmpty(value.getItemCode()));
            if (item == null || item <= 0 || !members.contains(item)) errors.add(n, "itemCode", "请填写本单已启用的唯一可见款号");
            boolean accessory = "辅料".equals(value.getKind());
            if (!accessory && !"面料".equals(value.getKind())) errors.add(n, "kind", "请填写面料或辅料");
            var material = (accessory ? accessoryIds : fabricIds).get(StringUtils.stripToEmpty(value.getMaterialCode()));
            Long matchId = material;
            boolean create = !StringUtils.isAllBlank(value.getNewMaterialName(), value.getNewCategoryCode(),
                    value.getNewPurchaseUnit(), value.getNewProcessUnit());
            if (material == null && create) {
                check(newMaterials != null && newMaterials.canCreate(accessory), "缺少该类物料的建档权限");
                var definition = ProductionMaterialImport.Missing.from(value, accessory, n);
                var key = definition.key();
                if (!definition.complete()) errors.add(n, "newMaterialName", "补建缺料须填名称、分类编码、采购和工艺单位");
                var prior = pending.putIfAbsent(key, definition);
                if (prior != null && !definition.data().equals(prior.data()))
                    errors.add(n, "newMaterialName", "同一新料的名称、分类或单位不一致");
                links.put(list.size(), key);
                matchId = -(long) (prior == null ? n : prior.row());
            } else if (material == null || material <= 0) {
                errors.add(n, "materialCode", "请填写对应类型已启用的唯一可见物料编码");
            } else if (create) {
                errors.add(n, "newMaterialName", "物料已存在，请清除全部新料建档信息");
            }
            if (item != null && matchId != null && !seen.add(identity(item, matchId, value.getUsageName(), value.getPo(),
                    value.getStyleColor(), value.getStyleSize(), value.getSpecName(), value.getColorNumber())))
                errors.add(n, "materialCode", "同一用料适用条件与原单或本批其他行重复，请核对");
            var line = new ProductionBomUpdateDTO();
            line.setItemId(item);
            line.setMaterialId(material);
            line.setUsageName(StringUtils.stripToNull(value.getUsageName()));
            line.setPo(StringUtils.stripToNull(value.getPo()));
            line.setStyleColor(StringUtils.stripToNull(value.getStyleColor()));
            line.setStyleSize(StringUtils.stripToNull(value.getStyleSize()));
            line.setSpecName(StringUtils.stripToNull(value.getSpecName()));
            line.setColorNumber(StringUtils.stripToNull(value.getColorNumber()));
            line.setUnitName(StringUtils.stripToNull(value.getUnitName()));
            line.setRemark(StringUtils.stripToNull(value.getRemark()));
            value.setMateSource(StringUtils.stripToNull(value.getMateSource()));
            value.setSpareFlag(StringUtils.stripToNull(value.getSpareFlag()));
            line.setMateSource(value.getMateSource());
            line.setSpareFlag(value.getSpareFlag() == null ? null : "是".equals(value.getSpareFlag()));
            line.setQuantity(decimal(value.getQuantity(), "quantity", n, errors));
            line.setPrice(decimal(value.getPrice(), "price", n, errors));
            line.setLossRate(decimal(value.getLossRate(), "lossRate", n, errors));
            list.add(line);
        }
        input.setProductionBom(list);
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "productionBom"));
        return Collections.nCopies(rows.size(), new ProductionMaterialImport.Batch(input, pending, links));
    }

    /** 同张生产草稿只触发一次事务和一次变更审计。 */
    @Override
    protected void save(List<ProductionMaterialImport.Batch> prepared) {
        var batch = prepared.getFirst();
        if (batch.missing().isEmpty()) service.update(batch.input());
        else newMaterials.commit(batch);
    }
}
