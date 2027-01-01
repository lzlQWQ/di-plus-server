package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.boot.module.business.basic.contract.service.BasicAgreementService;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.ProcessingService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import java.math.BigDecimal;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseMaterialPolicies;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.task.constant.OrderApprovalAction;
import com.diluxue.diplus.boot.module.business.task.dao.OrderApprovalDao;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderApprovalEntity;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.TradeOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.AdjustmentHistoryQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.service.*;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.period.dao.ApsPeriodDao;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.period.service.ApsPeriodService;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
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
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import jakarta.annotation.Resource;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.*;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 按单头范围、单据类型及版本统一约束主从写入与状态流转。 */
@Service
@RequiredArgsConstructor
public class TradeOrderServiceImpl implements TradeOrderService {
    @jakarta.annotation.Resource
    private BasicAgreementService agreements;
    @Resource
    private OrderApprovalDao approvalEvents;
    @Resource
    private ObjectProvider<TransportService> transport;
    @Resource
    private AutomationService closureSettings;
    @Resource
    private ProductItemPolicyService itemPolicy;
    @Resource
    private com.diluxue.diplus.boot.module.business.mps.service.MpsService mpsService;
    @Resource
    private MaterialPlanService materialPlans;
    @jakarta.annotation.Resource
    private PageDesignService pageFields;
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
    private SrmSelectionService selection;
    @Resource
    private PurchaseAutomation purchases;
    @Resource
    private PurchaseReview purchaseReview;

    @Resource
    private ApsPeriodService apsPeriodService;

    @Resource
    private ApsPeriodDao apsPeriodDao;

    @Resource
    private ApsWorkflowDao apsWorkflowDao;

    @Resource
    private ApsNodeDao apsNodeDao;

    /** 标记当前线程正处于整批导入事务内，区分导入方案重验与网页选方案操作权。 */
    private static final ThreadLocal<Boolean> IMPORTING = new ThreadLocal<>();

    /** 重排预览与保存必须具备查看权的单头日期、周期天数与方案字段列表。 */
    private static final List<String> SCHEDULE_HEADER_VIEW_FIELDS = List.of(
            "orderDate", "plannedOfflineDate", "exFactoryDate", "deliveryDate", "cycleDays", "periodName");

    /** 供同包单元测试装配排产与动态字段依赖，保持既有 16 参构造签名向后兼容。 */
    void bindApsDependencies(ApsPeriodService apsPeriodService, ApsPeriodDao apsPeriodDao,
                             ApsWorkflowDao apsWorkflowDao, ApsNodeDao apsNodeDao,
                             PageDesignService pageFields) {
        this.apsPeriodService = apsPeriodService;
        this.apsPeriodDao = apsPeriodDao;
        this.apsWorkflowDao = apsWorkflowDao;
        this.apsNodeDao = apsNodeDao;
        if (pageFields != null) {
            this.pageFields = pageFields;
        }
    }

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
    @Resource
    private SampleService sampleService;

    private LambdaQueryWrapper<TradeOrderEntity> scope(TradeOrderQueryDTO query) {
        if (query.getPartyId() != null) refs.requireParty(query.getPartyId());
        var itemIds = StringUtils.isBlank(query.getItemKeyword()) ? List.<Long>of()
                : refs.matchingItems(query.getItemKeyword().strip());
        var sourceScope = current() != PRODUCTION_ORDER && StringUtils.isNotBlank(query.getPo())
                && refs.productionSourceKeys().contains("po") ? resolver.resolve(PRODUCTION_ORDER.scope) : null;
        // 生产订单先解析关联排产周期的读权限与读范围，确保计数、关键词、表头筛选、排序与导出共用同一方案名可见规则。
        boolean canReadPeriod = current() == PRODUCTION_ORDER
                && hasPermission(ApsPeriodEntity.PERM_QUERY)
                && fields.canView(ApsPeriodEntity.RESOURCE, "name");
        ResolvedDataScope periodScope = canReadPeriod ? resolver.read(DataScopeTypeEnum.APS_PERIOD) : null;
        // 先校验动态字段可见性、可筛选性与值类型，再与单头范围共同参与计数、分页和导出。
        var wrapper = query.toWrapper(itemIds, sourceScope, periodScope, canReadPeriod)
                .eq(TradeOrderEntity::getKind, current().name());
        if (StringUtils.isNotBlank(query.getExtensionFilter())) {
            for (var filter : pageFields.filters(current().resource, query.getExtensionFilter())) {
                applyExtensionFilter(wrapper, current().resource, filter);
            }
        }
        // 抄送按当前身份过滤，不能由请求指定收件人，且必须保留原单范围。
        if (Boolean.TRUE.equals(query.getCopiedToMe())) {
            check(!Boolean.TRUE.equals(query.getApprovalOnly()), "抄送与审批待办请分开查询");
            check(DemandLedger.allowed("order:task:query") && DemandLedger.allowed("order:task:approval")
                    && fields.canView("tradeApproval", "action") && fields.canView(current().resource, "status")
                    && fields.canView(current().resource, "orderNo"), "请检查审批及原单查看权限");
            // 开放应用必须能够读取审批轨迹，分页与导出共用本条件。
            RequestUtil.requireOpenRoute("GET /openapi/order/task/approvals/{id}");
            wrapper.exists("SELECT 1 FROM trade_order_approval ta WHERE ta.copy_user_id={0} AND ta.order_id=trade_order.id",
                    RequestUtil.getRequestUserId());
            return scopes.query(wrapper, current().scope, TradeOrderEntity::getDepartmentId);
        }
        // 审批队列采用原单审核动作的可写范围，不能把关联只读记录计入待办。
        if (Boolean.TRUE.equals(query.getApprovalOnly())) {
            var kind = current();
            String permission = "order:" + kind.resource.toLowerCase(Locale.ROOT) + ":";
            check(DemandLedger.allowed(permission + "query") && DemandLedger.allowed(permission + "approve")
                    && fields.canView(kind.resource, "status") && fields.canView(kind.resource, "orderNo"),
                    "请检查当前单据的查询、审核、单号和状态权限");
            // 采购已提交时仍需可达。未强制提交时历史提交单也须纳入队列。
            // 同版驳回仅在原单重启后回到待办。失败记录仍要保留供显式重试，抄送不改变结论。
            wrapper.notExists("SELECT 1 FROM trade_order_approval ta WHERE ta.order_id=trade_order.id "
                    + "AND ta.order_version=trade_order.version AND ta.action={0} "
                    + "AND NOT EXISTS (SELECT 1 FROM trade_order_approval newer WHERE newer.order_id=ta.order_id "
                    + "AND newer.revision>ta.revision AND newer.action<>{1})",
                    OrderApprovalAction.REJECT.name(), OrderApprovalAction.COPY.name());
            if (kind == FABRIC_PURCHASE || kind == ACCESSORY_PURCHASE) {
                if (purchaseReview.requiresSubmit()) wrapper.eq(TradeOrderEntity::getStatus, "SUBMITTED");
                else wrapper.in(TradeOrderEntity::getStatus, "DRAFT", "SUBMITTED");
            } else if (kind.requisition()) {
                if (purchases.requiresRequisitionSubmit()) wrapper.eq(TradeOrderEntity::getStatus, "SUBMITTED");
                else wrapper.in(TradeOrderEntity::getStatus, "DRAFT", "SUBMITTED");
            } else wrapper.eq(TradeOrderEntity::getStatus, "DRAFT");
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
        // 通用编辑沿用版本条件更新。
        return read(id, version, display, false);
    }

    /** 复核原始权限 -> 审批动作在原单锁内读取同版实例 -> 核对用户提交版本。 */
    private TradeOrderEntity read(Long id, Integer version, boolean display, boolean approval) {
        // 写入时在同一条 UPDATE 中复核原版本，竞争失败整批回滚。
        var w = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, current().name()).eq(TradeOrderEntity::getId, id);
        var row = orders.selectOne(display ? scopes.read(w,current().scope,TradeOrderEntity::getDepartmentId)
                : scopes.query(w, current().scope, TradeOrderEntity::getDepartmentId).last(approval, "FOR UPDATE"));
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
        // 只在生产单反结案时清空触发依据，避免其他入口的局部更新意外擦除历史归属。
        if (current() == PRODUCTION_ORDER && "CLOSED".equals(expectedStatus) && "FINANCED".equals(row.getStatus())) {
            condition.set(TradeOrderEntity::getStockCloseKind, null).set(TradeOrderEntity::getStockCloseRatio, null);
        }
        return scopes.update(condition, current().scope, TradeOrderEntity::getDepartmentId);
    }

    /** 修改人和时间由统一填充器取当次会话，不能沿用刚查询出的旧审计值。 */
    private int updateCurrent(TradeOrderEntity row, String expectedStatus) {
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        // 状态和版本同时匹配才允许更新，冲突时由调用方回滚关联事务。
        return orders.update(row, writable(row, expectedStatus));
    }

