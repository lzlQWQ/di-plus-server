package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeAllocationDao;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeUpdateDTO.Allocation;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeAllocation;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeSource.Demand;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeSource.Source;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.notice.service.NoticeService.check;
import static com.diluxue.diplus.boot.module.business.notice.service.NoticeService.require;

/**
 * 通知不直接写库存流水。配库占可用量，转出在同一事务交由原领料单接管。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
class NoticeStock {
    /** 批次锁与物料采购单位。 */
    private final SupplyDao lots;
    /** 共用批次鉴权、可用余额和生产领料。 */
    private final SupplyService supply;
    /** 外协领料与加工领料共用原校验。 */
    private final CooperationService cooperation;
    /** 批次分配和领料单追溯键。 */
    private final NoticeAllocationDao allocations;
    /** 配库行号生成。 */
    private final SnowflakeIdGenerator ids;
    /** 下游来源字段授权。 */
    private final FieldAccess fields;
    /** 仅旧采购行没有色号时复核其原色名。 */
    private final OrderLineDao orders;

    /** 不允许借另一个物料入口选择批次。 */
    static MaterialArchive archive(NoticeKind k) {
        return MaterialArchive.of(k == NoticeKind.accessory);
    }

    /** 同一需求与批次必须属于同一物料，来源有规格、色号或单位时同时比较。 */
    static boolean matches(Demand d, SupplyRecord lot) {
        return Objects.equals(lot.materialId, d.materialId()) && fits(d.spec(), lot.spec)
                && fits(d.unit(), lot.unit) && fits(d.color(), lot.color);
    }

    /** 与生产直接领料一致，只有真实采购行缺失色号才允许按计划原色名匹配，内部批次只认色号。 */
    boolean compatible(Demand d, SupplyRecord lot) {
        if (matches(d,lot)) return true;
        if (!Objects.equals(lot.materialId,d.materialId()) || !fits(d.spec(),lot.spec) || !fits(d.unit(),lot.unit)
                || lot.purchaseId==null || d.colorName()==null || d.colorName().isBlank()
                || !d.colorName().equals(lot.color)) return false;
        var purchase=orders.selectById(lot.purchaseId);
        return purchase!=null && (purchase.getColorCode()==null || purchase.getColorCode().isBlank())
                && d.colorName().equals(purchase.getColor());
    }

    /** 来源留空表示不指定该维度。 */
    private static boolean fits(String expected, String actual) {
        return expected == null || expected.isBlank() || expected.equals(actual);
    }

    /** 旧库存精度可达十位。通知保留八位，不能向上舍入挤占未分配数量。 */
    static BigDecimal usable(BigDecimal value) {
        return value.scale()>8 ? value.setScale(8,java.math.RoundingMode.DOWN) : value;
    }

    /** 仓库、库存维度和物料档案须同时授权，避免经筛选反推批次特征。 */
    void access(NoticeKind k) {
        require(supply.canReadLots() && fields.canView(SupplyKind.Inbound.resource,"quantity")
                && fields.canView(SupplyKind.Inbound.resource,"available")
                && fields.canView(SupplyKind.Inbound.resource,"spec") && fields.canView(SupplyKind.Inbound.resource,"unit")
                && fields.canView(SupplyKind.Inbound.resource,"color") && fields.canView(archive(k).resource,"purchaseUnitId")
                && fields.canView(archive(k).resource,"specifications") && fields.canView(archive(k).resource,"colors"));
    }

    /** 可用数只做选批提示，提交后重新锁定。 */
    List<Map<String,Object>> options(NoticeKind k, NoticeDocument doc, Demand demand, String keyword) {
        access(k);
        var result = new ArrayList<Map<String,Object>>();
        for (var lot : supply.cooperationLots(archive(k),doc.warehouseId,demand.materialId(),keyword)) {
            // 合作批次候选只投影库存维度，物料由 SQL 的精确条件决定。
            lot.materialId = demand.materialId();
            if (!compatible(demand,lot)) continue;
            if (demand.unit()==null && !Objects.equals(lot.unit,lots.cooperationUnit(lot.materialId))) continue;
            var amount = usable(supply.availableForStock(lot,null));
            if (amount.signum()>0) result.add(Map.of("value",lot.id.toString(),"label",lot.batch,
                    "remaining",amount.stripTrailingZeros().toPlainString()));
        }
        return result;
    }

    /** 一张通知内同一批次按所有行累计，优先使用可用量大的批次，数量相同时按主键稳定排序。 */
    static List<Allocation> distribute(List<NoticeLine> lines, Map<Long,Demand> needs,
                                      Map<Long,SupplyRecord> pool, Map<Long,BigDecimal> remaining) {
        return distribute(lines,needs,pool,remaining,NoticeStock::matches);
    }

    /** 从同一个余额池分摊。匹配器负责兼容历史采购行。 */
    private static List<Allocation> distribute(List<NoticeLine> lines, Map<Long,Demand> needs,
                                      Map<Long,SupplyRecord> pool, Map<Long,BigDecimal> remaining,
                                      BiPredicate<Demand,SupplyRecord> match) {
        // 普通通知仍按可用量优先，智能调拨另按本仓、余料、先入库、小余量排序。
        return distribute(lines, needs, pool, remaining, match,
                Comparator.<SupplyRecord,BigDecimal>comparing(lot -> remaining.get(lot.id))
                        .reversed().thenComparing(lot -> lot.id));
    }

    /** 按调用场景指定的批次顺序逐行分摊，同一批可分多行但共享一份实时可用量。 */
    static List<Allocation> distribute(List<NoticeLine> lines, Map<Long,Demand> needs,
                                      Map<Long,SupplyRecord> pool, Map<Long,BigDecimal> remaining,
                                      BiPredicate<Demand,SupplyRecord> match, Comparator<SupplyRecord> priority) {
        var results = new ArrayList<Allocation>();
        // 先满足颜色和规格受限的需求，避免不限规格行抢占唯一可用批次。
        var sorted = lines.stream().sorted(Comparator.comparingLong(row ->
                pool.values().stream().filter(lot -> match.test(needs.get(row.id),lot)).count())).toList();
        for (var row : sorted) {
            var demand = needs.get(row.id);
            var lots = pool.values().stream().filter(lot -> match.test(demand,lot))
                    .sorted(priority).toList();
            BigDecimal left = row.quantity;
            for (var lot : lots) {
                var take = left.min(usable(remaining.get(lot.id)));
                if (take.signum()<=0) continue;
                results.add(new Allocation(row.id,lot.id,take));
                remaining.put(lot.id,remaining.get(lot.id).subtract(take));
                left = left.subtract(take);
                if (left.signum()==0) break;
            }
            check(left.signum()==0,"自动配库未找到足量匹配组合，请核对批次可用量或手工选批");
        }
        return results;
    }

    /** 手选和自动结果使用相同校验，拒绝伪造行、跨仓、重复批次、超领和漏配。 */
    static void verify(List<NoticeLine> lines, Map<Long,Demand> needs, List<Allocation> selected,
                       Map<Long,SupplyRecord> pool, Map<Long,BigDecimal> free) {
        verify(lines,needs,selected,pool,free,NoticeStock::matches);
    }

    /** 使用与自动配库一致的匹配口径校验全部明细。 */
    private static void verify(List<NoticeLine> lines, Map<Long,Demand> needs, List<Allocation> selected,
                       Map<Long,SupplyRecord> pool, Map<Long,BigDecimal> free, BiPredicate<Demand,SupplyRecord> match) {
        check(selected!=null && !selected.isEmpty() && selected.size()<=2000,"请为全部需求分配批次，最多 2000 项");
        var used = new HashMap<Long,BigDecimal>();
        var totaled = new HashMap<Long,BigDecimal>();
        var pairs = new java.util.HashSet<String>();
        for (var row : selected) {
            var lot = pool.get(row.lotId());
            check(lot!=null && needs.containsKey(row.lineId()) && match.test(needs.get(row.lineId()),lot),
                    "所选批次与明细不匹配");
            check(pairs.add(row.lineId()+"/"+row.lotId()),"同一行同一批次请合并填写");
            var n = row.quantity();
            check(n!=null && n.signum()>0 && n.scale()<=8 && n.precision()-n.scale()<=16,"配库数量无效");
            check(used.merge(lot.id,n,BigDecimal::add).compareTo(free.get(lot.id))<=0,"批次可用量不足，请重新配库");
            totaled.merge(row.lineId(),n,BigDecimal::add);
        }
        for (var row : lines) check(row.quantity.compareTo(totaled.getOrDefault(row.id,BigDecimal.ZERO))==0,
                "请逐行配足通知数量");
    }

    /** 先锁定全部有权批次，再重算可用量，按完整配库结果一次落库。 */
    void allocate(NoticeKind k, NoticeDocument doc, Source source, List<Allocation> manual) {
        access(k);
        var needs = new LinkedHashMap<Long,Demand>();
        var candidates = new java.util.TreeSet<Long>();
        for (var row : doc.lines) needs.put(row.id,source.rows().get(NoticeService.demandKey(doc,row)));
        var materials = doc.lines.stream().map(row -> row.materialId).distinct().toList();
        if (manual==null) {
            // 查询该仓所有已过账候选，不能用界面的分页上限截断真实库存。
            var filter = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId)
                    .eq(SupplyRecord::getWarehouseId,doc.warehouseId).eq(SupplyRecord::getStatus,"POSTED")
                    .in(SupplyRecord::getKind,"Inbound",SupplyRecord.PROCESSED_LOT,SupplyRecord.STOCK_LOT)
                    .in(SupplyRecord::getMaterialId,materials);
            lots.selectList(filter).forEach(lot -> candidates.add(lot.id));
            check(candidates.size()<=2000,"候选批次过多，请手工选批或拆分通知");
        } else {
            manual.forEach(row -> candidates.add(row.lotId()));
        }
        var pool = new TreeMap<Long,SupplyRecord>();
        var free = new HashMap<Long,BigDecimal>();
        for (var id : candidates) {
            check(lots.lock(id)!=null,"批次不可用");
            var lot = lots.selectById(id);
            if (!supply.canUseLot(lot,archive(k),true) || !doc.warehouseId.equals(lot.warehouseId)
                    || !materials.contains(lot.materialId)) {
                require(manual==null);
                continue;
            }
            if (!"plan".equals(doc.sourceType) && (lot.unit==null || !lot.unit.equals(lots.cooperationUnit(lot.materialId)))) {
                check(manual==null,"加工领料的库存单位与物料采购单位不符");
                continue;
            }
            if (needs.values().stream().noneMatch(demand -> compatible(demand,lot))) continue;
            pool.put(id,lot);
            free.put(id,supply.availableForStock(lot,null));
        }
        var selected = manual!=null ? manual : distribute(doc.lines,needs,pool,new HashMap<>(free),this::compatible);
        verify(doc.lines,needs,selected,pool,free,this::compatible);
        for (var row : selected) {
            var claim = new NoticeAllocation();
            claim.id=ids.nextLongId();
            claim.documentId=doc.id;
            claim.lineId=row.lineId();
            claim.lotId=row.lotId();
            claim.quantity=row.quantity();
            check(allocations.insert(claim)==1,"配库保存失败，请刷新后重试");
        }
    }

    /** 状态变更时读取该通知的全部分配，稳定排序避免跨通知反序锁。 */
    List<NoticeAllocation> claims(Long id) {
        return allocations.selectList(Wrappers.lambdaQuery(NoticeAllocation.class)
                .eq(NoticeAllocation::getDocumentId,id).orderByAsc(NoticeAllocation::getLotId,NoticeAllocation::getId));
    }

    /** 仅允许取消尚未生成领料单的分配。 */
    void release(Long id) {
        var rows=claims(id);
        for (var row : rows) check(row.targetId==null && lots.lock(row.lotId)!=null,"已转领料或批次失效，不能解除");
        check(!rows.isEmpty() && allocations.delete(Wrappers.lambdaQuery(NoticeAllocation.class)
                .eq(NoticeAllocation::getDocumentId,id).isNull(NoticeAllocation::getTargetId))==rows.size(),"配库已变化");
    }

    /** 已被领料单接管的配库，按全部门共同占用的实际库存再次校验，任一失败回滚整单。 */
    void transfer(NoticeKind k, NoticeDocument doc, Source source) {
        access(k);
        var rows = claims(doc.id);
        var lines = new HashMap<Long,NoticeLine>();
        var needs = new HashMap<Long,Demand>();
        for (var line : doc.lines) {
            lines.put(line.id,line);
            needs.put(line.id,source.rows().get(NoticeService.demandKey(doc,line)));
        }
        var free = new HashMap<Long,BigDecimal>();
        var pool = new HashMap<Long,SupplyRecord>();
        for (var row : rows) {
            check(row.targetId==null && lots.lock(row.lotId)!=null,"批次不可用或已转单");
            var lot = lots.selectById(row.lotId);
            require(supply.canUseLot(lot,archive(k),true) && doc.warehouseId.equals(lot.warehouseId));
            pool.put(row.lotId,lot);
            free.put(row.lotId,supply.availableForStock(lot,null));
        }
        verify(doc.lines,needs,rows.stream().map(row -> new Allocation(row.lineId,row.lotId,row.quantity)).toList(),pool,free,this::compatible);
        for (var row : rows) {
            var line = lines.get(row.lineId);
            if ("plan".equals(doc.sourceType)) {
                row.targetKind=SupplyKind.Issue.name();
                var patch = new LinkedHashMap<>(Map.of("bizDate",doc.date.toString(),"sourceId",row.lotId.toString(),
                        "quantity",row.quantity.stripTrailingZeros().toPlainString(),"demand",NoticeService.demandKey(doc,line)));
                // 通知已交出占量，逐批次创建的领料在当前事务内接管同一制单行。
                if (doc.mpsId != null) patch.put("mpsId", doc.mpsId.toString());
                row.targetId = Long.valueOf(supply.execute(SupplyKind.Issue,"add",new SupplyService.Command(null,null,patch,null)));
            } else {
                var kind = CooperationKind.valueOf(k.name()+("process".equals(doc.sourceType)?"pick":"issue"));
                row.targetKind=kind.name();
                var command = new CooperationUpdateDTO();
                command.put("date",doc.date.toString());
                command.put("sourceId",doc.sourceId.toString());
                command.put("warehouseId",doc.warehouseId.toString());
                var item = new CooperationUpdateDTO.Item();
                item.put("lineType","OUTPUT");
                item.put("sourceLineId",line.sourceLineId.toString());
                item.put("materialId",line.materialId.toString());
                item.put("stockId",row.lotId.toString());
                item.put("quantity",row.quantity.stripTrailingZeros().toPlainString());
                var spec=needs.get(row.lineId).spec();
                if (spec!=null && !spec.isBlank()) item.put("spec",spec);
                command.setLines(List.of(item));
                row.targetId = Long.valueOf(cooperation.save(kind,command,true));
            }
            check(allocations.updateById(row)==1,"转单追溯保存失败");
        }
    }

    /** 目标业务单号仅从该业务的受限详情获取。 */
    String target(NoticeAllocation row) {
        if (row.targetId==null) return null;
        var target = "Issue".equals(row.targetKind) ? supply.detail(SupplyKind.Issue,row.targetId)
                : cooperation.detail(CooperationKind.valueOf(row.targetKind),row.targetId);
        return (String)target.get("number");
    }

    /** 显示批次只需查询范围，不要求仓库操作权。 */
    String label(NoticeKind k, Long id) {
        var lot=lots.selectById(id);
        return supply.canUseLot(lot,archive(k),false) ? lot.batch : null;
    }
}
