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
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeSourceDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.MaterialPlanActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicies;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageModule;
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
    private NoticeSourceDao noticeSourceDao;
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
        // 适用备料确认的单据先确认再审核，确认和审核均有独立开关与授权。
        boolean confirm = review && confirmationRequired(row);
        boolean autoConfirm = confirm && Boolean.TRUE.equals(automation.get(ProductItemPolicies.CONFIRM));
        boolean autoReview = review && automation.get(OrderBomPolicies.AUTO_APPROVE);
        if (review && !autoConfirm && (confirm || !autoReview)) return;
        boolean reserve = !review && (automation.get(OrderBomPolicies.HOLD) || automation.get(OrderBomPolicies.TRANSIT));
        if (!review && !reserve && !automation.get(OrderBomPolicies.PURCHASE)) return;
        check(current() == PRODUCTION_ORDER && "APPROVED".equals(row.getStatus())
                && DemandLedger.allowed("order:productionorder:approve"), "没有生产订单审核权限");
        if (!review && !reserve && !matchesType(row)) return;
        if (!bom.exists(Wrappers.lambdaQuery(ProductionBomEntity.class).eq(ProductionBomEntity::getOrderId, row.getId()))) return;
        if (review) {
            // 自动确认和自动审核均进代理，记录独立审计且在同一生产审核事务内失败回滚。
            var input = new MaterialPlanActionDTO();
            input.setId(row.getId());
            input.setVersion(row.getVersion());
            if (autoConfirm) {
                check(DemandLedger.allowed("order:materialplan:autoConfirm"), "缺少计划自动确认备料权限");
                RequestUtil.requireOpenRoute("PUT /openapi/order/material-plan/confirm");
                self.getObject().confirm(input, true);
                if (!autoReview) return;
                // 使用锁内确认后的版本，禁止沿用生产审核前读取的旧版本。
                input.setVersion(orders.selectById(row.getId()).getVersion());
            }
            RequestUtil.requireOpenRoute("PUT /openapi/order/material-plan/approve");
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
        // 生产审核自动触发沿用无明细的整单请求。
        var rows = input instanceof MaterialPlanActionDTO action ? action.getRows() : null;
        return changePlan(input, rows, approve, false);
    }

    /**
     * 锁定来源 → 复核备料确认或撤销条件 → 保存原单版本和行状态。
     * @param input 原单及配码行
     * @param confirm 是否确认
     * @return 计划主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "物料计划备料确认",
            operationExpression = "#confirm ? '确认订单物料计划备料' : '取消订单物料计划备料确认'")
    public String confirm(MaterialPlanActionDTO input, boolean confirm) {
        return changePlan(input, input.getRows(), confirm, true);
    }

    /** 锁定最新生产单 -> 重查已审或免审的选中需求 -> 按公司策略补抵余料 -> 提升原单版本防重。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "物料计划匹配余料")
    public String reserveSelected(MaterialPlanActionDTO input) {
        // 不允许以空选或省略明细自动匹配整张计划。
        check(input.getRows() != null, "请选择需要匹配余料的需求明细");
        check(current() == PRODUCTION_ORDER && DemandLedger.allowed("order:productionorder:query")
                && DemandLedger.allowed("order:materialplan:query") && DemandLedger.allowed("order:materialplan:transfer")
                && DemandLedger.allowed("order:productionorder:transfer") && fields.canView("productionOrder", "status")
                && fields.canView("productionOrder", "orderNo") && fields.canView("materialPlan", "orderNo")
                && fields.canView("materialPlan", "approvalRequired") && fields.canView("materialPlan", "approved")
                && fields.canView("materialPlan", "partialApproved") && fields.canView("materialPlanLine", "approved")
                && fields.canView("materialPlanLine", "plannedQty"), "缺少物料计划转单或需求状态查看权限");
        // 明细键和整批审批使用同一生产单范围与版本锁。
        var selected = selectedKeys(input.getRows());
        var row = lockPlan(input);
        // 公司启用逐行审核时，禁止用全单中其他已审行替代本次所选行。
        boolean required = automation.get(OrderBomPolicies.APPROVAL);
        var lines = new ArrayList<MaterialPlanLineVO>();
        for (var line : demandForReview(row)) {
            // 冻结 BOM 与配码共同定位一条需求。
            var detail = line.getSourceLineIds().getFirst();
            if (!selected.remove(line.getSourceBomId() + ":" + detail)) continue;
            check(!required || row.planApproved(line.getSourceBomId(), detail), "请先审核选中的物料需求");
            lines.add(line);
        }
        // 不接受跨订单、过期或仅存在于筛选汇总中的行。
        check(selected.isEmpty() && !lines.isEmpty(), "所选需求已变化，请刷新物料计划");
        reserveDemand(row, lines, true);
        // 生成抵扣单与原单版本同时提交，重复请求不得沿用旧版本。
        persistPlan(row, Boolean.TRUE.equals(row.getMaterialPlanApproved()));
        return row.getId().toString();
    }

    /** 校验实际可操作的生产单范围 -> 锁后重验版本 -> 排除调整中的订单。 */
    private TradeOrderEntity lockPlan(OrderActionDTO input) {
        // 行锁覆盖确认、审核、生产调整和下游需求分配。
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .eq(TradeOrderEntity::getId, input.getId())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED");
        var row = orders.selectOne(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId).last("FOR UPDATE"));
        check(row != null && row.getVersion().equals(input.getVersion()),
                "计划状态或版本已变化，或不在可操作范围内，请刷新");
        check(!"PENDING".equals(row.getAdjustmentStatus()), "请先处理生产订单调整申请");
        return row;
    }

    /** 验证独立操作和字段 → 锁单复核 → 落库 → 仅对新通过的需求执行自动化。 */
    private String changePlan(OrderActionDTO input, List<MaterialPlanActionDTO.Row> rows, boolean forward, boolean confirmation) {
        // 仅由内部审核和确认入口指定动作，客户端不能传目标状态。
        String permission = confirmation ? (forward ? "confirm" : "unconfirm") : (forward ? "approve" : "unapprove");
        check(current() == PRODUCTION_ORDER && DemandLedger.allowed("order:productionorder:query")
                && DemandLedger.allowed("order:materialplan:query")
                && DemandLedger.allowed("order:materialplan:" + permission)
                && fields.canView("materialPlan", "approvalRequired") && fields.canView("materialPlan", "approved")
                && fields.canView("productionOrder", "status") && fields.canView("productionOrder", "orderNo")
                && fields.canView("materialPlan", "orderNo"), "缺少物料计划审核操作或状态查看权限");
        check(!forward || automation.get(OrderBomPolicies.APPROVAL), "公司未启用计划审核");
        // 与匹配余料、需求分摊使用相同的生产单锁。
        var row = lockPlan(input);
        // 开关关闭后仍可逆向释放历史确认和审核。
        boolean needConfirmation = forward && confirmationRequired(row);
        check(!confirmation || !forward || needConfirmation, "本单未启用备料确认");
        if (confirmation || needConfirmation) check(fields.canView("materialPlan", "confirmationRequired")
                && fields.canView("materialPlanLine", "confirmed"), "缺少备料确认状态查看权限");
        // 既有整单撤审不依赖已停用的款号、颜色或物料档案。
        boolean approved = Boolean.TRUE.equals(row.getMaterialPlanApproved());
        boolean partial = row.getMaterialPlanRows() != null && !row.getMaterialPlanRows().isEmpty();
        if (rows != null || confirmation || partial) check(fields.canView("materialPlanLine", "approved")
                && fields.canView("materialPlan", "partialApproved"), "缺少物料计划逐行审核状态查看权限");
        // 只把本次新审批的行交给后续抵扣和采购。
        List<MaterialPlanLineVO> lines = List.of();
        if (!confirmation && !forward && rows == null) {
            check(approved || partial, "物料计划尚未审核");
            // 所有部门的有效占用都需要保护，错误中不披露关联单据内容。
            var used = ledger.balances(Set.of(row.getId()), null, true);
            check(used.pending.isEmpty() && used.purchased.isEmpty(), "请先释放计划关联申购和采购占用");
            check(used.offsets.isEmpty(), "请先释放计划关联库存及在途抵扣");
            check(used.issued.values().stream().allMatch(qty -> qty.signum() == 0), "请先释放计划关联领料");
            check(noticeSourceDao.pendingIssues(row.getId()).isEmpty(), "请先释放计划关联的领料通知或待过账领料");
            check(orders.materialProcessingClaim(row.getId(), null) == null, "请先释放计划关联的物料加工");
            row.setMaterialPlanApproved(false);
            row.setMaterialPlanRows(Set.of());
        } else {
            lines = transition(row, rows, forward, confirmation, needConfirmation);
        }
        // 后续采购必须使用保存后的最新版本。
        persistPlan(row, approved);
        if (forward && !confirmation) afterReview(row, lines);
        return row.getId().toString();
    }

    /** 复核当前授权 -> 按生产状态、原审核标记和版本更新计划，冲突整笔回滚。 */
    private void persistPlan(TradeOrderEntity row, boolean approved) {
        RequestUtil.verifyCurrentSession();
        // 原始整单状态及乐观锁版本必须仍匹配。
        var condition = Wrappers.lambdaUpdate(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getId, row.getId()).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .eq(TradeOrderEntity::getMaterialPlanApproved, approved).eq(TradeOrderEntity::getStatus, row.getStatus());
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        check(orders.update(row, scopes.update(condition, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)) == 1,
                "计划已被修改，请刷新");
    }

    /** 限制选择数 -> 去重冻结用料与配码的组合键；整单审批允许省略行。 */
    private static Set<String> selectedKeys(List<MaterialPlanActionDTO.Row> rows) {
        // 后续从此集合移除命中项，剩余键表示有不存在或跨单的请求。
        var selected = new HashSet<String>();
        if (rows != null) {
            check(!rows.isEmpty() && rows.size() <= 500, "一次请选择 1 到 500 条需求");
            for (var part : rows) check(part != null && selected.add(part.getSourceBomId() + ":" + part.getSourceLineId()),
                    "需求明细重复或为空");
        }
        return selected;
    }

    /** 按数据库真实适用的 BOM 与生产明细核对请求，防止用任意主键拼接或重复勾选。 */
    private List<MaterialPlanLineVO> transition(TradeOrderEntity row, List<MaterialPlanActionDTO.Row> rows,
                                               boolean forward, boolean confirmation, boolean required) {
        // 整单反向校验与逐行操作都依据当前完整需求，不能借筛选遗漏不可见行。
        var all = demandForReview(row);
        var selected = selectedKeys(rows);
        // 整单已审历史记录按原需求还原，支持撤审其中一行。
        var approvals = new LinkedHashSet<String>();
        var confirmations = new LinkedHashSet<String>();
        if (row.getMaterialConfirmedRows() != null) confirmations.addAll(row.getMaterialConfirmedRows());
        // 撤审或取消确认时仅保护所选行上的有效占用。
        var used = forward ? null : ledger.balances(Set.of(row.getId()), null, true);
        // 通知转出后由领料接管，按配码一次性查全所有部门待处理占用，不按 BOM 整组扩大限制。
        var pending = forward ? Set.<DemandLedger.Key>of() : noticeSourceDao.pendingIssues(row.getId()).stream()
                .map(line -> new DemandLedger.Key(line.bomId, String.valueOf(line.styleLineId))).collect(Collectors.toSet());
        var changed = new ArrayList<MaterialPlanLineVO>();
        for (var line : all) {
            // 分摊账与审批使用完全相同的两级键。
            var key = new DemandLedger.Key(line.getSourceBomId(), line.getSourceLineIds().getFirst());
            String id = key.bomId() + ":" + key.lineId();
            boolean approved = row.planApproved(key.bomId(), key.lineId());
            if (approved) approvals.add(id);
            if (rows != null && !selected.remove(id)) continue;
            if ((confirmation ? confirmations.contains(id) : approved) == forward) {
                check(rows == null, "选中需求状态已变化，请刷新后重新选择");
                continue;
            }
            if (used != null) {
                check(!pending.contains(key), "请先释放所选需求关联的领料通知或待过账领料");
                // 全额转拨后的原抵扣净量为零，但反拨仍会恢复该配码的占用。与整单撤审一样，先释放原抵扣。
                check(!used.offsets.containsKey(key) && used.occupied(key).signum() == 0
                                && used.issued.getOrDefault(key, ZERO).signum() == 0,
                        "请先释放所选需求关联的申购、采购、抵扣或领料");
            }
            if (confirmation) {
                check(!approved, "请先撤审所选需求再变更备料确认");
                if (forward) confirmations.add(id);
                else confirmations.remove(id);
            } else if (forward) {
                check(!required || confirmations.contains(id), "请先确认所选需求的备料");
                approvals.add(id);
            } else approvals.remove(id);
            changed.add(line);
        }
        check(selected.isEmpty() && !changed.isEmpty(), "未找到可操作的需求，请刷新计划");
        if (!forward) {
            // 加工按同一 BOM 的所有配码合并，任一配码撤审都将导致原单来源失效。
            var ids = changed.stream().map(MaterialPlanLineVO::getSourceBomId).collect(Collectors.toSet());
            check(orders.materialProcessingClaim(row.getId(), ids) == null, "请先释放所选用料关联的物料加工");
        }
        if (confirmation) row.setMaterialConfirmedRows(confirmations);
        else {
            row.setMaterialPlanApproved(approvals.size() == all.size());
            row.setMaterialPlanRows(row.getMaterialPlanApproved() ? Set.of() : approvals);
        }
        return changed;
    }

    /**
     * 加工单已在同一事务持有生产单锁。复核生产范围和状态 → 展开全部适用配码 → 按所选 BOM 逐一核验审批。
     * @param orderId 生产单主键
     * @param bomIds 加工产出实际引用的冻结用料主键
     * @return 已复核的完整需求，供加工单继续校验物料、规格、单位和数量
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public MaterialPlanVO assertProcessingAllowed(Long orderId, Set<Long> bomIds) {
        check(orderId != null && bomIds != null && !bomIds.isEmpty(), "请选择加工所需的订单用料");
        RequestUtil.requireOpenRoute("GET /openapi/order/material-plan/page");
        check(DemandLedger.allowed("order:productionorder:query") && DemandLedger.allowed("order:materialplan:query")
                && fields.canView("productionOrder", "orderNo") && fields.canView("productionOrder", "status")
                && fields.canView("materialPlan", "orderNo"), "缺少生产订单或物料计划查询权限");
        // 在加工侧持有的生产单锁内读当前状态，排除待调整、已结案或不在数据范围内的来源。
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getId, orderId).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED");
        var source = orders.selectOne(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId).last("FOR UPDATE"));
        check(source != null && !"PENDING".equals(source.getAdjustmentStatus()), "生产订单不可用或有待审批调整");
        // 先复核来源完整可见性，不允许把无权配码从待审核集合中排除。
        var plan = completeDemand(Set.of(orderId)).get(orderId);
        check(plan != null, "请核对订单物料、款色码及用量查看权限");
        boolean review = automation.get(OrderBomPolicies.APPROVAL);
        if (review) check(fields.canView("materialPlan", "approvalRequired") && fields.canView("materialPlan", "approved")
                && (Boolean.TRUE.equals(source.getMaterialPlanApproved()) || fields.canView("materialPlanLine", "approved")),
                "缺少物料计划审核状态查看权限");
        // 同一用料可能对应多条生产配码，必须全部审核，且每个请求的 BOM 都要有实际适用行。
        var matched = new HashSet<Long>();
        for (var line : plan.getLines()) {
            if (!bomIds.contains(line.getSourceBomId())) continue;
            matched.add(line.getSourceBomId());
            if (review) check(line.getSourceLineIds() != null && !line.getSourceLineIds().isEmpty()
                    && line.getSourceLineIds().stream().allMatch(id -> source.planApproved(line.getSourceBomId(), id)),
                    "请先审核加工用料对应的全部配码需求");
        }
        check(matched.equals(bomIds), "加工用料已变化，请重新核对生产订单");
        return plan;
    }

    /** 先按已存在的占用取净需求，再分配批次和在途，最后由采购重新查询实际占用。 */
    private void afterReview(TradeOrderEntity row, List<MaterialPlanLineVO> lines) {
        // 只有审批联动能自动采购，事后匹配余料不会生成新采购单。
        reserveDemand(row, lines, false);
        if (automation.get(OrderBomPolicies.PURCHASE) && matchesType(row)) purchase(row, lines);
    }

    /** 校验抵扣开关与授权 -> 重算实际未覆盖量 -> 按来源分配，手工触发时无匹配应明确反馈。 */
    private void reserveDemand(TradeOrderEntity row, List<MaterialPlanLineVO> lines, boolean manual) {
        // 手工补抵与原审核后联动使用完全相同的公司策略。
        boolean hold = automation.get(OrderBomPolicies.HOLD);
        boolean transit = automation.get(OrderBomPolicies.TRANSIT);
        check(!manual || hold || transit, "公司尚未启用库存或在途自动抵扣，请改用单行手工抵扣");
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
            // 抵扣策略仅限定本次分配范围，采购仍复核所有新审核需求的净额。
            var eligible = reservationLines(row, lines);
            if (manual) {
                // 主动选择不得静默忽略不符合策略或已经没有余额的行。
                check(eligible.size() == lines.size(), "部分需求不符合公司抵扣范围，请核对备料确认、物料来源和备料标记");
                check(eligible.stream().allMatch(line -> line.getRemainingQty().signum() > 0),
                        "部分需求已结案或没有未覆盖量，请重新选择");
            }
            // 占用服务逐行扣减本次成功生成的抵扣量，不能跨物料或计量单位相加。
            var before = manual ? eligible.stream().map(MaterialPlanLineVO::getRemainingQty).toList() : List.of();
            if (!eligible.isEmpty()) supply.getObject().reservePlan(row, eligible);
            if (manual) check(!before.equals(eligible.stream().map(MaterialPlanLineVO::getRemainingQty).toList()),
                    "未找到可抵扣的库存或在途余料，请核对仓库、规格、颜色和单位");
        }
    }

    /** 读取公司策略 → 校验筛选字段的来源和计划权限 → 按确认、物料来源或备料标记选择。 */
    List<MaterialPlanLineVO> reservationLines(TradeOrderEntity row, List<MaterialPlanLineVO> lines) {
        // 旧公司未配置时延续全部需求。
        String scope = StringUtils.defaultIfBlank(automation.get(OrderBomPolicies.RESERVE_SCOPE), "1");
        if ("1".equals(scope)) return lines;
        if ("3".equals(scope)) {
            check(fields.canView("materialPlanLine", "mateSource") && fields.canView("productionOrderBom", "mateSource"),
                    "自动抵扣缺少物料来源查看权限");
            return lines.stream().filter(line -> !"库存".equals(line.getMateSource())).toList();
        }
        check("2".equals(scope) || "4".equals(scope), "请检查自动抵扣范围配置");
        check(fields.canView("materialPlanLine", "confirmed"), "自动抵扣缺少备料确认状态查看权限");
        if ("4".equals(scope)) check(fields.canView("materialPlanLine", "spareFlag")
                && fields.canView("productionOrderBom", "spareFlag"), "自动抵扣缺少备料标记查看权限");
        if (row.getMaterialConfirmedRows() == null) return List.of();
        return lines.stream().filter(line -> row.getMaterialConfirmedRows()
                        .contains(line.getSourceBomId() + ":" + line.getSourceLineIds().getFirst()))
                .filter(line -> !"4".equals(scope) || !Boolean.TRUE.equals(line.getSpareFlag())).toList();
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
        return matchesType(row, automation.get(OrderBomPolicies.SCOPE));
    }

    /** 启用时只约束公司选择的订单类型，沿用历史空值按普通订单处理。 */
    private boolean confirmationRequired(TradeOrderEntity row) {
        if (!Boolean.TRUE.equals(automation.get(OrderBomPolicies.CONFIRM))) return false;
        check(fields.canView("productionOrder", "orderType"), "缺少生产订单类型查看权限");
        return matchesType(row, automation.get(OrderBomPolicies.CONFIRM_SCOPE));
    }

    /** 备料确认与自动采购采用相同类型字典，分别读取各自配置。 */
    private static boolean matchesType(TradeOrderEntity row, String scope) {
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
        if (StringUtils.isNotBlank(query.getExtensionFilter())) {
            pageFields.restrictProjection(filter, PageModule.materialPlan, query.getExtensionFilter());
        }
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
        // 配置和行状态各自受控，不让无法查看审批状态的调用方通过部分标记推算。
        boolean seePartial = seeApproval && fields.canView("materialPlan", "partialApproved");
        boolean seeDetails = seeApproval && fields.canView("materialPlanLine", "approved");
        boolean seeConfirmed = fields.canView("materialPlanLine", "confirmed");
        boolean seeConfirmation = fields.canView("materialPlan", "confirmationRequired");
        boolean confirm = seeConfirmation && Boolean.TRUE.equals(automation.get(OrderBomPolicies.CONFIRM));
        String confirmationScope = confirm && fields.canView("productionOrder", "orderType")
                ? automation.get(OrderBomPolicies.CONFIRM_SCOPE) : null;
        for (var record : page.getRecords()) {
            var header = new MaterialPlanVO();
            header.setApprovalRequired(required);
            if (seeApproval) header.setApproved(record.getMaterialPlanApproved());
            if (seePartial) header.setPartialApproved(record.getMaterialPlanRows() != null && !record.getMaterialPlanRows().isEmpty());
            if (seeConfirmation && (!confirm || confirmationScope != null)) {
                header.setConfirmationRequired(confirm && matchesType(record, confirmationScope));
            }
            header.setId(record.getId());
            header.setVersion(record.getVersion());
            header.setOrderNo(record.getOrderNo());
            if (columns.containsKey("deliveryDate")) header.setDeliveryDate(record.getDeliveryDate());
            header.setLines(new ArrayList<>());
            output.put(header.getId(),header);
        }
        if (!Boolean.TRUE.equals(query.getHeadersOnly()) && !output.isEmpty() && fields.canView("materialPlan","lines") && fields.canView("materialPlanLine","itemId")
                && keys.containsAll(List.of("productionBom","sourceStyle","bom.itemId","bom.materialId","bom.po",
                        "bom.styleColor","bom.styleSize"))) {
            expand(output,keys,query,null,false);
            // 只向授权的订单用料明细回填，汇总选择器和业务占用计算均不消费赠量。
            if (fields.canView("materialPlanLine", "deliveryGiftQty")) {
                supply.getObject().fillDeliveryGifts(output.values().stream().flatMap(header -> header.getLines().stream()).toList());
            }
            // 只在权限过滤过的实际需求上回显，聚合选择器不复用逐行审核状态。
            for (var record : page.getRecords()) {
                for (var line : output.get(record.getId()).getLines()) {
                    // 普通计划逐行展开，配码键唯一。
                    String id = line.getSourceLineIds().getFirst();
                    if (seeDetails) line.setApproved(record.planApproved(line.getSourceBomId(), id));
                    if (seeConfirmed) line.setConfirmed(record.getMaterialConfirmedRows() != null
                            && record.getMaterialConfirmedRows().contains(line.getSourceBomId() + ":" + id));
                }
            }
        }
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
        if (keys.contains("bom.mateSource") && fields.canView("materialPlanLine", "mateSource")) line.setMateSource(m.getMateSource());
        if (keys.contains("bom.spareFlag") && fields.canView("materialPlanLine", "spareFlag")) line.setSpareFlag(m.getSpareFlag());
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
