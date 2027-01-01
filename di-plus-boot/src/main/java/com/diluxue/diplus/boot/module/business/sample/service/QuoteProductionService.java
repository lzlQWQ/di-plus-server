package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.service.impl.ProductionSourceBinding;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQuoteDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.QuoteProductionVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.quote;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleService.*;

/**
 * 按原生产订单的 BOM 单耗、损耗和单价刷新报价草稿。
 * 单次选择明确的原行，既有报价保持原行键和未选行，不推断物料名称、汇率、整单用量或跨单位换算。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class QuoteProductionService {
    private static final String INVALID = "所选用料已变化或不适用，请重新核对生产单、物料及报价行";
    private final SampleService samples;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final ProductionBomDao boms;
    private final OrderLineDao orderLines;
    private final MaterialItemDao materials;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;
    private final DictDataDao dictionaries;

    /** 仅报价现有列可表达的物料与规格共同参与匹配，其他维度需由操作人按源行明确选择。 */
    record Key(Long id, String spec) {}
    /** 生产配码和当前款色、尺码编码表。 */
    record Variants(List<OrderLineEntity> lines, Map<String, Set<String>> colors, Map<String, Set<String>> sizes) {}
    /** 原报价和用料核对结果，仅服务内部持有未裁剪的原行。 */
    private record Match(List<SampleLine> original, QuoteProductionVO preview) {}

    /**
     * 核对草稿与来源版本 -> 读取授权生产用料 -> 仅展示可核验的变更。
     * @param id 报价标识
     * @param query 报价版本，另选生产单时须同时传主键和版本
     * @return 生产来源与可核对的用料，不返回无权原始档案
     */
    @Transactional(readOnly = true)
    public QuoteProductionVO preview(Long id, SampleQuoteDTO.ProductionQuery query) {
        // 未绑定时先返回未选择状态，由操作人单独选单。
        check((query.getProductionOrderId() == null) == (query.getProductionOrderVersion() == null),
                "请选择生产单并同时提供版本");
        return compare(id, query.getVersion(), query.getProductionOrderId(), query.getProductionOrderVersion(), null).preview;
    }

    /**
     * 锁定报价 -> 锁定生产单并重新核价 -> 确认全部行后一次保存。
     * @param request 原单、来源、行主键、版本和覆盖确认
     * @return 更新的报价主键，任一授权或资料不满足时回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String refresh(SampleQuoteDTO.ProductionRefresh request) {
        // 开放应用必须同时具备本项预览与各来源的只读授权。
        RequestUtil.requireOpenRoute("GET /openapi/sample/quote/{id}/production-materials");
        check(request.productionOrderId() != null && request.productionOrderVersion() != null
                && request.rows() != null && !request.rows().isEmpty() && request.rows().size() <= 500, INVALID);
        var selected = request.rows().stream().map(SampleQuoteDTO.ProductionRow::bomId).collect(Collectors.toSet());
        check(!selected.contains(null) && selected.size() == request.rows().size(), "不能重复选择同一生产用料");
        var match = compare(request.id(), request.version(), request.productionOrderId(),
                request.productionOrderVersion(), selected);
        var input = updates(request, match.original, match.preview.rows());
        var result = samples.saveProductionQuote(input);
        // 日志只记业务定位和计数，行明细、工料价格、客户名称不写入。
        log.info("报价单 - 按生产单刷新用料, 报价标识: {}, 生产单标识: {}, 来源版本: {}, 选择行数: {}",
                request.id(), request.productionOrderId(), request.productionOrderVersion(), selected.size());
        return result;
    }

    /** 逐一检查显示和写入列，禁止通过比对结果推断受限物料、单价或生产范围。 */
    private void permissions() {
        require(granted("sample:quote:query") && granted("sample:quote:update") && granted("sample:quote:refreshProduction")
                && granted("order:productionorder:query") && granted("order:productionorder:transfer") && granted("product:item:query"));
        require(List.of("status", "styleId", "customerId", "color", "size", "lines", "materialId", "spec",
                "quantity", "lossRate", "price", "lineAmount", "amount").stream().allMatch(k -> samples.authorized(quote, k)));
        require(List.of("lines", "quantity", "lossRate", "price").stream().allMatch(k -> fields.canEdit(quote.resource, k)));
        require(fields.canView("productionOrder", "productionBom") && fields.canView("productItem", "colors")
                && fields.canView("productItem", "sizes"));
        require(List.of("itemId", "po", "color", "sizeName", "quantity").stream()
                .allMatch(k -> fields.canView("productionOrderLine", k)));
        require(List.of("itemId", "childItemId", "materialId", "materialCode", "materialName", "accessoryFlag",
                "sourceVersion", "usageName", "specName", "colorNumber", "styleColor", "styleSize", "po",
                "unitName", "quantity", "lossRate", "price").stream().allMatch(k -> fields.canView("productionOrderBom", k)));
    }

    /** 只使用服务器复核后的原行。写入时仅取选中行，同一来源和行版本仍须一一对应。 */
    private Match compare(Long id, Integer version, Long source, Integer sourceVersion, Set<Long> selected) {
        permissions();
        boolean write = selected != null;
        var doc = samples.productionQuote(id, version, write);
        boolean bound = doc.productionOrderId != null;
        if (!bound && source == null) {
            check(!write, INVALID);
            return new Match(List.of(), new QuoteProductionVO(version, false, null, null, null, List.of()));
        }
        var order = samples.quoteProductionOrder(doc, source == null ? doc.productionOrderId : source, sourceVersion);
        var prior = samples.productionQuoteLines(doc);
        var where = Wrappers.lambdaQuery(ProductionBomEntity.class)
                .eq(ProductionBomEntity::getOrderId, order.getId()).eq(ProductionBomEntity::getItemId, doc.styleId)
                .isNull(ProductionBomEntity::getChildItemId).orderByAsc(ProductionBomEntity::getPositionNo, ProductionBomEntity::getId);
        if (write) where.in(ProductionBomEntity::getId, selected);
        var lines = boms.selectList(where);
        if (write) check(lines.size() == selected.size(), INVALID);
        var ids = lines.stream().map(ProductionBomEntity::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (write) samples.lockQuoteMaterials(doc, prior, ids);
        var variants = variants(order.getId(), doc.styleId);
        var valid = visibleMaterials(ids);
        var units = units(valid.values(), write);
        // 新增也只接受本次已核准的物料和规格，绝不写入生产单自定义列。
        var grouped = prior.stream().collect(Collectors.groupingBy(row -> new Key(row.materialId, row.spec)));
        var rows = new ArrayList<QuoteProductionVO.Row>();
        for (var line : lines) {
            var material = valid.get(line.getMaterialId());
            if (!compatible(line, material, units) || !applies(doc, line, variants)) continue;
            var matches = grouped.getOrDefault(new Key(line.getMaterialId(), line.getSpecName()), List.of());
            if (matches.isEmpty() && (!fields.canEdit(quote.resource, "materialId")
                    || line.getSpecName() != null && !fields.canEdit(quote.resource, "spec"))) continue;
            rows.add(compareLine(line, material, matches));
        }
        if (write) check(rows.size() == selected.size(), INVALID);
        return new Match(prior, new QuoteProductionVO(version, bound, order.getId().toString(),
                order.getVersion(), order.getOrderNo(), rows));
    }

    /** 原款配码维度按款号原键和启用编码建立索引，复用生产来源的同名消歧规则。 */
    private Variants variants(Long orderId, Long styleId) {
        var order = orderLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getPo, OrderLineEntity::getColor,
                        OrderLineEntity::getSizeName, OrderLineEntity::getQuantity)
                .eq(OrderLineEntity::getOrderId, orderId).eq(OrderLineEntity::getItemId, styleId));
        var colorNames = new HashMap<Long, Map<String, Set<String>>>();
        var sizeNames = new HashMap<Long, Map<String, Set<String>>>();
        for (var c : colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                .eq(ProductItemColorEntity::getItemId, styleId).eq(ProductItemColorEntity::getDisabledFlag, false))) {
            ProductionSourceBinding.indexVariant(colorNames, styleId, c.getCode(), c.getName());
        }
        for (var s : sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                .eq(ProductItemSizeEntity::getItemId, styleId).eq(ProductItemSizeEntity::getDisabledFlag, false))) {
            ProductionSourceBinding.indexVariant(sizeNames, styleId, s.getCode(), s.getName());
        }
        return new Variants(order, colorNames.getOrDefault(styleId, Map.of()), sizeNames.getOrDefault(styleId, Map.of()));
    }

    /** 限色、限码用料仅供已明确同色码的报价。PO 必须有同一条生产配码行同时匹配。 */
    static boolean applies(SampleDocument doc, ProductionBomEntity line, Variants variants) {
        if (line.getChildItemId() != null || !Objects.equals(doc.styleId, line.getItemId())
                || !matches(line.getStyleColor(), doc.color, variants.colors)
                || !matches(line.getStyleSize(), doc.size, variants.sizes)) return false;
        return variants.lines.stream().anyMatch(row -> row.getQuantity() != null && row.getQuantity().signum() > 0
                && (line.getPo() == null || line.getPo().isBlank() || line.getPo().equals(row.getPo()))
                && matches(doc.color, row.getColor(), variants.colors)
                && matches(doc.size, row.getSizeName(), variants.sizes));
    }

    /** 旧档只有名称、已停用或名称对应多个编码时，拒绝自动匹配。 */
    private static boolean matches(String expected, String actual, Map<String, Set<String>> variants) {
        if (expected == null || expected.isBlank()) return true;
        if (actual == null || actual.isBlank()) return false;
        var keys = variants.get(expected);
        return keys != null && keys.size() == 1 && keys.equals(variants.get(actual));
    }

    /** 分别核对面料、辅料授权和部门范围，仅装载本次用料实际引用的有效档案。 */
    private Map<Long, MaterialItemEntity> visibleMaterials(Set<Long> ids) {
        var result = new HashMap<Long, MaterialItemEntity>();
        if (ids.isEmpty()) return result;
        for (var type : MaterialArchive.values()) {
            if (!granted(type.permission + "query") || !List.of("code", "name", "purchasePrice", "processUnitId", "purchaseUnitId")
                    .stream().allMatch(k -> fields.canView(type.resource, k))) continue;
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getVersion, MaterialItemEntity::getCode,
                            MaterialItemEntity::getName, MaterialItemEntity::getAccessoryFlag, MaterialItemEntity::getPurchaseUnitId,
                            MaterialItemEntity::getProcessUnitId, MaterialItemEntity::getDisabledFlag)
                    .eq(MaterialItemEntity::getAccessoryFlag, type.accessory()).eq(MaterialItemEntity::getDisabledFlag, false)
                    .in(MaterialItemEntity::getId, ids);
            var rows = materials.selectList(scopes.query(query, type.scope, MaterialItemEntity::getDepartmentId));
            if (!rows.isEmpty()) RequestUtil.requireOpenRoute(type.accessory()
                    ? "GET /openapi/material/accessory/{id}" : "GET /openapi/material/item/{id}");
            for (var row : rows) result.put(row.getId(), row);
        }
        return result;
    }

    /** 生产快照只保留工艺单位文字，必须与当前原档的有效同一单位一致，不由标签反推单位主键。 */
    private Map<Long, String> units(Collection<MaterialItemEntity> values, boolean write) {
        var ids = values.stream().map(MaterialItemEntity::getProcessUnitId).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        var result = new HashMap<Long, String>();
        if (ids.isEmpty()) return result;
        if (write) {
            for (var id : ids) result.put(id, dictionaries.lockActiveLabel("product_unit", id));
        } else {
            for (var row : dictionaries.getAll()) {
                if (ids.contains(row.getId()) && "product_unit".equals(row.getDictCode())
                        && Boolean.FALSE.equals(row.getDisabledFlag()) && Boolean.FALSE.equals(row.getDictDisabledFlag())) {
                    result.put(row.getId(), row.getDataLabel());
                }
            }
        }
        return result;
    }

    /** 档案必须同类、同一版本、可用且可见。未确认的来源行不以当前采购价或零价补缺。 */
    private boolean compatible(ProductionBomEntity line, MaterialItemEntity material, Map<Long, String> units) {
        if (!validSnapshot(line, material, units)) return false;
        var resource = MaterialArchive.of(line.getAccessoryFlag()).resource;
        return (line.getSpecName() == null || fields.canView(resource, "specifications"))
                && (line.getColorNumber() == null || fields.canView(resource, "colors"));
    }

    /** 快照版本和单价共同属于选中的原行。禁止在单位变更、原行缺失时做单位推断或拼接价格。 */
    static boolean validSnapshot(ProductionBomEntity line, MaterialItemEntity material, Map<Long, String> units) {
        return material != null && Boolean.FALSE.equals(material.getDisabledFlag())
                && line.getId() != null && line.getVersion() != null && line.getSourceVersion() != null
                && line.getSourceVersion().equals(material.getVersion()) && line.getMaterialId() != null
                && line.getMaterialId().equals(material.getId()) && line.getAccessoryFlag() != null
                && line.getAccessoryFlag().equals(material.getAccessoryFlag())
                && material.getProcessUnitId() != null && material.getProcessUnitId().equals(material.getPurchaseUnitId())
                && line.getUnitName() != null && !line.getUnitName().isBlank()
                && line.getUnitName().equals(units.get(material.getProcessUnitId()))
                && line.getQuantity() != null && line.getQuantity().signum() > 0 && line.getPrice() != null
                && line.getPrice().signum() >= 0 && (line.getLossRate() == null || line.getLossRate().signum() >= 0
                && line.getLossRate().compareTo(BigDecimal.valueOf(100)) <= 0)
                && (line.getSpecName() == null || !line.getSpecName().isBlank() && line.getSpecName().length() <= 120
                && line.getSpecName().equals(line.getSpecName().strip()));
    }

    /** 报价的材料与规格必须恰好一致。只标明差异，不将同名物料或近似规格互相改挂。 */
    static QuoteProductionVO.Row compareLine(ProductionBomEntity line, MaterialItemEntity material, List<SampleLine> matches) {
        var old = matches.size() == 1 ? matches.getFirst() : null;
        boolean same = old != null && Objects.equals(decimal(old.quantity), decimal(line.getQuantity()))
                && Objects.equals(decimal(old.lossRate), decimal(line.getLossRate()))
                && Objects.equals(decimal(old.price), decimal(line.getPrice()));
        String action = matches.isEmpty() ? "ADD" : old == null ? "CONFLICT" : same ? "SAME" : "UPDATE";
        return new QuoteProductionVO.Row(line.getId().toString(), line.getVersion(), old == null ? null : old.id.toString(),
                old == null ? null : old.version, action, material.getId().toString(), material.getCode() + " · " + material.getName(),
                line.getAccessoryFlag(), line.getSpecName(),
                line.getUnitName(), line.getUsageName(), line.getColorNumber(), line.getPo(), decimal(line.getQuantity()),
                decimal(line.getLossRate()), decimal(line.getPrice()));
    }

    /** 以普通十进制文本比较，空损耗与明确的零损耗不互换。 */
    private static String decimal(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    /** 按原报价顺序保留所有行键，仅写用户所选差异，新增缺项按确认顺序追加到末尾。 */
    static SampleUpdateDTO updates(SampleQuoteDTO.ProductionRefresh request, List<SampleLine> original,
                                   List<QuoteProductionVO.Row> rows) {
        var byBom = rows.stream().collect(Collectors.toMap(QuoteProductionVO.Row::bomId, r -> r));
        var existing = new LinkedHashMap<Long, SampleUpdateDTO.Item>();
        for (var row : original) {
            var keep = new SampleUpdateDTO.Item();
            keep.setId(row.id);
            existing.put(row.id, keep);
        }
        var additions = new ArrayList<SampleUpdateDTO.Item>();
        var touched = new HashSet<Key>();
        for (var choice : request.rows()) {
            // 服务端比对结果只来自已锁定的生产单及报价，调用人不能替换金额或改挂其他行。
            var row = byBom.remove(choice.bomId().toString());
            check(row != null && row.bomVersion().equals(choice.bomVersion()), INVALID);
            var key = new Key(Long.valueOf(row.materialId()), row.spec());
            check(touched.add(key), "同一物料与规格仅可选一行，请核对使用部位、色号和 PO");
            SampleUpdateDTO.Item line;
            if ("ADD".equals(row.action())) {
                check(choice.lineId() == null && choice.lineVersion() == null && Boolean.FALSE.equals(choice.replace()), "新增缺项不能覆盖原报价行");
                line = new SampleUpdateDTO.Item();
                line.put("materialId", row.materialId());
                if (row.spec() != null) line.put("spec", row.spec());
                additions.add(line);
            } else {
                check("UPDATE".equals(row.action()) && Boolean.TRUE.equals(choice.replace()) && choice.lineId() != null
                        && choice.lineVersion() != null && choice.lineVersion().equals(row.lineVersion())
                        && choice.lineId().toString().equals(row.lineId()) && existing.containsKey(choice.lineId()),
                        "请核对唯一匹配的报价行并明确确认覆盖");
                line = existing.get(choice.lineId());
            }
            line.put("quantity", row.quantity());
            line.put("lossRate", row.lossRate());
            line.put("price", row.price());
        }
        check(byBom.isEmpty() && !touched.isEmpty() && existing.size() == original.size(), INVALID);
        var values = new ArrayList<>(existing.values());
        values.addAll(additions);
        check(values.size() <= 500, "报价用料最多 500 行，请减少新增项");
        var result = new SampleUpdateDTO();
        result.setId(request.id());
        result.setVersion(request.version());
        result.setLines(values);
        return result;
    }
}
