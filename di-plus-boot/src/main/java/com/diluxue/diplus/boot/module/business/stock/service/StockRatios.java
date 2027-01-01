package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.dao.StockAllocationRatioDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO.Cell;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO.Group;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockAllocationRatio;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.check;

/**
 * 已核权配货单的箱规明细。所有写入由库存主服务先锁仓、锁主单，配比没有独立于主单的写入通道。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
@Component
@RequiredArgsConstructor
public class StockRatios {
    /** 配比按原行的非零项保存，允许整单五百行各出现于正箱和尾包。 */
    private static final int MAX_CELLS = 2 * StockUpdateDTO.MAX_LINES;
    /** 沿用按箱转出一次最多生成的草稿数。 */
    private static final int MAX_BOXES = 100;
    private final StockAllocationRatioDao ratios;

    /** 调用者持有原单锁或一致性读视图，只读取一张原配货的有效分组。 */
    List<Group> current(StockDocument doc) {
        // 同组明细排序不影响配货行身份。按原单行序生成出库草稿。
        var rows = ratios.selectList(Wrappers.lambdaQuery(StockAllocationRatio.class)
                .eq(StockAllocationRatio::getDocumentId, doc.id)
                .orderByAsc(StockAllocationRatio::getGroupNo, StockAllocationRatio::getSourceLineId));
        return rebuild(doc, rows);
    }

    /** 拒绝跨单、不同修订、断号和同组冲突，防止用第一行的箱数覆盖其他行。 */
    static List<Group> rebuild(StockDocument doc, List<StockAllocationRatio> rows) {
        if (rows.isEmpty()) return List.of();
        var revision = rows.getFirst().getDocumentVersion();
        check(revision != null && revision > 0 && revision <= doc.version && rows.size() <= MAX_CELLS,
                "配比分组版本或条数异常，请核对原单");
        var result = new ArrayList<Group>();
        for (var row : rows) {
            // 同批保存的记录只允许与当前配货单绑定。
            check(doc.id.equals(row.getDocumentId()) && revision.equals(row.getDocumentVersion())
                    && row.getGroupNo() != null && row.getBoxCount() != null && row.getTail() != null,
                    "配比归属或版本不一致，请核对原单");
            if (row.getGroupNo() == result.size() + 1) {
                result.add(new Group(row.getBoxCount(), row.getTail(), new ArrayList<>()));
            }
            check(!result.isEmpty() && row.getGroupNo() == result.size(), "配比分组顺序异常，请核对原单");
            var group = result.getLast();
            check(group.boxCount().equals(row.getBoxCount()) && group.tail().equals(row.getTail()), "配比组内箱数或尾包标志不一致");
            group.lines().add(new Cell(row.getSourceLineId(), row.getSourceLineVersion(), row.getUnitsPerBox()));
        }
        return result.stream().map(group -> new Group(group.boxCount(), group.tail(), List.copyOf(group.lines()))).toList();
    }

    /**
     * 配货原行按键扣减，以组序展开每箱组成。保存草稿可以暂有未配数，审核、过账和按配比转出必须逐行核平。
     * @param doc 已核权并复核过版本的原配货单
     * @param rows 当前原单全部配货行，不能用页面可见的子集代替
     * @param groups 当前明确提交或从数据库重新取得的分组
     * @param complete 是否要求每条原行均无余量
     * @return 按组序展开的每箱原行件数，单箱内同一原行只出现一次
     */
    static List<Map<Long, BigDecimal>> batches(StockDocument doc, List<StockLine> rows, List<Group> groups, boolean complete) {
        // 配货单按件装箱，不改变原行精度，也不把“套”和“件”混算。
        check(!groups.isEmpty() && groups.size() <= MAX_BOXES, "请先在配货草稿中保存配比，每单最多 100 箱");
        check(rows.size() <= StockUpdateDTO.MAX_LINES && StockService.singleUnit(rows), "配货配比须使用同一计量单位");
        var remaining = new HashMap<Long, BigDecimal>();
        var versions = new HashMap<Long, Integer>();
        for (var row : rows) {
            // 原行归属和版本在创建草稿、审核及转出时均复核，不凭颜色或规格推算。
            check(doc.id.equals(row.documentId) && row.id != null && row.id > 0 && row.version != null && row.version >= 0
                    && row.quantity != null && row.quantity.signum() > 0 && row.quantity.stripTrailingZeros().scale() <= 0
                    && row.quantity.compareTo(BigDecimal.valueOf((long) Integer.MAX_VALUE * MAX_BOXES)) <= 0
                    && remaining.put(row.id, row.quantity) == null, "配货原行异常、非整件或超出一百箱可分数量");
            versions.put(row.id, row.version);
        }
        var boxes = new ArrayList<Map<Long, BigDecimal>>();
        boolean tail = false;
        int cells = 0;
        for (var group : groups) {
            // 尾包按单箱独立保存，不能用重复箱数放大余量。
            check(group != null && group.boxCount() != null && group.boxCount() > 0
                    && group.boxCount() <= MAX_BOXES - boxes.size() && group.tail() != null,
                    "箱数应为正整数，每单最多 100 箱");
            check(group.tail() ? group.boxCount() == 1 : !tail, "尾包必须排在常规箱之后，每组一箱");
            tail = group.tail();
            check(group.lines() != null && !group.lines().isEmpty() && group.lines().size() <= rows.size(),
                    "每组至少选择一个原行，禁止重复");
            cells += group.lines().size();
            check(cells <= MAX_CELLS, "每张配货单的非零配比最多 1000 项");
            var box = new LinkedHashMap<Long, BigDecimal>();
            for (var cell : group.lines()) {
                check(cell != null && cell.id() != null && cell.version() != null
                        && cell.version().equals(versions.get(cell.id())), "配货原行或版本已变更，请重新读取");
                check(cell.unitsPerBox() != null && cell.unitsPerBox() > 0 && !box.containsKey(cell.id()),
                        "每箱件数须为正整数，同组不能重复选用原行");
                var units = BigDecimal.valueOf(cell.unitsPerBox());
                var left = remaining.get(cell.id()).subtract(units.multiply(BigDecimal.valueOf(group.boxCount())));
                check(left.signum() >= 0, "配比超过原行件数，请逐行核对");
                remaining.put(cell.id(), left);
                box.put(cell.id(), units);
            }
            // 相同箱共享只读明细，生成草稿时不改变调用方的原单和行。
            var fixed = Map.copyOf(box);
            for (int repeat = 0; repeat < group.boxCount(); repeat++) boxes.add(fixed);
        }
        check(!complete || remaining.values().stream().allMatch(value -> value.signum() == 0),
                "配比尚有未分件数，请在草稿中补足配比、生成尾包或清空方案");
        return List.copyOf(boxes);
    }

    /** 使用主单刚刚成功写入的版本，原子逻辑删除旧分组，再写入已核验的新分组。 */
    void replace(StockDocument doc, List<Group> before, List<Group> groups) {
        // 事务内再次查验会话，数量不符则包括主单版本在内全部回滚。
        RequestUtil.verifyCurrentSession();
        if (!before.isEmpty()) {
            int count = before.stream().mapToInt(group -> group.lines().size()).sum();
            int deleted = ratios.delete(Wrappers.lambdaQuery(StockAllocationRatio.class)
                    .eq(StockAllocationRatio::getDocumentId, doc.id));
            check(deleted == count, "配比已变化，请刷新");
        }
        int groupNo = 0;
        for (var group : groups) {
            groupNo++;
            for (var cell : group.lines()) {
                // 新主键由系统生成，来源行和版本不得由组号、名称或位置替代。
                var row = new StockAllocationRatio();
                row.setDocumentId(doc.id);
                row.setDocumentVersion(doc.version);
                row.setGroupNo(groupNo);
                row.setBoxCount(group.boxCount());
                row.setTail(group.tail());
                row.setSourceLineId(cell.id());
                row.setSourceLineVersion(cell.version());
                row.setUnitsPerBox(cell.unitsPerBox());
                row.setDeleted(false);
                check(ratios.insert(row) == 1, "保存配比失败，请刷新核对");
            }
        }
        RequestUtil.verifyCurrentSession();
    }
}