    /**
     * 在申购范围内锁定原单并推进版本，失败时随所有采购单一起回滚。
     * 执行流程：来源和权限校验 -> 加锁比对版本 -> 分供应商建单。
     * @param input 已校验的选行与版本
     * @return 新建采购单主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "按供应商转采购")
    public List<String> purchaseBySupplier(RequisitionPurchaseDTO input) {
        purchases.requireTransfer();
        var row = demand.lockHeaders(Set.of(input.getId()), current()).get(0);
        check(Set.of("APPROVED", "FINANCED").contains(row.getStatus()) && row.getVersion().equals(input.getVersion()),
                "申购已变更或未审核，请刷新后重新选单");
        RequestUtil.verifyCurrentSession();
        check(updateCurrent(row, row.getStatus()) == 1, "申购已变更，请刷新后重新选单");
        return purchases.purchaseBySupplier(row, details(row.getId()), input.getLines());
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
        // 仅提供表单锁定标识，生产订单不得借此读取其他部门的样品信息。
        if (current() == PRODUCTION_ORDER && orders.sampleOrigin(id)!=null) result.setSampleLinked(true);
        if (current() == PRODUCTION_ORDER && refs.canReadOrderSku()
                && (Boolean.TRUE.equals(result.getSampleLinked()) || orders.hasSalesOrigin(id))) {
            result.setSkuSelectionLocked(true);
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
        if (current() == PRODUCTION_ORDER && fields.canView("fabricPurchase", "status")) {
            for (int i = 0; i < result.size(); i++)
                result.get(i).setProductionReview(ProductionReviewVO.from(rows.get(i).getProductionReviews()));
        }
        if (detail || !includeLines) pageFields.fill(current().resource, result);
        users.fillAuditNames(result, current().resource, detail);
        fillFinanceNames(result, detail);
        var referenceAccess = refs.accessFor(result);
        // 生产订单按来源周期查询权、名称查看权与 APS_PERIOD 读范围裁剪已绑定方案，未绑定历史纯文本不受影响
        if (current() == PRODUCTION_ORDER) {
            protectBoundPeriods(result);
        }
        Map<Long, List<OrderLineVO>> grouped = Map.of();
        if (!includeLines && !result.isEmpty() && fields.canView("fabricPurchase", "lines")) fillSummaries(result);
        if (includeLines && !result.isEmpty() && fields.canView("fabricPurchase", "lines")) {
            var children = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                    .in(OrderLineEntity::getOrderId, result.stream().map(TradeOrderVO::getId).toList())
                    .orderByAsc(OrderLineEntity::getOrderId, OrderLineEntity::getPositionNo));
            var ids = children.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet());
            var visible = fields.canView("fabricPurchaseLine","itemId") ? refs.items(ids,false).keySet() : Set.of();
            boolean readSkus = current() == PRODUCTION_ORDER && refs.canReadOrderSku();
            var skus = readSkus ? refs.visibleOrderSkus(children) : Map.<Long, Long>of();
            var salesSkus = readSkus ? refs.salesSkuBarcodes(children) : Map.<Long, String>of();
            var sourceIds = children.stream().map(OrderLineEntity::getSourceOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
            Set<String> keys = sourceIds.isEmpty() ? Set.of() : refs.productionSourceKeys();
            var sources = visibleSources(sourceIds, keys);
            var styleAccess = bindings.visibleStyles(children, sources.keySet(), keys);
            grouped = new HashMap<>();
            for (var child : children) {
                var line = BeanUtil.copy(child, OrderLineVO.class);
                if (!current().requisition()) {
                    line.setSuggestedSupplierId(null);
                    line.setSuggestedSupplierName(null);
                    line.setCuttingPlanId(null);
                    line.setCuttingPlanVersion(null);
                    line.setCuttingPlanNo(null);
                }
                if (child.getSourceOrderId() != null) {
                    var allowed = sources.containsKey(child.getSourceOrderId()) ? keys : Set.<String>of();
                    protectSource(line, allowed, styleAccess.contains(child.getId()));
                }
                if (line.getSourceLineIds() == null || !fields.canView("fabricPurchaseLine","productionNo")
                        || !fields.canView("fabricPurchaseLine","quantity")) line.setDemandShares(null);
                if (!fields.canView("fabricPurchaseLine", "po")) line.setRequestedPo(null);
                if (!fields.canView("fabricPurchaseLine", "quantity")) line.setRequestedQuantity(null);
                // 仅原款和原规格均可核验时返回。历史未选与无权查看不能使用同一展示值。
                if (readSkus && visible.contains(line.getItemId())) {
                    line.setSkuRecorded(OrderReferences.skuRecorded(child, skus));
                    line.setSalesSkuBarcode(salesSkus.get(child.getId()));
                }
                if (!Boolean.TRUE.equals(line.getSkuRecorded())) {
                    line.setSkuId(null);
                    line.setSkuVersion(null);
                    line.setSkuBarcode(null);
                }
                if (!visible.contains(line.getItemId())) {
                    line.setItemId(null);
                    line.setItemName(null);
                    line.setItemCode(null);
                }
                grouped.computeIfAbsent(child.getOrderId(), ignored -> new ArrayList<>()).add(line);
            }
            demand.decorate(children,grouped);
            if (current().requisition()) refs.decorateSuggestedSuppliers(grouped.values());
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
        if (input.getSuggestedSupplierId() != null) fields.requireEdit("fabricPurchaseLineCreate", "suggestedSupplierId");
        if (input.getCuttingPlanId() != null || input.getCuttingPlanVersion() != null)
            fields.requireEdit("fabricPurchaseLineCreate", "cuttingPlanId");
        // 绑定加工单必须单独授权，创建后不允许覆盖该字段。
        if (input.getProcessingLineId() != null) fields.requireEdit("fabricPurchaseLineCreate","processingLineId");
        if (input.getSkuId() != null || input.getSkuVersion() != null) {
            check(current() == PRODUCTION_ORDER && input.getSkuId() != null && input.getSkuVersion() != null,
                    "生产明细选用规格须同时提供主键和版本");
            fields.requireEdit("productionOrderLineCreate", "skuId");
        }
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
        // 新增明细和复制已有配码都要重新核验本单的英文颜色新增权。
        if (!fields.canEdit("fabricPurchaseLineCreate", "colorNameEn")) row.setColorNameEn(null);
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

    /**
     * 执行流程：核对应用与个人权限 -> 锁定样品原单和版本 -> 保存订单及明细 -> 建立占用。
     * 仅保存草稿，沿用普通生产订单审批与后续制单流程。
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String createFromSample(Long sampleOrderId, Integer sampleOrderVersion, TradeOrderAddDTO input) {
        return createFromSample(sampleOrderId, sampleOrderVersion, input, null);
    }

    /** 锁内核对所选技术组，再通过原新增服务保存快照和转产时的样单版本。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String createFromSample(Long sampleOrderId, Integer sampleOrderVersion, TradeOrderAddDTO input, String sampleSections) {
        // 目标按实际控制器固定，应用必须另获目标建单权。
        check(current()==PRODUCTION_ORDER, "样品转产仅支持生产订单");
        RequestUtil.requireOpenRoute("POST /openapi/order/production-order");
        boolean sampleBom = false;
        if (sampleSections == null) {
            sampleService.lockForProduction(sampleOrderId, sampleOrderVersion, input);
        } else {
            sampleBom = sampleService.lockForProduction(sampleOrderId, sampleOrderVersion, input, sampleSections);
        }
        // 通过代理保留原有单据审计、动态列及明细保存，同一事务失败全部回滚。
        var id = self.getObject().create(input);
        // 新增时可能命中整单件数阶梯，须按最终生效的损耗率复核，失败时连同生产单一起回滚。
        if (sampleBom) snapshots.checkSampleDemand(Long.valueOf(id), input);
        RequestUtil.verifyCurrentSession();
        check(orders.claimSample(Long.valueOf(id),sampleOrderId,sampleOrderVersion,
                RequestUtil.getRequestUserId(),DateUtil.now())==1, "样单转产占用失败，请刷新核对");
        // 草稿保存成功后才允许触发已配置的页面动作。
        pageFields.notifySuccess(PRODUCTION_ORDER.resource, "create", List.of(Long.valueOf(id)));
        return id;
    }

    /**
     * 执行流程：按已授权生产单反查来源 -> 校验原样品权限 -> 作废或删除成功后释放。
     * @param id 生产订单主键
     * @param release 是否在目标状态已条件更新后释放占用
     */
    private void guardSample(Long id, boolean release) {
        if (current()!=PRODUCTION_ORDER) return;
        // 普通订单没有样品来源，无需附加授权。
        var source = orders.sampleOrigin(id);
        if (source==null) return;
        sampleService.requireProductionSource(source);
        if (release) {
            // 精确按目标主键释放，不能冲掉其他生产单新占用的样品。
            check(orders.releaseSample(id,RequestUtil.getRequestUserId(),DateUtil.now())==1,
                    "样单转产占用已变化，请刷新核对");
        }
    }

