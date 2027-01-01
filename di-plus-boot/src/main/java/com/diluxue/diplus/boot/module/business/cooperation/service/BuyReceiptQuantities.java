package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO.OrderLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO.Receipt;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO.Returned;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.BuyReceiptTraceVO.Totals;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.diluxue.diplus.boot.module.business.cooperation.constant.BuyReceiptState.POSTED;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buy;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buyin;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.buyreturn;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.require;
import static java.math.BigDecimal.ZERO;

/**
 * 逐级核验成品收退来源。仅按真实外购行及入库行计量，不计价、不转账、不按名称或规格猜测归属。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
final class BuyReceiptQuantities {
    /** 无实例的只读投影。 */
    private BuyReceiptQuantities() {}

    /**
     * 检查稳定键 -> 按实际父行归组 -> 复核上游已占数量 -> 生成不含内部键的展示结果。
     * @param order 原外购单
     * @param original 原外购行
     * @param labels 通过档案权限检查的款号名称
     * @param receipts 有效入库单
     * @param inbound 有效入库行
     * @param returns 有效退货单
     * @param refunds 有效退货行
     * @param reserved 转单与调整共用的全范围占用结果
     * @return 分行的入库、退货及财审数量
     */
    static BuyReceiptTraceVO project(CooperationDocument order, List<CooperationLine> original, Map<Long, String> labels,
                                     Map<Long, CooperationDocument> receipts, List<CooperationLine> inbound,
                                     Map<Long, CooperationDocument> returns, List<CooperationLine> refunds,
                                     List<CooperationLine> reserved) {
        require(order.id != null && order.sourceId == null && BuyReceiptState.APPROVED.name().equals(order.status));
        var source = index(buy, Map.of(order.id, order), original);
        var stock = index(buyin, receipts, inbound);
        index(buyreturn, returns, refunds);
        var received = group(inbound, receipts, source, Map.of(order.id, order), false);
        var returned = group(refunds, returns, stock, receipts, true);
        var amounts = new HashMap<Long, BigDecimal>();
        for (var row : reserved) {
            // 未能定位到原行或重复分组说明当前口径无法证明，不能展示平均值或局部数量。
            require(source.containsKey(row.id) && row.quantity != null && amounts.putIfAbsent(row.id, row.quantity) == null);
        }
        var output = new ArrayList<OrderLine>();
        for (var row : original) {
            require(row.sourceLineId == null && labels.get(row.id) != null && !labels.get(row.id).isBlank());
            var summary = new Sum();
            var children = new ArrayList<Receipt>();
            for (var item : received.getOrDefault(row.id, List.of())) {
                // 分批入库各自核算，先核每个批次，再累加到对应外购行。
                var head = receipts.get(item.documentId);
                var part = new Sum();
                var state = state(head);
                boolean reviewed = Boolean.TRUE.equals(head.financeApproved);
                if (state == POSTED) {
                    require(head.financeApproved != null);
                    part.posted = item.quantity;
                } else {
                    require(!reviewed);
                    part.pending = item.quantity;
                }
                var reversed = new ArrayList<Returned>();
                for (var back : returned.getOrDefault(item.id, List.of())) {
                    // 只有已过账退货冲减实际入库。冲销后回已审核，仍占用可退数量。
                    var refund = returns.get(back.documentId);
                    var status = state(refund);
                    if (status == POSTED) part.returned = part.returned.add(back.quantity);
                    else part.held = part.held.add(back.quantity);
                    reversed.add(new Returned(refund.number, back.seq, status, decimal(back.quantity)));
                }
                var free = part.net().subtract(part.held);
                require(free.signum() >= 0);
                if (reviewed) part.reviewed = free;
                else part.awaiting = free;
                summary.plus(part);
                children.add(new Receipt(head.number, item.seq, state, decimal(item.quantity), reviewed, part.totals(), reversed));
            }
            // 退货草稿仅占入库批次，不能提前恢复上游入库额度。
            var used = summary.pending.add(summary.net());
            require(used.compareTo(amounts.getOrDefault(row.id, ZERO)) == 0 && used.compareTo(row.quantity) <= 0);
            output.add(new OrderLine(row.seq, labels.get(row.id), decimal(row.quantity), decimal(summary.pending),
                    decimal(summary.posted), summary.totals(), children));
        }
        return new BuyReceiptTraceVO(order.number, output);
    }

    /** 核对单据种类、行归属、单内序号和每行原始正数，一张有效单据都不得漏行。 */
    private static Map<Long, CooperationLine> index(CooperationKind kind, Map<Long, CooperationDocument> headers,
                                                    List<CooperationLine> rows) {
        var found = new HashMap<Long, CooperationLine>();
        var sequences = new HashMap<Long, Set<Integer>>();
        for (var row : rows) {
            var head = headers.get(row.documentId);
            require(head != null && Objects.equals(row.documentId, head.id) && kind.name().equals(head.kind)
                    && head.number != null && !head.number.isBlank() && row.seq != null && row.seq > 0);
            require(row.id != null && row.styleId != null && "OUTPUT".equals(row.lineType)
                    && row.quantity != null && row.quantity.signum() > 0);
            require(found.putIfAbsent(row.id, row) == null);
            require(sequences.computeIfAbsent(row.documentId, ignored -> new HashSet<>()).add(row.seq));
        }
        require(sequences.keySet().equals(headers.keySet()));
        return found;
    }

    /** 核对行键及所属单据两层对应，退货还要回到原已过账入库仓库。 */
    private static Map<Long, List<CooperationLine>> group(List<CooperationLine> children,
            Map<Long, CooperationDocument> heads, Map<Long, CooperationLine> parents,
            Map<Long, CooperationDocument> origins, boolean refund) {
        var grouped = new HashMap<Long, List<CooperationLine>>();
        for (var row : children) {
            var head = heads.get(row.documentId);
            var parent = parents.get(row.sourceLineId);
            require(parent != null && parent.documentId.equals(head.sourceId) && parent.styleId.equals(row.styleId));
            if (refund) {
                var origin = origins.get(head.sourceId);
                require(origin != null && state(origin) == POSTED && head.warehouseId != null
                        && head.warehouseId.equals(origin.warehouseId));
            }
            grouped.computeIfAbsent(parent.id, ignored -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    /** 未知及已作废状态都不能混入核对。 */
    private static BuyReceiptState state(CooperationDocument head) {
        for (var state : BuyReceiptState.values()) {
            if (state != BuyReceiptState.VOID && state.name().equals(head.status)) return state;
        }
        require(false);
        throw new IllegalStateException();
    }

    /** 完整保留原计量精度，不转浮点或科学计数法。 */
    private static String decimal(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    /** 同一原行或同一入库行内的数量汇总。 */
    private static final class Sum {
        /** 待过账入库，已占外购额度。 */
        private BigDecimal pending = ZERO;
        /** 实际过账入库。 */
        private BigDecimal posted = ZERO;
        /** 已过账退货。 */
        private BigDecimal returned = ZERO;
        /** 退货预占。 */
        private BigDecimal held = ZERO;
        /** 已财审可核数量。 */
        private BigDecimal reviewed = ZERO;
        /** 等待财审数量。 */
        private BigDecimal awaiting = ZERO;

        /** 合并同一外购行的一个受权入库批次。 */
        private void plus(Sum amount) {
            pending = pending.add(amount.pending);
            posted = posted.add(amount.posted);
            returned = returned.add(amount.returned);
            held = held.add(amount.held);
            reviewed = reviewed.add(amount.reviewed);
            awaiting = awaiting.add(amount.awaiting);
        }

        /** 仅已过账退货抵减实际入库。 */
        private BigDecimal net() {
            return posted.subtract(returned);
        }

        /** 投影计算口径，不附带库存余量、应付金额或对账指令。 */
        private Totals totals() {
            return new Totals(decimal(returned), decimal(held), decimal(net()), decimal(reviewed), decimal(awaiting));
        }
    }
}
