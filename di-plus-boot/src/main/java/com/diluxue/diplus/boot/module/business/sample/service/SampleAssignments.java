package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleService.check;
import static java.math.BigDecimal.ZERO;

/**
 * 样板派工按原样单配码行和节点核量，报工按原排期任务核量。调用端负责锁定及数据权限。
 * @author Codex
 * @since 2026/12/31
 */
final class SampleAssignments {
    /** 两个关联列均由已有业务接口校验，不接受通用下拉回填。 */
    static final Set<String> LINKS = Set.of("orderLineId", "scheduleLineId");

    private SampleAssignments() {}

    /** 同一节点和原明细共同标识一份可派额度，使用稳定主键区分同色同码的多行。 */
    private record Portion(Long nodeId, Long orderLineId) {}

    /** 只有双端可见的关联才能参与精确分组，历史无键仍按原节点和人员归集。 */
    record Group(Long nodeId, Long employeeId, Long orderLineId, Long taskId) {}

    /** 为选项和回读使用相同的行号及色码，不将文字解析回业务主键。 */
    static String label(SampleLine source) {
        return "第" + source.seq + "行 · " + source.color + " · " + source.size + " · 原单"
                + source.quantity.stripTrailingZeros().toPlainString() + "件";
    }

    /** 任务显示名称不包含员工姓名、工作号或工资信息。 */
    static String taskLabel(SampleDocument doc, SampleLine task) {
        return doc.number + " · 第" + task.seq + "行";
    }

    /** 明细行合并后判定有无派工含义的变化。历史无键允许保留，已绑定的报工不能直接改挂。 */
    static void changed(SampleKind kind, SampleLine before, SampleLine row) {
        if (kind == schedule) {
            boolean old = row.id != null && before.orderLineId == null
                    && Objects.equals(before.nodeId, row.nodeId) && Objects.equals(before.employeeId, row.employeeId)
                    && Objects.equals(before.repairLineId, row.repairLineId) && before.quantity != null
                    && row.quantity != null && before.quantity.compareTo(row.quantity) == 0;
            check(row.orderLineId != null || old, "新增或调整派工时请选择原样单配码行");
        } else if (kind == progress || kind == capacity) {
            check((row.orderLineId == null) == (row.scheduleLineId == null), "排期报工请同时指定排期任务和原样单配码行");
            if (row.id != null && before.scheduleLineId != null) {
                check(Objects.equals(before.scheduleLineId, row.scheduleLineId) && Objects.equals(before.orderLineId, row.orderLineId),
                        "不可直接解绑或改挂已保存的报工任务，请先移除原行再重新选择");
            }
        }
    }

    /** 换样单或换返修评审时，未携带行组也必须复核存量任务。 */
    static void switched(SampleDocument before, SampleDocument head, List<SampleLine> rows) {
        if (before == null || !Objects.equals(before.sourceId, head.sourceId)
                || !Objects.equals(before.repairReviewId, head.repairReviewId)) {
            check(rows.stream().allMatch(row -> row.orderLineId != null), "请为每条派工任务选择当前样单的配码");
        }
    }

    /** 样单配码明细必须属于已锁的样单，不能使用同款、同名或其他样单的主键替代。 */
    static Map<Long, SampleLine> ordered(Long sampleId, List<SampleLine> rows) {
        var result = new LinkedHashMap<Long, SampleLine>();
        for (var row : rows) {
            check(sampleId != null && sampleId.equals(row.documentId) && row.id != null && row.seq != null
                    && row.quantity != null && row.quantity.signum() > 0 && row.quantity.stripTrailingZeros().scale() <= 0
                    && row.color != null && !row.color.isBlank() && row.size != null && !row.size.isBlank()
                    && result.put(row.id, row) == null, "原样单配码资料不完整，请核对原始明细");
        }
        return result;
    }

