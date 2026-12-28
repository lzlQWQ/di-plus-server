package com.diluxue.diplus.boot.module.business.track.service;

import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 把子款执行件数换算回原生产行的齐套数。使用生产订单冻结的全部组成，不能以已下达部分代替整套。
 * @author DiPlus
 * @since 2026/12/29
 */
final class TrackSets {
    /** 已经复核范围的制单配码。 */
    private final Map<Long, MpsLine> sources;
    /** 生产行到各子款每套用量。 */
    private final Map<Long, Map<Long, Integer>> requirements = new HashMap<>();
    /** 来源不一致时同时隐藏各执行阶段的齐套量。 */
    private final Set<Long> unknown = new HashSet<>();

    /** 按生产行识别拆单 -> 校验订单组成、配码和每套用量 -> 为各阶段复用相同口径。 */
    TrackSets(Map<Long, MpsLine> sources, Map<Long, OrderTrackVO> rows, Map<Long, TradeOrderEntity> orders) {
        this.sources = sources;
        // 分行校验原套装款号和规格，禁止把不同配码的组成拼成一套。
        var first = new HashMap<Long, MpsLine>();
        for (var line : sources.values()) {
            var key = line.productionLineId;
            var other = first.putIfAbsent(key, line);
            if (other != null && (!java.util.Objects.equals(line.setItemId, other.setItemId)
                    || !java.util.Objects.equals(line.setSkuId, other.setSkuId))) unknown.add(key);
            if (line.piecesPerSet == null && line.setItemId == null && line.setSkuId == null && line.childSkuId == null) continue;
            var order = orders.get(rows.get(key).getOrderId());
            if (!validate(line, order)) unknown.add(key);
        }
    }

    /** 订单可能只下达部分子款，未下达的组成仍须参与最小值计算。 */
    private boolean validate(MpsLine line, TradeOrderEntity order) {
        if (order == null || order.getSuitData() == null || order.getSuitData().parts() == null
                || line.setItemId == null || line.itemId == null || line.setSkuId == null
                || line.childSkuId == null || line.piecesPerSet == null) return false;
        // 同一配码对应的每个子款必须有唯一的规格映射。
        var parts = new HashMap<Long, Integer>();
        for (var part : order.getSuitData().parts()) {
            if (part == null) return false;
            if (!line.setItemId.equals(part.setItemId())) continue;
            if (part.childItemId() == null || part.quantity() == null || part.quantity() <= 0
                    || parts.put(part.childItemId(), part.quantity()) != null || part.mappings() == null) return false;
            var pairs = part.mappings().stream().filter(p -> p != null && line.setSkuId.equals(p.setSkuId())).toList();
            if (pairs.size() != 1 || pairs.getFirst().childSkuId() == null) return false;
            if (line.itemId.equals(part.childItemId()) && !line.childSkuId.equals(pairs.getFirst().childSkuId())) return false;
        }
        if (!line.piecesPerSet.equals(parts.get(line.itemId))) return false;
        requirements.put(line.productionLineId, parts);
        return true;
    }

    /** 初始化一个独立阶段，排产、报工、入库之间不共享件数。 */
    Stage stage(Collection<Long> ids, boolean granted) {
        var totals = TrackExecution.totals(ids, granted);
        totals.keySet().removeAll(unknown);
        return new Stage(totals);
    }

    /** 每阶段按生产行和子款先累积实际件数，只在展示时向下取整。 */
    final class Stage {
        /** 普通款累计件数，同时作为每个生产行的可见性标记。 */
        final Map<Long, BigDecimal> totals;
        /** 子款的净件数，负数表示同源退回。 */
        private final Map<Long, Map<Long, BigDecimal>> quantities = new HashMap<>();

        /** 创建带授权的阶段。 */
        private Stage(Map<Long, BigDecimal> totals) {
            this.totals = totals;
        }

        /** 核对制单行和款号 -> 普通行直接累加，拆单按子款分组；失权后禁止恢复局部值。 */
        void add(Long id, Long mpsLineId, Long styleId, BigDecimal amount, boolean visible) {
            if (!totals.containsKey(id)) return;
            if (!requirements.containsKey(id)) {
                TrackExecution.add(totals, id, amount, visible);
                return;
            }
            var source = mpsLineId == null ? null : sources.get(mpsLineId);
            if (!visible || amount == null || source == null || !id.equals(source.productionLineId)
                    || !source.itemId.equals(styleId)) {
                totals.remove(id);
                return;
            }
            quantities.computeIfAbsent(id, ignored -> new HashMap<>()).merge(styleId, amount, BigDecimal::add);
        }

        /** 单一阶段按生产行取齐套数。 */
        BigDecimal value(Long id) {
            return combined(id, null);
        }

        /** 先按子款合并两个阶段的净件数 -> 分别折回套数 -> 最少的组成决定可用整套数。 */
        BigDecimal combined(Long id, Stage other) {
            if (!totals.containsKey(id) || other != null && !other.totals.containsKey(id)) return null;
            var required = requirements.get(id);
            if (required == null) return other == null ? totals.get(id) : totals.get(id).add(other.totals.get(id));
            var local = quantities.getOrDefault(id, Map.of());
            Map<Long, BigDecimal> extra = other == null ? Map.of() : other.quantities.getOrDefault(id, Map.of());
            // 一种组成尚未执行时该套未齐，不能把另一种组成的超量拿来补足。
            BigDecimal complete = null;
            for (var part : required.entrySet()) {
                var pieces = local.getOrDefault(part.getKey(), BigDecimal.ZERO)
                        .add(extra.getOrDefault(part.getKey(), BigDecimal.ZERO));
                var count = pieces.max(BigDecimal.ZERO).divide(BigDecimal.valueOf(part.getValue()), 0, RoundingMode.DOWN);
                complete = complete == null ? count : complete.min(count);
            }
            return complete;
        }
    }
}
