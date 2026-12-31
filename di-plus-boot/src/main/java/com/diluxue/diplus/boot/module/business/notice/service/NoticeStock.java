package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationStock;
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
import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;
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
    /** 物料加工批次专用归属及多级加工防回流。 */
    @Resource
    private CooperationStock processing;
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
    /** 独立来源校验后只允许转入其他出库。 */
    private final NoticeIndependent independent;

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

    /**
     * 普通计划沿用原匹配 -> 外协及加工额外按真实用料行限制专供批次和循环来源。
     * @param k 当前通知的面辅料类别
     * @param doc 已核实原始单据和仓库范围的通知
     * @param lots 经过物料及仓库授权的候选
     * @return 配库匹配条件，转单仍在实际领料事务中重新锁定并复核
     */
    BiPredicate<Demand, SupplyRecord> eligible(NoticeKind k, NoticeDocument doc, Collection<SupplyRecord> lots) {
        // 生产通知没有外协原料行，沿用生产领料的原始来源校验。
        if (NoticeKind.Source.plan.name().equals(doc.sourceType)) return this::compatible;
        if (NoticeKind.Source.independent(doc.sourceType)) return independent.eligible(k, doc, lots);
        // 外协加工不允许使用物料加工的专属采购，面辅料按通知类别选对应目标。
        var material = NoticeKind.Source.material.name().equals(doc.sourceType);
        // 目标单据类型与实际转领料一致，候选不能提前替代转单的权限检查。
        var kind = CooperationKind.valueOf(k.name() + (material ? "issue" : "pick"));
        // 仅在本次已授权的需求和候选内匹配，专供批次以用料主键区分。
        var bound = processing.eligible(kind, lots, material ? doc.sourceId : null, false);
        return (need, lot) -> compatible(need, lot) && bound.test(Long.valueOf(need.key()), lot);
    }

    /** 可用数只做选批提示，提交后重新锁定。 */
    List<Map<String,Object>> options(NoticeKind k, NoticeDocument doc, Demand demand, String keyword) {
        access(k);
        if (NoticeKind.Source.independent(doc.sourceType)) return independent.options(k, doc, demand, keyword);
        return supply.cooperationLots(archive(k), doc.warehouseId, demand.materialId(), keyword, candidates -> {
            // 每段批量核对加工链，原计划仍需通过颜色、规格和单位匹配。
            var match = eligible(k, doc, candidates);
            var unit = demand.unit() == null ? lots.cooperationUnit(demand.materialId()) : null;
            return candidates.stream().filter(lot -> match.test(demand, lot))
                    .filter(lot -> demand.unit() != null || Objects.equals(lot.unit, unit))
                    .map(lot -> {
                        // 通知仅允许选择有可用量的批次。满额后不再查询本段余下记录的预留。
                        var amount = usable(supply.availableForStock(lot, null));
                        if (amount.signum() <= 0) return null;
                        return Map.<String, Object>of("value", lot.id.toString(), "label", lot.batch,
                                "remaining", amount.stripTrailingZeros().toPlainString());
                    }).filter(Objects::nonNull);
        });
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
        return distribute(lines, candidates(needs, pool, match), remaining,
                Comparator.<SupplyRecord,BigDecimal>comparing(lot -> remaining.get(lot.id))
                        .reversed().thenComparing(lot -> lot.id), lot -> 0);
    }

    /** 锁定后按物料、颜色、规格和单位筛选 -> 固定每行可选范围，重排时不重复查询采购行。 */
    static Map<Long, List<SupplyRecord>> candidates(Map<Long, Demand> needs, Map<Long, SupplyRecord> pool,
                                                   BiPredicate<Demand, SupplyRecord> match) {
        // 明细键独立，同一物料的不同需求仍可能指定不同维度。
        var choices = new HashMap<Long, List<SupplyRecord>>();
        needs.forEach((id, demand) -> choices.put(id,
                pool.values().stream().filter(lot -> match.test(demand, lot)).toList()));
        return choices;
    }

    /** 按可选批次数排序 -> 各仓组内优先直配，再调换已分配的相符批次 -> 仅将真实缺口转入下一组。 */
    static List<Allocation> distribute(List<NoticeLine> lines, Map<Long, List<SupplyRecord>> choices,
                                      Map<Long, BigDecimal> remaining, Comparator<SupplyRecord> priority,
                                      ToIntFunction<SupplyRecord> tier) {
        // 普通配库只有一组。智能调拨先穷尽本仓可行组合，再依次使用余料仓和其他仓。
        var sorted = lines.stream().sorted(Comparator.comparingInt(row -> choices.get(row.id).size())).toList();
        var tiers = choices.values().stream().flatMap(List::stream).mapToInt(tier).distinct().sorted().toArray();
        // 每批按通知行记录拟分数量，只有最终全部满足才允许写入预占或生成调拨。
        var shares = new HashMap<Long, Map<Long, BigDecimal>>();
        var pending = new HashMap<Long, BigDecimal>();
        lines.forEach(row -> pending.put(row.id, row.quantity));
        var eligible = new LinkedHashMap<Long, List<Long>>();
        for (int level : tiers) {
            // 上一组已有分配的行也可换批，首次参与的行在直配时再按实时余额排序。
            for (var row : sorted) {
                if (pending.get(row.id).compareTo(row.quantity) == 0) continue;
                eligible.put(row.id, choices.get(row.id).stream().filter(lot -> tier.applyAsInt(lot) <= level)
                        .sorted(priority).map(SupplyRecord::getId).toList());
            }
            for (var row : sorted) {
                // 先直接消耗当前候选，普通配库每行按最新可用量降序。
                var left = pending.get(row.id);
                if (left.signum() == 0) continue;
                var ordered = choices.get(row.id).stream().filter(lot -> tier.applyAsInt(lot) <= level)
                        .sorted(priority).map(SupplyRecord::getId).toList();
                eligible.put(row.id, ordered);
                for (var id : ordered) {
                    var take = left.min(usable(remaining.get(id)));
                    if (take.signum() <= 0) continue;
                    shares.computeIfAbsent(id, key -> new LinkedHashMap<>()).merge(row.id, take, BigDecimal::add);
                    remaining.put(id, remaining.get(id).subtract(take));
                    left = left.subtract(take);
                    if (left.signum() == 0) break;
                }
                // 规格限定行与颜色限定行可能争用同一批次，直配不足不能直接判定缺料。
                while (left.signum() > 0) {
                    var moved = exchange(row.id, left, eligible, shares, remaining);
                    if (moved.signum() == 0) break;
                    left = left.subtract(moved);
                }
                pending.put(row.id, left);
            }
            if (pending.values().stream().allMatch(value -> value.signum() == 0)) break;
        }
        check(pending.values().stream().allMatch(value -> value.signum() == 0),
                "自动配库未找到足量匹配组合，请核对批次可用量或手工选批");
        // 多次重排后每行每批仍只输出一项，零数量不落库。
        var results = new ArrayList<Allocation>();
        eligible.forEach((line, lots) -> lots.forEach(lot -> {
            var amount = shares.getOrDefault(lot, Map.of()).get(line);
            if (amount != null && amount.signum() > 0) results.add(new Allocation(line, lot, amount));
        }));
        return results;
    }

    /** 从缺料行沿相符批次查找可换批的行 -> 找到空余额后按整条路径最小值换批，其他行总量不变。 */
    private static BigDecimal exchange(Long start, BigDecimal left, Map<Long, List<Long>> eligible,
                                       Map<Long, Map<Long, BigDecimal>> shares, Map<Long, BigDecimal> remaining) {
        // 两张反向索引各访问一次，避免循环换批或递归回溯。
        var queue = new ArrayDeque<Long>();
        queue.add(start);
        var neededBy = new HashMap<Long, Long>();
        var giveUp = new HashMap<Long, Long>();
        while (!queue.isEmpty()) {
            // 匹配范围由锁定后确定，不能换到无权、不同物料或未开放的仓组。
            var line = queue.remove();
            for (var lot : eligible.get(line)) {
                if (neededBy.putIfAbsent(lot, line) != null) continue;
                var take = left.min(usable(remaining.get(lot)));
                if (take.signum() <= 0) {
                    // 该批无剩余，尝试让已分配给它的其他行使用各自可用的替代批次。
                    shares.getOrDefault(lot, Map.of()).forEach((owner, amount) -> {
                        if (!start.equals(owner) && amount.signum() > 0 && giveUp.putIfAbsent(owner, lot) == null) {
                            queue.add(owner);
                        }
                    });
                    continue;
                }
                // 只能换出路径中每行实际占有的数量，末端可用量也必须向下取八位。
                for (var id = line; !start.equals(id); id = neededBy.get(giveUp.get(id))) {
                    take = take.min(shares.get(giveUp.get(id)).get(id));
                }
                remaining.put(lot, remaining.get(lot).subtract(take));
                // 中间批次一进一出，不增减其可用量。
                for (var id = lot; id != null; id = giveUp.get(neededBy.get(id))) {
                    var owner = neededBy.get(id);
                    shares.computeIfAbsent(id, key -> new LinkedHashMap<>()).merge(owner, take, BigDecimal::add);
                    if (!start.equals(owner)) shares.get(giveUp.get(owner)).merge(owner, take, BigDecimal::subtract);
                }
                return take;
            }
        }
        return BigDecimal.ZERO;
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
        if (manual == null && "stock".equals(doc.sourceType)) {
            // 库存领用必须锁原批次，不能按同名同规格改配另一个批次。
            doc.lines.forEach(line -> candidates.add(line.stockLotId));
        } else if (manual==null) {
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
            if (!"plan".equals(doc.sourceType) && !NoticeKind.Source.independent(doc.sourceType) && (lot.unit==null || !lot.unit.equals(lots.cooperationUnit(lot.materialId)))) {
                check(manual==null,"加工领料的库存单位与物料采购单位不符");
                continue;
            }
            if (needs.values().stream().noneMatch(demand -> compatible(demand,lot))) continue;
            pool.put(id,lot);
            free.put(id,supply.availableForStock(lot,null));
        }
        // 手选和自动分摊共用真实批次来源，避免先占到无法转出的专供或循环批次。
        var match = eligible(k, doc, pool.values());
        var selected = manual!=null ? manual : distribute(doc.lines,needs,pool,new HashMap<>(free),match);
        verify(doc.lines,needs,selected,pool,free,match);
        for (var row : selected) {
            var claim = new NoticeAllocation();
            claim.id=ids.nextLongId();
            claim.documentId=doc.id;
            claim.lineId=row.lineId();
            claim.lotId=row.lotId();
            claim.quantity=row.quantity();
            // 同一通知的配库行都是新增。现场标签不得借配库动作绕开逐列新增授权。
            var bean = new org.springframework.beans.BeanWrapperImpl(claim);
            for (var key : NoticeService.TAGS) {
                // 只接收显式提交且已获授权的现场标记，扫码必须与锁定批次一致。
                String value = switch (key) {
                    case "dyeLot" -> row.dyeLot();
                    case "caseCode" -> row.caseCode();
                    case "groupCode" -> row.groupCode();
                    case "rollCode" -> row.rollCode();
                    case "frameCode" -> row.frameCode();
                    case "scanCode" -> row.scanCode();
                    default -> null;
                };
                if (value == null) continue;
                require(fields.canView(k.resource, key) && fields.canEdit(k.resource + "Create", key));
                check(!value.isBlank() && value.strip().length() <= 64, "请核对现场标识");
                if ("scanCode".equals(key)) check(value.strip().equals(pool.get(row.lotId()).batch), "所扫批号与配库批次不一致");
                bean.setPropertyValue(key, value.strip());
            }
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

    /** 复核目标路由 -> 按全部门实际占用复核库存 -> 转单并登记追溯，任一失败回滚整单。 */
    void transfer(NoticeKind k, NoticeDocument doc, Source source) {
        access(k);
        // 整单目标一致，开放应用的通知转单授权不能替代对应领料入口的新增路由。
        boolean direct = NoticeKind.Source.independent(doc.sourceType);
        var kind = direct || NoticeKind.Source.plan.name().equals(doc.sourceType) ? null
                : CooperationKind.valueOf(k.name() + (NoticeKind.Source.process.name().equals(doc.sourceType) ? "pick" : "issue"));
        RequestUtil.requireOpenRoute(direct ? "POST /openapi/stock/otherout"
                : kind == null ? "POST /openapi/supply/" + SupplyKind.Issue.name() : "POST /openapi/cooperation/" + kind.name());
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
            // 强制复核和普通转单都用持锁后的真实批号复核现场扫码记录，防止配库后换批错发。
            if (row.scanCode != null) {
                require(fields.canView(k.resource, "scanCode"));
                check(row.scanCode.equals(lot.batch), "所扫批号与当前库存不符，请撤回强制申请或重新配库");
            }
            pool.put(row.lotId,lot);
            free.put(row.lotId,supply.availableForStock(lot,null));
        }
        // 锁内复查本仓普通物料归属及指定批次，避免把库存来源转为另一张单的物料。
        BiPredicate<Demand, SupplyRecord> match = direct ? independent.eligible(k, doc, pool.values()) : this::compatible;
        verify(doc.lines,needs,rows.stream().map(row -> new Allocation(row.lineId,row.lotId,row.quantity)).toList(),pool,free,match);
        for (var row : rows) {
            var line = lines.get(row.lineId);
            if (direct) {
                row.targetKind = "otherout";
                row.targetId = independent.transfer(doc, row);
            } else if (kind == null) {
                row.targetKind=SupplyKind.Issue.name();
                var patch = new LinkedHashMap<>(Map.of("bizDate",doc.date.toString(),"sourceId",row.lotId.toString(),
                        "quantity",row.quantity.stripTrailingZeros().toPlainString(),"demand",NoticeService.demandKey(doc,line)));
                // 通知已交出占量，逐批次创建的领料在当前事务内接管同一制单行。
                if (doc.mpsId != null) patch.put("mpsId", doc.mpsId.toString());
                row.targetId = Long.valueOf(supply.execute(SupplyKind.Issue,"add",new SupplyService.Command(null,null,patch,null)));
            } else {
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

    /** 读取对应领料单详情 -> 复核过账状态，限制未实际发出的批次转盘点。 */
    boolean posted(NoticeAllocation row) {
        if (row.targetId == null) return false;
        // 读取目标必须同时满足应用路径、账号、字段和目标记录范围。
        if ("otherout".equals(row.targetKind)) return "POSTED".equals(independent.target(row.targetId).get("status"));
        boolean production = "Issue".equals(row.targetKind);
        RequestUtil.requireOpenRoute("GET /openapi/" + (production ? "supply/" : "cooperation/") + row.targetKind + "/{id}");
        var target = production ? supply.detail(SupplyKind.Issue,row.targetId)
                : cooperation.detail(CooperationKind.valueOf(row.targetKind),row.targetId);
        return "POSTED".equals(target.get("status"));
    }

    /** 目标业务单号仅从该业务的受限详情获取。 */
    String target(NoticeAllocation row) {
        if (row.targetId==null) return null;
        if ("otherout".equals(row.targetKind)) return (String) independent.target(row.targetId).get("number");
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
