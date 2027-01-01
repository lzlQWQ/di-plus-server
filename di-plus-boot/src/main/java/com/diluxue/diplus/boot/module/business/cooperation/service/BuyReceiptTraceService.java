package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buy;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buyin;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buyreturn;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.require;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/**
 * 成品外购收退只读核对。对整张外购单核对有效来源，不能用部分可见的记录反推其他部门或仓库的占用。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
public class BuyReceiptTraceService {
    /** 单次按父键批量查询的上限，超出后继续下一批。 */
    private static final int BATCH = 500;

    private final CooperationService orders;
    private final CooperationDocumentDao documents;
    private final CooperationLineDao lines;
    private final CooperationAllocationDao allocations;
    private final CooperationReferences references;

    /**
     * 校验三方字段 -> 追溯审核外购单 -> 核对收退全量范围 -> 复核已占数量后投影。
     * @param kind 入口单据
     * @param id 入口主键
     * @param version 入口已读版本
     * @return 同一数据库快照内的行级收退核对
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public BuyReceiptTraceVO query(CooperationKind kind, Long id, Integer version) {
        // 只允许三类成品单据。即使没有下游，也要先验证三方权限，再决定是否可返回零值。
        require((kind == buy || kind == buyin || kind == buyreturn) && id != null && id > 0 && version != null && version >= 0);
        authorize();
        var entry = one(kind, id);
        check(version.equals(entry.version), "当前单据已有变动，请重新打开后核对");
        // 每跳均用直接来源的真实类别重新取单，客户端不能指派上游。
        var receipt = kind == buyreturn ? one(buyin, entry.sourceId) : kind == buyin ? entry : null;
        var order = receipt == null ? entry : one(buy, receipt.sourceId);
        require(BuyReceiptState.APPROVED.name().equals(order.status) && order.sourceId == null);
        require(references.label(buy, "supplierId", order.supplierId) != null);
        // 完整核对该外购单的各批入库与退货。退货入口不能跳到另一张入库。
        var received = children(buyin, Set.of(order.id));
        var returned = children(buyreturn, received.keySet());
        require(receipt == null || received.containsKey(receipt.id));
        require(kind != buyreturn || returned.containsKey(entry.id));
        // 明细只在所有单头均可见后读取。款号档案缺权时也不输出行数或部分合计。
        var original = detail(buy, Map.of(order.id, order));
        var stock = detail(buyin, received);
        var refunds = detail(buyreturn, returned);
        var names = new LinkedHashMap<Long, String>();
        for (var row : original) {
            // preload 已按本次请求批量取得授权标签。
            names.put(row.id, references.label(buy, "styleId", row.styleId));
        }
        // 用原转单占用再验一次完整性，只比较数量，不向调用者返回跨部门键。
        return BuyReceiptQuantities.project(order, original, names, received, stock, returned, refunds,
                allocations.reserved(order.id, null));
    }

    /** 校验固定入口、明细组和派生数量所依赖的全部字段。 */
    private void authorize() {
        for (var kind : List.of(buy, buyin, buyreturn)) {
            // 汇总与明细同权，不能借用财务端或某一张原单的查询权限。
            orders.require(kind, "query");
            for (var key : List.of("number", "status", "lines", "lineType", "styleId", "quantity", "available")) {
                require(orders.authorized(kind, key));
            }
            if (kind != buy) {
                for (var key : List.of("warehouseId", "sourceId", "sourceLineId")) require(orders.authorized(kind, key));
            }
        }
        require(orders.authorized(buy, "supplierId") && orders.authorized(buyin, "financeApproved"));
    }

    /** 仅取核对字段，不加载价格、费用、客户、照片或附件。 */
    private LambdaQueryWrapper<CooperationDocument> columns(CooperationKind kind) {
        // 原有仓库条件先合入，业务条件齐备后再统一附加部门及创建人范围。
        return orders.criteria(kind).select(CooperationDocument::getId, CooperationDocument::getNumber,
                CooperationDocument::getKind, CooperationDocument::getStatus, CooperationDocument::getSourceId,
                CooperationDocument::getWarehouseId, CooperationDocument::getSupplierId,
                CooperationDocument::getFinanceApproved, CooperationDocument::getVersion);
    }

    /** 读取当前入口或上游，人员关联查看不扩大跨单收退核对的权限。 */
    private CooperationDocument one(CooperationKind kind, Long id) {
        require(id != null && id > 0);
        var query = columns(kind).eq(CooperationDocument::getId, id);
        var doc = documents.selectOne(orders.scoped(kind, query, false));
        // 缺失、失权和已作废均采用相同的拒绝结果。
        require(doc != null && kind.name().equals(doc.kind) && !BuyReceiptState.VOID.name().equals(doc.status));
        return doc;
    }

    /** 先取关联键，再对照同类别、部门和仓库均有权的集合。存在一张不可见时整份隐藏。 */
    private Map<Long, CooperationDocument> children(CooperationKind kind, Set<Long> parents) {
        var result = new LinkedHashMap<Long, CooperationDocument>();
        var keys = List.copyOf(parents);
        for (int start = 0; start < keys.size(); start += BATCH) {
            // 权限前仅收集有效主键，用于完整性比较，不取单号、数量或仓库。
            var batch = keys.subList(start, Math.min(start + BATCH, keys.size()));
            var expected = documents.selectList(Wrappers.lambdaQuery(CooperationDocument.class)
                    .select(CooperationDocument::getId).eq(CooperationDocument::getKind, kind.name())
                    .in(CooperationDocument::getSourceId, batch)
                    .ne(CooperationDocument::getStatus, BuyReceiptState.VOID.name()))
                    .stream().map(CooperationDocument::getId).toList();
            for (int index = 0; index < expected.size(); index += BATCH) {
                // 仍按主键分批查询，多个仓库和同一原单的多次收退均不截断。
                var ids = expected.subList(index, Math.min(index + BATCH, expected.size()));
                var query = columns(kind).in(CooperationDocument::getId, ids);
                var allowed = documents.selectList(orders.scoped(kind, query, false));
                require(complete(ids, allowed));
                for (var doc : allowed) {
                    require(batch.contains(doc.sourceId) && references.canSeeWarehouse(doc.warehouseId));
                    require(result.putIfAbsent(doc.id, doc) == null);
                }
            }
        }
        return result;
    }

    /** 精确比较主键集合，防止仅比较条数时被重复行或错单替代。 */
    static boolean complete(List<Long> ids, List<CooperationDocument> allowed) {
        var expected = new HashSet<>(ids);
        if (expected.size() != ids.size() || allowed.size() != ids.size()) return false;
        for (var row : allowed) {
            // 相同主键不应重复命中。
            if (!expected.remove(row.id)) return false;
        }
        return expected.isEmpty();
    }

    /** 按可见单头批量加载稳定行键、行序、用量和核对款号。 */
    private List<CooperationLine> detail(CooperationKind kind, Map<Long, CooperationDocument> heads) {
        var result = new ArrayList<CooperationLine>();
        var ids = heads.keySet().stream().sorted().toList();
        for (int start = 0; start < ids.size(); start += BATCH) {
            var batch = ids.subList(start, Math.min(start + BATCH, ids.size()));
            var rows = lines.selectList(Wrappers.lambdaQuery(CooperationLine.class)
                    .select(CooperationLine::getId, CooperationLine::getDocumentId, CooperationLine::getSeq,
                            CooperationLine::getSourceLineId, CooperationLine::getLineType, CooperationLine::getStyleId,
                            CooperationLine::getQuantity)
                    .in(CooperationLine::getDocumentId, batch)
                    .orderByAsc(CooperationLine::getDocumentId, CooperationLine::getSeq, CooperationLine::getId));
            // 核对可见仓库和款号档案，不展示主键。不以同款同色同码替代来源行键。
            var current = batch.stream().map(heads::get).toList();
            references.preload(kind, current, rows);
            if (kind != buy) {
                for (var doc : current) require(references.label(kind, "warehouseId", doc.warehouseId) != null);
            }
            for (var row : rows) {
                require(Objects.nonNull(row.styleId) && references.label(kind, "styleId", row.styleId) != null);
            }
            result.addAll(rows);
        }
        return result;
    }
}
