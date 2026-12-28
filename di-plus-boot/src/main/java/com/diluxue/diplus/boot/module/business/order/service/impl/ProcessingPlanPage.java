package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.MaterialPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import java.text.Collator;
import java.util.*;
import org.apache.commons.lang3.StringUtils;

import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/**
 * 加工用料选择器的单次查询。上游按生产单和 BOM 顺序供给已匹配的来源，汇总后再查排和计数。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
final class ProcessingPlanPage {
    private record Row(long index, String number, MaterialPlanLineVO line) {
        /** 仅允许读取已裁剪的显示列，不使用隐藏的来源编号或主键替代空值。 */
        String value(String field) {
            return StringUtils.defaultString(switch (field) {
                case "orderNo" -> number;
                case "itemCode" -> line.getItemCode();
                case "itemName" -> line.getItemName();
                case "spec" -> line.getSpec();
                case "accessoryFlag" -> line.getAccessoryFlag() ? "辅料" : "面料";
                case "plannedQty" -> line.getPlannedQty().stripTrailingZeros().toPlainString();
                case "unitName" -> line.getUnitName();
                case "po" -> line.getPo();
                case "orderColor" -> line.getOrderColor();
                case "orderSize" -> line.getOrderSize();
                default -> throw new IllegalArgumentException("无效用料列");
            });
        }
    }

    private final MaterialPlanQueryDTO query;
    private final long offset;
    private final boolean summary;
    private final Set<String> visible = new HashSet<>();
    private final Map<Boolean,Set<String>> archives = new HashMap<>();
    private final Comparator<Row> comparator;
    private final PriorityQueue<Row> ranked;
    private final List<Row> page = new ArrayList<>();
    private long total;
    private Row group;
    private final Set<String> po = new LinkedHashSet<>();
    private final Set<String> colors = new LinkedHashSet<>();
    private final Set<String> sizes = new LinkedHashSet<>();

    /** 验证明细和所有参与计算的来源字段，明细白名单与单头表头分开。 */
    ProcessingPlanPage(MaterialPlanQueryDTO query, Set<String> keys, FieldAccess access) {
        PageUtil.validateHeaders(query);
        check(!Boolean.TRUE.equals(query.getHeadersOnly()) && query.getPageNum() <= Integer.MAX_VALUE,
                "用料明细分页条件无效");
        this.query = query;
        summary = query.getProcessingMode() == MaterialPlanQueryDTO.ProcessingMode.BOM;
        offset = (query.getPageNum() - 1) * query.getPageSize();
        check(keys.containsAll(List.of("productionBom", "sourceStyle", "orderQty", "bom.itemId", "bom.materialId",
                        "bom.po", "bom.styleColor", "bom.styleSize", "bom.quantity", "bom.lossRate"))
                && access.canView("materialPlan", "lines") && access.canView("productionOrderBom", "accessoryFlag")
                && List.of("itemId", "plannedQty", "accessoryFlag").stream()
                .allMatch(key -> access.canView("materialPlanLine", key)), "缺少用料计划或生产需求明细查看权限");
        visible.addAll(List.of("orderNo", "plannedQty", "accessoryFlag"));
        for (var field : List.of("po", "orderColor", "orderSize")) {
            if (keys.contains(field) && access.canView("materialPlanLine", field)) visible.add(field);
        }
        for (var field : List.of("itemCode", "itemName")) {
            if (access.canView("materialPlanLine", field) && access.canView("productionOrderBom",
                    "itemCode".equals(field) ? "materialCode" : "materialName")) visible.add(field);
        }
        check(visible.contains("itemCode") || visible.contains("itemName"), "缺少物料编码或名称查看权限");
        // 实际物料的类别、记录范围、查询及编码名称授权由原计划的 OrderReferences.items 复核。
        for (var archive : MaterialArchive.values()) {
            if (!access.canView(archive.resource, "purchaseUnitId")) continue;
            var columns = new HashSet<String>();
            if (keys.contains("bom.specName") && access.canView("materialPlanLine", "spec")
                    && access.canView(archive.resource, "specifications")) columns.add("spec");
            if (keys.contains("bom.unitName") && access.canView("materialPlanLine", "unitName")
                    && access.canView(archive.resource, "processUnitId")) columns.add("unitName");
            archives.put(archive.accessory(), columns);
            visible.addAll(columns);
        }
        if (query.getHeaderFilters() != null) {
            for (var filter : query.getHeaderFilters()) check(visible.contains(filter.getField()), "筛选列不可见");
        }
        var sort = query.getHeaderSort();
        if (sort == null) {
            comparator = null;
            ranked = null;
        } else {
            String field = sort.getField();
            check(visible.contains(field), "排序列不可见");
            var collator = Collator.getInstance(Locale.CHINA);
            Comparator<Row> primary = "plannedQty".equals(field) ? Comparator.comparing(row -> row.line().getPlannedQty())
                    : Comparator.comparing(row -> row.value(field), collator);
            comparator = (sort.getAsc() ? primary : primary.reversed()).thenComparingLong(Row::index);
            ranked = new PriorityQueue<>(comparator.reversed());
        }
    }

    /** 先裁剪授权列和无效数量，再按订单与 BOM 行共同归并，维度去重保留来源顺序。 */
    void accept(MaterialPlanVO header, OrderLineEntity detail, ProductionBomEntity material) {
        var archive = archives.get(material.getAccessoryFlag());
        if (archive == null || material.getMaterialId() == null) return;
        String code = visible.contains("itemCode") ? material.getMaterialCode() : null;
        String name = visible.contains("itemName") ? material.getMaterialName() : null;
        if (StringUtils.isEmpty(code) && StringUtils.isEmpty(name)) return;
        var gross = OrderRules.plannedQuantity(detail.getQuantity(), material.getQuantity(), material.getLossRate());
        if (gross == null || gross.signum() <= 0) return;
        if (group != null && (!group.line().getSourceBomId().equals(material.getId())
                || !group.line().getSourceOrderId().equals(header.getId()))) flush();
        if (group == null) {
            var line = new MaterialPlanLineVO();
            line.setSourceOrderId(header.getId());
            line.setSourceOrderVersion(header.getVersion());
            line.setSourceBomId(material.getId());
            line.setSourceLineIds(new ArrayList<>());
            line.setItemId(material.getMaterialId());
            line.setItemCode(code);
            line.setItemName(name);
            line.setAccessoryFlag(material.getAccessoryFlag());
            if (archive.contains("spec")) line.setSpec(material.getSpecName());
            if (archive.contains("unitName")) line.setUnitName(material.getUnitName());
            line.setPlannedQty(gross);
            group = new Row(total, header.getOrderNo(), line);
        } else {
            group.line().setPlannedQty(group.line().getPlannedQty().add(gross));
        }
        group.line().getSourceLineIds().add(detail.getId().toString());
        if (visible.contains("po") && StringUtils.isNotEmpty(detail.getPo())) po.add(detail.getPo());
        if (visible.contains("orderColor") && StringUtils.isNotEmpty(detail.getColor())) colors.add(detail.getColor());
        if (visible.contains("orderSize") && StringUtils.isNotEmpty(detail.getSizeName())) sizes.add(detail.getSizeName());
        if (!summary) flush();
    }

    /** 普通翻页仅保留本页，排序时仅保留截至本页末的最优行。 */
    private void flush() {
        if (group == null) return;
        var row = group;
        group = null;
        if (!po.isEmpty()) row.line().setPo(String.join(",", po));
        if (!colors.isEmpty()) row.line().setOrderColor(String.join(",", colors));
        if (!sizes.isEmpty()) row.line().setOrderSize(String.join(",", sizes));
        po.clear();
        colors.clear();
        sizes.clear();
        if (query.getHeaderFilters() != null) {
            for (var filter : query.getHeaderFilters()) {
                if (!row.value(filter.getField()).contains(filter.getValue())) return;
            }
        }
        if (ranked == null) {
            if (total >= offset && page.size() < query.getPageSize()) page.add(row);
        } else if (ranked.size() < offset + query.getPageSize()) {
            ranked.add(row);
        } else if (comparator.compare(row, ranked.element()) < 0) {
            ranked.remove();
            ranked.add(row);
        }
        total++;
    }

    /** 每条结果只携带一个物料行，保持跨生产单的明细全局顺序，兼容原计划返回结构。 */
    PageResult<MaterialPlanVO> result() {
        flush();
        if (ranked != null) {
            while (ranked.size() > offset) page.add(ranked.remove());
            Collections.reverse(page);
        }
        var window = new Page<MaterialPlanVO>(query.getPageNum(), query.getPageSize());
        window.setTotal(total);
        return PageUtil.convert2PageResult(window, page.stream().map(row -> {
            var result = new MaterialPlanVO();
            result.setId(row.line().getSourceOrderId());
            result.setOrderNo(row.number());
            result.setVersion(row.line().getSourceOrderVersion());
            result.setLines(List.of(row.line()));
            return result;
        }).toList());
    }
}
