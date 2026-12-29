package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseMaterialPolicies;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.notice.service.NoticeService.check;
import static com.diluxue.diplus.boot.module.business.notice.service.NoticeService.require;
import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.transfer;

/**
 * 发料前按缺口调拨。与领料通知共用事务和版本，调拨建单、审核、过账均走库存原服务。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
class NoticeAllot {
    /** 公司策略及仓库档案授权。 */
    private final AutomationService automation;
    private final WarehouseMaterialPolicies warehousePolicies;
    private final FieldAccess fields;
    /** 库存批次锁、预占和原配库匹配口径。 */
    private final SupplyDao lots;
    private final SupplyService supply;
    private final NoticeStock matcher;
    /** 调拨单据和生命周期。 */
    private final StockDocumentDao documents;
    private final StockService stock;

    /** 来源已由通知服务复核，调拨单号仍按目标权限过滤。 */
    List<String> numbers(NoticeDocument doc) {
        return stock.noticeTransfers(doc.id, doc.warehouseId);
    }

    /** 按已锁定的通知和目标仓检查全部门关联，不能借数据范围绕过已生成的调拨。 */
    void guardLinked(NoticeDocument doc, boolean allowPosted) {
        // 目标仓和来源都不可改写。作废或已删除的草稿不再占用通知。
        var linked = Wrappers.lambdaQuery(StockDocument.class)
                .eq(StockDocument::getTargetWarehouseId, doc.warehouseId)
                .eq(StockDocument::getKind, transfer.name()).eq(StockDocument::getNoticeAllotId, doc.id)
                .ne(StockDocument::getStatus, "VOID").ne(allowPosted, StockDocument::getStatus, "POSTED");
        check(!documents.exists(linked), allowPosted ? "请先将关联调拨全部过账或作废" : "存在有效调拨，请先冲销并作废关联调拨单");
    }

    /** 调拨审核及过账均复核调入生产订单的关闭策略与调出仓参与标记。 */
    void guardWarehouse(NoticeDocument doc, BasicWarehouseEntity from) {
        require(fields.canView("basicWarehouse", "isAutoAllot"));
        check(Boolean.TRUE.equals(from.getIsAutoAllot()), "调出仓已不参与智能调拨");
        warehousePolicies.guardTransfer(doc.warehouseId, doc.sourceId);
    }

    /** 先扣本仓，再按余料仓、入库日期、入库时刻、小余量、主键稳定选批。 */
    private static Comparator<SupplyRecord> priority(ToIntFunction<SupplyRecord> tier, Map<Long, BigDecimal> free) {
        // 历史缺失入库日期的批次排在同类最后。
        return Comparator.comparingInt(tier)
                .thenComparing(row -> row.bizDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(SupplyRecord::getCreateTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(row -> free.get(row.id)).thenComparing(row -> row.id);
    }

    /** 同一来源批次在多行中共享余量，调拨行合并同一批次，本仓占用仅用于测算。 */
    static Map<Long, Map<Long, BigDecimal>> plan(NoticeDocument doc, NoticeSource.Source source,
            Map<Long, SupplyRecord> pool, Map<Long, BigDecimal> free, Set<Long> leftovers,
            java.util.function.BiPredicate<NoticeSource.Demand, SupplyRecord> matches) {
        // 复用通知配库的约束优先规则，任何一行不足都会在第一张调拨落库前失败。
        var needs = new LinkedHashMap<Long, NoticeSource.Demand>();
        for (var line : doc.lines) {
            needs.put(line.id, source.rows().get(NoticeService.demandKey(doc, line)));
        }
        // 跨仓生成的内部批次不再带采购行。只有本仓能复核旧采购的色名回退，调入批次必须直接匹配色号。
        var choices = NoticeStock.candidates(needs, pool,
                (demand, lot) -> doc.warehouseId.equals(lot.warehouseId)
                        ? matches.test(demand, lot) : NoticeStock.matches(demand, lot));
        // 每组先换批补足已有库存，避免规格与颜色交叉时误生成跨仓调拨。
        ToIntFunction<SupplyRecord> tier = lot -> doc.warehouseId.equals(lot.warehouseId) ? 0
                : leftovers.contains(lot.warehouseId) ? 1 : 2;
        var selected = NoticeStock.distribute(doc.lines, choices, free, priority(tier, free), tier);
        var groups = new TreeMap<Long, Map<Long, BigDecimal>>();
        for (var row : selected) {
            Long warehouse = pool.get(row.lotId()).warehouseId;
            if (!doc.warehouseId.equals(warehouse)) {
                groups.computeIfAbsent(warehouse, key -> new LinkedHashMap<>()).merge(row.lotId(), row.quantity(), BigDecimal::add);
            }
        }
        check(!groups.isEmpty(), "发料仓库存充足，无需调拨，请按正常流程审核并配库");
        return groups;
    }

    /** 复核操作权限和配置 -> 取授权仓库及已过账批次 -> 锁后重算实际可用量并统一生成。 */
    void execute(NoticeKind kind, NoticeDocument doc, NoticeSource.Source source,
                 Supplier<List<BasicWarehouseEntity>> donors) {
        // 未获目标操作授权时，不披露公司设置、历史关联或可参与的调出仓。
        require(fields.canView("basicWarehouse", "isAutoAllot"));
        matcher.access(kind);
        stock.require(transfer, "add");
        require(stock.authorized(transfer, "available") && stock.authorized(transfer, "lotId"));
        check(automation.get(NoticeAllotPolicies.ENABLED), "公司尚未启用智能调拨");
        guardLinked(doc, false);
        warehousePolicies.guardTransfer(doc.warehouseId, doc.sourceId);
        // 仅已启用、可查可操作且勾选参与的其他仓可以调出。目标仓可以未勾选。
        var warehouses = donors.get();
        var allowed = warehouses.stream().filter(row -> Boolean.TRUE.equals(row.getIsAutoAllot()))
                .map(BasicWarehouseEntity::getId).filter(id -> !doc.warehouseId.equals(id)).collect(Collectors.toSet());
        check(!allowed.isEmpty(), "请核对参与自动调拨的调出仓及仓库权限");
        var leftovers = warehouses.stream().filter(row -> row.getName() != null && row.getName().contains("余料"))
                .map(BasicWarehouseEntity::getId).collect(Collectors.toSet());
        allowed.add(doc.warehouseId);
        // 先查候选主键，按固定顺序锁定。仓库、状态和物料必须以锁后结果为准。
        var materials = doc.lines.stream().map(row -> row.materialId).collect(Collectors.toSet());
        var candidates = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId)
                .in(SupplyRecord::getWarehouseId, allowed).eq(SupplyRecord::getStatus, "POSTED")
                .in(SupplyRecord::getKind, "Inbound", SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
                .in(SupplyRecord::getMaterialId, materials).orderByAsc(SupplyRecord::getId);
        var keys = lots.selectList(candidates);
        check(keys.size() <= 2000, "智能调拨候选批次过多，请拆分通知或手动调拨");
        var pool = new LinkedHashMap<Long, SupplyRecord>();
        var free = new HashMap<Long, BigDecimal>();
        for (var key : keys) {
            check(lots.lock(key.id) != null, "候选批次已变化，请刷新");
            var lot = lots.selectById(key.id);
            if (!supply.canUseLot(lot, NoticeStock.archive(kind), true) || !allowed.contains(lot.warehouseId)
                    || !materials.contains(lot.materialId)) continue;
            var balance = NoticeStock.usable(supply.availableForStock(lot, null));
            if (balance.signum() <= 0) continue;
            free.put(lot.id, balance);
            pool.put(lot.id, lot);
        }
        // 跨仓移库前先核对加工专供和循环来源，不能调来领料单不可使用的批次。
        var groups = plan(doc, source, pool, free, leftovers, matcher.eligible(kind, doc, pool.values()));
        boolean approve = automation.get(NoticeAllotPolicies.APPROVE);
        boolean post = automation.get(NoticeAllotPolicies.POST);
        check(!post || approve, "过账前必须先启用自动审核");
        for (var entry : groups.entrySet()) {
            create(doc, entry.getKey(), entry.getValue(), approve, post);
        }
    }

    /** 每个调出仓一张单，按批次建行，逐步验证开放应用路由和当前版本。 */
    private void create(NoticeDocument doc, Long from, Map<Long, BigDecimal> quantities, boolean approve, boolean post) {
        RequestUtil.requireOpenRoute("POST /openapi/stock/transfer");
        var input = new StockUpdateDTO();
        input.put("date", doc.date.toString());
        input.put("warehouseId", from.toString());
        input.put("targetWarehouseId", doc.warehouseId.toString());
        var lines = new ArrayList<StockUpdateDTO.Item>();
        check(quantities.size() <= 500, "单张调拨超过 500 个批次，请拆分通知");
        for (var entry : quantities.entrySet()) {
            var line = new StockUpdateDTO.Item();
            line.put("lotId", entry.getKey().toString());
            line.put("quantity", entry.getValue().toPlainString());
            lines.add(line);
        }
        input.setLines(lines);
        Long id = Long.valueOf(stock.createNoticeTransfer(input, doc.id));
        if (approve) transition(id, "approve");
        if (post) transition(id, "post");
    }

    /** 同事务内读取新单当前版本，避免依赖乐观锁初始值。 */
    private void transition(Long id, String action) {
        RequestUtil.requireOpenRoute("POST /openapi/stock/transfer/transitions/" + action);
        var current = documents.selectById(id);
        check(current != null, "调拨单已变化，请刷新");
        stock.transition(transfer, action, new StockUpdateDTO.Transition(id, current.version));
    }
}
