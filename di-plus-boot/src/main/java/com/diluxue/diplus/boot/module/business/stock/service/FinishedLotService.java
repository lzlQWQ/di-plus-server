package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.order.service.FinishedHoldService;
import com.diluxue.diplus.boot.module.business.stock.dao.FinishedLotDao;
import com.diluxue.diplus.boot.module.business.stock.dao.FinishedLotDao.Claim;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.FinishedLotUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.FinishedLotUpdateDTO.Snapshot;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.FinishedLotChange;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.FinishedLotVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Sku;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportKind.finished;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.*;

/**
 * 原入库行始终是批次主键。改批追加显示历史，合并沿用调整单审批、占用、过账和冲销。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
public class FinishedLotService {
    private final StockLots lots;
    private final StockReportSources sources;
    private final StockReferences references;
    private final StockService stock;
    private final StockPeriodGuard periods;
    private final StockAudit audit;
    private final FieldAccess fields;
    private final FinishedLotDao changes;
    private final CooperationDocumentDao cooperationHeads;
    private final CooperationService cooperation;
    private final DataScopeOperations scopes;
    private final ObjectProvider<FinishedHoldService> holds;

    /** 按目前台账字段逐列检查，不复用操作权限推断。 */
    private boolean view(String key) {
        return fields.canView(finished.resource, key);
    }

    /** 原外协单按仓、组织、类别求交 -> 只返回原单头，人员关联仅用于查看。 */
    private List<CooperationDocument> heads(CooperationKind kind, Collection<Long> ids, Long warehouse, boolean display) {
        // 限定已核过查询范围的批次仓库，原始入库和原单退货均不得跨仓。
        var query = Wrappers.lambdaQuery(CooperationDocument.class).eq(CooperationDocument::getKind, kind.name())
                .eq(CooperationDocument::getWarehouseId, warehouse).in(CooperationDocument::getId, ids);
        return cooperationHeads.selectList(display
                ? scopes.read(query, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy)
                : scopes.query(query, kind.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy));
    }

    /** 复核来源 -> 按类型合并查询单头 -> 禁止利用批次越过单据范围。 */
    Set<Long> origins(List<Lot> rows, boolean display) {
        var authorized = new HashSet<Long>();
        // 每个操作选择集只允许一个仓库。调拨还要有调出仓权限。
        var groups = rows.stream().collect(Collectors.groupingBy(row -> row.originKind));
        for (var group : groups.entrySet()) {
            var ids = group.getValue().stream().map(row -> row.originId).collect(Collectors.toSet());
            // 跨来源单头可能同键，只在当前类别内展开批次。
            var visible = new HashSet<Long>();
            if ("cooperation".equals(group.getValue().getFirst().origin)) {
                // 入库属于外协板块。
                var kind = CooperationKind.valueOf(group.getKey());
                if (!(granted(kind.permission + "query") && cooperation.authorized(kind, "status")
                        && cooperation.authorized(kind, "warehouseId") && cooperation.authorized(kind, "lines")
                        && cooperation.authorized(kind, "styleId"))) continue;
                var found = heads(kind, ids, rows.getFirst().warehouseId, display);
                found.stream().filter(doc -> "POSTED".equals(doc.status)).forEach(doc -> visible.add(doc.id));
            } else {
                // 入库属于库存单据板块。
                var kind = StockKind.valueOf(group.getKey());
                if (!(granted(kind.permission + "query") && stock.authorized(kind, "status")
                        && stock.authorized(kind, "warehouseId") && stock.authorized(kind, "styleId")
                        && (kind != StockKind.transfer || stock.authorized(kind, "targetWarehouseId")))) continue;
                var found = stock.finishedHeads(kind, ids, display);
                found.stream().filter(doc -> "POSTED".equals(doc.status)).forEach(doc -> visible.add(doc.id));
            }
            group.getValue().stream().filter(l -> visible.contains(l.originId)).forEach(l -> authorized.add(l.id));
        }
        return authorized;
    }

    /** 核对仓库、单头、商品、规格、库位、制单范围 -> 不允许略过未授权的选中行。
     * @param ids 单仓成品批次主键集合，空集合不展开查询
     * @param display 仅查询允许人员关联，写入必须传 false
     * @return 仅供业务内部核验，不可直接序列化
     */
    public List<Lot> selected(List<Long> ids, boolean display) {
        if (ids.isEmpty()) return List.of();
        var keys = sources.access(finished, false);
        require(keys.containsAll(List.of("warehouseName", "batch", "itemCode", "balance", "available", "reserved")));
        // 拒绝重复键和原始主键冲突。
        var requested = new TreeSet<>(ids);
        check(requested.size() == ids.size(), "同一批次不能重复选择");
        var rows = lots.byIds(requested, false);
        require(rows.size() == requested.size() && rows.stream().map(l -> l.id).collect(Collectors.toSet()).equals(requested)
                && rows.stream().allMatch(l -> l.styleId != null && l.materialId == null && l.batch != null));
        // 操作整组选中行时仍须全部通过，不能跳过其中无权的批次。
        require(reservable(rows, display).size() == rows.size());
        return rows;
    }

    /** 生产订单预留按仓批量裁剪候选，只返回可见批次及仓库标签。 */
    public Map<Long, String> reservable(List<Lot> rows, boolean display) {
        if (rows.isEmpty()) return Map.of();
        var keys = sources.access(finished, false);
        require(keys.containsAll(List.of("warehouseName", "batch", "itemCode", "balance", "available", "reserved")));
        var warehouse = rows.getFirst().warehouseId;
        var label = sources.warehouses(warehouse).get(warehouse);
        if (label == null) return Map.of();
        check(rows.stream().allMatch(l -> warehouse.equals(l.warehouseId)), "请选择同一仓库的成品批次");
        // 复用台账商品与货品来源裁剪。
        var items = sources.items(finished, keys, rows.stream().map(l -> new Product(null, l.styleId)).collect(Collectors.toSet()));
        var skus = sources.skus(rows, items);
        var bins = sources.bins(rows);
        var mps = rows.stream().map(l -> l.mpsLineId).filter(Objects::nonNull).collect(Collectors.toSet());
        var numbers = !mps.isEmpty() && keys.contains("mpsNo") ? sources.mpsNumbers(mps).keySet() : Set.of();
        var visible = origins(rows, display);
        var result = new HashMap<Long, String>();
        for (var lot : rows) {
            var item = items.get(new Product(null, lot.styleId));
            if (visible.contains(lot.id) && (lot.mpsLineId == null || numbers.contains(lot.mpsLineId))
                    && item != null && Sku.read(lot, item, skus) != null
                    && (lot.binId == null || keys.contains("binName") && bins.containsKey(lot.id))) result.put(lot.id, label);
        }
        return result;
    }

    /** 候选筛选前同时检查仓库查询和操作范围，防止推测无权仓的库存。 */
    public void requireHoldWarehouse(Long warehouseId) {
        sources.requireNoteWarehouse(warehouseId);
    }

    /** 预留和出库共用批次锁，停用后只可释放既有占用。 */
    public Lot lockHold(Long id, boolean releasing) {
        var warehouse = selected(List.of(id), false).getFirst().warehouseId;
        if (releasing) references.lockWarehouses(StockKind.allocate, List.of(warehouse));
        else references.lockFinishedWarehouse(warehouse);
        var locked = lots.lock(id, null);
        require(locked != null && warehouse.equals(locked.warehouseId) && reservable(List.of(locked), false).containsKey(id));
        return locked;
    }

    /** 选中批次 -> 再取真实的改批及流水版本。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FinishedLotVO.Preview> snapshots(List<Long> ids) {
        // 只提供允许查看批号的现存批次。
        return selected(ids, true).stream().map(l -> new FinishedLotVO.Preview(l.id.toString(), l.batch,
                l.eventMark.toString(), l.revision.toString(), l.balance.stripTrailingZeros().toPlainString())).toList();
    }

    /** 按文本输出长整型，不使用 JS 数字传递。 */
    private static Snapshot snapshot(Lot row) {
        return new Snapshot(row.id.toString(), row.batch, row.eventMark.toString(), row.revision.toString());
    }

    /** 更新前按仓、批次顺序加锁 -> 比对确认版本 -> 重验上游范围和占用。 */
    private List<Lot> lock(FinishedLotUpdateDTO input) {
        var expected = new TreeMap<Long, Snapshot>();
        for (var row : input.lots()) {
            // 验证字符串转长整型的范围和唯一性。
            var id = (Long) parse(Long.class, row.id(), "id");
            check(expected.put(id, row) == null, "同一批次不能重复选择");
        }
        var keys = List.copyOf(expected.keySet());
        var warehouse = selected(keys, false).getFirst().warehouseId;
        // 操作仓须启用，和库存业务共享仓锁顺序。
        references.lockFinishedWarehouse(warehouse);
        periods.requireOpen(warehouse, null, DateUtil.now().toLocalDate());
        var locked = new ArrayList<Lot>();
        for (var id : keys) {
            // 入库冲销、调整和退货共用批次锁，锁后重读版本。
            var lot = lots.lock(id, null);
            check(lot != null && warehouse.equals(lot.warehouseId) && snapshot(lot).equals(expected.get(id)),
                    "批次或流水已变更，请刷新后重新选择");
            check(lot.balance.signum() > 0 && lot.balance.compareTo(lot.available) == 0, "只能处理实存为正且未占用的批次");
            locked.add(lot);
        }
        // 正调整不占用实存，仍不能与改批或新合并并行。
        check(!changes.pending(keys), "所选批次有待处理的库存单，请先完成或作废原单");
        selected(keys, false);
        RequestUtil.verifyCurrentSession();
        return locked;
    }

    /** 改批与合并均按相同版本递增 -> 同一请求重放由唯一键及快照阻断。 */
    private FinishedLotChange append(Lot lot, String batch, Long document, Long target) {
        var change = new FinishedLotChange();
        change.lotId = lot.id;
        change.oldBatch = lot.batch;
        change.newBatch = batch;
        change.documentId = document;
        change.targetLotId = target;
        change.eventMark = lot.eventMark;
        change.revision = Math.addExact(lot.revision, 1);
        // 批次冲突、写入失败均交事务回滚。
        check(changes.insert(change) == 1, "未能保存批次变更");
        return change;
    }

    /** 复核动作和字段 -> 锁整批 -> 逐批追加历史，任一行失败全部回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String rebatch(FinishedLotUpdateDTO input) {
        require(granted("stock:finished:rebatch") && view("newBatch"));
        fields.requireEdit(finished.resource, "newBatch");
        check(input.targetId() == null && input.newBatch() != null && !input.newBatch().isBlank(), "改批只需指定有效的新批号");
        var batch = input.newBatch().strip();
        var rows = lock(input);
        check(rows.stream().noneMatch(l -> l.batch.equals(batch)), "选中批次已经使用该批号，请取消选择后重试");
        Long first = null;
        for (var lot : rows) {
            // 单独保留每批改前值和审计版本。
            var change = append(lot, batch, null, null);
            audit.rebatch(lot.id, change.revision);
            if (first == null) first = change.id;
        }
        return Objects.requireNonNull(first).toString();
    }

    /** 核准保留批次 -> 生成负数调出与正数调入 -> 追加来源映射，不直接过账。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String merge(FinishedLotUpdateDTO input) {
        require(granted("stock:finished:merge"));
        // 合并会新建库存调整单，开放请求还须得到目标接口的独立授权。
        RequestUtil.requireOpenRoute("POST /openapi/stock/adjust");
        stock.require(StockKind.adjust, "add");
        check(input.newBatch() == null && input.targetId() != null && input.lots().size() > 1, "合并至少选择两批并指定保留批次");
        var rows = lock(input);
        // 不允许通过混合维度合并探测无权字段。
        require(sources.access(finished, false).containsAll(List.of("skuId", "po", "color", "size", "unit"))
                && fields.canView("productItem", "colors") && fields.canView("productItem", "sizes"));
        check(changes.compatible(rows.stream().map(l -> l.id).toList()) == rows.size(), "批次来源、价格或备注不同，不能合并");
        var draft = adjustment(rows, input.targetId());
        var doc = stock.save(StockKind.adjust, draft, true);
        // 关联行只能由当前调整草稿产生。
        for (var lot : rows) append(lot, lot.batch, Long.valueOf(doc), input.targetId());
        return doc;
    }

    /** 锁定行逐维比较 -> 非保留批全量调出 -> 保留批增加完全相同的数量。 */
    static StockUpdateDTO adjustment(List<Lot> rows, Long target) {
        var base = rows.getFirst();
        check(rows.stream().anyMatch(l -> target.equals(l.id)), "保留批次不在选择范围内");
        var total = BigDecimal.ZERO;
        var lines = new ArrayList<StockUpdateDTO.Item>();
        for (var lot : rows) {
            check(base.skuId != null && base.skuId.equals(lot.skuId) && Objects.equals(base.styleId, lot.styleId)
                    && Objects.equals(base.warehouseId, lot.warehouseId) && Objects.equals(base.binId, lot.binId)
                    && Objects.equals(base.po, lot.po) && Objects.equals(base.color, lot.color)
                    && Objects.equals(base.size, lot.size) && Objects.equals(base.mpsLineId, lot.mpsLineId)
                    && Objects.equals(base.unit, lot.unit) && Objects.equals(base.originKind, lot.originKind),
                    "仅同仓、同库位、同款色码、同制单、同 PO、同单位和同类来源的成品可以合并");
            if (target.equals(lot.id)) continue;
            // 直接使用持锁实存，不接收浏览器传入数量。
            total = total.add(lot.balance);
            lines.add(line(lot.id, lot.balance.negate()));
        }
        lines.add(line(target, total));
        var draft = new StockUpdateDTO();
        draft.put("date", DateUtil.now().toLocalDate().toString());
        draft.put("reason", "成品批次合并");
        draft.put("warehouseId", base.warehouseId.toString());
        draft.setLines(lines);
        return draft;
    }

    /** 调整数量统一经过原库存单十进制校验。 */
    private static StockUpdateDTO.Item line(Long lot, BigDecimal quantity) {
        var row = new StockUpdateDTO.Item();
        row.put("lotId", lot.toString());
        row.put("quantity", quantity.toPlainString());
        return row;
    }

    /** 已授权的调整单集合 -> 按调整单主键批量匹配 -> 返回禁止改写的单据。 */
    Set<Long> lockedMerges(List<Long> documents) {
        return changes.selectList(Wrappers.lambdaQuery(FinishedLotChange.class).select(FinishedLotChange::getDocumentId)
                .in(FinishedLotChange::getDocumentId, documents).groupBy(FinishedLotChange::getDocumentId))
                .stream().map(c -> c.documentId).collect(Collectors.toSet());
    }

    /** 拒绝合并草稿的任意编辑，删除改用作废。 */
    void requireManual(Long document) {
        check(!changes.exists(Wrappers.lambdaQuery(FinishedLotChange.class).eq(FinishedLotChange::getDocumentId, document)),
                "合并单保留原批次和数量，请作废后重新生成");
    }

    /** 由原调整单持仓锁和单头锁调用 -> 核对原批次版本及可用量 -> 再由引擎审核、过账或冲销。 */
    void guard(Long document, String action) {
        if ("delete".equals(action)) {
            requireManual(document);
            return;
        }
        if (!Set.of("approve", "post", "reverse").contains(action)) return;
        var links = changes.selectList(Wrappers.lambdaQuery(FinishedLotChange.class)
                .eq(FinishedLotChange::getDocumentId, document).orderByAsc(FinishedLotChange::getLotId));
        if (links.isEmpty()) return;
        // 冲销按原批次恢复，由原引擎验证反向可用量；冲销过的合并单须作废后重新建单。
        selected(links.stream().map(c -> c.lotId).toList(), false);
        if ("reverse".equals(action)) return;
        for (var link : links) {
            // 仅排除本单预占。
            var lot = lots.lock(link.lotId, document);
            check(lot != null && link.revision.equals(lot.revision) && link.eventMark.equals(lot.eventMark)
                    && lot.balance.compareTo(lot.available) == 0, "合并批次已有变动或占用，请作废后重新生成");
        }
    }
    /** 按有权批次找占用 -> 来源单逐类复核 -> 追加改批记录，源单失权不以占位或条数泄露。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FinishedLotVO> trace(Long lotId) {
        require(granted("stock:finished:trace") && view("sourceKind"));
        var lot = selected(List.of(lotId), true).getFirst();
        var result = new ArrayList<FinishedLotVO>();
        // 来源单号、状态及数量取双方字段权限交集。与预占公用剩余量 SQL。
        var groups = changes.claims(lotId).stream().collect(Collectors.groupingBy(Claim::kind, LinkedHashMap::new, Collectors.toList()));
        for (var rows : groups.values()) {
            var first = rows.getFirst();
            var keys = rows.stream().map(Claim::documentId).distinct().toList();
            if (first.cooperation()) {
                // 只显示原外购或加工退货的本批次占用。
                var kind = CooperationKind.valueOf(first.kind());
                if (!granted(kind.permission + "query") || !cooperation.authorized(kind, "status")
                        || !cooperation.authorized(kind, "warehouseId") || !cooperation.authorized(kind, "sourceLineId")) continue;
                var docs = heads(kind, keys, lot.warehouseId, true).stream().collect(Collectors.toMap(doc -> doc.id, doc -> doc));
                for (var row : rows) {
                    var doc = docs.get(row.documentId());
                    if (doc != null) result.add(project(row, kind.title,
                            cooperation.authorized(kind, "number") ? doc.number : null, doc.status, cooperation.authorized(kind, "quantity")));
                }
            } else {
                // 调拨同时核对来源仓与目标仓范围，负调整和正调整方向不可混淆。
                var kind = StockKind.valueOf(first.kind());
                if (!granted(kind.permission + "query") || !stock.authorized(kind, "status")
                        || !stock.authorized(kind, "warehouseId") || !stock.authorized(kind, "lotId")) continue;
                var docs = stock.finishedHeads(kind, keys, true).stream().collect(Collectors.toMap(doc -> doc.id, doc -> doc));
                for (var row : rows) {
                    var doc = docs.get(row.documentId());
                    if (doc == null || !lot.warehouseId.equals(doc.warehouseId)) continue;
                    var title = row.merged() ? (row.quantity().signum() > 0 ? "合并转入" : "合并转出") : kind.title;
                    result.add(project(row, title, stock.authorized(kind, "number") ? doc.number : null, doc.status,
                            stock.authorized(kind, "quantity") && (kind != StockKind.count || stock.authorized(kind, "difference"))));
                }
            }
        }
        // 生产订单预留由来源服务核对订单和字段权限，目标台账再次裁剪。
        for (var hold : holds.getObject().finishedClaims(lotId)) {
            result.add(new FinishedLotVO(hold.id(), hold.sourceKind(), view("sourceNumber") ? hold.sourceNumber() : null,
                    view("sourceStatus") ? hold.sourceStatus() : null, view("sourceQuantity") ? hold.sourceQuantity() : null,
                    null, null, null));
        }
        // 历史仅在当前批次授权通过后读取，批号与事件时间各自裁剪。
        if (view("oldBatch") || view("newBatch") || view("eventTime")) {
            var history = changes.selectList(Wrappers.lambdaQuery(FinishedLotChange.class)
                    .eq(FinishedLotChange::getLotId, lotId).isNull(FinishedLotChange::getDocumentId)
                    .orderByDesc(FinishedLotChange::getRevision));
            for (var row : history) {
                result.add(new FinishedLotVO(row.id.toString(), "改批", null, null, null, view("oldBatch") ? row.oldBatch : null,
                        view("newBatch") ? row.newBatch : null, view("eventTime") ? row.getCreateTime().toString().replace('T', ' ') : null));
            }
        }
        return result;
    }

    /**
     * 执行流程：按台账权限裁剪原单号 -> 管理端且单号可见时按真实来源模块及原单键配对，
     * 其余入口省略引用 -> 独立裁剪状态和数量。
     * @param claim 已按所属模块、仓库和原单范围核验的占用行
     * @param title 原单名称或合并方向，不用作模块判断
     * @param number 已经原单字段授权裁剪的编号
     * @param status 已通过原单状态查看权的状态
     * @param canReadQuantity 原单数量及必要派生列是否可见
     * @return 保留占用行身份的追溯记录，不可见或缺失的单号不带引用
     */
    private FinishedLotVO project(Claim claim, String title, String number, String status, boolean canReadQuantity) {
        // 台账与原单的单号查看权取交集，来源类型权限已在追溯入口复核。
        var visibleNumber = view("sourceNumber") ? number : null;
        // 开放应用与非管理端入口保持原契约，明细 id 不可替代原单主键。
        boolean reference = visibleNumber != null && !visibleNumber.isBlank() && claim.documentId() != null
                && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
        // 只使用原单 SQL 提供的模块分支和业务枚举，合并转入和转出均指向实际调整单。
        String module = reference ? (claim.cooperation() ? CooperationKind.valueOf(claim.kind()).resource
                : StockKind.valueOf(claim.kind()).resource) : null;
        // 数量保留原精度；来源的占用和已经过账的合并不可相加。
        return new FinishedLotVO(claim.id().toString(), title, visibleNumber,
                view("sourceStatus") ? status : null,
                canReadQuantity && view("sourceQuantity") ? claim.quantity().stripTrailingZeros().toPlainString() : null,
                null, null, null, module, reference ? claim.documentId().toString() : null);
    }
}