    /**
     * 独立制单专用入口。校验无历史来源 → 复用生产订单新增 → 仅审核刚生成的原单并下达。
     * @param input 新生产订单正文
     * @return 同事务生成的生产订单主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "独立制单反建并审核生产订单")
    public String createWithMps(TradeOrderAddDTO input) {
        check(current() == PRODUCTION_ORDER && input.getLines() != null && !input.getLines().isEmpty()
                && input.getLines().stream().allMatch(line -> line.getRequisitionLineId() == null
                && line.getCuttingPlanId() == null && line.getCuttingPlanVersion() == null
                && line.getProcessingLineId() == null && line.getSourceOrderId() == null
                && line.getSourceOrderVersion() == null && line.getSourceBomId() == null
                && (line.getSourceLineIds() == null || line.getSourceLineIds().isEmpty())), "独立制单仅支持无来源的新生产配码");
        mpsService.prepareReverse(input.getPartyId(), input.getExternalNo());
        input.setExternalNo(input.getExternalNo().strip());
        var id = create(input);
        var command = new OrderActionDTO();
        command.setId(Long.valueOf(id));
        command.setVersion(0);
        // 只接受服务端刚刚分配的主键，来源订单的正向下达由本次手动下达取代。
        changeState(command, "approve", null, null, true);
        pageFields.notifySuccess(PRODUCTION_ORDER.resource, "create", List.of(command.getId()));
        pageFields.notifySuccess(PRODUCTION_ORDER.resource, "approve", List.of(command.getId()));
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新建单据")
    public String create(TradeOrderAddDTO input) {
        // 转产、导入与其他原单类型沿用各自的来源约束。
        check(input.getItemVersion() == null, "仅手工生产订单可传选款版本");
        return createOrder(input, false);
    }

    /**
     * 手工建单和复制新单均以一个实际款号为主款。
     * 执行流程：核对业务入口及主款唯一性 -> 复用原单建档和逐行授权 -> 锁内核对款号及配码。
     *
     * @param input 生产订单新增正文
     * @return 新订单主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新建生产订单")
    public String createManualProduction(TradeOrderAddDTO input) {
        check(current() == PRODUCTION_ORDER, "当前入口不能手工建立生产订单");
        // 先核对单一主款，再发号。未传版本的历史调用也不能提交空款或混款。
        var lines = input.getLines();
        check(lines != null && !lines.isEmpty() && lines.stream().allMatch(line -> line != null
                && line.getItemId() != null && line.getItemId() > 0 && line.getItemId().equals(lines.getFirst().getItemId())),
                "请先选择一个款号，同一生产订单的全部配码须属于该款号");
        return createOrder(input, true);
    }

    /**
     * 各来源共用主从保存、审批初态、扩展字段和审计事务。
     * 执行流程：建立草稿 -> 合并受控字段 -> 校验并保存主从 -> 回填扩展列。
     *
     * @param input 建单正文
     * @param manualProduction 是否由生产订单直接建单入口调用
     * @return 新订单主键
     */
    private String createOrder(TradeOrderAddDTO input, boolean manualProduction) {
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
        boolean production = current() == PRODUCTION_ORDER;
        if (!production) {
            check(input.getPeriodId() == null
                    && (input.getRemovedMilestoneIds() == null || input.getRemovedMilestoneIds().isEmpty())
                    && input.getMilestoneReschedule() == null, "采购单不能填写生产专用字段");
        }
        // 生产订单先按固定表序锁定并核验关联周期方案与重排依据，再组装周期节点完整组
        Set<Long> manualNodeIds = production
                ? snapshots.collectNewManualNodeIds(List.of(), input.getMilestones(), true) : Set.of();
        ApsPeriodVO lockedPeriod = production ? resolveAndLockPeriodForCreate(row, input, manualNodeIds) : null;
        ProductionSnapshots.MilestonePlan milestonePlan = snapshots.create(row, input, lockedPeriod, production);
        save(row, null, list, List.of(), manualProduction, input.getItemVersion());
        // 手工、导入、库存预警和计划等均在主从插入后按真实行键记草稿，异常与来源占用一起回滚。
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) {
            selection.purchase(row, list, "DRAFT", input.getSelectionConfirmed(), input.getSelectionReason());
        }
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
        if (milestonePlan != null) {
            // 新行取得真实雪花主键后，将与最终行序等长对齐的完整组交给动态列服务保存
            pageFields.saveRows(current().resource, row.getId(), "milestones",
                    milestonePlan.detailColumns(),
                    milestonePlan.oldKeys(),
                    milestonePlan.rows().stream().map(ProductionMilestoneEntity::getId).toList(), true);
        }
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
        check(current() == PRODUCTION_ORDER || input.getItemVersion() == null, "仅生产订单可传选款版本");
        check("DRAFT".equals(old.getStatus()),"仅未审核单据可修改");
        guardSample(old.getId(),false);
        if (current() == PRODUCTION_ORDER) ProductionReview.editable(old, input);
        // 纯扩展修改沿用单据锁与版本，避免触发历史明细重算或重新占用需求。
        var submitted = RequestUtil.getSubmittedProperties(input);
        if (input.getExtensions() != null && submitted != null
                && Set.of("id", "version", "extensions").containsAll(submitted)) {
            if (pageFields.save(current().resource, old.getId(), input.getExtensions(), false)) {
                check(updateCurrent(old, "DRAFT") == 1, "单据已变更，请刷新");
                // 单改动态列也要检查当前供货资格，禁止借此更新已暂停的采购草稿。
                if (current() != PRODUCTION_ORDER) {
                    selection.suggest(old, details(old.getId()));
                }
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
                if (fields.submitted(v, "skuId") || fields.submitted(v, "skuVersion")) {
                    check(current() == PRODUCTION_ORDER && fields.submitted(v, "skuId") && fields.submitted(v, "skuVersion")
                            && (v.getSkuId() == null) == (v.getSkuVersion() == null), "请同时选用或清空订单规格与版本");
                    fields.requireEdit("productionOrderLine", "skuId");
                }
                var merged = fields.merge(BeanUtil.copy(previous,OrderLineUpdateDTO.class),v);
                var item = BeanUtil.copy(previous,OrderLineEntity.class);
                BeanUtil.copyProperties(merged,item);
                check(Objects.equals(previous.getCuttingPlanId(), item.getCuttingPlanId())
                        && Objects.equals(previous.getCuttingPlanVersion(), item.getCuttingPlanVersion()),
                        "已保存的超裁来源不可更换，请删除后重新选单");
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
            if (current() == PRODUCTION_ORDER && remaining.values().stream().anyMatch(line -> line.getSkuId() != null)) {
                requireOldSkus(remaining.values());
            }
        }
        settlement.update(row, old, input, current() == PRODUCTION_ORDER || current().requisition());
        boolean notes = fields.submitted(input,"orderPictureNotes") && fields.canEdit("fabricPurchase","orderPictureNotes");
        boolean sort = fields.submitted(input,"orderPictureSort") && fields.canEdit("fabricPurchase","orderPictureSort");
        if (notes || sort) check(fields.canView("fabricPurchase", "orderPictures"), "请先取得单据图片查看权限");
        alignPictures(row, old, notes, sort);
        boolean production = current() == PRODUCTION_ORDER;
        if (!production) {
            check(row.getPeriodId() == null
                    && (input.getRemovedMilestoneIds() == null || input.getRemovedMilestoneIds().isEmpty())
                    && input.getMilestoneReschedule() == null, "采购单不能填写生产专用字段");
        }
        // 生产订单先按固定表序锁定并核验方案变更与重排依据，再执行完整组增量合并与锁内重算复验
        Set<Long> manualNodeIds = Set.of();
        if (production && input.getMilestones() != null
                && input.getMilestones().stream().anyMatch(m -> m != null && m.getNodeId() != null)) {
            manualNodeIds = snapshots.collectNewManualNodeIds(snapshots.loadMilestones(old.getId()), input.getMilestones(), false);
        }
        ApsPeriodVO lockedPeriod = production ? resolveAndLockPeriodForUpdate(row, old, input, manualNodeIds) : null;
        ProductionSnapshots.MilestonePlan milestonePlan = snapshots.update(row, old, input, lockedPeriod, production);
        boolean changed = save(row, old, list, existing, false, input.getItemVersion());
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
        if (milestonePlan != null) {
            check(row.getMilestones() != null && fields.canEdit("fabricPurchase","milestones"), "无权修改明细或明细不适用于当前单据");
            // 仅将已补齐原行与真实新主键的完整周期节点组交给动态列保存，避免未改动行动态列被误删
            extra |= pageFields.saveRows(current().resource, old.getId(), "milestones",
                    milestonePlan.detailColumns(),
                    milestonePlan.oldKeys(),
                    milestonePlan.rows().stream().map(ProductionMilestoneEntity::getId).toList(), false);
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
        // 重评后即使仍选原供方，也允许重新确认。在条件更新后使用新版本追加事件，避免沿用旧确认。
        boolean purchase = current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE;
        // 授权表单中选择版本的变化也可触发重验，版本本身不授予写入资格。
        boolean reconfirm = purchase && (StringUtils.isNotBlank(input.getSelectionStamp())
                || patch.getSelectionConfirmed() != null || patch.getSelectionReason() != null)
                && selection.enabled("PURCHASE");
        if (reconfirm && !changed && !extra && patch.getSelectionConfirmed() == null && patch.getSelectionReason() == null) {
            // 仅凭候选摘要重选原供方时也须有采购供应商修改权。
            fields.requireEdit("fabricPurchase", "partyId");
        }
        if ((extra || reconfirm) && !changed) {
            // 同一采购版本只允许一次写入，旧页面不得覆盖最新选商。
            check(updateCurrent(row, old.getStatus()) == 1, "单据已变更，请刷新");
        }
        if (purchase && !changed && !extra && !reconfirm) {
            // 没有有效修改也需检查供货资格，但不能重复记账或推进版本。
            selection.suggest(row, list);
        } else if (purchase) {
            // 版本是普通校验参数，确认和理由必须取授权合并后的值。
            row.setSelectionStamp(input.getSelectionStamp());
            selection.purchase(row, list, "DRAFT", patch.getSelectionConfirmed(), patch.getSelectionReason());
            if (changed || extra) {
                // 单独复核选商不重建预付款。
                paymentAutomation.generate(row, "save", false);
            }
        }
    }

    // 换档不能让受限的旧价格或规格静默转到另一档案。只允许改动有权重填的历史快照。
    private static final List<String> COLOR_VALUES = List.of("colorCode", "customerColorCode", "customerColor", "colorNameEn",
            "supplierColorCode", "supplierColor");
    private static final List<String> ITEM_VALUES = List.of("spec", "color", "sizeName", "unitName", "price",
            "orderColor", "orderColorCode", "orderSize", "orderQty", "singleQty", "usageUnit", "minQty",
            "lineSeason", "lineWave", "priceType", "purpose", "mateSource", "supplierItemCode", "width", "weight", "lossRate", "styleCode", "productionNo", "supplierUnit",
            "supplierPrice", "supplierQty", "unitRate", "rollWeight", "tareWeight", "paperWeight", "metersPerKg",
            "netPrice", "part", "batchNo", "costPrice", "processingPrice", "customsPrice", "ratio", "ratioQty", "rolls", "overRate");

    /** 移除、替换已绑定的行时，须同时能核对和编辑原单的实际规格。 */
    private void requireOldSkus(Collection<OrderLineEntity> affected) {
        fields.requireEdit("productionOrderLine", "skuId");
        var visible = refs.visibleOrderSkus(affected);
        check(affected.stream().allMatch(line -> line.getSkuId() == null
                || Boolean.TRUE.equals(OrderReferences.skuRecorded(line, visible))),
                "原明细含受限规格，无法删除或更换，请核对权限");
    }

    /** 仅主动改选、明确清空或更换订单品牌时复核已记录的规格。 */
    static boolean changedSku(OrderLineEntity prior, OrderLineEntity line, boolean brandChanged, boolean editable) {
        if (prior == null || prior.getSkuId() == null && line.getSkuId() == null) {
            check(line.getSkuId() == null && line.getSkuVersion() == null
                    || editable && line.getSkuId() != null && line.getSkuVersion() != null,
                    "请在手工生产订单中成对选用规格及版本");
            return line.getSkuId() != null;
        }
        boolean changed = !Objects.equals(prior.getSkuId(), line.getSkuId());
        check(!changed || editable, "转产订单不可更换规格");
        if (!changed) {
            check(Objects.equals(prior.getSkuVersion(), line.getSkuVersion()), "保留原规格时不能单独更改版本");
            return brandChanged && editable;
        }
        check((line.getSkuId() == null) == (line.getSkuVersion() == null), "订单规格与版本不完整");
        line.setSkuBarcode(null);
        return true;
    }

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

    /**
     * 执行流程：核验表头、行及来源占用 -> 锁定已授权档案，生产单仅复核新增或换款的下单许可，
     * 其他单据沿用采购或申购规则 -> 重算并比对原单，无变化返回，否则在调用事务内保存主从记录。
     * @param row 合并后的单头
     * @param old 锁定的原单，新建为空
     * @param list 本次保存的完整明细
     * @param existing 合并前的原始明细
     * @return 是否实际写入单据
     * @throws BusinessException 来源、下单许可、业务约束或版本校验失败
     */
    private boolean save(TradeOrderEntity row, TradeOrderEntity old, List<OrderLineEntity> list,
                         List<OrderLineEntity> existing, boolean manualProduction, Integer itemVersion) {
        pageFields.validateRequired(current().resource, row, old);
        // 只有申购允许建议供应商留空，其他入口保留原始约束。
        check(current().requisition() || row.getPartyId() != null, "请补全往来单位");
        check(row.getOrderDate() != null && row.getDeliveryDate() != null, "请补全开单和交货日期");
        // 合并后整单校验，明细省略或仅更新类型时同样检查生产来源。
        OrderRules.checkRequest(current(), row, list);
        if (current().requisition()) {
            // 建议不计成交，也不代替转单时的重新选商和必要确认。
            refs.checkSuggestedSuppliers(list, existing);
            selection.suggest(row, list);
        }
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
        // 销售转产额外锁定外部单号；样单转产只锁定客户、配码及原始行。
        boolean editingProduction = old != null && current() == PRODUCTION_ORDER;
        boolean fromSales = editingProduction && orders.hasSalesOrigin(old.getId());
        boolean transferred = fromSales || editingProduction && orders.sampleOrigin(old.getId()) != null;
        if (transferred) {
            var originals = existing.stream().collect(Collectors.toMap(OrderLineEntity::getId, line -> line));
            check(Objects.equals(row.getPartyId(), old.getPartyId())
                    && (!fromSales || Objects.equals(row.getExternalNo(), old.getExternalNo()))
                    && existing.size() == list.size(), "转产订单不可替换客户、来源或增删明细");
            for (var item : list) {
                var original = originals.remove(item.getId());
                check(original != null && Objects.equals(item.getItemId(), original.getItemId())
                        && Objects.equals(item.getColor(), original.getColor())
                        && Objects.equals(item.getSizeName(), original.getSizeName()), "转产订单不可替换款色码");
            }
        }
        if (old != null && current() != PRODUCTION_ORDER && !current().requisition()) {
            warningPurchases.guardUpdate(row, old, list, existing);
            // 原调价按订单和明细主键追溯。撤审后禁止改挂其他供应商、仓库、来源或物料。
            if (adjustments.hasPrices(old.getId())) {
                check(Objects.equals(old.getPartyId(), row.getPartyId()) && Objects.equals(old.getWarehouse(), row.getWarehouse())
                        && Objects.equals(old.getCurrencyId(), row.getCurrencyId()) && existing.size() == list.size(),
                        "已有调价轨迹，不能改变采购供应商、仓库、币种或明细数量");
                var originals = existing.stream().collect(Collectors.toMap(OrderLineEntity::getId, line -> line));
                for (var item : list) {
                    var prior = originals.remove(item.getId());
                    check(prior != null && Objects.equals(prior.getItemId(), item.getItemId())
                            && Objects.equals(prior.getRequisitionLineId(), item.getRequisitionLineId())
                            && Objects.equals(prior.getSourceOrderId(), item.getSourceOrderId())
                            && Objects.equals(prior.getSourceBomId(), item.getSourceBomId())
                            && Objects.equals(prior.getProcessingLineId(), item.getProcessingLineId()),
                            "已有调价轨迹，不能更换采购明细和来源");
                }
            }
        }
        if (current() != PRODUCTION_ORDER) {
            check(row.getPeriodId() == null, "采购单不能填写生产专用字段");
            validateSources(list, existing);
        }
        demand.reserve(row, list, existing, false);
        // 新单、调整数量和删行都要在加工来源锁内核算，避免多张草稿同时占用。
        if (list.stream().anyMatch(v -> v.getProcessingLineId() != null)
                || existing.stream().anyMatch(v -> v.getProcessingLineId() != null)) {
            processing.reserve(current(), row.getId(), list, existing);
        }
        refs.resolve(row,old);
        verifyFiles(row.getAttachmentIds(), old == null ? null : old.getAttachmentIds(), false);
        verifyFiles(row.getOrderPictures(), old == null ? null : old.getOrderPictures(), true);
        // 以原始明细主键识别换款，后续增量写入复用同一份索引。行序和展示名均不能证明原款身份。
        var originals = new HashMap<Long, OrderLineEntity>();
        // 只收录已锁定订单的原行，增行即使同款也须检查。
        for (var prior : existing) originals.put(prior.getId(), prior);
        // 手建只允许一个主款。保留旧多款和有来源订单的原行关系，不把历史单强行合成一款。
        boolean verifyVariants = manualProduction || editingProduction && !transferred;
        boolean singleStyle = verifyVariants && (manualProduction
                || existing.stream().map(OrderLineEntity::getItemId).distinct().limit(2).count() == 1);
        // 新增、换款和重新配码必须核验真实来源。没有变更的历史配码不因档案后来停用而失去编辑备注的资格。
        var selected = new ArrayList<OrderLineEntity>();
        var replaced = new ArrayList<OrderLineEntity>();
        boolean brandChanged = editingProduction && !Objects.equals(row.getBrandId(), old.getBrandId());
        var newStyles = new HashSet<Long>();
        if (current() == PRODUCTION_ORDER) {
            for (var line : list) {
                var prior = originals.get(line.getId());
                boolean newStyle = prior == null || !Objects.equals(prior.getItemId(), line.getItemId());
                boolean newVariant = verifyVariants && (newStyle || !Objects.equals(prior.getColor(), line.getColor())
                        || !Objects.equals(prior.getColorCode(), line.getColorCode())
                        || !Objects.equals(prior.getSizeName(), line.getSizeName()));
                boolean skuChanged = changedSku(prior, line, brandChanged, verifyVariants);
                if (prior != null && prior.getSkuId() != null && (skuChanged || newVariant)) replaced.add(prior);
                if (newStyle || newVariant || skuChanged && line.getSkuId() != null) newStyles.add(line.getItemId());
                if (newVariant || skuChanged && line.getSkuId() != null) selected.add(line);
            }
            if (!replaced.isEmpty()) requireOldSkus(replaced);
        }
        // 无展示快照的历史行仍按原逻辑补全，并确保所有新引用都先通过来源权限与共享锁。
        var needed = list.stream().filter(l -> l.getItemName() == null)
                .map(OrderLineEntity::getItemId).collect(Collectors.toCollection(HashSet::new));
        // 已携带名称的内部转产行也不能略过主款来源校验。
        needed.addAll(newStyles);
        // 明确传入版本时也要锁定该款号，防止只改订单其他字段时静默接受过期选择。
        if (itemVersion != null) {
            check(singleStyle, "多款历史订单或来源转产不接受单一款号版本");
            needed.add(list.getFirst().getItemId());
        }
        // 空款号不能进入后续批量查询。
        check(!needed.contains(null), "请选择物料或款号");
        // 先锁定合法来源再复核许可，失败由外层事务撤回整次转产。
        var cache = refs.items(needed,true);
        if (!newStyles.isEmpty()) {
            // 以目标类型判断例外，不沿用销售或样品来源的例外。
            itemPolicy.requireOrderable(PRODUCTION_ORDER.number, newStyles);
        }
        if (singleStyle) {
            // 在合并已授权字段之后核对，防止利用只读款号、漏传旧行或复制行混入其他主款。
            Long styleId = list.getFirst().getItemId();
            check(styleId != null && list.stream().allMatch(line -> styleId.equals(line.getItemId())),
                    "同一生产订单的全部配码须属于一个款号");
            if (!selected.isEmpty() || itemVersion != null) {
                if (selected.stream().anyMatch(line -> line.getSkuId() != null)) {
                    refs.checkProductionSelection(styleId, itemVersion, selected, row.getBrandId());
                } else refs.checkProductionSelection(styleId, itemVersion, selected);
            }
        } else if (!selected.isEmpty()) {
            // 历史多款没有共用档案版本。只按变动行所属款号分组，锁内逐款复核真实配码。
            var groups = selected.stream().collect(Collectors.groupingBy(
                    OrderLineEntity::getItemId, TreeMap::new, Collectors.toList()));
            groups.forEach((styleId, variants) -> {
                if (variants.stream().anyMatch(line -> line.getSkuId() != null)) {
                    refs.checkProductionSelection(styleId, null, variants, row.getBrandId());
                } else refs.checkProductionSelection(styleId, null, variants);
            });
        }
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
        if (current() == PRODUCTION_ORDER) ProductionReview.editable(row, null);
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) {
            check(!adjustments.hasPrices(row.getId()), "存在审后调价历史，请保留采购原单");
        }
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
        guardSample(row.getId(),true);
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
        // 人工结案不写入收发触发标记，反结案清除原标记。
        changeState(input, action, null, null, false);
    }

