package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.MaterialPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.service.*;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import static java.math.BigDecimal.ZERO;

/** 由单据冻结的 BOM 实时展开订单用量。无库存时不推算库存或可承诺数量。 */
@Service
@RequiredArgsConstructor
public class MaterialPlanService {
    private final TradeOrderDao orders;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;
    private final ProductionBomDao bom;
    private final ProductionSourceBinding bindings;
    private final DemandLedger ledger;
    private final DataScopeOperations scopes;
    private final OrderReferences refs;
    private final FieldAccess fields;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;

    /** 分页及总数使用生产订单权限，子行与可用量读取同一个事务视图。 */
    @Transactional(readOnly = true)
    public PageResult<MaterialPlanVO> queryPage(MaterialPlanQueryDTO query) {
        check(query.getPageNum() > 0 && query.getPageSize() > 0 && query.getPageSize() <= 500,"分页范围无效");
        var keys = refs.productionSourceKeys(true);
        check(keys.contains("productionNo") && fields.canView("productionOrder","status")
                && fields.canView("materialPlan","orderNo"), "请取得生产订单查询、单号和状态查看权限");
        if (query.getAccessoryFlag() != null) check(fields.canView("materialPlanLine","accessoryFlag")
                && fields.canView("productionOrderBom","accessoryFlag"),"缺少面辅类型查看权限");
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, "APPROVED","FINANCED")
                .eq(query.getOrderId() != null,TradeOrderEntity::getId,query.getOrderId())
                .like(StringUtils.isNotBlank(query.getKeyword()),TradeOrderEntity::getOrderNo,StringUtils.trim(query.getKeyword()));
        if (StringUtils.isNotBlank(query.getPo())) {
            check(keys.contains("po") && fields.canView("materialPlan","lines") && fields.canView("materialPlanLine","po"),"缺少 PO 查看权限");
            filter.exists("SELECT 1 FROM trade_order_line d WHERE d.order_id=trade_order.id AND d.deleted=0 AND LOCATE({0},d.po)>0",
                    query.getPo().strip());
        }
        if (StringUtils.isNotBlank(query.getExtensionFilter())) pageFields.restrict(filter, "productionOrder", query.getExtensionFilter());
        var columns = new HashMap<String,SFunction<TradeOrderEntity,?>>();
        columns.put("orderNo",TradeOrderEntity::getOrderNo);
        if (fields.canView("productionOrder","deliveryDate")) columns.put("deliveryDate",TradeOrderEntity::getDeliveryDate);
        PageUtil.applyHeaders(query,filter,columns).orderByDesc(TradeOrderEntity::getId);
        query.setSortItemList(null);
        Page<TradeOrderEntity> page = orders.selectPage(PageUtil.convert2PageQuery(query),
                scopes.query(filter, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId));
        var output = new LinkedHashMap<Long,MaterialPlanVO>();
        for (var record : page.getRecords()) {
            var header = new MaterialPlanVO();
            header.setId(record.getId());
            header.setVersion(record.getVersion());
            header.setOrderNo(record.getOrderNo());
            if (columns.containsKey("deliveryDate")) header.setDeliveryDate(record.getDeliveryDate());
            header.setLines(new ArrayList<>());
            output.put(header.getId(),header);
        }
        if (!Boolean.TRUE.equals(query.getHeadersOnly()) && !output.isEmpty() && fields.canView("materialPlan","lines") && fields.canView("materialPlanLine","itemId")
                && keys.containsAll(List.of("productionBom","sourceStyle","bom.itemId","bom.materialId","bom.po",
                        "bom.styleColor","bom.styleSize"))) expand(output,keys,query,null,false);
        return PageUtil.convert2PageResult(page,new ArrayList<>(output.values()));
    }

    /**
     * 物料反查计划：按生产单原范围缩小候选 -> 每批展开 PO、款色和尺码 -> 返回真实存在需求行的单号主键。
     * @param archive 由面料或辅料档案入口固定的物料类型
     * @param materialId 原档案主键，按精确关联查找
     * @return 已通过明细及字段权限的生产单主键，仅用于后续计划单头分页
     */
    public Set<Long> usageOrderIds(MaterialArchive archive, Long materialId) {
        // 与计划页明细展开保持一致，不能从单头数量反推出隐藏用料。
        var keys = refs.productionSourceKeys(true);
        if (materialId == null || !fields.canView("materialPlan","lines") || !fields.canView("materialPlanLine","itemId")
                || !fields.canView("materialPlanLine","accessoryFlag") || !fields.canView("productionOrderBom","accessoryFlag")
                || !keys.containsAll(List.of("productionNo","productionBom","sourceStyle","bom.itemId",
                        "bom.materialId","bom.po","bom.styleColor","bom.styleSize"))) return Set.of();
        // 在收集主键前先按生产单范围过滤，不在未授权单据中扫描详情。
        var filter = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).in(TradeOrderEntity::getStatus,"APPROVED","FINANCED")
                .exists("SELECT 1 FROM trade_order_bom b WHERE b.order_id=trade_order.id AND b.deleted=0"
                        + " AND b.material_id={0} AND b.accessory_flag={1}", materialId, archive.accessory());
        // 与计划页共享该原始范围，不能因人员关联额外扩大可见计划。
        var candidates = orders.selectList(scopes.query(filter, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId));
        // 仅提供筛选与精确比对所需的来源类别，不预取成本、金额和库存。
        var query = new MaterialPlanQueryDTO();
        query.setAccessoryFlag(archive.accessory());
        // 每批最多一百张单，避免逐单查询以及一次性读取全部款色、款码。
        var matching = new HashSet<Long>();
        for (int offset = 0; offset < candidates.size(); offset += 100) {
            // 保留原单头的主键，所有可见性及 PO 匹配由原计划展开逻辑判断。
            var headers = new HashMap<Long,MaterialPlanVO>();
            for (var candidate : candidates.subList(offset, Math.min(offset + 100, candidates.size()))) {
                var header = new MaterialPlanVO();
                header.setId(candidate.getId());
                headers.put(header.getId(),header);
            }
            // 先按实际命中去重，再让调用方统一计数及分页。
            matching.addAll(expand(headers,keys,query,materialId,false));
        }
        return matching;
    }

    /**
     * 供订单跟踪使用。复核计划和款色码来源字段 -> 按生产单原范围查询 -> 仅返回全部用料可见的单据。
     * @param ids 已在进度报表获得查看权的生产订单主键
     * @return 单据不存在或无完整权限时不返回该键，无适用用料时保留空明细
     */
    public Map<Long, MaterialPlanVO> completeDemand(Set<Long> ids) {
        // 隐藏任一适用条件可能导致少算 BOM 行，不能据此宣布齐料。
        var keys = refs.productionSourceKeys(true);
        if (ids.isEmpty() || !fields.canView("materialPlan", "orderNo") || !fields.canView("materialPlan", "lines")
                || !fields.canView("materialPlanLine", "itemId") || !fields.canView("materialPlanLine", "plannedQty")
                || !fields.canView("productionOrder", "status") || !keys.containsAll(List.of("productionNo",
                "productionBom", "sourceStyle", "bom.itemId", "bom.materialId", "bom.po", "bom.styleColor",
                "bom.styleSize", "po", "orderQty", "bom.quantity", "bom.lossRate", "styleColors", "styleSizes",
                "orderColor", "orderColorCode", "orderSize"))) return Map.of();
        // 结案只读追溯，仍不允许在计划页转单或继续占用。
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .in(TradeOrderEntity::getId, ids).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED", "CLOSED");
        // 按原计划范围批量筛选，不能凭报表权限扩大计划可见范围。
        var headers = new HashMap<Long, MaterialPlanVO>();
        for (var candidate : orders.selectList(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))) {
            // 空清单表示来源有效但无用料。
            var header = new MaterialPlanVO();
            header.setId(candidate.getId());
            header.setLines(new ArrayList<>());
            headers.put(header.getId(), header);
        }
        // 只计算毛需求，不读申购、采购、在途等尚未满足生产的预占量。
        if (!headers.isEmpty()) expand(headers, keys, new MaterialPlanQueryDTO(), null, true);
        return headers;
    }

    /** 取有权来源 -> 校验订单明细适用范围 -> 反查时只记命中的单头，齐料时整单排除缺权档案。 */
    private Set<Long> expand(Map<Long,MaterialPlanVO> headers, Set<String> keys, MaterialPlanQueryDTO query,
                            Long materialId, boolean completeOnly) {
        // 档案反查仅需标记已命中单头的主键。
        var matched = new HashSet<Long>();
        var ids = headers.keySet();
        var materials = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .in(ProductionBomEntity::getOrderId,ids)
                .eq(materialId!=null,ProductionBomEntity::getMaterialId,materialId)
                .eq(query.getAccessoryFlag()!=null,ProductionBomEntity::getAccessoryFlag,query.getAccessoryFlag())
                .orderByAsc(ProductionBomEntity::getPositionNo,ProductionBomEntity::getId));
        if (materials.isEmpty()) return matched;
        var styles = refs.sourceStyles(materials.stream().map(ProductionBomEntity::getItemId).collect(Collectors.toSet()),false).keySet();
        if (styles.isEmpty() && !completeOnly) return matched;
        var visible = new HashSet<Long>();
        for (var kind : List.of(FABRIC_PURCHASE,ACCESSORY_PURCHASE)) {
            var selected = materials.stream().filter(v -> Objects.equals(v.getAccessoryFlag(),kind.accessory()))
                    .map(ProductionBomEntity::getMaterialId).collect(Collectors.toSet());
            visible.addAll(refs.items(selected,false,kind).keySet());
        }
        if (completeOnly) {
            // 整单屏蔽，不能把无法查看的款号或物料当成无需领料。
            for (var m : materials) {
                if (!styles.contains(m.getItemId()) || !visible.contains(m.getMaterialId())) headers.remove(m.getOrderId());
            }
            if (headers.isEmpty() || styles.isEmpty()) return matched;
        }
        var variants = new HashMap<Long, Map<String,Set<String>>>();
        var dimensions = new HashMap<Long, Map<String,Set<String>>>();
        if (keys.contains("styleColors"))
            for (var c : colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class).in(ProductItemColorEntity::getItemId,styles)))
                ProductionSourceBinding.indexVariant(variants,c.getItemId(),c.getCode(),c.getName());
        if (keys.contains("styleSizes"))
            for (var s : sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class).in(ProductItemSizeEntity::getItemId,styles)))
                ProductionSourceBinding.indexVariant(dimensions,s.getItemId(),s.getCode(),s.getName());
        // 查计划关联时不读取占用量，只有明细展示需要计算。
        var balances = materialId == null && !completeOnly ? ledger.balances(ids,null,false) : null;
        var lines = bindings.productionLines(ids,false);
        var grouped = lines.values().stream().sorted(Comparator.comparing(OrderLineEntity::getId))
                .collect(Collectors.groupingBy(OrderLineEntity::getOrderId));
        int count = 0;
        for (var material : materials) {
            // 一张生产单的多个用量、配色、尺码只计一张计划。
            if (matched.contains(material.getOrderId())) continue;
            var style = material.getItemId();
            if (!styles.contains(style) || !visible.contains(material.getMaterialId())) continue;
            var header = headers.get(material.getOrderId());
            // 同单其余用料也不能进入不完整的计划。
            if (completeOnly && header == null) continue;
            for (var detail : grouped.getOrDefault(header.getId(),List.of())) {
                if (!Objects.equals(style,detail.getItemId())) continue;
                if (StringUtils.isNotBlank(query.getPo()) && !StringUtils.contains(detail.getPo(),query.getPo().strip())) continue;
                if (StringUtils.isNotBlank(material.getPo()) && (!keys.contains("po") || !material.getPo().equals(detail.getPo()))) continue;
                var source = new OrderLineEntity();
                source.setSourceLineIds(List.of(detail.getId().toString()));
                if (!ProductionSourceBinding.applies(source,lines,keys,material.getStyleColor(),material.getStyleSize(),
                        variants.get(style),dimensions.get(style))) continue;
                if (materialId != null) {
                    matched.add(header.getId());
                    break;
                }
                // 进度报表由系统分批整单读取，不能让同批其他订单占用当前订单的展开额度。
                if (completeOnly) check(header.getLines().size() < 20000, "单张生产订单需求超过两万行，请核对该单用料");
                else check(++count <= 20000,"需求超过两万行，请按单号、类型或 PO 缩小范围");
                header.getLines().add(project(header,detail,material,keys,balances));
            }
        }
        return matched;
    }

    private MaterialPlanLineVO project(MaterialPlanVO header, OrderLineEntity d, ProductionBomEntity m, Set<String> keys,
                                       DemandLedger.Balances balances) {
        var line = new MaterialPlanLineVO();
        var archive = MaterialArchive.of(m.getAccessoryFlag()).resource;
        line.setSourceOrderId(header.getId());
        line.setSourceOrderNo(header.getOrderNo());
        line.setSourceOrderVersion(header.getVersion());
        line.setSourceBomId(m.getId());
        line.setSourceLineIds(List.of(d.getId().toString()));
        if (keys.contains("styleCode")) line.setStyleCode(d.getItemCode());
        if (keys.contains("po")) line.setPo(d.getPo());
        if (keys.contains("orderColor")) line.setOrderColor(d.getColor());
        if (keys.contains("orderColorCode")) line.setOrderColorCode(d.getColorCode());
        if (keys.contains("orderSize")) line.setOrderSize(d.getSizeName());
        if (keys.contains("orderQty")) line.setOrderQty(d.getQuantity());
        line.setItemId(m.getMaterialId());
        if (fields.canView("productionOrderBom","materialCode")) line.setItemCode(m.getMaterialCode());
        if (fields.canView("productionOrderBom","materialName")) line.setItemName(m.getMaterialName());
        if (fields.canView("productionOrderBom","accessoryFlag")) line.setAccessoryFlag(m.getAccessoryFlag());
        if (keys.contains("bom.specName") && fields.canView(archive,"specifications")) line.setSpec(m.getSpecName());
        if (keys.contains("bom.colorNumber") && fields.canView(archive,"colors")) {
            String name = StringUtils.defaultString(m.getColorNumber()).replaceFirst("[(（][^()（）]+[)）]$", "").strip();
            if (!name.equals(m.getColorNumber())) line.setColor(name);
            line.setColorCode(StringUtils.defaultString(m.getColorNumber()).replaceFirst("^.*[(（]([^()（）]+)[)）]$", "$1"));
        }
        if (keys.contains("bom.unitName") && fields.canView(archive,"processUnitId")) line.setUnitName(m.getUnitName());
        if (keys.contains("bom.usageName")) line.setUsageName(m.getUsageName());
        if (keys.contains("bom.lossRate")) line.setLossRate(m.getLossRate());
        if (keys.contains("bom.quantity")) line.setSingleQty(m.getQuantity());
        if (keys.containsAll(List.of("orderQty","bom.quantity","bom.lossRate"))) {
            var gross = OrderRules.plannedQuantity(d.getQuantity(),m.getQuantity(),m.getLossRate());
            var key = new DemandLedger.Key(m.getId(),d.getId().toString());
            line.setPlannedQty(gross);
            // 进度只读取实际满足量，不将抵扣、采购草稿当成到料。
            if (balances == null) return line;
            line.setPendingQty(balances.pending.getOrDefault(key,ZERO));
            line.setPurchasedQty(balances.purchased.getOrDefault(key,ZERO));
            line.setOffsetQty(balances.offsets.getOrDefault(key,ZERO));
                line.setIssuedQty(balances.issued.getOrDefault(key,ZERO));
                line.setRemainingQty(gross.subtract(balances.occupied(key)).max(ZERO));
        }
        return line;
    }
}
