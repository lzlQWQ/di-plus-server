package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.ProcessingService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseMaterialPolicies;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.TradeOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.service.*;
import java.util.stream.Collectors;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.*;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.apache.commons.lang3.StringUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import org.springframework.beans.factory.ObjectProvider;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 按单头范围、单据类型及版本统一约束主从写入与状态流转。 */
@Service
@RequiredArgsConstructor
public class TradeOrderServiceImpl implements TradeOrderService {
    @Resource
    private com.diluxue.diplus.boot.module.business.mps.service.MpsService mpsService;
    @Resource
    private MaterialPlanService materialPlans;
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;
    /** 在采购金额计算前和生产用料落库前统一匹配。 */
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.business.material.pricing.service.PricingMatch pricingMatch;

    /** 预警转单关联只在面辅料采购入口使用。 */
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.business.stock.service.StockWarningPurchaseService warningPurchases;
    @Resource
    private ProcessingService processing;
    /** 采购审核按真实关联的生产单和收货仓核对结案。 */
    @Resource
    private WarehouseMaterialPolicies warehouseMaterialPolicies;
    @Resource
    private PurchaseAutomation purchases;
    @Resource
    private PurchaseReview purchaseReview;

    private final DemandLedger demand;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final PurchaseSettlement settlement;
    /** 仅在实际采购入口触发分期和预付款，保持与采购事务一致。 */
    @Resource
    private PurchasePaymentAutomation paymentAutomation;
    private final ProductionSnapshots snapshots;
    private final ProductionSourceBinding bindings;
    private final ProductionAdjustmentHistory adjustments;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final OrderReferences refs;
    private final UserService users;
    private final FileService files;
    private final UserDao userDao;
    private final ObjectProvider<TradeOrderService> self;

    private LambdaQueryWrapper<TradeOrderEntity> scope(TradeOrderQueryDTO query) {
        if (query.getPartyId() != null) refs.requireParty(query.getPartyId());
        var itemIds = StringUtils.isBlank(query.getItemKeyword()) ? List.<Long>of()
                : refs.matchingItems(query.getItemKeyword().strip());
        var sourceScope = current() != PRODUCTION_ORDER && StringUtils.isNotBlank(query.getPo())
                && refs.productionSourceKeys().contains("po") ? resolver.resolve(PRODUCTION_ORDER.scope) : null;
        // 先校验动态字段可见性、可筛选性与值类型，再与单头范围共同参与计数、分页和导出。
        var wrapper = query.toWrapper(itemIds, sourceScope).eq(TradeOrderEntity::getKind, current().name());
        if (StringUtils.isNotBlank(query.getExtensionFilter())) {
            for (var filter : pageFields.filters(current().resource, query.getExtensionFilter())) {
                applyExtensionFilter(wrapper, current().resource, filter);
            }
        }
        // 审批队列采用原单审核动作的可写范围，不能把关联只读记录计入待办。
        if (Boolean.TRUE.equals(query.getApprovalOnly())) {
            check(current() == PRODUCTION_ORDER && DemandLedger.allowed("order:productionorder:approve")
                    && fields.canView("fabricPurchase", "status"), "请检查生产订单审核和状态权限");
            wrapper.eq(TradeOrderEntity::getStatus, "DRAFT");
            return scopes.query(wrapper, current().scope, TradeOrderEntity::getDepartmentId);
        }
        return scopes.read(wrapper, current().scope, TradeOrderEntity::getDepartmentId);
    }

    /**
     * 将单个已授权条件追加到单头查询。文本按字面包含，字典、规范化数值与日期走等值索引。
     * 同字段多项取并集，不同字段取交集。只生成参数占位符，用户输入一律绑定传值。
     * @param wrapper 当前类型的查询条件
     * @param resource 控制器绑定的业务资源
     * @param filter 已复核的非空条件
     */
    static void applyExtensionFilter(LambdaQueryWrapper<TradeOrderEntity> wrapper, String resource,
            com.diluxue.diplus.boot.module.system.design.PageDesignService.Filter filter) {
        if(filter.applyStaff(wrapper)) return;
        // 子查询仅返回主键，多选命中多项时也不放大行数或分页总数。
        String prefix = "trade_order.id IN (SELECT pv.record_id FROM support_page_value pv "
                + "WHERE pv.resource_code={0} AND pv.field_code={1} AND ";
        if (filter.partial()) {
            var args = new ArrayList<Object>(List.of(resource, filter.code(), filter.values().getFirst()));
            wrapper.apply(prefix + "LOCATE({2},pv.stored_value)>0" + filter.correlatedConditions(args) + ")", args.toArray());
            return;
        }
        // 前两个参数固定，字典可多选；每个选项独立绑定。
        List<Object> parameters = new ArrayList<>(List.of(resource, filter.code()));
        StringJoiner slots = new StringJoiner(",");
        for (String value : filter.values()) {
            slots.add("{" + parameters.size() + "}");
            parameters.add(value);
        }
        wrapper.apply(prefix + "pv.stored_value IN (" + slots + ")" + filter.correlatedConditions(parameters) + ")", parameters.toArray());
    }

