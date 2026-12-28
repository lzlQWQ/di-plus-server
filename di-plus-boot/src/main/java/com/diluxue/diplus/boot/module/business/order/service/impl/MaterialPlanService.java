package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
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
import org.springframework.transaction.annotation.Isolation;
import org.springframework.beans.factory.ObjectProvider;
import jakarta.annotation.Resource;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import static java.math.BigDecimal.ZERO;

/** 由单据冻结的 BOM 实时展开订单用量。无库存时不推算库存或可承诺数量。 */
@Service
@RequiredArgsConstructor
public class MaterialPlanService {
    @Resource
    private AutomationService automation;
    @Resource
    private MaterialItemDao materialItems;
    @Resource
    private PurchaseAutomation purchases;
    @org.springframework.beans.factory.annotation.Autowired
    private ObjectProvider<MaterialPlanService> self;
    @org.springframework.beans.factory.annotation.Autowired
    private ObjectProvider<SupplyService> supply;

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

    /**
     * 生产审核已写入并持有单头锁。若启用独立审批，由计划审核成功后触发采购，避免执行两次。
     * @param row 刚审核通过的生产单
     */
    void onProductionApproved(TradeOrderEntity row) {
        boolean review = automation.get(OrderBomPolicies.APPROVAL);
        if (review && !automation.get(OrderBomPolicies.AUTO_APPROVE)) return;
        boolean reserve = !review && (automation.get(OrderBomPolicies.HOLD) || automation.get(OrderBomPolicies.TRANSIT));
        if (!review && !reserve && !automation.get(OrderBomPolicies.PURCHASE)) return;
        check(current() == PRODUCTION_ORDER && "APPROVED".equals(row.getStatus())
                && DemandLedger.allowed("order:productionorder:approve"), "没有生产订单审核权限");
        if (!review && !reserve && !matchesType(row)) return;
        if (!bom.exists(Wrappers.lambdaQuery(ProductionBomEntity.class).eq(ProductionBomEntity::getOrderId, row.getId()))) return;
        if (review) {
            RequestUtil.requireOpenRoute("PUT /openapi/order/material-plan/approve");
            var input = new OrderActionDTO();
            input.setId(row.getId());
            input.setVersion(row.getVersion());
            self.getObject().review(input, true);
            return;
        }
        afterReview(row, demandForReview(row));
    }

    /**
     * 校验计划权限和生产范围 → 锁定版本 → 核对整单需求或下游占用 → 更新并在同一事务转采购。
     * @param input 计划所在生产单的主键和页面版本
     * @param approve 审核为 true，撤审为 false
     * @return 计划主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "物料计划审核",
            operationExpression = "#approve ? '审核订单物料计划' : '撤审订单物料计划'")
    public String review(OrderActionDTO input, boolean approve) {
        check(current() == PRODUCTION_ORDER && DemandLedger.allowed("order:productionorder:query")
                && DemandLedger.allowed("order:materialplan:query")
                && DemandLedger.allowed(approve ? "order:materialplan:approve" : "order:materialplan:unapprove")
                && fields.canView("materialPlan", "approvalRequired") && fields.canView("materialPlan", "approved")
                && fields.canView("productionOrder", "status") && fields.canView("productionOrder", "orderNo")
                && fields.canView("materialPlan", "orderNo"), "缺少物料计划审核操作或状态查看权限");
        check(!approve || automation.get(OrderBomPolicies.APPROVAL), "公司未启用计划审核");
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .eq(TradeOrderEntity::getId, input.getId())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED");
        var row = orders.selectOne(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId).last("FOR UPDATE"));
        check(row != null && row.getVersion().equals(input.getVersion()) && !Boolean.valueOf(approve).equals(row.getMaterialPlanApproved()),
                "计划状态或版本已变化，或不在可操作范围内，请刷新");
        check(!"PENDING".equals(row.getAdjustmentStatus()), "请先处理生产订单调整申请");
        List<MaterialPlanLineVO> lines = List.of();
        if (approve) {
            lines = demandForReview(row);
        } else {
            // 所有部门的有效占用都需要保护，错误中不披露关联单据内容。
            var used = ledger.balances(Set.of(row.getId()), null, true);
            check(used.pending.isEmpty() && used.purchased.isEmpty(), "请先释放计划关联申购和采购占用");
            check(used.offsets.isEmpty(), "请先释放计划关联库存及在途抵扣");
        }
        RequestUtil.verifyCurrentSession();
        var condition = Wrappers.lambdaUpdate(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getId, row.getId()).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .eq(TradeOrderEntity::getMaterialPlanApproved, !approve).eq(TradeOrderEntity::getStatus, row.getStatus());
        row.setMaterialPlanApproved(approve);
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        check(orders.update(row, scopes.update(condition, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)) == 1,
                "计划已被修改，请刷新");
        if (approve) afterReview(row, lines);
        return row.getId().toString();
    }

    /** 先按已存在的占用取净需求，再分配批次和在途，最后由采购重新查询实际占用。 */
    private void afterReview(TradeOrderEntity row, List<MaterialPlanLineVO> lines) {
        boolean hold = automation.get(OrderBomPolicies.HOLD);
        boolean transit = automation.get(OrderBomPolicies.TRANSIT);
        if (hold || transit) {
            check(!hold || DemandLedger.allowed("order:materialplan:autoHold"), "缺少计划自动抵扣库存权限");
            check(!transit || DemandLedger.allowed("order:materialplan:autoTransit"), "缺少计划自动抵扣在途权限");
            check(DemandLedger.allowed("order:materialplan:transfer") && DemandLedger.allowed("order:productionorder:transfer")
                    && fields.canView("productionOrder", "orderDate") && fields.canView("productionOrderBom", "accessoryFlag")
                    && refs.productionSourceKeys(true).containsAll(List.of("bom.specName", "bom.colorNumber", "bom.unitName"))
                    && List.of("itemName", "sourceOrderNo", "accessoryFlag", "spec", "color", "colorCode", "unitName",
                    "pendingQty", "purchasedQty", "remainingQty", "offsetQty", "purchaseClosed").stream()
                    .allMatch(key -> fields.canView("materialPlanLine", key)), "缺少自动抵扣的转单或来源查看权限");
            var totals = ledger.balances(Set.of(row.getId()), null, true);
            for (var line : lines) {
                var key = new DemandLedger.Key(line.getSourceBomId(), line.getSourceLineIds().getFirst());
                line.setRemainingQty(Boolean.TRUE.equals(line.getPurchaseClosed()) ? ZERO
                        : line.getPlannedQty().subtract(totals.occupied(key)).max(ZERO));
            }
            supply.getObject().reservePlan(row, lines);
        }
        if (automation.get(OrderBomPolicies.PURCHASE) && matchesType(row)) purchase(row, lines);
    }

