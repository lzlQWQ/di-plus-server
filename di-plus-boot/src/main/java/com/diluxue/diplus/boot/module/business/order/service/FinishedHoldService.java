package com.diluxue.diplus.boot.module.business.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.order.dao.FinishedHoldDao;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.FinishedHoldAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.FinishedHoldEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.FinishedHoldVO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.FinishedLotVO;
import com.diluxue.diplus.boot.module.business.stock.service.FinishedLotService;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.PRODUCTION_ORDER;

/**
 * 成品预留只占用批次和生产行，不生成出入库流水。释放按原记录整笔撤销。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class FinishedHoldService {
    private static final String RESOURCE = "productionFinishedHold";
    private static final List<String> INPUT = List.of("lineId", "lotId", "quantity");
    private static final Set<String> ACTIVE = Set.of("APPROVED", "FINANCED");
    private final FinishedHoldDao holds;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;
    private final SupplyDao supply;
    private final StockLots lots;
    private final ObjectProvider<FinishedLotService> stock;

    /** 拒绝失权和越量请求，不泄露其他部门的明细。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            log.error("生产订单 - 成品预留校验失败, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 预留来源可见需同时具备订单查询和配码、数量、预留投影字段。 */
    private boolean visible() {
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || permissions != null && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains("order:productionorder:query"))
                && List.of("orderNo", "status", "lines").stream().allMatch(k -> fields.canView(PRODUCTION_ORDER.resource, k))
                && List.of("itemId", "color", "sizeName", "quantity").stream().allMatch(k -> fields.canView("productionOrderLine", k))
                && INPUT.stream().allMatch(k -> fields.canView(RESOURCE, k));
    }

    /** 订单页指定生产单范围，写入锁与自制及外协入库共用；不使用本人关联扩展写权。 */
    private TradeOrderEntity header(Long id, Integer version, boolean adding) {
        // 开放应用必须同时具备两端来源查询授权，单独授予写入口不能跳过来源范围。
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/stock/finished/page");
        check(visible() && List.of("batch", "color", "size", "warehouseName", "available", "reserved", "balance", "itemCode")
                .stream().allMatch(k -> fields.canView("stockFinished", k)), "缺少生产订单、预留或成品台账查看权限");
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getVersion, TradeOrderEntity::getStatus, TradeOrderEntity::getAdjustmentStatus)
                .eq(TradeOrderEntity::getId, id).eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name());
        var row = orders.selectOne(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)
                .last(version != null, "FOR UPDATE"));
        check(row != null && (version == null || version.equals(row.getVersion())), "订单已变更或不在权限范围，请刷新");
        if (adding) {
            // 审批中的数量不能继续分配，释放不受此限制。
            check(fields.canView(PRODUCTION_ORDER.resource, "adjustmentStatus") && ACTIVE.contains(row.getStatus())
                    && !"PENDING".equals(row.getAdjustmentStatus()), "请先审核生产订单并完成待批调整");
            INPUT.forEach(k -> fields.requireEdit(RESOURCE + "Create", k));
        }
        return row;
    }

    /** 只查当前已验权订单所属的配码。 */
    private OrderLineEntity line(Long orderId, Long id) {
        var row = lines.selectOne(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getItemId, OrderLineEntity::getSizeName,
                        OrderLineEntity::getColor, OrderLineEntity::getQuantity)
                .eq(OrderLineEntity::getOrderId, orderId).eq(OrderLineEntity::getId, id));
        check(row != null, "订单配码行已变化，请刷新");
        return row;
    }

    /** 空规格和无批号库存均不能靠文本猜测匹配。 */
    static boolean matches(OrderLineEntity line, Lot lot) {
        return lot.styleId != null && lot.styleId.equals(line.getItemId()) && lot.materialId == null
                && lot.batch != null && !lot.batch.isBlank()
                && lot.color != null && !lot.color.isBlank() && lot.color.equals(line.getColor())
                && lot.size != null && !lot.size.isBlank() && lot.size.equals(line.getSizeName());
    }

    /** 同一生产行按已入库、待入库、退货及有效预留合计，仅用于额度校验。 */
    private BigDecimal remaining(OrderLineEntity row) {
        var used = supply.finishedUsedBatch(Set.of(row.getId()), null, null).stream()
                .map(item -> item.quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        return row.getQuantity().subtract(used);
    }

    /** 批次和仓库来自库存台账，不接收前端文本。 */
    private static FinishedHoldVO project(Long lineId, Lot lot, String warehouse) {
        var out = new FinishedHoldVO();
        out.setLineId(lineId);
        out.setWarehouseName(warehouse);
        out.setLotId(lot.id);
        out.setBatch(lot.batch);
        return out;
    }

    /** 按所选生产配码和仓库查询，先按款色码筛选，再批量复核仓库、货品、库位和原入库单。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FinishedHoldVO> candidates(Long id, Long lineId, Long warehouseId) {
        header(id, null, true);
        stock.getObject().requireHoldWarehouse(warehouseId);
        var row = line(id, lineId);
        if (remaining(row).signum() <= 0) return List.of();
        var candidates = lots.list(Set.of(warehouseId), false).stream()
                .filter(lot -> matches(row, lot) && lot.available.compareTo(BigDecimal.ONE) >= 0).toList();
        var labels = stock.getObject().reservable(candidates, false);
        return candidates.stream().filter(lot -> labels.containsKey(lot.id)).map(lot -> {
            var out = project(lineId, lot, labels.get(lot.id));
            out.setAvailable(lot.available);
            return out;
        }).toList();
    }

    /** 读取有效预留，按同仓批量裁剪无权批次。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FinishedHoldVO> queryList(Long id) {
        header(id, null, false);
        var active = holds.selectList(Wrappers.lambdaQuery(FinishedHoldEntity.class)
                .eq(FinishedHoldEntity::getOrderId, id).eq(FinishedHoldEntity::getReleased, false)
                .orderByDesc(FinishedHoldEntity::getCreateTime, FinishedHoldEntity::getId));
        var ids = active.stream().map(FinishedHoldEntity::getLotId).collect(Collectors.toSet());
        var rows = lots.byIds(ids, false).stream().filter(lot -> lot.styleId != null && lot.materialId == null).toList();
        var byId = rows.stream().collect(Collectors.toMap(lot -> lot.id, Function.identity()));
        Map<Long, String> labels = new HashMap<>();
        rows.stream().collect(Collectors.groupingBy(lot -> lot.warehouseId)).values()
                .forEach(group -> labels.putAll(stock.getObject().reservable(group, true)));
        return active.stream().filter(item -> labels.containsKey(item.getLotId())).map(item -> {
            var out = project(item.getLineId(), byId.get(item.getLotId()), labels.get(item.getLotId()));
            out.setId(item.getId());
            out.setQuantity(item.getQuantity());
            return out;
        }).toList();
    }

    /** 台账已复核该批次和仓库，逐单补查订单范围，不反向暴露未授权预留。 */
    public List<FinishedLotVO> finishedClaims(Long lotId) {
        if (!visible()) return List.of();
        var active = holds.selectList(Wrappers.lambdaQuery(FinishedHoldEntity.class)
                .eq(FinishedHoldEntity::getLotId, lotId).eq(FinishedHoldEntity::getReleased, false)
                .orderByDesc(FinishedHoldEntity::getCreateTime, FinishedHoldEntity::getId));
        if (active.isEmpty()) return List.of();
        // 仅取经过订单范围校验的单头。
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getStatus)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getId, active.stream().map(FinishedHoldEntity::getOrderId).collect(Collectors.toSet()))
                .orderByDesc(TradeOrderEntity::getCreateTime, TradeOrderEntity::getId);
        var headers = orders.selectList(scopes.query(query, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))
                .stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        return active.stream().filter(item -> headers.containsKey(item.getOrderId())).map(item -> {
            var order = headers.get(item.getOrderId());
            return new FinishedLotVO(item.getId().toString(), "生产订单成品预留", order.getOrderNo(), order.getStatus(),
                    item.getQuantity().toPlainString(), null, null, null);
        }).toList();
    }

    /** 所有后续写入都由原订单状态、版本和范围共同保护。 */
    private void advance(TradeOrderEntity order) {
        // 等待库存或订单锁期间若会话已撤销，不再写入。
        RequestUtil.verifyCurrentSession();
        var update = Wrappers.lambdaUpdate(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, PRODUCTION_ORDER.name()).eq(TradeOrderEntity::getId, order.getId())
                .eq(TradeOrderEntity::getStatus, order.getStatus())
                .eq(TradeOrderEntity::getVersion, order.getVersion())
                .set(TradeOrderEntity::getVersion, order.getVersion() + 1)
                .set(TradeOrderEntity::getUpdateBy, RequestUtil.getRequestUserId())
                .set(TradeOrderEntity::getUpdateTime, DateUtil.now());
        // 只更改版本和审计列，避免局部实体触发原单可空字段的覆盖更新。
        check(orders.update(null, scopes.update(update, PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId)) == 1,
                "订单状态或版本已变化，请刷新");
    }

    /** 按实际可用与剩余生产量两项独立限额，拒绝部分成功。 */
    static void verify(OrderLineEntity line, Lot lot, BigDecimal remaining, BigDecimal quantity) {
        check(matches(line, lot), "请选择与订单款号、颜色和尺码一致的成品批次");
        check(quantity.compareTo(lot.available) <= 0, "成品批次可用量不足");
        check(quantity.compareTo(remaining) <= 0, "预留与已占用的入库量合计超过订单配码件数");
    }

    /** 原单、库存批次和关联记录同事务。版本推进失败时整笔撤销。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "预留成品")
    public void create(FinishedHoldAddDTO input) {
        header(input.getId(), null, true);
        // 先按仓和来源批次锁定，随后锁定生产单并重查额度。
        var lot = stock.getObject().lockHold(input.getLotId(), false);
        var order = header(input.getId(), input.getVersion(), true);
        var row = line(order.getId(), input.getLineId());
        verify(row, lot, remaining(row), input.getQuantity());
        var hold = new FinishedHoldEntity();
        hold.setOrderId(order.getId());
        hold.setOrderVersion(order.getVersion());
        hold.setLineId(row.getId());
        hold.setLotId(lot.id);
        hold.setQuantity(input.getQuantity());
        advance(order);
        check(holds.insert(hold) == 1, "预留失败，请刷新订单");
    }

    /** 只接受当前订单名下的在用预留，锁后通过版本和状态检验并发释放。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "释放成品")
    public void release(FinishedHoldAddDTO.Release input) {
        header(input.getId(), null, false);
        var hold = holds.selectOne(Wrappers.lambdaQuery(FinishedHoldEntity.class)
                .eq(FinishedHoldEntity::getId, input.getHoldId()).eq(FinishedHoldEntity::getOrderId, input.getId())
                .eq(FinishedHoldEntity::getReleased, false));
        check(hold != null, "预留已释放或不属于当前订单");
        stock.getObject().lockHold(hold.getLotId(), true);
        var order = header(input.getId(), input.getVersion(), false);
        line(order.getId(), hold.getLineId());
        advance(order);
        var patch = new FinishedHoldEntity();
        patch.setVersion(hold.getVersion());
        patch.setReleased(true);
        check(holds.update(patch, Wrappers.lambdaUpdate(FinishedHoldEntity.class)
                .eq(FinishedHoldEntity::getId, hold.getId()).eq(FinishedHoldEntity::getOrderId, order.getId())
                .eq(FinishedHoldEntity::getReleased, false)) == 1, "预留状态已变化，请刷新");
    }
}