    @Override
    public PageResult<TradeOrderVO> queryPage(TradeOrderQueryDTO query) {
        check(query.getPageNum() > 0 && query.getPageSize() > 0 && query.getPageSize() <= 500, "分页范围无效");
        query.setSortItemList(null);
        Page<TradeOrderEntity> page = orders.selectPage(PageUtil.convert2PageQuery(query), scope(query));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false, false));
    }

    private TradeOrderEntity read(Long id, Integer version) {
        return read(id,version,false);
    }

    private TradeOrderEntity read(Long id, Integer version, boolean display) {
        // 写入时在同一条 UPDATE 中复核原版本，竞争失败整批回滚。
        var w = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, current().name()).eq(TradeOrderEntity::getId, id);
        var row = orders.selectOne(display ? scopes.read(w,current().scope,TradeOrderEntity::getDepartmentId) : scopes.query(w, current().scope, TradeOrderEntity::getDepartmentId));
        check(row != null, "单据不存在或不可访问");
        check(version == null || version.equals(row.getVersion()), "单据已变更，请刷新");
        return row;
    }

    /** 单头写入由范围、类型与原版本共同约束，明细必须在成功更新单头后才能变更。 */
    private LambdaUpdateWrapper<TradeOrderEntity> writable(TradeOrderEntity row, String expectedStatus) {
        var condition = Wrappers.lambdaUpdate(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getId, row.getId())
                .eq(TradeOrderEntity::getStatus, expectedStatus)
                .eq(TradeOrderEntity::getKind, current().name());
        return scopes.update(condition, current().scope, TradeOrderEntity::getDepartmentId);
    }

    /** 修改人和时间由统一填充器取当次会话，不能沿用刚查询出的旧审计值。 */
    private int updateCurrent(TradeOrderEntity row, String expectedStatus) {
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        // 状态和版本同时匹配才允许更新，冲突时由调用方回滚关联事务。
        return orders.update(row, writable(row, expectedStatus));
    }

    private List<OrderLineEntity> details(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .eq(OrderLineEntity::getOrderId, id).orderByAsc(OrderLineEntity::getPositionNo));
    }

    @Override
    @Transactional(readOnly = true)
    public TradeOrderVO queryDetail(Long id) {
        var result = views(List.of(read(id,null,true)),true, true).getFirst();
        // 原采购范围及字段权限核对完成后，才提示草稿的不可变来源维度。
        if (current() != PRODUCTION_ORDER && !current().requisition() && warningPurchases.linked(id)) {
            result.setWarningLinked(true);
        }
        return result;
    }

    /** 本人关联的额外查看权不能用于转单。目标业务保存时仍走各自的来源、状态和额度校验。 */
    @Override
    @Transactional(readOnly = true)
    public TradeOrderVO transferPreview(Long id, Integer version, String target) {
        check(current() == PRODUCTION_ORDER && id != null && version != null && target != null, "生产订单或版本无效");
        String permission = switch (target) {
            case "quote", "order" -> "sample:" + target + ":";
            case "cooperation" -> "cooperation:process:";
            case "Schedule", "Outsource", "Extra" -> "supply:" + target.toLowerCase(Locale.ROOT) + ":";
            default -> "";
        };
        boolean sample = permission.startsWith("sample:");
        check(!permission.isEmpty() && DemandLedger.allowed("order:productionorder:query")
                && DemandLedger.allowed("order:productionorder:transfer") && DemandLedger.allowed(permission + "query")
                && DemandLedger.allowed(permission + "add") && (sample || DemandLedger.allowed(permission + "transfer")),
                "目标不存在或无转单权限");
        check(List.of("orderNo", "status", "lines", "adjustmentStatus").stream().allMatch(key -> fields.canView("productionOrder", key))
                && List.of("itemId", "itemName", "quantity", "po", "color", "sizeName").stream()
                .allMatch(key -> fields.canView("productionOrderLine", key)), "请检查生产订单及配码字段权限");
        var row = read(id, version);
        check(("APPROVED".equals(row.getStatus()) || "FINANCED".equals(row.getStatus()))
                && !"PENDING".equals(row.getAdjustmentStatus()), "仅可使用已审核且无待审批调整的生产订单");
        var result = new TradeOrderVO();
        result.setId(row.getId());
        result.setVersion(row.getVersion());
        result.setOrderNo(row.getOrderNo());
        result.setStatus(row.getStatus());
        if (sample && fields.canView("productionOrder", "partyId")) {
            result.setPartyId(row.getPartyId());
            refs.protect(result, refs.accessFor(List.of(result)));
        }
        if ((sample || "cooperation".equals(target)) && fields.canView("productionOrder", "deliveryDate"))
            result.setDeliveryDate(row.getDeliveryDate());
        var children = details(id);
        var visible = refs.items(children.stream().map(OrderLineEntity::getItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet()), false).keySet();
        boolean showCode = fields.canView("productionOrderLine", "itemCode");
        result.setLines(children.stream().filter(line -> line.getItemId() != null && visible.contains(line.getItemId())).map(line -> {
            var item = new OrderLineVO();
            item.setId(line.getId());
            item.setItemId(line.getItemId());
            if (showCode) item.setItemCode(line.getItemCode());
            item.setItemName(line.getItemName());
            item.setPo(line.getPo());
            item.setColor(line.getColor());
            item.setSizeName(line.getSizeName());
            item.setQuantity(line.getQuantity());
            return item;
        }).toList());
        check(!result.getLines().isEmpty(), "没有可用的款号明细，请核对款号查询和范围权限");
        return result;
    }

    private List<TradeOrderVO> views(List<TradeOrderEntity> rows, boolean includeLines, boolean detail) {
        var result = BeanUtil.copyList(rows, TradeOrderVO.class);
        if (detail || !includeLines) pageFields.fill(current().resource, result);
        users.fillAuditNames(result, current().resource, detail);
        fillFinanceNames(result, detail);
        var referenceAccess = refs.accessFor(result);
        Map<Long, List<OrderLineVO>> grouped = Map.of();
        if (!includeLines && !result.isEmpty() && fields.canView("fabricPurchase", "lines")) fillSummaries(result);
        if (includeLines && !result.isEmpty() && fields.canView("fabricPurchase", "lines")) {
            var children = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                    .in(OrderLineEntity::getOrderId, result.stream().map(TradeOrderVO::getId).toList())
                    .orderByAsc(OrderLineEntity::getOrderId, OrderLineEntity::getPositionNo));
            var ids = children.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet());
            var visible = fields.canView("fabricPurchaseLine","itemId") ? refs.items(ids,false).keySet() : Set.of();
            var sourceIds = children.stream().map(OrderLineEntity::getSourceOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
            Set<String> keys = sourceIds.isEmpty() ? Set.of() : refs.productionSourceKeys();
            var sources = visibleSources(sourceIds, keys);
            var styleAccess = bindings.visibleStyles(children, sources.keySet(), keys);
            grouped = new HashMap<>();
            for (var child : children) {
                var line = BeanUtil.copy(child, OrderLineVO.class);
                if (child.getSourceOrderId() != null) {
                    var allowed = sources.containsKey(child.getSourceOrderId()) ? keys : Set.<String>of();
                    protectSource(line, allowed, styleAccess.contains(child.getId()));
                }
                if (line.getSourceLineIds() == null || !fields.canView("fabricPurchaseLine","productionNo")
                        || !fields.canView("fabricPurchaseLine","quantity")) line.setDemandShares(null);
                if (!fields.canView("fabricPurchaseLine", "po")) line.setRequestedPo(null);
                if (!fields.canView("fabricPurchaseLine", "quantity")) line.setRequestedQuantity(null);
                if (!visible.contains(line.getItemId())) {
                    line.setItemId(null);
                    line.setItemName(null);
                    line.setItemCode(null);
                }
                grouped.computeIfAbsent(child.getOrderId(), ignored -> new ArrayList<>()).add(line);
            }
            demand.decorate(children,grouped);
            // 原料采购按加工单权限回显单号，隐藏来源时同时去掉关联键。
            if (children.stream().anyMatch(v -> v.getProcessingLineId() != null)) processing.decorate(grouped);
        }
        for (var row : result) {
            refs.protect(row, referenceAccess);
            if (detail && current() != PRODUCTION_ORDER && !current().requisition()) settlement.detail(row);
            if (detail && current() == PRODUCTION_ORDER) {
                // 只把本单冻结组成传给可见用料选择器，禁止原始配码对照进入通用响应。
                var source = rows.stream().filter(order -> order.getId().equals(row.getId())).findFirst().orElseThrow();
                snapshots.detail(row, source.getSuitData());
            }
            row.setLines(grouped.get(row.getId()));
            if (detail) {
                pageFields.fillRows(current().resource,row.getId(),"lines",row.getLines(), OrderLineVO::getId);
                pageFields.fillRows(current().resource,row.getId(),"productionBom",row.getProductionBom(), ProductionBomVO::getId);
                pageFields.fillRows(current().resource,row.getId(),"measurements",row.getMeasurements(), ProductionMeasurementVO::getId);
                pageFields.fillRows(current().resource,row.getId(),"ratioPlans",row.getRatioPlans(), ProductionRatioPlanVO::getId);
                pageFields.fillRows(current().resource,row.getId(),"milestones",row.getMilestones(), ProductionMilestoneVO::getId);
                pageFields.fillRows(current().resource,row.getId(),"installments",row.getInstallments(), OrderInstallmentVO::getId);
                pageFields.fillRows(current().resource,row.getId(),"expenses",row.getExpenses(), OrderExpenseVO::getId);
            }
            attachPictures(row, detail);
            if (detail && row.getAttachmentIds() != null && !row.getAttachmentIds().isEmpty()
                    && fields.canView("fabricPurchase","attachmentIds")) {
                row.setAttachmentFiles(files.getFileListByIds(row.getAttachmentIds().stream().map(Long::valueOf).toList()).stream()
                        .map(TradeOrderServiceImpl::preview).toList());
            } else row.setAttachmentIds(null);
        }
        return result;
    }

    /** 单批查询来源，复核单据类型、状态、部门及创建人，旧单手填快照不反查。 */
    private Map<Long, String> visibleSources(Set<Long> ids, Set<String> keys) {
        if (ids.isEmpty() || !keys.contains("productionNo")) return Map.of();
        var result = new HashMap<Long, String>();
        var unique = new ArrayList<>(ids);
        for (int start = 0; start < unique.size(); start += 1000) {
            var filter = Wrappers.lambdaQuery(TradeOrderEntity.class)
                    .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo)
                    .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).ne(TradeOrderEntity::getStatus, "CANCELLED")
                    .in(TradeOrderEntity::getId, unique.subList(start, Math.min(start + 1000, unique.size())));
            orders.selectList(scopes.query(filter, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))
                    .forEach(source -> result.put(source.getId(), source.getOrderNo()));
        }
        return result;
    }

    static void protectSource(OrderLineVO line, Set<String> keys, boolean inStyleScope) {
        if (!inStyleScope) {
            keys = new HashSet<>(keys);
            keys.remove("sourceStyle");
            keys.remove("styleCode");
        }
        protectSource(line, keys);
    }

    static void protectSource(OrderLineVO line, Set<String> keys) {
        boolean bound = line.getSourceOrderVersion() != null;
        if (bound) {
            boolean bom = line.getSourceBomId() != null;
            boolean visible = keys.contains("productionNo") && keys.contains("sourceStyle")
                    && keys.contains("productionBom") && (bom ? keys.contains("bom.materialId") : keys.contains("styleBom"));
            if (!visible || bom && !keys.contains("bom.quantity")) {
                line.setSingleQty(null);
                line.setPlannedQty(null);
            }
            if (!visible || bom && !keys.contains("bom.lossRate")) {
                line.setLossRate(null);
                line.setPlannedQty(null);
            }
            if (!visible || bom && !keys.contains("bom.unitName")) line.setUsageUnit(null);
            if (!visible || bom && !keys.contains("bom.usageName")) line.setPart(null);
            if (!visible) {
                line.setSourceBomId(null);
                line.setSourceLineIds(null);
            }
        }
        if (!keys.contains("productionNo")) {
            line.setSourceOrderVersion(null);
            line.setSourceBomId(null);
            line.setSourceLineIds(null);
            line.setSourceOrderId(null);
            line.setProductionNo(null);
        }
        if (!keys.contains("po")) line.setPo(null);
        if (!keys.contains("orderColor")) line.setOrderColor(null);
        if (!keys.contains("orderColorCode")) line.setOrderColorCode(null);
        if (!keys.contains("orderSize")) line.setOrderSize(null);
        if (!keys.contains("styleCode")) line.setStyleCode(null);
        if (!keys.contains("lineSeason")) line.setLineSeason(null);
        if (!keys.contains("lineWave")) line.setLineWave(null);
        if (!keys.contains("orderQty")) {
            line.setOrderQty(null);
            line.setPlannedQty(null);
        }
    }

    private static final List<String> SOURCE_VALUES = List.of("po", "orderColor", "orderColorCode", "orderSize",
            "styleCode", "lineSeason", "lineWave", "orderQty");

    /** 只校验新关联、解绑与快照变更。原单不可见时仍可改无关字段，不能解绑后绕过来源权。 */
    private void validateSources(List<OrderLineEntity> list, List<OrderLineEntity> existing) {
        var prior = new HashMap<Long, OrderLineEntity>();
        var ids = new HashSet<Long>();
        for (var row : existing) {
            prior.put(row.getId(), row);
            if (row.getSourceOrderId() != null) ids.add(row.getSourceOrderId());
        }
        for (var row : list) if (row.getSourceOrderId() != null) ids.add(row.getSourceOrderId());
        if (ids.isEmpty()) {
            list.forEach(ProductionSourceBinding::rejectLooseKeys);
            return;
        }
        var keys = refs.productionSourceKeys();
        var sources = visibleSources(ids, keys);
        var visiblePrior = bindings.visibleStyles(existing, sources.keySet(), keys);
        for (var row : list) {
            var old = prior.get(row.getId());
            var before = old == null ? null : old.getSourceOrderId();
            var after = row.getSourceOrderId();
            if (before == null && after == null) continue;
            boolean relink = !Objects.equals(before, after)
                    || old != null && (!Objects.equals(old.getSourceBomId(), row.getSourceBomId())
                            || !Objects.equals(old.getSourceLineIds(), row.getSourceLineIds()));
            if (old != null && old.getSourceOrderVersion() != null && relink) {
                check(visiblePrior.contains(old.getId()) && keys.contains("productionBom")
                        && (old.getSourceBomId() == null ? keys.contains("styleBom") :
                        keys.containsAll(List.of("bom.itemId", "bom.materialId", "bom.quantity", "bom.lossRate",
                                "bom.unitName", "bom.usageName"))), "原款号或用料字段不可见，不能变更生产来源");
            }
            boolean changed = old == null || relink || !Objects.equals(old.getProductionNo(), row.getProductionNo());
            var original = old == null ? null : new org.springframework.beans.BeanWrapperImpl(old);
            var current = new org.springframework.beans.BeanWrapperImpl(row);
            for (String key : SOURCE_VALUES) {
                Object from = original == null ? null : original.getPropertyValue(key);
                Object to = current.getPropertyValue(key);
                if (Objects.equals(from, to) && (!relink || to == null)) continue;
                check(keys.contains(key), "无权读取对应生产单字段");
                if (relink && from != null) fields.requireEdit("fabricPurchaseLine", key);
                changed = true;
            }
            if (!changed) continue;
            check(before == null || sources.containsKey(before), "原生产单不可用或不可访问");
            if (after == null) continue;
            var number = sources.get(after);
            check(number != null, "所选生产单不可用或不可访问");
            check(StringUtils.isBlank(row.getProductionNo()) || number.equals(row.getProductionNo()), "生产单号与所选生产单不匹配");
            row.setProductionNo(number);
        }
        bindings.validate(list, prior, keys);
    }

    /** 列表仅投影汇总需要的列，按明细顺序去重。授权不足时不返回快照编码。 */
    private void fillSummaries(List<TradeOrderVO> rows) {
        boolean po = fields.canView("fabricPurchase", "poSummary")
                && fields.canView("fabricPurchaseLine", "po");
        boolean item = fields.canView("fabricPurchase", "itemSummary") && fields.canView("fabricPurchaseLine", "itemId")
                && fields.canView("fabricPurchaseLine", "itemCode");
        if (!po && !item) return;
        var query = Wrappers.lambdaQuery(OrderLineEntity.class)
                .in(OrderLineEntity::getOrderId, rows.stream().map(TradeOrderVO::getId).toList())
                .orderByAsc(OrderLineEntity::getOrderId, OrderLineEntity::getPositionNo);
        if (po && item) query.select(OrderLineEntity::getOrderId, OrderLineEntity::getItemId, OrderLineEntity::getItemCode, OrderLineEntity::getPo, OrderLineEntity::getSourceOrderId);
        else if (po) query.select(OrderLineEntity::getOrderId, OrderLineEntity::getPo, OrderLineEntity::getSourceOrderId);
        else query.select(OrderLineEntity::getOrderId, OrderLineEntity::getItemId, OrderLineEntity::getItemCode);
        var entries = lines.selectList(query);
        var sourceIds = entries.stream().map(OrderLineEntity::getSourceOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> keys = sourceIds.isEmpty() ? Set.of() : refs.productionSourceKeys();
        var sources = visibleSources(sourceIds, keys);
        var visible = item ? refs.items(entries.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet()), false).keySet() : Set.of();
        var numbers = new HashMap<Long, Set<String>>();
        var codes = new HashMap<Long, Set<String>>();
        for (var entry : entries) {
            if (po && StringUtils.isNotBlank(entry.getPo()) && (entry.getSourceOrderId() == null
                    || keys.contains("po") && sources.containsKey(entry.getSourceOrderId())))
                numbers.computeIfAbsent(entry.getOrderId(), ignored -> new LinkedHashSet<>()).add(entry.getPo());
            if (item && visible.contains(entry.getItemId()) && StringUtils.isNotBlank(entry.getItemCode()))
                codes.computeIfAbsent(entry.getOrderId(), ignored -> new LinkedHashSet<>()).add(entry.getItemCode());
        }
        for (var row : rows) {
            if (numbers.containsKey(row.getId())) row.setPoSummary(String.join("、", numbers.get(row.getId())));
            if (codes.containsKey(row.getId())) row.setItemSummary(String.join("、", codes.get(row.getId())));
        }
    }

    /** 财审人沿用单据审计字段查看权，仅管理员详情返回主键。 */
    private void fillFinanceNames(List<TradeOrderVO> rows, boolean detail) {
        boolean view = fields.canView("fabricPurchase", "financeBy");
        var actor = RequestUtil.getRequestUser();
        boolean showIds = detail && view && actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag());
        var ids = rows.stream().map(TradeOrderVO::getFinanceBy).filter(id -> id != null && id > 0).distinct().toList();
        Map<Long,String> names = new HashMap<>();
        if (view && !ids.isEmpty()) {
            userDao.selectList(Wrappers.lambdaQuery(UserEntity.class)
                    .select(UserEntity::getId, UserEntity::getRealName).in(UserEntity::getId, ids))
                    .forEach(user -> names.put(user.getId(), user.getRealName()));
        }
        for (var row : rows) {
            row.setFinanceByName(names.get(row.getFinanceBy()));
            if (!showIds) row.setFinanceBy(null);
        }
    }

    /** 新单、导入及编辑中追加的行都需独立的明细新增权。 */
    private OrderLineEntity newLine(OrderLineAddDTO input) {
        fields.requireEdit("fabricPurchaseLineCreate", "itemId");
        fields.requireEdit("fabricPurchaseLineCreate", "quantity");
        if (input.getRequisitionLineId() != null) fields.requireEdit("fabricPurchaseLineCreate","requisitionLineId");
        // 绑定加工单必须单独授权，创建后不允许覆盖该字段。
        if (input.getProcessingLineId() != null) fields.requireEdit("fabricPurchaseLineCreate","processingLineId");
        var row = BeanUtil.copy(input, OrderLineEntity.class);
        if (!fields.canEdit("fabricPurchaseLineCreate", "orderColorCode")) row.setOrderColorCode(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "orderColor")) row.setOrderColor(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "orderSize")) row.setOrderSize(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "orderQty")) row.setOrderQty(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "singleQty")) row.setSingleQty(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "usageUnit")) row.setUsageUnit(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "lineSeason")) row.setLineSeason(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "lineWave")) row.setLineWave(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "supplierColor")) row.setSupplierColor(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "purpose")) row.setPurpose(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "minQty")) row.setMinQty(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "priceType")) row.setPriceType(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "mateSource")) row.setMateSource(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "spec")) row.setSpec(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "color")) row.setColor(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "sizeName")) row.setSizeName(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "unitName")) row.setUnitName(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "price")) row.setPrice(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "rolls")) row.setRolls(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "dueDate")) row.setDueDate(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "note")) row.setNote(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "colorCode")) row.setColorCode(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "supplierColorCode")) row.setSupplierColorCode(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "supplierItemCode")) row.setSupplierItemCode(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "batchNo")) row.setBatchNo(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "weight")) row.setWeight(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "width")) row.setWidth(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "lossRate")) row.setLossRate(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "overRate")) row.setOverRate(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "supplierUnit")) row.setSupplierUnit(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "unitRate")) row.setUnitRate(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "supplierQty")) row.setSupplierQty(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "supplierPrice")) row.setSupplierPrice(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "plannedDueDate")) row.setPlannedDueDate(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "part")) row.setPart(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "paperWeight")) row.setPaperWeight(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "tareWeight")) row.setTareWeight(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "rollWeight")) row.setRollWeight(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "metersPerKg")) row.setMetersPerKg(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "netPrice")) row.setNetPrice(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "productionNo")) {
            row.setProductionNo(null);
            row.setSourceOrderId(null);
            ProductionSourceBinding.clear(row);
        }
        if (!fields.canEdit("fabricPurchaseLineCreate", "styleCode")) row.setStyleCode(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "po")) row.setPo(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "customerColorCode")) row.setCustomerColorCode(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "customerColor")) row.setCustomerColor(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "countryName")) row.setCountryName(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "loadPort")) row.setLoadPort(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "arrivalPort")) row.setArrivalPort(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "transportName")) row.setTransportName(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "originalDueDate")) row.setOriginalDueDate(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "factoryDueDate")) row.setFactoryDueDate(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "channel")) row.setChannel(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "mainMark")) row.setMainMark(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "sideMark")) row.setSideMark(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "costPrice")) row.setCostPrice(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "processingPrice")) row.setProcessingPrice(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "customsPrice")) row.setCustomsPrice(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "ratio")) row.setRatio(null);
        if (!fields.canEdit("fabricPurchaseLineCreate", "ratioQty")) row.setRatioQty(null);
        return row;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新建单据")
    public String create(TradeOrderAddDTO input) {
        // 申购可暂不指定供应商，必填改为申购类型。采购和生产仍必须具备往来单位新增权。
        fields.requireEdit("fabricPurchaseCreate", current().requisition() ? "requestType" : "partyId");
        var scope = resolver.resolve(current().scope);
        Long dept = RequestUtil.getRequestUser().getDepartmentId();
        check(dept != null && dept > 0 && scope.kind() != ResolvedDataScope.Kind.NONE
                && (scope.kind() != ResolvedDataScope.Kind.DEPARTMENTS || scope.departmentIds().contains(dept)), "无当前部门建档权限");
        var row = BeanUtil.copy(input, TradeOrderEntity.class);
        row.setDepartmentId(dept);
        row.setOrderNo(numbers.generateOrderNo(current().number));
        row.setKind(current().name());
        row.setStatus("DRAFT");
        row.setVersion(0);
        check(input.getLines() != null && !input.getLines().isEmpty(),"请录入明细");
        var list = input.getLines().stream().map(this::newLine).toList();
        // 申购与生产共用禁止录入采购结算子表的规则。
        settlement.create(row, input, current() == PRODUCTION_ORDER || current().requisition());
        alignPictures(row, null, row.getOrderPictureNotes() != null, row.getOrderPictureSort() != null);
        snapshots.create(row, input, current() == PRODUCTION_ORDER);
        save(row,null,list,List.of());
        if (input.getLines() != null) pageFields.saveRows(current().resource,row.getId(),"lines",input.getLines(),
                Collections.nCopies(input.getLines().size(), null), list.stream().map(r -> r.getId()).toList(),true);
        if (input.getProductionBom() != null && !input.getProductionBom().isEmpty()) check(row.getProductionBom() != null, "该明细不适用于当前单据");
        if (input.getProductionBom() != null && !input.getProductionBom().isEmpty()) pageFields.saveRows(current().resource,row.getId(),"productionBom",input.getProductionBom(),
                Collections.nCopies(input.getProductionBom().size(), null), row.getProductionBom().stream().map(r -> r.getId()).toList(),true);
        if (input.getMeasurements() != null && !input.getMeasurements().isEmpty()) check(row.getMeasurements() != null, "该明细不适用于当前单据");
        if (input.getMeasurements() != null && !input.getMeasurements().isEmpty()) pageFields.saveRows(current().resource,row.getId(),"measurements",input.getMeasurements(),
                Collections.nCopies(input.getMeasurements().size(), null), row.getMeasurements().stream().map(r -> r.getId()).toList(),true);
        if (input.getRatioPlans() != null && !input.getRatioPlans().isEmpty()) check(row.getRatioPlans() != null, "该明细不适用于当前单据");
        if (input.getRatioPlans() != null && !input.getRatioPlans().isEmpty()) pageFields.saveRows(current().resource,row.getId(),"ratioPlans",input.getRatioPlans(),
                Collections.nCopies(input.getRatioPlans().size(), null), row.getRatioPlans().stream().map(r -> r.getId()).toList(),true);
        if (input.getMilestones() != null && !input.getMilestones().isEmpty()) check(row.getMilestones() != null, "该明细不适用于当前单据");
        if (input.getMilestones() != null && !input.getMilestones().isEmpty()) pageFields.saveRows(current().resource,row.getId(),"milestones",input.getMilestones(),
                Collections.nCopies(input.getMilestones().size(), null), row.getMilestones().stream().map(r -> r.getId()).toList(),true);
        if (input.getInstallments() != null && !input.getInstallments().isEmpty()) check(row.getInstallments() != null, "该明细不适用于当前单据");
        if (input.getInstallments() != null && !input.getInstallments().isEmpty()) pageFields.saveRows(current().resource,row.getId(),"installments",input.getInstallments(),
                Collections.nCopies(input.getInstallments().size(), null), row.getInstallments().stream().map(r -> r.getId()).toList(),true);
        if (input.getExpenses() != null && !input.getExpenses().isEmpty()) check(row.getExpenses() != null, "该明细不适用于当前单据");
        if (input.getExpenses() != null && !input.getExpenses().isEmpty()) pageFields.saveRows(current().resource,row.getId(),"expenses",input.getExpenses(),
                Collections.nCopies(input.getExpenses().size(), null), row.getExpenses().stream().map(r -> r.getId()).toList(),true);
        var createdId = row.getId().toString();
        pageFields.save(current().resource, Long.valueOf(createdId), input.getExtensions(), true);
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) paymentAutomation.generate(row, "save", true);
        return createdId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改单据")
    public void update(TradeOrderUpdateDTO input) {
        var old = read(input.getId(),input.getVersion());
        check("DRAFT".equals(old.getStatus()),"仅未审核单据可修改");
        // 纯扩展修改沿用单据锁与版本，避免触发历史明细重算或重新占用需求。
        var submitted = RequestUtil.getSubmittedProperties(input);
        if (input.getExtensions() != null && submitted != null
                && Set.of("id", "version", "extensions").containsAll(submitted)) {
            if (pageFields.save(current().resource, old.getId(), input.getExtensions(), false)) {
                check(updateCurrent(old, "DRAFT") == 1, "单据已变更，请刷新");
            }
            RequestUtil.verifyCurrentSession();
            return;
        }
        var patch = fields.merge(BeanUtil.copy(old,TradeOrderUpdateDTO.class), input);
        var row = BeanUtil.copy(old,TradeOrderEntity.class);
        BeanUtil.copyProperties(patch,row);
        var existing = details(old.getId());
        List<OrderLineEntity> list = BeanUtil.copyList(existing, OrderLineEntity.class);
        if (fields.submitted(input,"lines") && fields.canEdit("fabricPurchase","lines")) {
            check(patch.getLines() != null && !patch.getLines().isEmpty(),"请至少保留一行明细");
            list = new ArrayList<>();
            var remaining = new HashMap<Long,OrderLineEntity>();
            for (var v : existing) remaining.put(v.getId(),v);
            for (var v : patch.getLines()) {
                if (v.getId() == null) {
                    list.add(newLine(BeanUtil.copy(v,OrderLineAddDTO.class)));
                    continue;
                }
                var previous = remaining.remove(v.getId());
                check(previous != null,"明细重复或不属于此单据");
                var merged = fields.merge(BeanUtil.copy(previous,OrderLineUpdateDTO.class),v);
                var item = BeanUtil.copy(previous,OrderLineEntity.class);
                BeanUtil.copyProperties(merged,item);
                if (!Objects.equals(previous.getProductionNo(), item.getProductionNo()) && !fields.submitted(v, "sourceOrderId")) {
                    item.setSourceOrderId(null);
                }
                if (previous.getSourceOrderId() != null && item.getSourceOrderId() == null) {
                    ProductionSourceBinding.clear(item);
                }
                checkVariantChange(fields, previous, item);
                if (!Objects.equals(previous.getItemId(), item.getItemId())) {
                    item.setItemCode(null);
                    item.setItemName(null);
                }
                list.add(item);
            }
            // 省略已有明细相当于清除整行数量，纵向明细与 PO 矩阵遵守同一授权。
            if (!remaining.isEmpty()) fields.requireEdit("fabricPurchaseLine", "quantity");
        }
        settlement.update(row, old, input, current() == PRODUCTION_ORDER || current().requisition());
        boolean notes = fields.submitted(input,"orderPictureNotes") && fields.canEdit("fabricPurchase","orderPictureNotes");
        boolean sort = fields.submitted(input,"orderPictureSort") && fields.canEdit("fabricPurchase","orderPictureSort");
        if (notes || sort) check(fields.canView("fabricPurchase", "orderPictures"), "请先取得单据图片查看权限");
        alignPictures(row, old, notes, sort);
        snapshots.update(row, old, input, current() == PRODUCTION_ORDER);
        boolean changed = save(row,old,list,existing);
        boolean extra = false;
        if (input.getLines() != null) {
            check(list != null && fields.canEdit("fabricPurchase","lines"), "无权修改明细或明细不适用于当前单据");
            extra |= pageFields.saveRows(current().resource,old.getId(),"lines",input.getLines(),
                    input.getLines().stream().map(r -> r.getId()).toList(), list.stream().map(r -> r.getId()).toList(),false);
        }
        if (input.getProductionBom() != null) {
            check(row.getProductionBom() != null && fields.canEdit("fabricPurchase","productionBom"), "无权修改明细或明细不适用于当前单据");
            extra |= pageFields.saveRows(current().resource,old.getId(),"productionBom",input.getProductionBom(),
                    input.getProductionBom().stream().map(r -> r.getId()).toList(), row.getProductionBom().stream().map(r -> r.getId()).toList(),false);
        }
        if (input.getMeasurements() != null) {
            check(row.getMeasurements() != null && fields.canEdit("fabricPurchase","measurements"), "无权修改明细或明细不适用于当前单据");
            extra |= pageFields.saveRows(current().resource,old.getId(),"measurements",input.getMeasurements(),
                    input.getMeasurements().stream().map(r -> r.getId()).toList(), row.getMeasurements().stream().map(r -> r.getId()).toList(),false);
        }
        if (input.getRatioPlans() != null) {
            check(row.getRatioPlans() != null && fields.canEdit("fabricPurchase","ratioPlans"), "无权修改明细或明细不适用于当前单据");
            extra |= pageFields.saveRows(current().resource,old.getId(),"ratioPlans",input.getRatioPlans(),
                    input.getRatioPlans().stream().map(r -> r.getId()).toList(), row.getRatioPlans().stream().map(r -> r.getId()).toList(),false);
        }
        if (input.getMilestones() != null) {
            check(row.getMilestones() != null && fields.canEdit("fabricPurchase","milestones"), "无权修改明细或明细不适用于当前单据");
            extra |= pageFields.saveRows(current().resource,old.getId(),"milestones",input.getMilestones(),
                    input.getMilestones().stream().map(r -> r.getId()).toList(), row.getMilestones().stream().map(r -> r.getId()).toList(),false);
        }
        if (input.getInstallments() != null) {
            check(row.getInstallments() != null && fields.canEdit("fabricPurchase","installments"), "无权修改明细或明细不适用于当前单据");
            extra |= pageFields.saveRows(current().resource,old.getId(),"installments",input.getInstallments(),
                    input.getInstallments().stream().map(r -> r.getId()).toList(), row.getInstallments().stream().map(r -> r.getId()).toList(),false);
        }
        if (input.getExpenses() != null) {
            check(row.getExpenses() != null && fields.canEdit("fabricPurchase","expenses"), "无权修改明细或明细不适用于当前单据");
            extra |= pageFields.saveRows(current().resource,old.getId(),"expenses",input.getExpenses(),
                    input.getExpenses().stream().map(r -> r.getId()).toList(), row.getExpenses().stream().map(r -> r.getId()).toList(),false);
        }
        if (input.getExtensions() != null) extra |= pageFields.save(current().resource, old.getId(), input.getExtensions(), false);
        if (extra && !changed) check(updateCurrent(row,old.getStatus())==1,"单据已变更，请刷新");
        if ((changed || extra) && (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE))
            paymentAutomation.generate(row, "save", false);
    }

    // 换档不能让受限的旧价格或规格静默转到另一档案。只允许改动有权重填的历史快照。
    private static final List<String> COLOR_VALUES = List.of("colorCode", "customerColorCode", "customerColor", "supplierColorCode", "supplierColor");
    private static final List<String> ITEM_VALUES = List.of("spec", "color", "sizeName", "unitName", "price",
            "orderColor", "orderColorCode", "orderSize", "orderQty", "singleQty", "usageUnit", "minQty",
            "lineSeason", "lineWave", "priceType", "purpose", "mateSource", "supplierItemCode", "width", "weight", "lossRate", "styleCode", "productionNo", "supplierUnit",
            "supplierPrice", "supplierQty", "unitRate", "rollWeight", "tareWeight", "paperWeight", "metersPerKg",
            "netPrice", "part", "batchNo", "costPrice", "processingPrice", "customsPrice", "ratio", "ratioQty", "rolls", "overRate");

    static void checkVariantChange(FieldAccess fields, OrderLineEntity old, OrderLineEntity next) {
        boolean changeItem = !Objects.equals(old.getItemId(), next.getItemId());
        if (!changeItem && Objects.equals(old.getColor(), next.getColor())) return;
        var snapshot = new org.springframework.beans.BeanWrapperImpl(old);
        for (String key : COLOR_VALUES) checkReplacement(fields, snapshot, key);
        if (changeItem) for (String key : ITEM_VALUES) checkReplacement(fields, snapshot, key);
    }

    private static void checkReplacement(FieldAccess fields, org.springframework.beans.BeanWrapper snapshot, String key) {
        Object value = snapshot.getPropertyValue(key);
        if (value != null && !"".equals(value)) {
            check(fields.canEdit("fabricPurchaseLine", key), "原明细含只读关联资料，无法直接换档或换色，请新增明细");
        }
    }

    /** 图片按单据字段授权。文件管理只返回用于预览的最小信息，不透传上传人及存储键。 */
    private void attachPictures(TradeOrderVO row, boolean detail) {
        var ids = row.getOrderPictures();
        if (!detail || ids == null || ids.isEmpty() || !fields.canView("fabricPurchase", "orderPictures")) {
            row.setOrderPictures(null);
            row.setOrderPictureNotes(null);
            row.setOrderPictureSort(null);
            return;
        }
        if (!fields.canView("fabricPurchase", "orderPictureNotes")) row.setOrderPictureNotes(null);
        if (!fields.canView("fabricPurchase", "orderPictureSort")) row.setOrderPictureSort(null);
        var found = files.getFileListByIds(ids.stream().map(Long::valueOf).toList()).stream()
                .filter(TradeOrderServiceImpl::imageFile)
                .collect(Collectors.toMap(f -> f.getId().toString(), f -> f));
        row.setOrderPictureFiles(ids.stream().map(found::get).filter(Objects::nonNull)
                .map(TradeOrderServiceImpl::preview).toList());
    }

    private static FileVO preview(FileVO file) {
        var result = new FileVO();
        result.setId(file.getId());
        result.setFileName(file.getFileName());
        result.setFileType(file.getFileType());
        result.setFileUrl(file.getFileUrl());
        return result;
    }

    static boolean imageFile(FileVO file) {
        return FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "webp");
    }

    /** 仅核验本次新增的引用。旧文件失效不应阻止用户修改其它资料或移除失效文件。 */
    private void verifyFiles(List<String> ids, List<String> previous, boolean pictures) {
        if (ids == null || ids.isEmpty() || Objects.equals(ids, previous)) return;
        checkIds(ids);
        var additions = ids.stream().filter(id -> previous == null || !previous.contains(id)).map(Long::valueOf).toList();
        if (additions.isEmpty()) return;
        var access = RequestUtil.getUserPermission();
        check(access != null && access.getPermissionList() != null && access.getPermissionList().contains("support:file:upload"),
                "请先取得文件上传权限");
        var actual = files.getFileListByIds(additions);
        var user = RequestUtil.getRequestUserId();
        boolean manage = access.getPermissionList().contains("support:file:query");
        check(actual.size() == additions.size() && actual.stream().allMatch(file ->
                FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && (manage || user != null && user.equals(file.getCreateBy()))), "文件不存在或无权引用");
        if (pictures) check(actual.stream().allMatch(TradeOrderServiceImpl::imageFile), "单据图片仅支持 JPG、PNG 和 WebP");
    }

    private static void checkIds(List<String> ids) {
        check(ids.size() <= 30 && ids.stream().allMatch(v -> v != null && v.matches("[1-9][0-9]{0,18}")
                && (v.length() < 19 || v.compareTo(Long.toString(Long.MAX_VALUE)) <= 0))
                && ids.stream().distinct().count() == ids.size(), "文件编号无效或重复");
    }

    /** 以原始文件顺序对应备注，调整展示顺序不移动备注。编辑者未提交的字段按文件编号保留。 */
    static void alignPictures(TradeOrderEntity row, TradeOrderEntity old, boolean notesSubmitted, boolean sortSubmitted) {
        List<String> ids = row.getOrderPictures() == null ? List.of() : row.getOrderPictures();
        List<String> before = old == null || old.getOrderPictures() == null ? List.of() : old.getOrderPictures();
        if (ids.equals(before) && !notesSubmitted && !sortSubmitted) return;
        checkIds(ids);
        check(ids.stream().filter(before::contains).toList().equals(before.stream().filter(ids::contains).toList()),
                "调整图片顺序请使用排序字段");
        check(ids.stream().skip(before.stream().filter(ids::contains).count()).noneMatch(before::contains), "请将新图片追加在已有图片之后");
        if (notesSubmitted) {
            check(row.getOrderPictureNotes() != null && row.getOrderPictureNotes().size() == ids.size()
                    && row.getOrderPictureNotes().stream().allMatch(s -> s != null && s.length() <= 300), "图片备注必须与图片逐一对应，最多 300 字");
        } else if (!ids.equals(before)) {
            var notes = old == null ? null : old.getOrderPictureNotes();
            row.setOrderPictureNotes(ids.stream().map(id -> {
                int idx = before.indexOf(id);
                return idx >= 0 && notes != null && idx < notes.size() ? notes.get(idx) : "";
            }).toList());
        }
        if (sortSubmitted) {
            var sort = row.getOrderPictureSort();
            check(sort != null && sort.size() == ids.size() && sort.containsAll(ids), "图片排序必须且只能包含当前图片各一次");
        } else if (!ids.equals(before)) {
            var order = new LinkedHashSet<String>();
            if (old != null && old.getOrderPictureSort() != null) order.addAll(old.getOrderPictureSort());
            order.retainAll(ids);
            order.addAll(ids);
            row.setOrderPictureSort(List.copyOf(order));
        }
    }

    private boolean save(TradeOrderEntity row, TradeOrderEntity old, List<OrderLineEntity> list, List<OrderLineEntity> existing) {
        pageFields.validateRequired(current().resource, row, old);
        // 只有申购允许建议供应商留空，其他入口保留原始约束。
        check(current().requisition() || row.getPartyId() != null, "请补全往来单位");
        check(row.getOrderDate() != null && row.getDeliveryDate() != null, "请补全开单和交货日期");
        // 合并后整单校验，明细省略或仅更新类型时同样检查生产来源。
        OrderRules.checkRequest(current(), row, list);
        if (row.getAutoCloseOddments() != null) {
            check(current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE, "仅采购单可以指定余料结案");
            if (old == null || !Objects.equals(row.getAutoCloseOddments(), old.getAutoCloseOddments())) {
                fields.requireEdit(old == null ? "fabricPurchaseCreate" : "fabricPurchase", "autoCloseOddments");
                purchaseReview.requireOddments(row);
            }
        }
        check(!row.getOrderDate().isAfter(row.getDeliveryDate()),"交货日期不能早于开单日期");
        check(row.getCurrencyId() == null || row.getExchangeRate() != null,"选择币种后请填写汇率");
        check(!list.isEmpty() && list.size() <= 500,"每单需 1 至 500 行明细");
        OrderRules.checkColumns(row, list, current() == PRODUCTION_ORDER);
        // 转产行以双方行键关联，不允许替换成其他规格后接收销售调整。
        if (old != null && current() == PRODUCTION_ORDER && orders.hasSalesOrigin(old.getId())) {
            var originals = existing.stream().collect(Collectors.toMap(OrderLineEntity::getId, line -> line));
            check(Objects.equals(row.getPartyId(), old.getPartyId()) && Objects.equals(row.getExternalNo(), old.getExternalNo())
                    && existing.size() == list.size(), "销售转产不可替换客户、来源或增删明细");
            for (var item : list) {
                var original = originals.remove(item.getId());
                check(original != null && Objects.equals(item.getItemId(), original.getItemId())
                        && Objects.equals(item.getColor(), original.getColor())
                        && Objects.equals(item.getSizeName(), original.getSizeName()), "销售转产不可替换款色码");
            }
        }
        if (old != null && current() != PRODUCTION_ORDER && !current().requisition()) {
            warningPurchases.guardUpdate(row, old, list, existing);
        }
        if (current() != PRODUCTION_ORDER) validateSources(list, existing);
        demand.reserve(row, list, existing, false);
        // 新单、调整数量和删行都要在加工来源锁内核算，避免多张草稿同时占用。
        if (list.stream().anyMatch(v -> v.getProcessingLineId() != null)
                || existing.stream().anyMatch(v -> v.getProcessingLineId() != null)) {
            processing.reserve(current(), row.getId(), list, existing);
        }
        refs.resolve(row,old);
        verifyFiles(row.getAttachmentIds(), old == null ? null : old.getAttachmentIds(), false);
        verifyFiles(row.getOrderPictures(), old == null ? null : old.getOrderPictures(), true);
        var needed = list.stream().filter(l -> l.getItemName() == null)
                .map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        check(!needed.contains(null), "请选择物料或款号");
        var cache = refs.items(needed,true);
        for (var l : list) {
            if (l.getItemName() == null) {
                var item = cache.get(l.getItemId());
                l.setItemCode(item.getItemCode());
                l.setItemName(item.getItemName());
            }
            check(l.getDueDate() == null || !l.getDueDate().isBefore(row.getOrderDate()),"明细交期不能早于开单日期");
        }
        int adjusted = current() == PRODUCTION_ORDER || current().requisition() ? 0
                : pricingMatch.purchase(row, list, existing);
        OrderRules.calculate(row, list, current() == PRODUCTION_ORDER);
        for (int i = 0; i < list.size(); i++) list.get(i).setPositionNo(i + 1);
        if (current() == PRODUCTION_ORDER) {
            snapshots.validate(row, old, list, existing);
            // 冻结套装用量与规格对照并核验用料归属，防止审核时从变更后的档案静默重算。
            mpsService.freezeSuit(row, old, list);
            pricingMatch.production(row, list);
        }
        else if (!current().requisition()) {
            if (old != null) paymentAutomation.refreshPlan(row, old);
            settlement.validate(row, old);
        }
        if (old != null && row.equals(old) && existing.equals(list)) return false;
        // 升级前可能已有草稿生产单被直接采购引用，不能修改其生产行或 BOM。
        if (old != null && current() == PRODUCTION_ORDER) demand.guard(old,existing);
        RequestUtil.verifyCurrentSession();
        if (old == null) check(orders.insert(row) == 1,"新单保存失败");
        else {
            check(updateCurrent(row, row.getStatus()) == 1, "单据已变更，请刷新");
            var keep = list.stream().map(OrderLineEntity::getId).filter(Objects::nonNull).collect(Collectors.toSet());
            var removed = existing.stream().map(OrderLineEntity::getId).filter(id -> !keep.contains(id)).toList();
            if (!removed.isEmpty()) {
                var condition = Wrappers.lambdaQuery(OrderLineEntity.class)
                        .eq(OrderLineEntity::getOrderId,row.getId()).in(OrderLineEntity::getId,removed);
                check(lines.delete(condition) == removed.size(), "明细已变更，请刷新");
            }
        }
        var originals = new HashMap<Long, OrderLineEntity>();
        for (var prior : existing) originals.put(prior.getId(), prior);
        for (var l : list) {
            l.setOrderId(row.getId());
            if (l.getId() == null) check(lines.insert(l) == 1,"新增明细失败");
            else if (!l.equals(originals.get(l.getId()))) {
                var condition = Wrappers.lambdaUpdate(OrderLineEntity.class)
                        .eq(OrderLineEntity::getOrderId, row.getId()).eq(OrderLineEntity::getId, l.getId());
                l.setUpdateBy(null);
                l.setUpdateTime(null);
                check(lines.update(l, condition) == 1, "明细已变更");
            }
        }
        if (current() == PRODUCTION_ORDER) snapshots.save(row, old);
        else if (!current().requisition()) settlement.save(row, old);
        if (adjusted > 0) pricingMatch.recordAdjustment(row.getId(), adjusted);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除单据")
    public void delete(OrderActionDTO input) {
        var row = read(input.getId(),input.getVersion());
        check("DRAFT".equals(row.getStatus()),"仅未审核单据可删除");
        RequestUtil.verifyCurrentSession();
        // 生产单保护历史外协引用，采购单需在锁后读取财务事务的最新提交，避免失效来源。
        if (!current().requisition()) demand.guard(row, current() == PRODUCTION_ORDER ? details(row.getId()) : List.of(), true);
        // 删除无实体，不走 @Version 插件，必须在删除条件中显式核对版本。
        var deleting = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getId, row.getId())
                .eq(TradeOrderEntity::getKind, current().name())
                .eq(TradeOrderEntity::getStatus, "DRAFT")
                .eq(TradeOrderEntity::getVersion, row.getVersion());
        check(orders.delete(scopes.query(deleting, current().scope, TradeOrderEntity::getDepartmentId)) == 1,
                "单据已变更，删除失败");
        lines.delete(Wrappers.lambdaQuery(OrderLineEntity.class).eq(OrderLineEntity::getOrderId,row.getId()));
        if (current() == PRODUCTION_ORDER) snapshots.delete(row.getId());
        else if (!current().requisition()) settlement.delete(row.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "状态变更",
            operationExpression = "T(com.diluxue.diplus.boot.module.business.order.service.OrderRules).operation(#action)")
    public void transition(OrderActionDTO input, String action) {
        var row = read(input.getId(),input.getVersion());
        check(fields.canView("fabricPurchase","status"),"无状态查看权限");
        check(!"PENDING".equals(row.getAdjustmentStatus()), "请先处理待审批的 PO 调整申请");
        // 保留原状态供条件更新使用，申购无需经过采购财审。
        var previousStatus = row.getStatus();
        var next = OrderRules.next(current(), previousStatus, action);
        if (current() == PRODUCTION_ORDER && "restore".equals(action)) {
            check(!orders.hasSalesOrigin(row.getId()), "销售转产作废已释放来源，不能直接恢复，请从销售订单重新审核");
        }
        if (current() == PRODUCTION_ORDER && "DRAFT".equals(next)) {
            check(!Boolean.TRUE.equals(row.getMaterialPlanApproved()), "请先撤审订单物料计划");
        }
        // 已释放额度不能因恢复或反结案绕过预警采购上限。
        if (current() != PRODUCTION_ORDER && !current().requisition()
                && ("restore".equals(action) || "reopen".equals(action))) {
            warningPurchases.guardRestore(row.getId());
        }
        if ("reject".equals(action)) {
            check(StringUtils.isNotBlank(input.getReason()),"请填写拒绝原因");
            fields.requireEdit("fabricPurchase","reason");
        }
        row.setReason("reject".equals(action) ? input.getReason().strip() : null);
        if ("approve".equals(action)) {
            // 申购与生产单自身不属于仓库物料采购审核。
            if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) {
                warehouseMaterialPolicies.guardPurchase(row);
            }
            row.setApprovedAt(LocalDateTime.now());
            row.setApprovedBy(RequestUtil.getRequestUserId());
        }
        if ("finance".equals(action)) {
            row.setFinanceAt(LocalDateTime.now());
            row.setFinanceBy(RequestUtil.getRequestUserId());
        }
        if ("DRAFT".equals(next)) {
            row.setApprovedBy(null);
            row.setApprovedAt(null);
        }
        if ("APPROVED".equals(next) || "DRAFT".equals(next)) {
            row.setFinanceAt(null);
            row.setFinanceBy(null);
        }
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) paymentAutomation.undo(row, action);
        if ("unapprove".equals(action) || "reject".equals(action) || "cancel".equals(action)) demand.guard(row,details(row.getId()));
        if (current() != PRODUCTION_ORDER && ("restore".equals(action) || current().requisition() && "reopen".equals(action))) {
            var detail = details(row.getId());
            var previous = BeanUtil.copyList(detail,OrderLineEntity.class);
            validateSources(detail, List.of());
            demand.reserve(row,detail,"restore".equals(action) ? List.of() : previous,"reopen".equals(action));
            // 作废已释放占用，恢复必须重新核实加工状态、用量和角色权限。
            if (detail.stream().anyMatch(v -> v.getProcessingLineId() != null)) {
                processing.reserve(current(), row.getId(), detail, List.of());
            }
            for (int i = 0; i < detail.size(); i++) {
                var item = detail.get(i);
                if (Objects.equals(item.getDemandShares(), previous.get(i).getDemandShares())) continue;
                // 分摊重建属于本次恢复操作，由自动填充器记录当前人和当前时间。
                item.setUpdateTime(null);
                item.setUpdateBy(null);
                check(lines.update(item, Wrappers.lambdaUpdate(OrderLineEntity.class)
                        .eq(OrderLineEntity::getOrderId,row.getId()).eq(OrderLineEntity::getId,item.getId())) == 1,
                        "分摊已变化，请刷新");
            }
        }
        if (current().requisition() && "close".equals(action)) demand.beforeClose(row, details(row.getId()));
        if (current() == PRODUCTION_ORDER && "close".equals(action)) demand.guardCloseTasks(row.getId());
        row.setStatus(next);
        RequestUtil.verifyCurrentSession();
        check(updateCurrent(row, previousStatus) == 1,"单据已变更，请刷新");
        // 当前审批取得版本写锁后再执行，所有衍生动作失败随本次审批整体回滚。
        if (current().requisition() && "approve".equals(action)) {
            purchases.requisition(row, details(row.getId()));
        }
        if ((current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE)
                && ("approve".equals(action) || "unapprove".equals(action) || "reject".equals(action) && "APPROVED".equals(previousStatus))) {
            purchaseReview.afterTransition(row, details(row.getId()), "approve".equals(action));
        }
        // 先通过采购价和授权校验，才可建立分期及预付款。
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) paymentAutomation.generate(row, action, false);
        if (current() == PRODUCTION_ORDER && "approve".equals(action)) {
            // 先锁定审核版本，再在同一事务下达制单和处理订单用料。任一步失败均撤销。
            mpsService.generateOnApproval(row);
            materialPlans.onProductionApproved(row);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<TradeOrderAddDTO> rows) {
        rows.forEach(self.getObject()::create);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TradeOrderExcelVO> exportRows(TradeOrderQueryDTO query) {
        query.setSortItemList(null);
        var rows = orders.selectPage(new Page<TradeOrderEntity>(1, 1001, false), scope(query)).getRecords();
        check(rows.size() <= 1000,"单次最多导出一千张单据，请缩小筛选范围");
        var projected = views(rows, true, false);
        // 导出只需要附件名称。按已授权单头一次查找，避免逐单载入详情和结算子表。
        if (fields.canView("fabricPurchase", "attachmentIds")) {
            var ids = rows.stream().map(TradeOrderEntity::getAttachmentIds).filter(Objects::nonNull)
                    .flatMap(List::stream).map(Long::valueOf).distinct().toList();
            if (!ids.isEmpty()) {
                var attachments = files.getFileListByIds(ids).stream().collect(Collectors.toMap(FileVO::getId, file -> file));
                for (int i = 0; i < rows.size(); i++) {
                    var fileIds = rows.get(i).getAttachmentIds();
                    if (fileIds != null) projected.get(i).setAttachmentFiles(fileIds.stream()
                            .map(Long::valueOf).map(attachments::get).filter(Objects::nonNull).toList());
                }
            }
        }
        if (fields.canView("fabricPurchase", "orderPictures")) {
            var ids = rows.stream().map(TradeOrderEntity::getOrderPictures).filter(Objects::nonNull)
                    .flatMap(List::stream).map(Long::valueOf).distinct().toList();
            if (!ids.isEmpty()) {
                var pictures = files.getFileListByIds(ids).stream().filter(TradeOrderServiceImpl::imageFile)
                        .collect(Collectors.toMap(f -> f.getId().toString(), f -> f));
                for (int i = 0; i < rows.size(); i++) {
                    var row = rows.get(i);
                    var fileIds = row.getOrderPictures();
                    if (fileIds == null || fileIds.isEmpty()) continue;
                    var order = fields.canView("fabricPurchase", "orderPictureSort") && row.getOrderPictureSort() != null
                            ? row.getOrderPictureSort() : fileIds;
                    var visible = order.stream().filter(fileIds::contains).filter(pictures::containsKey).toList();
                    projected.get(i).setOrderPictureFiles(visible.stream().map(pictures::get).toList());
                    if (fields.canView("fabricPurchase","orderPictureNotes") && row.getOrderPictureNotes() != null) {
                        projected.get(i).setOrderPictureNotes(visible.stream().map(id ->
                                row.getOrderPictureNotes().get(fileIds.indexOf(id))).toList());
                    }
                }
            }
        }
        return TradeOrderExcelVO.flatten(projected, fields);
    }

    private final DataChangeLogDao logs;

    /** 只允许生产订单从授权档案带入快照。 */
    @Override
    @Transactional(readOnly = true)
    public TradeOrderVO productionSnapshots(Long itemId) {
        check(current() == PRODUCTION_ORDER && itemId != null && itemId > 0, "请选择生产订单款号");
        return snapshots.options(itemId);
    }

    @Override
    public List<OrderHistoryVO> history(Long id) {
        read(id,null);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1,100,false), query).stream()
                .map(v -> new OrderHistoryVO(v.getOccurTime(), v.getOperation())).toList();
    }

    /** 先按当前部门和创建人范围定位单头，历史不接受客户端的明细或人员主键。 */
    @Override
    @Transactional(readOnly = true)
    public PageResult<AdjustmentHistoryVO> adjustmentHistory(Long id, long pageNum, long pageSize) {
        check(current() == PRODUCTION_ORDER, "仅生产订单支持调整");
        return adjustments.page(read(id, null).getId(), pageNum, pageSize);
    }

    /** 调整仅在已审核、未财审阶段进行。更新单头时校验原版本，避免与财审并发。 */
    private TradeOrderEntity adjustmentOrder(OrderActionDTO input, boolean pending) {
        check(current() == PRODUCTION_ORDER, "仅生产订单支持调整");
        var row = read(input.getId(), input.getVersion());
        check("APPROVED".equals(row.getStatus()), "仅待财审生产订单可调整");
        check(pending == "PENDING".equals(row.getAdjustmentStatus()), "调整申请状态已变化，请刷新");
        for (var key : List.of("status", "adjustmentStatus", "adjustmentReason", "lines"))
            check(fields.canView("fabricPurchase", key), "缺少调整单据查看权");
        return row;
    }

    /** 原值和待审值均需可见，申请人还需对应原字段修改权。 */
    private void adjustmentAccess(String key, String proposed, boolean apply) {
        check(fields.canView("fabricPurchaseLine", key) && fields.canView("fabricPurchaseLine", proposed),
                "缺少调整明细查看权");
        if (apply) fields.requireEdit("fabricPurchaseLine", key);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "申请调整")
    public void applyAdjustment(ProductionAdjustmentDTO input) {
        var row = adjustmentOrder(input, false);
        check(!Boolean.TRUE.equals(row.getMaterialPlanApproved()), "请先撤审订单物料计划再调整 PO 或数量");
        fields.requireEdit("fabricPurchase", "adjustmentReason");
        fields.requireEdit("fabricPurchase", "lines");
        check(StringUtils.isNotBlank(input.getReason()), "请填写调整原因");
        var list = details(row.getId());
        var before = BeanUtil.copyList(list, OrderLineEntity.class);
        var indexed = list.stream().collect(Collectors.toMap(OrderLineEntity::getId, v -> v));
        for (var item : list) {
            item.setRequestedPo(null);
            item.setRequestedQuantity(null);
        }
        for (var change : input.getChanges()) {
            var item = indexed.remove(change.getId());
            check(item != null, "明细重复或不属于此单据");
            if (change.getPo() != null) {
                adjustmentAccess("po", "requestedPo", true);
                check(StringUtils.isNotBlank(change.getPo()), "调整后的 PO 不能为空");
                if (!change.getPo().strip().equals(item.getPo())) item.setRequestedPo(change.getPo().strip());
            }
            if (change.getQuantity() != null) {
                adjustmentAccess("quantity", "requestedQuantity", true);
                if (change.getQuantity().compareTo(item.getQuantity()) != 0) item.setRequestedQuantity(change.getQuantity());
            }
            check(item.getRequestedPo() != null || item.getRequestedQuantity() != null, "调整行未发生变化");
        }
        row.setAdjustmentStatus("PENDING");
        row.setAdjustmentReason(input.getReason().strip());
        row.setAdjustmentReply(null);
        // 先对副本按正式审批规则试算，不能把必然溢出的申请推进待审批。
        applyProposed(BeanUtil.copy(row, TradeOrderEntity.class), BeanUtil.copyList(list, OrderLineEntity.class));
        saveAdjustment(row, before, list, "申请调整");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审批调整",
            operationExpression = "#accept ? '通过调整' : '驳回调整'")
    public void reviewAdjustment(OrderActionDTO input, boolean accept) {
        var row = adjustmentOrder(input, true);
        if (!accept) {
            fields.requireEdit("fabricPurchase", "adjustmentReply");
            check(StringUtils.isNotBlank(input.getReason()), "请填写驳回说明");
            row.setAdjustmentReply(input.getReason().strip());
        }
        var list = details(row.getId());
        boolean found = false;
        for (var item : list) {
            if (item.getRequestedPo() != null) {
                adjustmentAccess("po", "requestedPo", false);
                found = true;
            }
            if (item.getRequestedQuantity() != null) {
                adjustmentAccess("quantity", "requestedQuantity", false);
                found = true;
            }
        }
        check(found, "没有待处理明细");
        row.setAdjustmentStatus(accept ? "ACCEPTED" : "REJECTED");
        var before = BeanUtil.copyList(list, OrderLineEntity.class);
        if (accept) {
            demand.guard(row, list);
            applyProposed(row, list);
        }
        saveAdjustment(row, before, list, accept ? "通过调整" : "驳回调整");
    }

    /** 已获双端授权 -> 校验销售来源、生产状态与下游占用 -> 重算并按版本保存。 */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "销售调整同步生产")
    public void synchronizeSale(OrderActionDTO input, Long lineId, java.math.BigDecimal value, boolean quantity) {
        check(current() == PRODUCTION_ORDER && orders.hasSalesOrigin(input.getId()), "生产单无销售关联");
        var row = read(input.getId(), input.getVersion());
        check(Set.of("DRAFT", "APPROVED").contains(row.getStatus())
                && !"PENDING".equals(row.getAdjustmentStatus()), "生产单已财审、结案或正在审批，无法联动");
        check(!Boolean.TRUE.equals(row.getMaterialPlanApproved()), "订单物料计划已审核，无法直接同步销售调整");
        var key = quantity ? "quantity" : "price";
        check(fields.canView("fabricPurchase", "lines") && fields.canView("fabricPurchaseLine", key)
                && fields.canView("fabricPurchaseLine", "itemId"), "无权查看关联生产明细");
        fields.requireEdit("fabricPurchase", "lines");
        fields.requireEdit("fabricPurchaseLine", key);
        var list = details(row.getId());
        var original = BeanUtil.copyList(list, OrderLineEntity.class);
        demand.guard(row, list);
        var line = list.stream().filter(item -> lineId.equals(item.getId())).findFirst().orElse(null);
        check(line != null, "生产关联明细已变化");
        if (quantity) line.setQuantity(value);
        else line.setPrice(value);
        OrderRules.calculate(row, list, true);
        // 保留最近一次调整申请，严禁将历史 requestedPo、requestedQuantity 再次追加为本次审批。
        if (quantity && "APPROVED".equals(row.getStatus())) {
            var approval = BeanUtil.copy(row, TradeOrderEntity.class);
            approval.setAdjustmentReason("销售订单审核后调量");
            approval.setAdjustmentReply(null);
            var proposed = BeanUtil.copy(line, OrderLineEntity.class);
            proposed.setRequestedPo(null);
            proposed.setRequestedQuantity(value);
            var prior = original.stream().filter(item -> lineId.equals(item.getId())).findFirst().orElseThrow();
            adjustments.append(approval, row.getVersion(), prior, proposed, "销售调量同步");
        }
        saveAdjustment(row, original, list, null);
    }

    /** 将本次申请作用到传入的行上，试算与接受共用同一个金额算法。 */
    static void applyProposed(TradeOrderEntity row, List<OrderLineEntity> list) {
        for (var item : list) {
            if (item.getRequestedPo() != null) item.setPo(item.getRequestedPo());
            if (item.getRequestedQuantity() != null) item.setQuantity(item.getRequestedQuantity());
        }
        OrderRules.calculate(row, list, true);
    }

    /** 先占用单据版本，再更新变更行并追加原始值与申请值。任何失败均回滚整单。 */
    private void saveAdjustment(TradeOrderEntity row, List<OrderLineEntity> before,
                                List<OrderLineEntity> list, String operation) {
        RequestUtil.verifyCurrentSession();
        var version = row.getVersion();
        check(updateCurrent(row, row.getStatus()) == 1, "单据已变更，请刷新");
        for (int i = 0; i < list.size(); i++) {
            var item = list.get(i);
            var prior = before.get(i);
            if (operation != null && (item.getRequestedPo() != null || item.getRequestedQuantity() != null))
                adjustments.append(row, version, prior, item, operation);
            if (item.equals(prior)) continue;
            item.setUpdateBy(null);
            item.setUpdateTime(null);
            check(lines.update(item, Wrappers.lambdaUpdate(OrderLineEntity.class)
                    .eq(OrderLineEntity::getOrderId, row.getId()).eq(OrderLineEntity::getId, item.getId())) == 1,
                    "调整明细已变更，请刷新");
        }
    }
}