    /** 使用齐料查询相同的整单可见性和适用条件，禁止只按当前页面筛选结果审核。 */
    private List<MaterialPlanLineVO> demandForReview(TradeOrderEntity row) {
        RequestUtil.requireOpenRoute("GET /openapi/order/material-plan/page");
        check(DemandLedger.allowed("order:materialplan:query") && DemandLedger.allowed("order:productionorder:query"),
                "缺少生产订单或物料计划查询权限");
        var plan = completeDemand(Set.of(row.getId())).get(row.getId());
        check(plan != null, "请核对整张计划的 BOM、物料、款色码、用量和生产订单查看权限");
        check(!plan.getLines().isEmpty(), "没有适用的订单用料，请核对 PO、款色和款码");
        return plan.getLines();
    }

    /** 适用范围沿用订单类型字典，未知的自定义类型不自动下单。 */
    private boolean matchesType(TradeOrderEntity row) {
        check(fields.canView("productionOrder", "orderType"), "缺少生产订单类型查看权限");
        var scope = automation.get(OrderBomPolicies.SCOPE);
        return switch (StringUtils.defaultIfBlank(row.getOrderType(), "订单")) {
            case "订单" -> "0".equals(scope) || "2".equals(scope);
            case "板单" -> "1".equals(scope) || "2".equals(scope);
            default -> false;
        };
    }