    /** 执行流程：核对生产订单上下文 -> 复用原单状态机与版本控制 -> 事务成功后按单记录实际动作。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "成品达量联动",
            operationExpression = "#action == 'close' ? '成品达量自动结案' : '冲销或退货撤回自动结案'")
    public void transitionAfterStock(OrderActionDTO input, String action, String channel, BigDecimal ratio) {
        // 该入口只供订单服务内部按原交易渠道触发，不接受请求体的标记或比例。
        check(current() == PRODUCTION_ORDER && Set.of("close", "reopen").contains(action)
                && channel != null && ratio != null && ratio.signum() > 0, "成品结案参数无效");
        // 保持人工与自动操作的互斥规则、待办约束和审计一致。
        changeState(input, action, channel, ratio, false);
        // 自动流转不经过订单控制器，沿用原业务绑定及提交后的通知检查。
        pageFields.notifySuccess(PRODUCTION_ORDER.resource, action, List.of(input.getId()));
    }

    /** 执行流程：读取版本和状态 -> 各单据独立检查审批、结案前置条件 -> 状态更新成功后办理同事务联动。 */
    private void changeState(OrderActionDTO input, String action, String channel, BigDecimal ratio, boolean fromMps) {
        // 审批轨迹与状态变更必须按同一顺序锁原单。
        boolean decision = "approve".equals(action) || "reject".equals(action) || "retryApproval".equals(action);
        var row = read(input.getId(), input.getVersion(), false, decision);
        // 同版驳回须先重启，写回失败必须走重新核权的专用重试，不能从原单跳过。
        if (decision) {
            // 与任务审批使用同一原单锁，忽略不改变结论的抄送记录。
            var terminal = approvalEvents.selectOne(Wrappers.lambdaQuery(OrderApprovalEntity.class)
                    .select(OrderApprovalEntity::getAction)
                    .eq(OrderApprovalEntity::getOrderId, row.getId())
                    .eq(OrderApprovalEntity::getOrderVersion, row.getVersion())
                    .ne(OrderApprovalEntity::getAction, OrderApprovalAction.COPY)
                    .orderByDesc(OrderApprovalEntity::getRevision).last("LIMIT 1 FOR UPDATE"));
            // 受控重试只由审批服务发起，随后复用审核原有逻辑和所有关联校验。
            boolean retry = "retryApproval".equals(action);
            check(terminal == null || terminal.getAction() != OrderApprovalAction.REJECT, "审批已驳回，请原单创建人重启审批");
            check(retry == (terminal != null && terminal.getAction() == OrderApprovalAction.FAILED), "请在审批记录中重试审核写回");
            if (retry) action = "approve";
        }
        check(fields.canView("fabricPurchase","status"),"无状态查看权限");
        if (current() == PRODUCTION_ORDER) ProductionReview.transition(row, action, closureSettings, snapshots);
        check(!"PENDING".equals(row.getAdjustmentStatus()), "请先处理待审批的 PO 调整申请");
        // 保留原状态供条件更新使用。申购允许审批后直接结案，反结案须恢复原财审状态。
        var previousStatus = row.getStatus();
        var next = OrderRules.next(current(), previousStatus, action);
        if (current().requisition()) {
            if ("reopen".equals(action) && row.getFinanceAt() != null) next = "FINANCED";
            if ("approve".equals(action)) {
                check("SUBMITTED".equals(previousStatus) || !purchases.requiresRequisitionSubmit(), "请先提交申购单");
            }
            if (Set.of("submit", "approve", "finance").contains(action)) {
                var currentLines = details(row.getId());
                refs.checkSuggestedSuppliers(currentLines, List.of());
                if (!"finance".equals(action)) {
                    // 提交或首次审批按建议优先级逐行复核，既有履约不因后来停用卡死。
                    selection.suggest(row, currentLines);
                }
                demand.reserveExcess(row, currentLines);
            }
        }
        // 复用本次状态校验读取的全部采购行，原版本条件更新成功后才追加选商事件。
        List<OrderLineEntity> purchaseLines = null;
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) {
            // 状态机先拒绝错序动作，再核对公司开关和独立签批。
            purchaseReview.stage(row, action);
            if (Set.of("unapprove", "reject", "cancel").contains(action)) {
                check(!orders.hasLineClosure(row.getId(), null), "请先在采购明细进度撤销行结案");
            }
            // 仅采购审核绑定协议，撤审与审后拒绝释放同一关联，不影响复审与结案。
            if ("approve".equals(action) || "unapprove".equals(action)
                    || "reject".equals(action) && "APPROVED".equals(previousStatus)) {
                agreements.purchase(row, current().resource, "approve".equals(action));
            }
            // 空运绑定已审采购行，撤销可用状态前先解除有效装运占用。
            if (Set.of("APPROVED", "FINANCED").contains(previousStatus)
                    && !Set.of("APPROVED", "FINANCED").contains(next)) {
                transport.getObject().guardPurchase(row.getId());
            }
            // 所有采购状态变更都复核来源、供应商、仓库及物料。反向动作不因事后改限价或停用原档而锁死。
            boolean forward = Set.of("submit", "approve", "recheck", "factoryFinance", "finance", "restore").contains(action);
            purchaseLines = details(row.getId());
            validatePurchase(row, purchaseLines, forward);
        }
        if (current() == PRODUCTION_ORDER && "restore".equals(action)) {
            check(!orders.hasSalesOrigin(row.getId()), "销售转产作废已释放来源，不能直接恢复，请从销售订单重新审核");
            check(orders.sampleOrigin(row.getId())==null, "样单转产作废已释放来源，请从样品订单重新转产");
        }
        if (current() == PRODUCTION_ORDER && "DRAFT".equals(next)) {
            check(!row.planLocked(), "请先撤审订单物料计划并取消备料确认");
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
        // 只允许逆向变更撤回同一收发依据下的自动结案。手工撤销保留原有权限入口。
        if (current() == PRODUCTION_ORDER && "reopen".equals(action) && channel != null) {
            check(channel.equals(row.getStockCloseKind()) && row.getStockCloseRatio() != null
                    && ratio.compareTo(row.getStockCloseRatio()) == 0, "原达量结案已变化，请刷新");
        }
        // 触发依据和结案状态一次更新，撤销后不把旧比例传给下一次人工结案。
        if (current() == PRODUCTION_ORDER && Set.of("close", "reopen").contains(action)) {
            row.setStockCloseKind("close".equals(action) ? channel : null);
            row.setStockCloseRatio("close".equals(action) ? ratio : null);
        }
        row.setStatus(next);
        RequestUtil.verifyCurrentSession();
        check(updateCurrent(row, previousStatus) == 1,"单据已变更，请刷新");
        if ("cancel".equals(action) || "approve".equals(action)) guardSample(row.getId(),"cancel".equals(action));
        // 订单色行可在没有制单时独立送检。取得原单写锁后再次核对，禁止撤销仍被引用的生产订单。
        if (current() == PRODUCTION_ORDER && Set.of("unapprove", "cancel", "reject").contains(action)) {
            check(!orders.hasPhysical(row.getId(), PhysicalEntity.Source.OrderColor.name()), "请先作废生产订单色行关联的物测单");
        }
        // 手工和达量结案都保留已审核报告，在办物测仍需使用有效订单色行。
        if (current() == PRODUCTION_ORDER && "close".equals(action)) {
            check(!orders.hasUnfinishedPhysical(row.getId(), PhysicalEntity.Source.OrderColor.name()),
                    "请先完成生产订单色行关联的物测单或作废送检");
        }
        if (purchaseLines != null) {
            // 原单写锁已取得。退回草稿、结案前按实际单据类别排除尚占用采购行的物测，防止换行或丢失来源。
            if (Set.of("APPROVED", "FINANCED").contains(previousStatus) && !Set.of("APPROVED", "FINANCED").contains(next)) {
                // 订单类型与来源类型一起限定，不把同号生产行或送货当作采购明细。
                var source = current() == FABRIC_PURCHASE ? PhysicalEntity.Source.FabricPurchase : PhysicalEntity.Source.AccessoryPurchase;
                // 结案保留已核准的报告。反审或拒绝会重新开放采购行编辑，必须先释放所有送检占用。
                if ("CLOSED".equals(next)) {
                    check(!orders.hasUnfinishedPhysical(row.getId(), source.name()), "请先完成采购明细关联的物测单或作废送检");
                } else {
                    check(!orders.hasPhysical(row.getId(), source.name()), "请先作废采购明细关联的物测单");
                }
            }
            // 采购首次审核才生效。撤回到草稿时冲销原有效选择，收货、结算和结案不改历史。
            recordPurchaseSelection(row, purchaseLines, previousStatus, action);
        }
        // 单头条件更新已经持有生产单锁。撤销必须查询历史联动，不依赖今天的开关值。
        if (current() == PRODUCTION_ORDER && ("reopen".equals(action)
                || "close".equals(action) && closureSettings.get(OrderBomPolicies.SYNC_CLOSE))) {
            mpsService.syncCloseOnOrder(row.getId(), "close".equals(action));
        }
        // 当前审批取得版本写锁后再执行，所有衍生动作失败随本次审批整体回滚。
        if (current().requisition() && "approve".equals(action)) {
            purchases.requisition(row, details(row.getId()));
        }
        if ((current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE)
                && ("approve".equals(action) || "unapprove".equals(action) || "reject".equals(action) && "APPROVED".equals(previousStatus))) {
            purchaseReview.afterTransition(row, purchaseLines, "approve".equals(action));
        }
        // 先通过采购价和授权校验，才可建立分期及预付款。
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) paymentAutomation.generate(row, action, false);
        if (current() == PRODUCTION_ORDER && "approve".equals(action)) {
            // 先锁定审核版本，再在同一事务下达制单和处理订单用料。任一步失败均撤销。
            if (fromMps) mpsService.generateReverse(row);
            else mpsService.generateOnApproval(row);
            materialPlans.onProductionApproved(row);
        }
    }

    /**
     * 采购选商按原单状态转换记账。
     * 执行流程：提交时重验草稿 -> 审核时按行生效 -> 已审退回时冲销；恢复草稿仅重验资格，其他动作不计次。
     * @param row 已更新版本的采购单
     * @param rows 此版本的完整有序采购明细
     * @param previousStatus 变更前状态，用于区分是否曾生效
     * @param action 经原单状态机复核的实际动作（审批重试已归一为审核）
     */
    private void recordPurchaseSelection(TradeOrderEntity row, List<OrderLineEntity> rows, String previousStatus, String action) {
        // 由选商服务核对原草稿确认及规则版本，任何行失败会回滚本次状态变更。
        switch (action) {
            case "submit" -> selection.purchase(row, rows, "SUBMIT", null, null);
            case "approve" -> selection.purchase(row, rows, "EFFECTIVE", null, null);
            case "restore" -> selection.suggest(row, rows);
            case "unapprove", "cancel" -> selection.purchase(row, rows, "REVERSE", null, null);
            case "reject" -> {
                // 未生效的驳回没有成交。撤审后再次作废时由事实服务忽略已冲销的行。
                if ("APPROVED".equals(previousStatus)) {
                    selection.purchase(row, rows, "REVERSE", null, null);
                }
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(List<TradeOrderAddDTO> rows) {
        // 标记导入上下文，使事务内按导入权限口径重验已匹配的大货周期并禁止任何试算行为
        IMPORTING.set(Boolean.TRUE);
        try {
            rows.forEach(self.getObject()::create);
        } finally {
            IMPORTING.remove();
        }
    }

    /**
     * 在同一只读事务内按当前单据范围读取主从及扩展。超限整批拒绝，禁止只导出第一页。
     * @param query 列表已应用的筛选条件
     * @return 单头随明细展开的固定行和逐行对应的动态列
     */
    @Override
    @Transactional(readOnly = true)
    public TradeOrderExcelVO.Sheet exportRows(TradeOrderQueryDTO query) {
        // 沿用默认排序和一千张单据的上限，额外取一张判断是否溢出。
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
        // 仅为通过记录范围和来源复核的单据读取动态值。
        return exportSheet(projected);
    }

    /**
     * 按当前页面设计选列，再按真实单头和行主键批量回填。禁止跨表拼接其他独立明细组。
     * @param projected 已经业务查询裁剪的单据及其明细
     * @return 动态值与固定列同步展开的工作表
     */
    TradeOrderExcelVO.Sheet exportSheet(List<TradeOrderVO> projected) {
        // 页面资源仅由已匹配的控制器确定，元数据已逐字段校验当前查看权。
        var kind = current();
        var schema = pageFields.schema(kind.resource);
        // 表头沿用公司列表显示开关和隐藏设置，未配置排序的列保留发布顺序。
        var columns = new ArrayList<>(PageWorkbook.reportColumns(schema));
        if (!columns.isEmpty()) {
            // 仅按已授权单头批量取值，不因一张单的多条明细重复查询。
            pageFields.fill(kind.resource, projected);
            // 按公司表头中的位置稳定排序，不改变固定列顺序。
            if (schema.appearance() != null && schema.appearance().order() != null) {
                // 未上表的旧版字段仍按原发布顺序置于末尾。
                var order = schema.appearance().order();
                columns.sort(Comparator.comparingInt(column -> {
                    // 仅用授权字段的代码定位，忽略布局中已撤权的列。
                    int index = order.indexOf(column.field().code());
                    return index < 0 ? Integer.MAX_VALUE : index;
                }));
            }
        }
        // 行设计不使用单头的上表开关。无明细查看权时连行标题也不返回。
        if (fields.canView(kind.resource, "lines")) {
            // 仅生产订单的 PO 配码与分码明细共用行身份。
            var lineColumns = schema.fields().stream().filter(column -> column.field().active()
                    && ("rows.lines".equals(column.field().anchor())
                    || kind == PRODUCTION_ORDER && "rows.poRows".equals(column.field().anchor()))).toList();
            if (!lineColumns.isEmpty()) {
                // 只传入本次查询已复核的主键对，禁止用客户端传入的标识读取扩展。
                var grouped = projected.stream().filter(row -> row.getLines() != null && !row.getLines().isEmpty())
                        .collect(Collectors.toMap(TradeOrderVO::getId, TradeOrderVO::getLines));
                // 一次批量查询所有有明细的单据，按父子双键回填并裁剪不可见人员。
                pageFields.fillSnapshots(kind.resource, "lines", grouped, OrderLineVO::getId);
                // 明细按已发布的分组列顺序追加。
                columns.addAll(lineColumns);
            }
        }
        // 同一循环展开固定列与动态列，缺少明细的单据只保留一行。
        return TradeOrderExcelVO.flatten(projected, fields, columns);
    }

    private final DataChangeLogDao logs;

    /** 只允许生产订单从授权档案带入快照。 */
    @Override
    @Transactional(readOnly = true)
    public TradeOrderVO productionSnapshots(Long itemId) {
        check(current() == PRODUCTION_ORDER && itemId != null && itemId > 0, "请选择生产订单款号");
        return snapshots.options(itemId);
    }

    /**
     * 执行流程：未指定子款时保留主档逻辑 -> 指定时检查订单类型和主子键 -> 仅带入该子款。
     * @param itemId 套装款号
     * @param childItemId 本次指定的领料子款
     * @return 用料预填快照
     */
    @Override
    @Transactional(readOnly = true)
    public TradeOrderVO productionSnapshots(Long itemId, Long childItemId) {
        // 旧的按款号带入、销售联动继续读取主档。
        if (childItemId == null) return productionSnapshots(itemId);
        // 非生产订单不可使用子款用料预填。
        check(current() == PRODUCTION_ORDER && itemId != null && itemId > 0 && childItemId > 0 && !itemId.equals(childItemId),
                "请选择有效的套装和领料子款");
        return snapshots.options(itemId, childItemId);
    }

    /** 同批下发逐单经过权限和审计代理，按主键顺序写入，任一失败整体回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void releaseProduction(ProductionReleaseDTO input) {
        for (var order : ProductionReview.releaseList(input)) self.getObject().reviewProduction(order, "release");
    }

    /** 各审批动作使用原生产单版本进行条件更新，不向外部发送消息。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "生产订单分区审核",
            operationExpression = "T(com.diluxue.diplus.boot.module.business.order.service.impl.ProductionReview).operation(#action)")
    public void reviewProduction(OrderActionDTO input, String action) {
        check(current() == PRODUCTION_ORDER, "仅支持生产订单");
        var row = read(input.getId(), input.getVersion());
        ProductionReview.apply(row, details(row.getId()), action, fields, refs, snapshots);
        RequestUtil.verifyCurrentSession();
        check(updateCurrent(row, row.getStatus()) == 1, "生产订单已变更，请刷新重试");
    }

    /** 模拟下载以本地生产单作样本，排除额外关联查看权，不使用真实外部系统。 */
    @Override
    @Transactional(readOnly = true)
    public TradeOrderVO productionSandbox(Long id) {
        check(current() == PRODUCTION_ORDER && Boolean.TRUE.equals(closureSettings.get(ProductionReviewPolicies.SANDBOX)),
                "请先在公司配置开启生产订单模拟 ERP 下载");
        check(fields.canView("fabricPurchase", "status") && fields.canView("fabricPurchase", "orderNo")
                && fields.canView("fabricPurchase", "lines"), "请核对单号、状态和明细查看权限");
        var row = read(id, null);
        check(Set.of("APPROVED", "FINANCED", "CLOSED").contains(row.getStatus()), "仅支持已审核生产单模拟下载");
        return views(List.of(row), true, true).getFirst();
    }

    /** 转入草稿只使用有正常单据范围的已审来源，排除仅因本人关联而可读的记录。 */
    @Override
    @Transactional(readOnly = true)
    public TradeOrderVO sameStyle(String orderNo, Long itemId) {
        check(current() == PRODUCTION_ORDER && itemId != null && itemId > 0 && StringUtils.isNotBlank(orderNo)
                && orderNo.length() <= 100, "请填写来源生产单号并选择款号");
        check(fields.canView("fabricPurchase", "orderNo") && fields.canView("fabricPurchase", "status")
                && fields.canView("fabricPurchase", "lines") && fields.canView("fabricPurchaseLine", "itemId"),
                "请核对来源单号、状态及明细款号权限");
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).eq(TradeOrderEntity::getOrderNo, orderNo.strip())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED", "CLOSED");
        var found = orders.selectList(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId));
        check(found.size() == 1 && orderNo.strip().equals(found.getFirst().getOrderNo()), "请选择可用的已审核生产单");
        var source = found.getFirst();
        check(details(source.getId()).stream().anyMatch(line -> itemId.equals(line.getItemId())), "来源生产单没有所选款号");
        return snapshots.sameStyle(source, itemId);
    }

    /**
     * 按订单交期与所选生产周期试算预览生产订单周期节点计划完成日期（不写库、不发号）。
     *
     * 执行流程：步骤一 -> 校验生产订单入口、按交期排节点操作权与单头日期/天数/方案查看权 ->
     * 步骤二 -> 区分新建与编辑预览：核验节点组写权、子列写权、编辑草稿状态与版本及无权单头修改拦截 ->
     * 步骤三 -> 调用 apsPeriodService.queryForOrder(periodId, false) 完整校验周期、流程与全部节点范围 ->
     * 步骤四 -> 委托 snapshots.previewMilestones 合并人工差异并按统一算法试算返回三组结果。
     *
     * @param input 未落库单头草稿、周期 ID 及人工节点差异
     * @return 按新增、更新、保留分组的试算结果与来源版本依据
     */
    @Override
    @Transactional(readOnly = true)
    public ProductionMilestonePreviewVO previewMilestones(ProductionMilestonePreviewDTO input) {
        check(current() == PRODUCTION_ORDER, "仅生产订单支持按交期排节点");
        requirePermission(ApsPeriodEntity.PERM_ORDER_MILESTONE_PREVIEW, "缺少按交期排节点权限");
        requireScheduleHeaderViewPermissions();

        boolean creating = input.getOrderId() == null;
        List<ProductionMilestoneEntity> existing;
        if (creating) {
            requirePermission(ApsPeriodEntity.PERM_ORDER_APS_SELECT, "缺少生产订单选择排产方案权限");
            requireFieldView("fabricPurchase", "milestones", "缺少周期节点组查看权限");
            fields.requireEdit("fabricPurchaseCreate", "milestones");
            fields.requireEdit("productionOrderMilestoneCreate", "nodeName");
            fields.requireEdit("productionOrderMilestoneCreate", "plannedDate");
            check(input.getRemovedMilestoneIds() == null || input.getRemovedMilestoneIds().isEmpty(),
                    "新建订单预览不能提交待删除的周期节点");
            // 新建预览时校验非空单头草稿具备对应新增填写权
            verifyCreateDraftFieldEditPermissions(input);
            existing = List.of();
        } else {
            check(input.getVersion() != null, "编辑订单预览必须提供当前版本号");
            TradeOrderEntity old = read(input.getOrderId(), input.getVersion(), false);
            check("DRAFT".equals(old.getStatus()), "仅未审核单据可按交期排节点");
            if (!Objects.equals(old.getPeriodId(), input.getPeriodId())) {
                requirePermission(ApsPeriodEntity.PERM_ORDER_APS_SELECT, "缺少生产订单选择排产方案权限");
            }
            requireFieldView("fabricPurchase", "milestones", "缺少周期节点组查看权限");
            fields.requireEdit("fabricPurchase", "milestones");
            requireFieldView("productionOrderMilestone", "nodeName", "缺少周期节点名称查看权限");
            requireFieldView("productionOrderMilestone", "plannedDate", "缺少周期节点计划日期查看权限");
            fields.requireEdit("productionOrderMilestone", "nodeName");
            fields.requireEdit("productionOrderMilestone", "plannedDate");
            // 编辑预览时若单头草稿相对库中原值有变化，须具备对应单头字段修改权
            verifyUpdateDraftFieldEditPermissions(old, input);
            existing = snapshots.loadMilestones(old.getId());
        }

        check(apsPeriodService != null, "生产周期服务未就绪");
        ApsPeriodVO period = apsPeriodService.queryForOrder(input.getPeriodId(), false);
        ProductionSnapshots.ScheduleDraft draft = new ProductionSnapshots.ScheduleDraft(
                input.getOrderDate(),
                input.getPlannedOfflineDate(),
                input.getExFactoryDate(),
                input.getDeliveryDate(),
                input.getCycleDays());
        ProductionMilestonePreviewVO preview = snapshots.previewMilestones(
                draft, period, existing, input.getMilestoneChanges(), input.getRemovedMilestoneIds(), creating);
        // 改单预览若产生待新增的自动节点，提前复核新增行子列写权
        if (!creating && preview.getAdded() != null && !preview.getAdded().isEmpty()) {
            fields.requireEdit("productionOrderMilestoneCreate", "nodeName");
            fields.requireEdit("productionOrderMilestoneCreate", "plannedDate");
        }
        return preview;
    }

    /**
     * 按来源周期查询权、周期名称查看权与 APS_PERIOD 读范围裁剪已绑定订单的周期方案显示。
     *
     * 执行流程：步骤一 -> 收集当前结果集中所有非空 periodId，无绑定记录直接返回 ->
     * 步骤二 -> 若缺少订单 periodName 查看权、aps:period:query 或 apsPeriod.name 查看权，全部清空绑定方案键与名称 ->
     * 步骤三 -> 否则在 APS_PERIOD 读范围内批量查询有效周期（含已禁用周期），对不可见周期清空 periodId 与 periodName。
     *
     * @param rows 本次分页、详情或导出组装中的生产订单视图列表
     */
    private void protectBoundPeriods(List<TradeOrderVO> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> boundPeriodIds = rows.stream()
                .map(TradeOrderVO::getPeriodId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (boundPeriodIds.isEmpty()) {
            return;
        }
        Set<Long> visiblePeriodIds = Set.of();
        if (fields.canView("fabricPurchase", "periodName")
                && hasPermission(ApsPeriodEntity.PERM_QUERY)
                && fields.canView(ApsPeriodEntity.RESOURCE, "name")
                && apsPeriodDao != null) {
            var periodQuery = Wrappers.lambdaQuery(ApsPeriodEntity.class)
                    .select(ApsPeriodEntity::getId)
                    .in(ApsPeriodEntity::getId, boundPeriodIds);
            visiblePeriodIds = apsPeriodDao.selectList(
                            scopes.read(periodQuery, DataScopeTypeEnum.APS_PERIOD, ApsPeriodEntity::getDepartmentId))
                    .stream()
                    .map(ApsPeriodEntity::getId)
                    .collect(Collectors.toSet());
        }
        for (TradeOrderVO vo : rows) {
            if (vo.getPeriodId() != null && !visiblePeriodIds.contains(vo.getPeriodId())) {
                vo.setPeriodId(null);
                vo.setPeriodName(null);
            }
        }
    }

    /**
     * 新建生产订单时按固定表序锁定并核验生产周期方案与可选重排依据。
     *
     * 执行流程：步骤一 -> 存在重排载荷时校验重排权限、单头查看权、周期一致，按固定表序锁节点并调用 queryForOrder(id, true) ->
     * 步骤二 -> 否则若绑定了 periodId：导入上下文锁 aps_workflow -> aps_period 重验启用大货周期；普通新建调用 queryForOrder(id, true) ->
     * 步骤三 -> 未绑定 periodId 时拒绝手工提交非空方案文本。
     *
     * @param row           待新建的生产订单实体
     * @param input         新建订单请求 DTO
     * @param manualNodeIds 本次人工里程碑新绑定的生产节点主键集合
     * @return 加锁并核验通过的周期视图（无需重排且未调用 queryForOrder 时为 {@code null}）
     */
    private ApsPeriodVO resolveAndLockPeriodForCreate(TradeOrderEntity row,
                                                      TradeOrderAddDTO input,
                                                      Set<Long> manualNodeIds) {
        ProductionMilestonePreviewDTO.Reschedule reschedule = input.getMilestoneReschedule();
        if (reschedule != null) {
            requirePermission(ApsPeriodEntity.PERM_ORDER_APS_SELECT, "缺少生产订单选择排产方案权限");
            requirePermission(ApsPeriodEntity.PERM_ORDER_MILESTONE_PREVIEW, "缺少按交期排节点权限");
            requireScheduleHeaderViewPermissions();
            check(row.getPeriodId() != null && Objects.equals(reschedule.getPeriodId(), row.getPeriodId()),
                    "排产周期方案已变化，请重新按交期预览");
            prelockNodesInOrder(row.getPeriodId(), manualNodeIds);
            check(apsPeriodService != null, "生产周期服务未就绪");
            ApsPeriodVO locked = apsPeriodService.queryForOrder(row.getPeriodId(), true);
            row.setPeriodName(locked.getName());
            return locked;
        }
        if (row.getPeriodId() != null) {
            fields.requireEdit("fabricPurchaseCreate", "periodName");
            if (Boolean.TRUE.equals(IMPORTING.get())) {
                ApsPeriodEntity lockedPeriod = lockAndVerifyImportedPeriod(row.getPeriodId());
                row.setPeriodName(lockedPeriod.getName().strip());
                return null;
            }
            requirePermission(ApsPeriodEntity.PERM_ORDER_APS_SELECT, "缺少生产订单选择排产方案权限");
            prelockNodesInOrder(row.getPeriodId(), manualNodeIds);
            check(apsPeriodService != null, "生产周期服务未就绪");
            ApsPeriodVO locked = apsPeriodService.queryForOrder(row.getPeriodId(), true);
            row.setPeriodName(locked.getName());
            return locked;
        }
        check(StringUtils.isBlank(row.getPeriodName()), "请选择有效的生产周期方案，不能仅填写方案名称文本");
        row.setPeriodName(null);
        return null;
    }

    /**
     * 编辑生产订单时按固定表序锁定并核验生产周期方案变更、历史文本保护与可选重排依据。
     *
     * 执行流程：步骤一 -> 存在重排载荷时校验重排权限、单头查看权与周期一致，锁后重验（绑定未变保留原方案名快照） ->
     * 步骤二 -> 无重排且绑定了新 periodId 时锁并核验新大货周期并写入服务端方案名称；绑定未变不刷新且不阻断禁用周期 ->
     * 步骤三 -> 清空 periodId 时同步清空绑定快照；历史未绑定纯文本未变则保留，主动改新纯文本拒绝。
     *
     * @param row           合并单头后的待保存订单实体
     * @param old           库中原订单实体
     * @param input         编辑订单请求 DTO
     * @param manualNodeIds 本次人工里程碑新绑定的生产节点主键集合
     * @return 加锁并核验通过的周期视图（仅随单重排时非空）
     */
    private ApsPeriodVO resolveAndLockPeriodForUpdate(TradeOrderEntity row,
                                                      TradeOrderEntity old,
                                                      TradeOrderUpdateDTO input,
                                                      Set<Long> manualNodeIds) {
        ProductionMilestonePreviewDTO.Reschedule reschedule = input.getMilestoneReschedule();
        boolean periodChanged = !Objects.equals(old.getPeriodId(), row.getPeriodId());
        if (reschedule != null) {
            if (periodChanged) {
                requirePermission(ApsPeriodEntity.PERM_ORDER_APS_SELECT, "缺少生产订单选择排产方案权限");
            }
            requirePermission(ApsPeriodEntity.PERM_ORDER_MILESTONE_PREVIEW, "缺少按交期排节点权限");
            requireScheduleHeaderViewPermissions();
            check(row.getPeriodId() != null && Objects.equals(reschedule.getPeriodId(), row.getPeriodId()),
                    "排产周期方案已变化，请重新按交期预览");
            prelockNodesInOrder(row.getPeriodId(), manualNodeIds);
            check(apsPeriodService != null, "生产周期服务未就绪");
            ApsPeriodVO locked = apsPeriodService.queryForOrder(row.getPeriodId(), true);
            // 绑定未变时不刷新原订单保存的方案名称快照，新绑或换绑时取档案真实名称
            row.setPeriodName(periodChanged ? locked.getName() : old.getPeriodName());
            return locked;
        }
        if (row.getPeriodId() != null) {
            if (periodChanged) {
                requirePermission(ApsPeriodEntity.PERM_ORDER_APS_SELECT, "缺少生产订单选择排产方案权限");
                prelockNodesInOrder(row.getPeriodId(), manualNodeIds);
                check(apsPeriodService != null, "生产周期服务未就绪");
                ApsPeriodVO locked = apsPeriodService.queryForOrder(row.getPeriodId(), true);
                row.setPeriodName(locked.getName());
            } else {
                // 绑定未变：保留历史快照名称，即使周期已改名或禁用也不阻断无关编辑
                row.setPeriodName(old.getPeriodName());
            }
            return null;
        }
        // row.getPeriodId() == null：区分“解绑原周期”与“历史纯文本订单”
        if (old.getPeriodId() != null) {
            boolean periodNameSubmitted = fields.submitted(input, "periodName")
                    && fields.canEdit("fabricPurchase", "periodName");
            String submittedName = StringUtils.stripToNull(input.getPeriodName());
            if (periodNameSubmitted && submittedName != null
                    && !Objects.equals(submittedName, StringUtils.stripToNull(old.getPeriodName()))) {
                check(false, "请选择有效的生产周期方案，不能仅填写方案名称文本");
            }
            row.setPeriodName(null);
            return null;
        }
        // 历史未绑定纯文本订单：未修改保留原文本，允许显式清空，禁止填写新的纯文本替代绑定
        if (Objects.equals(old.getPeriodName(), row.getPeriodName())) {
            return null;
        }
        if (StringUtils.isBlank(row.getPeriodName())) {
            row.setPeriodName(null);
            return null;
        }
        check(false, "请选择有效的生产周期方案，不能仅填写方案名称文本");
        return null;
    }

    /**
     * 在既有手选节点又有周期锁定时，预先将两者全部节点主键合并按 ID 升序加锁，严格遵守 aps_node -> aps_workflow -> aps_period 表序。
     *
     * 执行流程：步骤一 -> 手选节点为空或缺少排产 DAO 时直接返回（由 queryForOrder 自身按表序加锁） ->
     * 步骤二 -> 无锁预读目标周期关联流程的节点主键并与手选节点合并排序 ->
     * 步骤三 -> 一次性按主键升序锁定 aps_node，避免后续 queryForOrder 与手选节点锁交错死锁。
     *
     * @param periodId      待锁定的生产周期主键
     * @param manualNodeIds 本次人工里程碑新绑定的生产节点主键集合
     */
    private void prelockNodesInOrder(Long periodId, Set<Long> manualNodeIds) {
        if (manualNodeIds == null || manualNodeIds.isEmpty() || apsNodeDao == null) {
            return;
        }
        Set<Long> combinedNodeIds = new HashSet<>(manualNodeIds);
        if (apsPeriodDao != null && apsWorkflowDao != null && periodId != null) {
            ApsPeriodEntity peekPeriod = apsPeriodDao.selectById(periodId);
            if (peekPeriod != null && peekPeriod.getWorkflowId() != null) {
                List<ApsWorkflowDao.RowRecord> peekRows = apsWorkflowDao.queryRows(peekPeriod.getWorkflowId());
                if (peekRows != null) {
                    for (ApsWorkflowDao.RowRecord rowRecord : peekRows) {
                        if (rowRecord.getNodeId() != null) {
                            combinedNodeIds.add(rowRecord.getNodeId());
                        }
                    }
                }
            }
        }
        List<Long> sortedIds = combinedNodeIds.stream().sorted().toList();
        apsNodeDao.lockNodes(sortedIds);
    }

    /**
     * 导入正式入库事务内按固定表序（aps_workflow -> aps_period）加锁重验生产周期仍有效、启用、大货、含主行且在双读范围内。
     *
     * 执行流程：步骤一 -> 校验导入方案所需周期与流程查询权及核心字段查看权 ->
     * 步骤二 -> 预读周期获取 workflowId，先锁 aps_workflow 再锁 aps_period，核对归属未变化 ->
     * 步骤三 -> 核验未禁用、大货（0）、含主排产行及 APS_PERIOD / APS_WORKFLOW 双读数据范围，返回锁定实体。
     *
     * @param periodId 导入匹配得到的生产周期主键
     * @return 已加排他锁且通过重验的生产周期实体
     */
    private ApsPeriodEntity lockAndVerifyImportedPeriod(Long periodId) {
        requirePermission(ApsPeriodEntity.PERM_QUERY, "缺少查询生产周期权限");
        requirePermission(ApsWorkflowEntity.PERM_QUERY, "缺少查询生产流程权限");
        requireFieldView(ApsPeriodEntity.RESOURCE, "name", "缺少生产周期名称查看权限");
        requireFieldView(ApsPeriodEntity.RESOURCE, "disabledFlag", "缺少生产周期状态查看权限");
        requireFieldView(ApsWorkflowEntity.RESOURCE, "orderType", "缺少生产流程订单类型查看权限");
        check(apsPeriodDao != null && apsWorkflowDao != null, "生产周期服务未就绪");

        ApsPeriodEntity peekPeriod = apsPeriodDao.selectById(periodId);
        check(peekPeriod != null && peekPeriod.getWorkflowId() != null, "生产周期不存在、已禁用或超出可用范围");
        ApsWorkflowEntity workflow = apsWorkflowDao.lockWorkflow(peekPeriod.getWorkflowId());
        ApsPeriodEntity period = apsPeriodDao.lockPeriod(periodId);
        check(period != null && workflow != null && Objects.equals(period.getWorkflowId(), peekPeriod.getWorkflowId()),
                "生产周期已变化或不存在，请重新导入");
        check(!period.isDisabled(), "生产周期已禁用，不能绑定到新订单");
        check(ApsWorkflowEntity.OrderType.BULK.equalsValue(workflow.getOrderType()),
                "仅大货生产周期可用于生产订单");
        check(apsWorkflowDao.hasMainRow(workflow.getId()), "来源生产流程缺少有效主排产节点");

        ResolvedDataScope periodScope = resolver.read(DataScopeTypeEnum.APS_PERIOD);
        ResolvedDataScope workflowScope = resolver.read(DataScopeTypeEnum.APS_WORKFLOW);
        check(matchesDataScope(period.getCreateBy(), period.getDepartmentId(), periodScope),
                "生产周期超出可见范围");
        check(matchesDataScope(workflow.getCreateBy(), workflow.getDepartmentId(), workflowScope),
                "来源生产流程超出可见范围");
        return period;
    }

    /** 校验重排预览及锁内重算所需的全部单头日期、周期天数与方案查看权。 */
    private void requireScheduleHeaderViewPermissions() {
        for (String field : SCHEDULE_HEADER_VIEW_FIELDS) {
            requireFieldView("fabricPurchase", field, "缺少按交期排节点所需的单头字段查看权限");
        }
    }

    /** 校验新建预览草稿中已填写的非空单头字段均具备新增填写权。 */
    private void verifyCreateDraftFieldEditPermissions(ProductionMilestonePreviewDTO input) {
        if (input.getOrderDate() != null) fields.requireEdit("fabricPurchaseCreate", "orderDate");
        if (input.getDeliveryDate() != null) fields.requireEdit("fabricPurchaseCreate", "deliveryDate");
        if (input.getPlannedOfflineDate() != null) fields.requireEdit("fabricPurchaseCreate", "plannedOfflineDate");
        if (input.getExFactoryDate() != null) fields.requireEdit("fabricPurchaseCreate", "exFactoryDate");
        if (input.getCycleDays() != null) fields.requireEdit("fabricPurchaseCreate", "cycleDays");
        if (input.getPeriodId() != null) fields.requireEdit("fabricPurchaseCreate", "periodName");
    }

    /** 校验编辑预览草稿中相对库中原值发生变化的单头字段均具备编辑修改权。 */
    private void verifyUpdateDraftFieldEditPermissions(TradeOrderEntity old, ProductionMilestonePreviewDTO input) {
        if (!Objects.equals(old.getOrderDate(), input.getOrderDate())) {
            fields.requireEdit("fabricPurchase", "orderDate");
        }
        if (!Objects.equals(old.getDeliveryDate(), input.getDeliveryDate())) {
            fields.requireEdit("fabricPurchase", "deliveryDate");
        }
        if (!Objects.equals(old.getPlannedOfflineDate(), input.getPlannedOfflineDate())) {
            fields.requireEdit("fabricPurchase", "plannedOfflineDate");
        }
        if (!Objects.equals(old.getExFactoryDate(), input.getExFactoryDate())) {
            fields.requireEdit("fabricPurchase", "exFactoryDate");
        }
        if (!Objects.equals(old.getCycleDays(), input.getCycleDays())) {
            fields.requireEdit("fabricPurchase", "cycleDays");
        }
        if (!Objects.equals(old.getPeriodId(), input.getPeriodId())) {
            fields.requireEdit("fabricPurchase", "periodName");
        }
    }

    /** 校验指定业务字段具备查看权，缺失时抛出 30005 无权异常。 */
    private void requireFieldView(String resource, String field, String message) {
        if (!fields.canView(resource, field)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, message);
        }
    }

    /** 校验当前登录人具备指定操作权限码，缺失时抛出 30005 无权异常。 */
    private void requirePermission(String permissionCode, String message) {
        if (!hasPermission(permissionCode)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, message);
        }
    }

    /** 判断当前登录人是否拥有指定操作权限码（超级管理员放行）。 */
    private static boolean hasPermission(String permissionCode) {
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains(permissionCode);
    }

    /** 按不可变 ResolvedDataScope 判定实体归属是否在有效数据范围内。 */
    private static boolean matchesDataScope(Long createBy, Long departmentId, ResolvedDataScope scope) {
        if (scope == null || scope.kind() == null || scope.kind() == ResolvedDataScope.Kind.NONE) {
            return false;
        }
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> scope.userId() != null && Objects.equals(createBy, scope.userId());
            case DEPARTMENTS -> scope.departmentIds() != null && departmentId != null
                    && scope.departmentIds().contains(departmentId);
            case SELF_OR_DEPARTMENTS -> (scope.userId() != null && Objects.equals(createBy, scope.userId()))
                    || (scope.departmentIds() != null && departmentId != null
                    && scope.departmentIds().contains(departmentId));
            case NONE, WAREHOUSES -> false;
        };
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

    /**
     * 查询当前部门和创建人范围内的生产订单调整历史。
     * 执行流程：核对单据类型 -> 按数据范围定位单头 -> 仅查本单可见历史。
     * @param id 生产订单主键
     * @param query 表头与分页条件
     * @return 调整轨迹分页结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public PageResult<AdjustmentHistoryVO> adjustmentHistory(Long id, AdjustmentHistoryQueryDTO query) {
        // 采购调价沿用调整历史，按单据类型限制可见列并核对关联档案。
        var order = read(id, null);
        if (current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE) {
            // 需要仓库、来源锁校验，当前事务仅作读取和锁定，不写数据。
            validatePurchase(order, details(id), false);
        } else check(current() == PRODUCTION_ORDER, "仅采购和生产订单支持调整");
        // 不接收客户端指定的明细或人员主键。
        return adjustments.page(order.getId(), query);
    }

    /**
     * 审批或改价前检查授权和原价上限。先重查关联来源 -> 校验仓库 -> 正向动作检查限价。
     * @param order 已通过单据范围校验的原单
     * @param rows 完整的已保存明细或本次调价后的明细
     * @param forward 是否执行正向动作
     */
    private void validatePurchase(TradeOrderEntity order, List<OrderLineEntity> rows, boolean forward) {
        // 加工采购由原料授权及需求校验补充订单侧范围。
        if (rows.stream().anyMatch(line -> line.getProcessingLineId() != null)) {
            processing.reserve(current(), order.getId(), rows, rows);
        }
        if (forward) warehouseMaterialPolicies.guardPurchase(order);
        purchaseReview.validate(order, rows, forward, false);
    }

    /**
     * 审后调价。执行流程：校验原单、调价和字段权限 -> 锁单检查执行及付款 ->
     * 按原行变更并校核限价 -> 更新版本、金额、逐行轨迹及审计。
     * @param input 当前版本、调整原因及逐行新价
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "采购审后调价")
    public void updatePrices(PurchasePriceDTO input) {
        // 独立动作只能写原币单价和本次原因，不允许普通编辑入口改写已审批单。
        check(current() == FABRIC_PURCHASE || current() == ACCESSORY_PURCHASE, "仅采购单允许审后调价");
        var row = read(input.getId(), input.getVersion());
        check(fields.canView("fabricPurchase", "status") && "APPROVED".equals(row.getStatus()),
                "仅可调整待财审的采购单");
        fields.requireEdit("fabricPurchase", "lines");
        fields.requireEdit("fabricPurchaseLine", "price");
        fields.requireEdit("fabricPurchase", "adjustmentReason");
        check(fields.canView("fabricPurchase", "adjustmentStatus")
                && fields.canView("fabricPurchaseLine", "quantity"), "请核对调整状态及采购数量查看权");
        purchaseReview.stage(row, "reprice");
        check(!orders.hasLineClosure(row.getId(), null), "请先在采购明细进度撤销行结案");
        // 采购锁与仓储、财务单据共用，已产生执行结果时不回刷原价。
        var before = details(row.getId());
        demand.guard(row, before);
        settlement.guardPrice(row.getId());
        // 分离变更前后行，静态校验之外还要拒绝越单、重复主键和未改动行。
        var next = BeanUtil.copyList(before, OrderLineEntity.class);
        var pending = next.stream().collect(Collectors.toMap(OrderLineEntity::getId, line -> line));
        for (var change : input.getChanges()) {
            var line = pending.remove(change.getId());
            check(line != null, "调价明细重复或不属于当前单据");
            check(line.getPrice() == null || line.getPrice().compareTo(change.getPrice()) != 0, "请只提交单价发生变化的行");
            line.setPrice(change.getPrice());
        }
        // 复用已有调价与限价授权，不再匹配新规则，也不重复自动结案。
        int count = pricingMatch.purchase(row, next, before);
        check(count == input.getChanges().size(), "调价明细已变化，请刷新");
        validatePurchase(row, next, true);
        OrderRules.calculate(row, next, false);
        row.setAdjustmentReason(input.getReason().strip());
        row.setAdjustmentStatus("ACCEPTED");
        RequestUtil.verifyCurrentSession();
        check(updateCurrent(row, "APPROVED") == 1, "采购单已变更，请刷新");
        // 按原顺序写入变更行，唯一键约束单据、操作前版本和行键。
        for (int index = 0; index < next.size(); index++) {
            var line = next.get(index);
            if (pending.containsKey(line.getId())) continue;
            var condition = Wrappers.lambdaUpdate(OrderLineEntity.class)
                    .eq(OrderLineEntity::getOrderId, row.getId()).eq(OrderLineEntity::getId, line.getId());
            line.setUpdateBy(null);
            line.setUpdateTime(null);
            check(lines.update(line, condition) == 1, "采购行已变更，请刷新");
            adjustments.append(row, input.getVersion(), before.get(index), line, "审后调价");
        }
        pricingMatch.recordAdjustment(row.getId(), count);
    }

    /**
     * 在来源锁内复核单据、版本、下发标志和用料权限。
     * @param input 生产订单及当前版本
     * @return 仅限允许同步用料的已审生产订单
     */
    private TradeOrderEntity bomOrder(OrderActionDTO input) {
        check(current() == PRODUCTION_ORDER && DemandLedger.allowed("order:productionorder:refreshBom")
                        && DemandLedger.allowed("order:productionorder:query")
                        && fields.canView("productionReview", "released")
                        && fields.canView("fabricPurchase", "status")
                        && fields.canView("fabricPurchase", "adjustmentStatus")
                        && fields.canView("fabricPurchase", "productionBom"),
                "请检查生产单及用料刷新授权");
        // 先锁生产单，后续制单下达、审核和领料也以此单为互斥边界。
        var row = read(input.getId(), input.getVersion(), false, true);
        check("APPROVED".equals(row.getStatus()) && !"PENDING".equals(row.getAdjustmentStatus())
                        && !ProductionReview.marks(row).contains("released"),
                "仅允许刷新未下发、无待审调整且尚未财审的已审生产订单");
        return row;
    }

    /**
     * 调整单耗及损耗。复核来源、原单版本和所有执行占用，再同步制单。
     * @param input 仅包含原用料行键与变化值
     * @return 实际更新的制单数，任一制单失效或不可改时回滚整单
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "调整用料并刷新制单")
    public int adjustBom(ProductionAdjustmentDTO.Bom input) {
        check(DemandLedger.allowed("order:productionorder:update") && DemandLedger.allowed("order:productionorder:adjustBom")
                && fields.canEdit("fabricPurchase", "productionBom"), "缺少生产订单用料调整权限");
        RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/bom/snapshots");
        // 物料计划可能已逐行确认或审核，不得通过调整用料使其失效。
        var row = bomOrder(input);
        check(!row.planLocked(), "请先撤审物料计划并取消备料确认");
        demand.guardBomAdjustment(row.getId());
        RequestUtil.verifyCurrentSession();
        check(updateCurrent(row, "APPROVED") == 1, "生产订单已变更，请刷新");
        snapshots.adjustConsumption(row, input.getRows());
        return mpsService.refreshMaterials(row);
    }

    /**
     * 只同步制单，不改变生产订单内容或版本。
     * @param input 生产单及版本
     * @return 刷新的制单数
     */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int refreshBom(OrderActionDTO input) {
        return mpsService.refreshMaterials(bomOrder(input));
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
        ProductionReview.lineChange(row);
        check(!row.planLocked(), "请先撤审订单物料计划并取消备料确认再调整 PO 或数量");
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
        if (accept) ProductionReview.lineChange(row);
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
        check(current() == PRODUCTION_ORDER && input.getVersion() != null && orders.hasSalesOrigin(input.getId()), "生产单无销售关联或版本已变化");
        // 销售单已锁，先在生产订单操作范围内读锁定版本，再读取生产行和制单，避免并发拆单漏检。
        var row = read(input.getId(), input.getVersion(), false, true);
        ProductionReview.lineChange(row);
        check(Set.of("DRAFT", "APPROVED").contains(row.getStatus())
                && !"PENDING".equals(row.getAdjustmentStatus()), "生产单已财审、结案或正在审批，无法联动");
        check(!row.planLocked(), "订单物料计划已审核或已确认备料，无法直接同步销售调整");
        var key = quantity ? "quantity" : "price";
        check(fields.canView("fabricPurchase", "lines") && fields.canView("fabricPurchaseLine", key)
                && fields.canView("fabricPurchaseLine", "itemId"), "无权查看关联生产明细");
        fields.requireEdit("fabricPurchase", "lines");
        fields.requireEdit("fabricPurchaseLine", key);
        var list = details(row.getId());
        var original = BeanUtil.copyList(list, OrderLineEntity.class);
        MpsOrder linked = null;
        if (quantity && "APPROVED".equals(row.getStatus())) {
            linked = demand.guardSalesQuantity(row, list);
            if (linked != null) {
                check(fields.canView("productionReview", "released"), "无权核对生产订单下发状态");
                RequestUtil.requireOpenRoute("PUT /openapi/mps/order");
            }
        } else {
            // 调价及生产草稿始终沿用原有有效制单阻断，不获取同步修改的例外。
            demand.guard(row, list);
        }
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
        if (linked != null) {
            // 同一事务锁内复核制单。拒绝任何范围、版本或用量偏差时，连同生产、销售和调整历史一并撤回。
            var prior = original.stream().filter(item -> lineId.equals(item.getId())).findFirst().orElseThrow();
            mpsService.synchronizeSaleQuantity(row, input.getVersion(), linked, prior, value);
        }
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
        // PO 是物测色行分组依据，申请及通过时都要核对。驳回保留原 PO，不受此限制。
        if (current() == PRODUCTION_ORDER && Set.of("PENDING", "ACCEPTED").contains(Objects.toString(row.getAdjustmentStatus(), ""))
                && operation != null && list.stream().anyMatch(line -> line.getRequestedPo() != null)) {
            check(!orders.hasPhysical(row.getId(), PhysicalEntity.Source.OrderColor.name()), "请先作废色行关联的物测单再调整 PO");
        }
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
