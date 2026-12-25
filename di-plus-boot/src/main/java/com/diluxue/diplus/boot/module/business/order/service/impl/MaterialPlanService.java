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
                        "bom.styleColor","bom.styleSize"))) expand(output,keys,query);
        return PageUtil.convert2PageResult(page,new ArrayList<>(output.values()));
    }

    private void expand(Map<Long,MaterialPlanVO> headers, Set<String> keys, MaterialPlanQueryDTO query) {
        var ids = headers.keySet();
        var materials = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .in(ProductionBomEntity::getOrderId,ids)
                .eq(query.getAccessoryFlag()!=null,ProductionBomEntity::getAccessoryFlag,query.getAccessoryFlag())
                .orderByAsc(ProductionBomEntity::getPositionNo,ProductionBomEntity::getId));
        if (materials.isEmpty()) return;
        var styles = refs.sourceStyles(materials.stream().map(ProductionBomEntity::getItemId).collect(Collectors.toSet()),false).keySet();
        if (styles.isEmpty()) return;
        var visible = new HashSet<Long>();
        for (var kind : List.of(FABRIC_PURCHASE,ACCESSORY_PURCHASE)) {
            var selected = materials.stream().filter(v -> Objects.equals(v.getAccessoryFlag(),kind.accessory()))
                    .map(ProductionBomEntity::getMaterialId).collect(Collectors.toSet());
            visible.addAll(refs.items(selected,false,kind).keySet());
        }
        var variants = new HashMap<Long, Map<String,Set<String>>>();
        var dimensions = new HashMap<Long, Map<String,Set<String>>>();
        if (keys.contains("styleColors"))
            for (var c : colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class).in(ProductItemColorEntity::getItemId,styles)))
                ProductionSourceBinding.indexVariant(variants,c.getItemId(),c.getCode(),c.getName());
        if (keys.contains("styleSizes"))
            for (var s : sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class).in(ProductItemSizeEntity::getItemId,styles)))
                ProductionSourceBinding.indexVariant(dimensions,s.getItemId(),s.getCode(),s.getName());
        var balances = ledger.balances(ids,null,false);
        var lines = bindings.productionLines(ids,false);
        var grouped = lines.values().stream().sorted(Comparator.comparing(OrderLineEntity::getId))
                .collect(Collectors.groupingBy(OrderLineEntity::getOrderId));
        int count = 0;
        for (var material : materials) {
            var style = material.getItemId();
            if (!styles.contains(style) || !visible.contains(material.getMaterialId())) continue;
            var header = headers.get(material.getOrderId());
            for (var detail : grouped.getOrDefault(header.getId(),List.of())) {
                if (!Objects.equals(style,detail.getItemId())) continue;
                if (StringUtils.isNotBlank(query.getPo()) && !StringUtils.contains(detail.getPo(),query.getPo().strip())) continue;
                if (StringUtils.isNotBlank(material.getPo()) && (!keys.contains("po") || !material.getPo().equals(detail.getPo()))) continue;
                var source = new OrderLineEntity();
                source.setSourceLineIds(List.of(detail.getId().toString()));
                if (!ProductionSourceBinding.applies(source,lines,keys,material.getStyleColor(),material.getStyleSize(),
                        variants.get(style),dimensions.get(style))) continue;
                check(++count <= 20000,"需求超过两万行，请按单号、类型或 PO 缩小范围");
                header.getLines().add(project(header,detail,material,keys,balances));
            }
        }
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
            line.setPendingQty(balances.pending.getOrDefault(key,ZERO));
            line.setPurchasedQty(balances.purchased.getOrDefault(key,ZERO));
            line.setOffsetQty(balances.offsets.getOrDefault(key,ZERO));
                line.setIssuedQty(balances.issued.getOrDefault(key,ZERO));
                line.setRemainingQty(gross.subtract(balances.occupied(key)).max(ZERO));
        }
        return line;
    }
}