    /**
     * 锁定实际占用 → 逐款色码扣除申购、在途和库存抵扣 → 按面辅料及供应商拆分采购。
     * @param row 已审核并持有写锁的生产单
     * @param lines 整单可见且已核对来源的毛需求
     */
    private void purchase(TradeOrderEntity row, List<MaterialPlanLineVO> lines) {
        check(DemandLedger.allowed("order:materialplan:autoPurchase"), "缺少计划自动转采购权限");
        check(DemandLedger.allowed("order:materialplan:transfer") && DemandLedger.allowed("order:productionorder:transfer"),
                "缺少生产订单或物料计划转单权限");
        check(fields.canView("productionOrder", "orderDate") && fields.canView("productionOrder", "deliveryDate")
                && fields.canView("materialPlan", "deliveryDate") && fields.canView("productionOrderBom", "accessoryFlag")
                && refs.productionSourceKeys(true).containsAll(List.of("styleCode", "bom.specName", "bom.colorNumber", "bom.unitName"))
                && List.of("sourceOrderNo", "styleCode", "po", "orderColor", "orderColorCode", "orderSize", "orderQty",
                "singleQty", "lossRate", "accessoryFlag", "spec", "color", "colorCode", "unitName", "remainingQty",
                "pendingQty", "purchasedQty", "offsetQty", "purchaseClosed").stream()
                .allMatch(key -> fields.canView("materialPlanLine", key)),
                "缺少订单日期、物料规格、用量或计划占用字段查看权限");
        var totals = ledger.balances(Set.of(row.getId()), null, true);
        boolean approve = automation.get(OrderBomPolicies.APPROVE_PURCHASE);
        for (var target : List.of(FABRIC_PURCHASE, ACCESSORY_PURCHASE)) {
            var drafts = new ArrayList<OrderLineAddDTO>();
            for (var source : lines) {
                check(source.getAccessoryFlag() != null, "请确认订单用料的面辅料类型");
                if (source.getAccessoryFlag() != target.accessory()) continue;
                var line = purchaseLine(row, source, totals);
                if (line != null) drafts.add(line);
            }
            if (drafts.isEmpty()) continue;
            var suppliers = suppliersFor(target, drafts.stream().map(OrderLineAddDTO::getItemId).collect(Collectors.toSet()));
            // 旧料单仅对已指定供应商的行自动采购，其他行仍保留在计划供人工选供方。
            var groups = drafts.stream().filter(line -> suppliers.containsKey(line.getItemId()))
                    .collect(Collectors.groupingBy(line -> suppliers.get(line.getItemId()),
                    TreeMap::new, Collectors.toList()));
            for (var group : groups.entrySet()) {
                var items = group.getValue();
                // 目标单据最多 500 行，保持生产行顺序及原始来源键，不能把超出的行丢弃。
                for (int start = 0; start < items.size(); start += 500) {
                    var draft = new TradeOrderAddDTO();
                    draft.setPartyId(group.getKey());
                    draft.setOrderDate(row.getOrderDate());
                    draft.setDeliveryDate(row.getDeliveryDate());
                    draft.setLines(items.subList(start, Math.min(items.size(), start + 500)));
                    purchases.create(target, draft, approve);
                }
            }
        }
    }