    /** 同批人员的数量先归并再校验。无键历史不猜配码，但会占用对应节点的整单可派量。 */
    static void assigned(Map<Long, SampleLine> ordered, List<SampleLine> other, List<SampleLine> rows) {
        var nodeTotals = new HashMap<Long, BigDecimal>();
        var lineTotals = new HashMap<Portion, BigDecimal>();
        var total = ordered.values().stream().map(value -> value.quantity).reduce(ZERO, BigDecimal::add);
        for (var part : List.of(other, rows)) {
            for (var row : part) {
                check(row.nodeId != null && row.quantity != null && row.quantity.signum() > 0, "请核对派工节点及件数");
                nodeTotals.merge(row.nodeId, row.quantity, BigDecimal::add);
                if (row.orderLineId != null) {
                    lineTotals.merge(new Portion(row.nodeId, row.orderLineId), row.quantity, BigDecimal::add);
                }
            }
        }
        // 仅检查本次有明确绑定的节点，不使其他历史节点异常阻断无关安排。
        for (var row : rows) {
            if (row.orderLineId == null) continue;
            var source = ordered.get(row.orderLineId);
            check(source != null, "派工配码不属于当前样品订单");
            check(lineTotals.get(new Portion(row.nodeId, row.orderLineId)).compareTo(source.quantity) <= 0,
                    "该节点累计派工超过原配码件数，请核对样单和已有排期");
            check(nodeTotals.get(row.nodeId).compareTo(total) <= 0, "该节点累计派工超过样单总件数，请核对未绑定的历史任务");
        }
    }

    /** 报工不能借主键换配码、换人或换节点，进度与产能按各自业务入口累计。 */
    static void reported(SampleKind kind, Map<Long, SampleLine> tasks, List<SampleLine> other, List<SampleLine> rows) {
        check(kind == progress || kind == capacity, "报工来源类型无效");
        var used = new HashMap<Long, BigDecimal>();
        for (var row : other) used.merge(row.scheduleLineId, row.quantity, BigDecimal::add);
        for (var row : rows) {
            if (row.scheduleLineId == null && row.orderLineId == null) continue;
            var task = tasks.get(row.scheduleLineId);
            check(task != null && row.orderLineId != null && row.orderLineId.equals(task.orderLineId)
                    && Objects.equals(row.employeeId, task.employeeId)
                    && (kind == capacity || Objects.equals(row.nodeId, task.nodeId)), "报工的配码、人员或节点与原排期任务不符");
            check(row.quantity != null && row.quantity.signum() > 0
                    && used.merge(task.id, row.quantity, BigDecimal::add).compareTo(task.quantity) <= 0,
                    "同一排期任务的累计件数超过计划，请核对已登记的草稿和已审核单据");
        }
    }

    /** 跟踪表只按已获授权的真实来源分组，不可由同名节点或可编辑工作号构造关联。 */
    static Group group(SampleLine row, SampleDocument head, Map<String, Map<String, String>> names) {
        Long taskId = schedule.name().equals(head.kind) ? row.id : row.scheduleLineId;
        if (row.orderLineId == null || taskId == null
                || !names.getOrDefault("orderLineId", Map.of()).containsKey(row.orderLineId.toString())
                || !names.getOrDefault("scheduleLineId", Map.of()).containsKey(taskId.toString())) {
            return new Group(row.nodeId, row.employeeId, null, null);
        }
        return new Group(row.nodeId, row.employeeId, row.orderLineId, taskId);
    }

    /** 计划单头和行已按跟踪权限筛选。无权计划即使被报工引用，也不返回其标签。 */
    static void track(Map<String, Map<String, String>> names, List<SampleLine> rows,
                      Map<Long, SampleDocument> heads, Map<Long, SampleLine> ordered) {
        names.put("orderLineId", ordered.values().stream().collect(Collectors.toMap(row -> row.id.toString(), SampleAssignments::label)));
        var tasks = new HashMap<String, String>();
        for (var row : rows) {
            var head = heads.get(row.documentId);
            if (schedule.name().equals(head.kind) && row.orderLineId != null && ordered.containsKey(row.orderLineId)) {
                tasks.put(row.id.toString(), taskLabel(head, row));
            }
        }
        names.put("scheduleLineId", tasks);
    }
}
