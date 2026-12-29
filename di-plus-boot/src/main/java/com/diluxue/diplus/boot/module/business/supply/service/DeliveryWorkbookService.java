package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.DeliveryExcelVO;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService.Command;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.*;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.*;

/**
 * 送货导入复用批量建单的来源锁与额度校验。导出全程使用同一读取快照。
 * @author Codex
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class DeliveryWorkbookService {
    private static final int BATCH_SIZE = 100;
    private static final int PAGE_SIZE = 500;
    private static final int MAX_EXPORT_ROWS = 1_048_575;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final PartnerSupplierAddressDao suppliers;
    private final DataScopeOperations scopes;
    private final SupplyService service;
    private final FieldAccess fields;
    private final PageDesignService design;

    /** 组合键由用户可见的采购单号和业务行号构成。 */
    record Source(String number, Integer position) {}

    /** 下载模板、上传和保存都复核当前送货类型和对应的采购权限。 */
    void requireImport(SupplyKind kind) {
        require(kind.delivery() && fields.canView(kind.resource, "status") && Stream.of("query", "import", "add", "transfer")
                .allMatch(action -> allowed(kind.permission + action)));
        require(canUseDeliverySource(kind, fields));
    }

    /** 只接受与送货菜单对应的采购类别。 */
    private static OrderKind purchase(SupplyKind kind) {
        return kind == SupplyKind.FabricDelivery ? OrderKind.FABRIC_PURCHASE : OrderKind.ACCESSORY_PURCHASE;
    }

    /** 批量查有权采购单 -> 精确匹配行号 -> 对实际使用的行复核物料和供应商来源。 */
    Map<Source, Long> purchases(SupplyKind kind, Set<Source> requested) {
        requireImport(kind);
        if (requested.isEmpty()) return Map.of();
        var order = purchase(kind);
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, order.name())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED")
                .in(TradeOrderEntity::getOrderNo, requested.stream().map(Source::number).distinct().toList());
        var heads = orders.selectList(scopes.query(query, order.scope, TradeOrderEntity::getDepartmentId));
        // 未授权与不存在采用相同的行级错误。
        var visible = new HashMap<Long, String>();
        var suppliersChecked = new HashMap<Long, Boolean>();
        for (var head : heads) {
            if (head.getPartyId() != null && suppliersChecked.computeIfAbsent(head.getPartyId(),
                    id -> !suppliers.suppliers(false, true, Set.of(id)).isEmpty())) {
                visible.put(head.getId(), head.getOrderNo());
            }
        }
        if (visible.isEmpty()) return Map.of();
        var detail = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .in(OrderLineEntity::getOrderId, visible.keySet())
                .in(OrderLineEntity::getPositionNo, requested.stream().map(Source::position).distinct().toList()));
        // 由业务选项按精确主键再次校验，避免截断超过首 100 行的采购明细。
        var result = new HashMap<Source, Long>();
        var ambiguous = new HashSet<Source>();
        for (var line : detail) {
            var source = new Source(visible.get(line.getOrderId()), line.getPositionNo());
            if (!requested.contains(source)) continue;
            if (service.options(kind, "purchaseId", line.getId(), null).isEmpty()) continue;
            if (result.putIfAbsent(source, line.getId()) != null) ambiguous.add(source);
        }
        // 历史重号不擅自取第一条。
        ambiguous.forEach(result::remove);
        return result;
    }

    /** 各批仍在同一事务，后一批超量或授权失效时全部回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void save(SupplyKind kind, List<Command> rows) {
        requireImport(kind);
        for (int start = 0; start < rows.size(); start += BATCH_SIZE) {
            // 与手工批量建单共用写锁、动态字段校验和送货额度。
            int end = Math.min(start + BATCH_SIZE, rows.size());
            service.deliveries(kind, new DeliveryBatchDTO(rows.subList(start, end)));
        }
    }

    /** 查询列表已裁剪的记录 -> 分页补齐可见动态字段 -> 仅输出可见列。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DeliveryExcelVO export(SupplyKind kind, SupplyQueryDTO query) {
        require(kind.delivery() && allowed(kind.permission + "query") && allowed(kind.permission + "export"));
        var titles = new LinkedHashMap<String, String>();
        Stream.concat(DeliveryExcelVO.OUTPUTS.stream(), DeliveryExcelVO.INPUTS.stream()
                        .filter(c -> kind.inputs.contains(c.field())))
                .filter(c -> fields.canView(kind.resource, c.field()))
                .forEach(c -> titles.put(c.field(), c.title()));
        var dynamic = design.schema(kind.resource).fields().stream().filter(v -> !v.field().detail()).toList();
        dynamic.forEach(v -> titles.put("ext:" + v.field().code(), v.field().name() + " [" + v.field().code() + "]"));
        require(!titles.isEmpty());
        var rows = new ArrayList<Map<String, String>>();
        query.setPageSize((long) PAGE_SIZE);
        for (long page = 1; ; page++) {
            query.setPageNum(page);
            var result = service.page(kind, query, null);
            long total = ((Number) result.get("total")).longValue();
            check(total <= MAX_EXPORT_ROWS, "工作表容量不足，请缩小筛选范围");
            var records = (List<?>) result.get("list");
            var extensions = new ArrayList<PageRecords.Entry>();
            for (Object item : records) {
                var record = (Map<?, ?>) item;
                var entry = new PageRecords.Entry();
                entry.setId(Long.valueOf(record.get("id").toString()));
                extensions.add(entry);
            }
            // 动态人员选项仍按用户可见范围裁剪。
            if (!dynamic.isEmpty()) design.fill(kind.resource, extensions);
            for (int index = 0; index < records.size(); index++) {
                var record = (Map<?, ?>) records.get(index);
                var cells = new LinkedHashMap<String, String>();
                for (String key : titles.keySet()) {
                    if (!key.startsWith("ext:")) cells.put(key, text(record, key));
                }
                var values = extensions.get(index).getExtensions();
                dynamic.forEach(v -> cells.put("ext:" + v.field().code(), PageWorkbook.display(v, values.get(v.field().code()))));
                rows.add(cells);
            }
            if (rows.size() >= total || records.isEmpty()) break;
        }
        var columns = new ArrayList<DynamicColumn>();
        titles.forEach((key, title) -> columns.add(new DynamicColumn(title, rows.stream().<Object>map(row -> row.get(key)).toList())));
        return new DeliveryExcelVO(rows, columns);
    }

    /** 关联值只读已授权标签，避免缺少来源字段权限时回显内部主键。 */
    static String text(Map<?, ?> row, String key) {
        String raw = Objects.toString(row.get(key.endsWith("Id") || "demand".equals(key) ? key + "Label" : key), "");
        if (!"status".equals(key)) return raw;
        return switch (raw) {
            case "DRAFT" -> "待审核";
            case "APPROVED" -> "已审核";
            case "VOID" -> "已作废";
            case "REVERSED" -> "已冲销";
            default -> raw;
        };
    }
}