    /** 供应商 ID 随档案的供应商名称授权。无关联时不按名称推断交易对象。 */
    private Map<Long, Long> suppliersFor(OrderKind target, Set<Long> ids) {
        var archive = MaterialArchive.of(target.accessory());
        check(DemandLedger.allowed(archive.permission + "query")
                && List.of("supplierName", "processUnitId", "colors", "specifications").stream()
                .allMatch(key -> fields.canView(archive.resource, key)), "缺少物料供应商、规格颜色或工艺单位查看权限");
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                .select(MaterialItemEntity::getId, MaterialItemEntity::getSupplierId)
                .eq(MaterialItemEntity::getAccessoryFlag, target.accessory()).eq(MaterialItemEntity::getDisabledFlag, false)
                .in(MaterialItemEntity::getId, ids).orderByAsc(MaterialItemEntity::getId);
        var rows = materialItems.selectList(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId).last("FOR SHARE"));
        check(rows.size() == ids.size(), "自动采购要求物料启用且可见，请核对物料档案");
        return rows.stream().filter(item -> item.getSupplierId() != null)
                .collect(Collectors.toMap(MaterialItemEntity::getId, MaterialItemEntity::getSupplierId));
    }

    /** 每个 BOM 和生产行只能使用一次净需求。价格通过采购单现行匹配规则确定，避免使用成本快照。 */
    static OrderLineAddDTO purchaseLine(TradeOrderEntity row, MaterialPlanLineVO source, DemandLedger.Balances totals) {
        if (Boolean.TRUE.equals(source.getPurchaseClosed())) return null;
        var key = new DemandLedger.Key(source.getSourceBomId(), source.getSourceLineIds().getFirst());
        var remaining = source.getPlannedQty().subtract(totals.occupied(key));
        if (remaining.signum() <= 0) return null;
        var line = new OrderLineAddDTO();
        line.setSourceOrderId(row.getId());
        line.setSourceOrderVersion(row.getVersion());
        line.setProductionNo(row.getOrderNo());
        line.setSourceBomId(source.getSourceBomId());
        line.setSourceLineIds(source.getSourceLineIds());
        line.setItemId(source.getItemId());
        // 库存抵扣列保留十位小数，去掉数据库补零，真实超过八位的差额仍由采购校验拒绝。
        line.setQuantity(remaining.setScale(Math.max(0, remaining.stripTrailingZeros().scale())));
        line.setSpec(source.getSpec());
        line.setColor(source.getColor());
        line.setColorCode(source.getColorCode());
        line.setUnitName(source.getUnitName());
        line.setStyleCode(source.getStyleCode());
        line.setOrderQty(source.getOrderQty());
        line.setSingleQty(source.getSingleQty());
        line.setLossRate(source.getLossRate());
        line.setPo(source.getPo());
        line.setOrderColor(source.getOrderColor());
        line.setOrderColorCode(source.getOrderColorCode());
        line.setOrderSize(source.getOrderSize());
        return line;
    }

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
        if (query.getProcessingMode() != null) {
            // 按原计划范围分批扫描，只有已授权明细参与计数和排序。每次仅向客户端返回一个结果页。
            var selected = new ProcessingPlanPage(query, keys, fields);
            var scope = scopes.query(filter.select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getVersion)
                    .orderByDesc(TradeOrderEntity::getId), PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId);
            for (int batch = 1; ; batch++) {
                var headers = new LinkedHashMap<Long, MaterialPlanVO>();
                var records = orders.selectPage(new Page<>(batch, 100, false), scope).getRecords();
                for (var row : records) {
                    var header = new MaterialPlanVO();
                    header.setId(row.getId());
                    header.setOrderNo(row.getOrderNo());
                    header.setVersion(row.getVersion());
                    headers.put(row.getId(), header);
                }
                if (!headers.isEmpty()) expand(headers, keys, query, null, false, selected);
                if (records.size() < 100) return selected.result();
            }
        }
        // 原单头查询仍只接受单号与交货日期，明细条件不得落到单头 SQL。
        var headerKeys = Set.of("orderNo", "deliveryDate");
        check((query.getHeaderSort() == null || headerKeys.contains(query.getHeaderSort().getField()))
                && (query.getHeaderFilters() == null || query.getHeaderFilters().stream()
                .allMatch(item -> headerKeys.contains(item.getField()))), "单头不支持该明细条件");
        var columns = new HashMap<String,SFunction<TradeOrderEntity,?>>();
        columns.put("orderNo",TradeOrderEntity::getOrderNo);
        if (fields.canView("productionOrder","deliveryDate")) columns.put("deliveryDate",TradeOrderEntity::getDeliveryDate);
        PageUtil.applyHeaders(query,filter,columns).orderByDesc(TradeOrderEntity::getId);
        query.setSortItemList(null);
        Page<TradeOrderEntity> page = orders.selectPage(PageUtil.convert2PageQuery(query),
                scopes.query(filter, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId));
        var output = new LinkedHashMap<Long,MaterialPlanVO>();
        Boolean required = fields.canView("materialPlan", "approvalRequired") ? automation.get(OrderBomPolicies.APPROVAL) : null;
        boolean seeApproval = fields.canView("materialPlan", "approved");
        for (var record : page.getRecords()) {
            var header = new MaterialPlanVO();
            header.setApprovalRequired(required);
            if (seeApproval) header.setApproved(record.getMaterialPlanApproved());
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
        return expand(headers, keys, query, materialId, completeOnly, null);
    }

    /** 加工选择器与常规计划复用可见范围和款色尺码匹配，仅处理毛需求时跳过占用台账。 */
    private Set<Long> expand(Map<Long,MaterialPlanVO> headers, Set<String> keys, MaterialPlanQueryDTO query,
                            Long materialId, boolean completeOnly, ProcessingPlanPage selectedPage) {
        // 档案反查仅需标记已命中单头的主键。
        var matched = new HashSet<Long>();
        var ids = headers.keySet();
        var materials = bom.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .in(ProductionBomEntity::getOrderId,ids)
                .eq(materialId!=null,ProductionBomEntity::getMaterialId,materialId)
                .eq(query.getAccessoryFlag()!=null,ProductionBomEntity::getAccessoryFlag,query.getAccessoryFlag())
                .orderByDesc(selectedPage != null, ProductionBomEntity::getOrderId)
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
        var balances = materialId == null && !completeOnly && selectedPage == null ? ledger.balances(ids,null,false) : null;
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
                if (selectedPage != null) {
                    // 逐行送入当前汇总组或有界排序堆，禁止把所有订单需求累积到单头。
                    selectedPage.accept(header, detail, material);
                    continue;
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
            line.setPurchaseClosed(m.getClosedByPurchaseId() != null);
            // 进度只读取实际满足量，不将抵扣、采购草稿当成到料。
            if (balances == null) return line;
            line.setPendingQty(balances.pending.getOrDefault(key,ZERO));
            line.setPurchasedQty(balances.purchased.getOrDefault(key,ZERO));
            line.setOffsetQty(balances.offsets.getOrDefault(key,ZERO));
            line.setIssuedQty(balances.issued.getOrDefault(key,ZERO));
            line.setRemainingQty(m.getClosedByPurchaseId() == null ? gross.subtract(balances.occupied(key)).max(ZERO) : ZERO);
        }
        return line;
    }
}
