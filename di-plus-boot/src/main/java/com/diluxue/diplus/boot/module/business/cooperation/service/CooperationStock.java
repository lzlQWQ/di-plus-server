package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import java.util.Collection;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.stock.service.StockPeriodGuard;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 外协、物料加工和供货共用的库存批次及过账流水。单据版本、来源行和仓库在主流程中锁定。
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CooperationStock {
    /** 只有已过账的加工批次可以在库存台账和领用选项中出现。 */
    private static final String POSTED = "POSTED";
    /** 冲销保留批次和不可变流水，重过账会使用新批次。 */
    private static final String REVERSED = "REVERSED";
    /** 供货库存规格最大可存字符数。 */
    private static final int SPEC_LIMIT = 200;

    private final CooperationDocumentDao documents;
    private final StockLotDao stockLotDao;
    private final SupplyService supply;
    private final SupplyDao dao;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final StockPeriodGuard months;

    /** 检查本单主从字段 -> 按仓库和物料筛选库存 -> 只返回有权读取的标签和可用量。 */
    public List<Map<String,Object>> options(CooperationKind k, String keyword, Long warehouseId, Long materialId) {
        // 无明确加工用料的旧调用只可选择普通批次。
        return options(k, keyword, warehouseId, materialId, null, null);
    }

    /** 取授权批次 -> 一次核对全部采购行 -> 只放行普通库存或属于当前用料的专用批次。 */
    public List<Map<String,Object>> options(CooperationKind k, String keyword, Long warehouseId, Long materialId,
                                            Long rawId, Long processingId) {
        // 非领料入口和被隐藏的关联字段都不能反查库存批次。
        if (!k.pick() || !visible(k) || warehouseId == null || materialId == null) return List.of();
        // 可用量须同时具备库存和外协单据的查看授权。
        boolean quantities = fields.canView(k.resource,"quantity") && fields.canView(k.resource,"available")
                && fields.canView(SupplyKind.Inbound.resource,"available");
        // 保留已耗尽的历史批次，便于编辑已经占满库存的领料草稿。
        return supply.cooperationLots(archive(k), warehouseId, materialId, keyword, lots -> {
            // 每段一次追溯真实采购行和加工链。被排除的专供或循环批次不占候选名额。
            var allowed = eligible(k, lots, processingId, false);
            return lots.stream().filter(lot -> allowed.test(rawId, lot)).map(lot -> {
                // 标签独立于可用数，不能因扣量影响原草稿的历史批次回显。
                Map<String, Object> option = new LinkedHashMap<>();
                option.put("value", lot.id.toString());
                option.put("label", title(k, lot));
                if (quantities) {
                    option.put("available", supply.cooperationAvailable(lot, null).stripTrailingZeros().toPlainString());
                }
                return option;
            });
        });
    }

    /**
     * 批次追溯 -> 排除加工单循环领料 -> 核对原采购归属。通知配库和领料入口共用，不能暴露上游单据。
     * @param kind 目标领料类别
     * @param lots 已核验仓库、物料和批次的候选，实际保存时已持批次锁
     * @param processingId 已授权加工单，仅用于物料加工，外协加工传空
     * @param lock 保存领料时已持当前加工单锁，继续锁定上游加工单以防并发成环
     * @return 对原料行和候选批次的匹配条件；异常时由调用事务回滚
     */
    public BiPredicate<Long, SupplyRecord> eligible(CooperationKind kind, Collection<SupplyRecord> lots,
                                                    Long processingId, boolean lock) {
        // 调拨、拆卷、装框不复制采购键，沿实际出库行追溯，不能用物料名称推断。
        var derived = lots.stream().filter(lot -> SupplyRecord.STOCK_LOT.equals(lot.kind))
                .map(SupplyRecord::getId).toList();
        // 只给派生批构建临时投影，不能给库存对象补写采购键并影响可用量。
        var roots = derived.isEmpty() ? Map.<Long, SupplyRecord>of() : stockLotDao.processingPurchases(derived).stream()
                .collect(Collectors.toMap(SupplyRecord::getId, lot -> lot));
        // 合并直接采购与派生批次的真实采购行，按批次判定是否专供。
        var purchases = Stream.concat(lots.stream(), roots.values().stream()).map(SupplyRecord::getPurchaseId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        // 聚合只用于判断，不对外显示限制来源和数量。
        var owners = purchases.isEmpty() ? Map.<Long, Long>of() : documents.boundPurchases(purchases).stream()
                .collect(Collectors.toMap(OrderLineEntity::getId, OrderLineEntity::getProcessingLineId));
        // 只有内部批次可能沿加工入库链回到当前加工单。
        var internal = lots.stream().filter(lot -> SupplyRecord.internalLot(lot.kind)).map(SupplyRecord::getId).toList();
        // 候选阶段仅排除冲突批次，提交阶段须在锁内复查。
        var blocked = processingId == null || internal.isEmpty() ? Set.<Long>of() : circular(internal, processingId, lock);
        return (raw, lot) -> !blocked.contains(lot.id) && belongs(kind, roots.getOrDefault(lot.id, lot), raw, owners);
    }

    /**
     * 沿多层领料查询上游 -> 预览直接筛掉回流批次，提交按主键顺序锁单后重读 -> 直到上游集合稳定。
     * @param lots 已获授权的内部批次
     * @param processingId 当前加工单
     * @param lock 仅实际保存领料时在现有事务内加锁
     * @return 会形成直接或间接循环的批次，存在并发状态冲突时终止写入
     */
    private Set<Long> circular(List<Long> lots, Long processingId, boolean lock) {
        // 其他领料保存也先锁所属加工单。读已提交事务等待锁时，上游可能刚增加一层领料。
        var locked = new HashSet<Long>();
        while (true) {
            // 只读取加工单与已选批次键。跨部门链路用于完整性校验，不能据此增加明细可见范围。
            var paths = documents.processingAncestors(lots);
            // 任何一条路径回指本单都不可领用。
            var blocked = paths.stream().filter(row -> processingId.equals(row.documentId))
                    .map(CooperationLine::getStockId).collect(Collectors.toSet());
            if (!lock || !blocked.isEmpty()) return blocked;
            // 排序并去重，共享原料的多个分支只锁一次。没有新增上游即完成锁后复核。
            var next = paths.stream().map(CooperationLine::getDocumentId).filter(locked::add).sorted().toList();
            if (next.isEmpty()) return blocked;
            // 上游已删除或并发成环时禁止在不确定的来源上继续扣量。
            for (var id : next) check(documents.lock(id) != null, "加工来源已变化，请重新选择批次");
        }
    }

    /** 无加工绑定时保留原授权 -> 已绑定则限对应加工面辅料原料行，外协成衣不能借用。 */
    static boolean belongs(CooperationKind kind, SupplyRecord lot, Long rawId, Map<Long, Long> owners) {
        if (lot.purchaseId == null || !owners.containsKey(lot.purchaseId)) return true;
        return (kind == CooperationKind.fabricissue || kind == CooperationKind.accessoryissue)
                && Objects.equals(owners.get(lot.purchaseId), rawId);
    }

    /** 检查本单权限 -> 回查库存和仓库权限 -> 无授权或跨品类时裁剪关联。 */
    public String label(CooperationKind k, Long id) {
        // 调用方须先取得有权访问的外协明细，仅用其中已存批次回显。
        if (id == null || !visible(k)) return null;
        // 候选和回显复用同一来源检查，回显无需操作仓库权限。
        var lot = dao.selectById(id);
        // 退料、核销只回显批号，不附加其他受限字段。
        if (k.outside()) return supply.canUseLot(lot,null,false) ? lot.batch : null;
        return supply.canUseLot(lot,archive(k),false) ? title(k,lot) : null;
    }

    /** 限定四种领料入口 -> 逐项检查批次关联涉及的主从列。 */
    boolean visible(CooperationKind k) {
        // 仓库和物料均影响选项，缺少授权时不能由标签逆推。
        return (k.pick() || k.outside()) && supply.canReadLots() && fields.canView(k.resource,"lines") && fields.canView(k.resource,"stockId")
                && fields.canView(k.resource,"warehouseId") && fields.canView(k.resource,"materialId");
    }

    /** 用服务端路径枚举区分面辅料 -> 选择对应的来源授权目录。 */
    private MaterialArchive archive(CooperationKind k) {
        // 不接受请求体中传入的品类。
        return "fabric".equals(k.materialType()) ? MaterialArchive.FABRIC : MaterialArchive.ACCESSORY;
    }

    /** 批次号固定在首段 -> 单位、规格和色号按授权追加 -> 空值不占段。 */
    private String title(CooperationKind k, SupplyRecord lot) {
        // 库存维度须再次检查原档字段权，不能通过字符串旁路查看。
        String item = archive(k).resource;
        // 这里不包含任何来源单号、供应商或价格。
        String stock = SupplyKind.Inbound.resource;
        // 规格还须具备当前外协行的字段权。
        return Stream.of(lot.batch,
                fields.canView(stock,"unit") && fields.canView(item,"purchaseUnitId") ? lot.unit : null,
                fields.canView(stock,"spec") && fields.canView(item,"specifications") && fields.canView(k.resource,"spec") ? lot.spec : null,
                fields.canView(stock,"color") && fields.canView(item,"colors") ? lot.color : null)
                .filter(v -> v != null && !v.isBlank()).collect(Collectors.joining(" · "));
    }

    /**
     * 按单据类型分流 -> 领料按批次合并占量，作废删除由单据状态释放 -> 加工入库维护批次 ->
     * 成品入库和退货按原行记账。只有过账和冲销产生流水，主单版本更新失败时全部回滚。
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void verify(CooperationKind k, CooperationDocument doc, List<CooperationLine> lines, String action) {
        // 作废、删除只释放原预留，不要求材料仍能新开单。
        if (!k.posting || k == CooperationKind.settle || "void".equals(action) || "delete".equals(action)
                || "unapprove".equals(action)) return;
        // 已过账冲销后变成待过账，领料由实扣切换为预占。
        boolean reverse = "reverse".equals(action);
        // 其他操作只核验预占，不产生实存流水。
        boolean movement = reverse || "post".equals(action);
        // 在外实耗与损耗不再扣仓库实存。面辅料加工入库、领退料及其冲销按物料期间校验。
        if (movement && (k.pick() || k == CooperationKind.refund
                || k == CooperationKind.fabricin || k == CooperationKind.accessoryin)) {
            months.requireMaterialOpen(doc.warehouseId, null, doc.date);
        }
        if (k.pick() || k.outside()) {
            // 同批合并后再校验，避免多条明细各自校验通过导致超额。
            picks(k,doc,lines,action);
            return;
        }
        if (k == CooperationKind.fabricin || k == CooperationKind.accessoryin) {
            // 入库行按物料采购单位建批，首次过账与重过账分别发号。
            for (var line : lines) {
                // 规格超出库存字段长度时在开单阶段即提示，禁止截断后混批。
                check(line.spec == null || line.spec.codePointCount(0,line.spec.length()) <= SPEC_LIMIT,
                        "加工入库规格不能超过 200 个字符");
                if (!movement) continue;
                // 冲销仍用原批次并检查下游，不能从前端指定冲销批次。
                var lot = reverse ? reverseLot(doc,line) : receive(doc,line);
                // 单据每行分别记账，保留批次维度。
                record(doc,line,lot.id,action,reverse ? line.quantity.negate() : line.quantity);
            }
            return;
        }
        // 成品没有供货批次，直接以入库行作账本键；来源锁和退货、结算共享额度由外协主流程核验。
        if (movement) {
            // 同一仓库的成品入库、退货和冲销必须与月结串行，不影响先前分流的面辅料。
            months.requireOpen(doc.warehouseId, null, doc.date);
            // 退货按对应入库行反向记账，冲销时恢复数量。
            boolean returned = k == CooperationKind.buyreturn || k == CooperationKind.processreturn;
            for (var line : lines) {
                // 逐行在同一事务中累计，即使多次退同一行也不能出现负数。
                Long lot = returned ? line.sourceLineId : line.id;
                if (!returned && reverse) {
                    // 入库单头已锁定。未过账的调拨、销售、盘点等即使尚未影响余额，也不允许冲掉来源。
                    check(!dao.stockUsed(lot) && dao.balance(lot).compareTo(line.quantity) == 0,
                            "成品批次已被引用或库存已发生变化，不能冲销");
                }
                // 退货过账和入库冲销扣减实存。
                record(doc,line,lot,action,returned != reverse ? line.quantity.negate() : line.quantity);
            }
        }
    }

    /** 按批次排序加锁 -> 核验库料、单位与规格 -> 合并整单数量 -> 过账或冲销时按行分记。 */
    private void picks(CooperationKind k, CooperationDocument doc, List<CooperationLine> lines, String action) {
        // 冲销不能跳过批次授权，但不受原材料采购单位后续改名影响。
        boolean reverse = "reverse".equals(action);
        // 必选列无权时不允许通过状态操作套用他人的批次。
        check(visible(k) && lines.stream().allMatch(line -> line.stockId != null),"请选择有权使用的库存批次");
        // 多批次并发按相同顺序加锁，避免 A、B 两单逆序交叉领取。
        var batches = lines.stream().collect(Collectors.groupingBy(line -> line.stockId, TreeMap::new, Collectors.toList()));
        // 锁后再批量核验所有正向领料。冲销按原流水退回，不能因后续绑定变化而丢失退出路径。
        var lockedLots = new TreeMap<Long, SupplyRecord>();
        for (var entry : batches.entrySet()) {
            // 与供货领料、采购退货、库存抵扣及批次冲销共用同一行锁。
            check(dao.lock(entry.getKey()) != null,"批次不可用");
            // 锁后按当前记录重查，不能接受已冲销或跨仓、跨档案的批次。
            var lot = dao.selectById(entry.getKey());
            check(supply.canUseLot(lot,k.outside() ? null : archive(k),true) && Objects.equals(lot.warehouseId,doc.warehouseId),
                    "请重新选择有权操作的本仓批次");
            // 仅已通过授权的批次进入之后的来源核对。
            if (k.pick() && !reverse) lockedLots.put(lot.id, lot);
            // 领料未提供换算参数，禁止按其他计量单位直接扣数。
            if (!reverse && k.pick()) check(lot.unit != null && lot.unit.equals(dao.cooperationUnit(lot.materialId)),
                    "本批次与当前物料的采购单位不一致，请核对计量单位");
            // 逐行确认实际物料与选定批次相符，并防止同一批次多行重复占量。
            BigDecimal required = BigDecimal.ZERO;
            for (var line : entry.getValue()) {
                // 未指定规格时允许选用本物料任一批次。
                check(Objects.equals(line.materialId,lot.materialId) && (line.spec == null || line.spec.isBlank()
                        || line.spec.equals(lot.spec)),"本批次的物料或规格与领料行不一致");
                // 按整单重算，不针对每一行单独申请同一余额。
                required = required.add(line.quantity);
            }
            // 过账前整单仍占预留，自身旧行从计算中排除，其他全部保留。
            // 退料冲销等同出库，须复核已扣除其他业务预占的剩余量。
            if (k.pick() && !reverse || k == CooperationKind.refund && reverse) check(supply.cooperationAvailable(lot,doc.id).compareTo(required) >= 0,
                    "批次可用量不足，已扣除其他领料、退货、预留及草稿");
        }
        if (!lockedLots.isEmpty()) {
            // 每个批次下的每条原料行均须属于该采购，不能只校验批次第一行。
            var processing = k == CooperationKind.fabricissue || k == CooperationKind.accessoryissue;
            // 原加工单已由来源分配服务加锁；外协成衣不产生面辅料入库批次。
            var allowed = eligible(k, lockedLots.values(), processing ? doc.sourceId : null, true);
            // 全单核对通过之后才能记库存流水，失败不能泄露其他部门的订单或工厂。
            check(lines.stream().allMatch(row -> allowed.test(row.sourceLineId, lockedLots.get(row.stockId))),
                    "批次属于其他加工用料，或领用后会形成循环加工，请重新选择批次");
        }
        // 实耗和损耗只记在外流水，不能再次扣减实存。
        if (k != CooperationKind.consume && (reverse || "post".equals(action))) {
            // 原领料正向为扣减，退料正向为增加，冲销方向相反。
            boolean increase = (k == CooperationKind.refund) != reverse;
            // 全部批次核验通过后再计入不可变流水。
            for (var line : lines) record(doc,line,line.stockId,action,increase ? line.quantity : line.quantity.negate());
        }
    }

    /** 读取采购单位 -> 预取行键作为库存批次 -> 以内部类型写入可领用的批次。 */
    private SupplyRecord receive(CooperationDocument doc, CooperationLine line) {
        // 主流程持有入库行对应单据的状态与版本锁，不允许同一行同时存在两个有效批次。
        check(dao.lockProcessedLot(line.id) == null,"该加工入库行已存在有效批次");
        // 加工入库与采购入库共用仓储入库号池，批次不含原加工单号。
        var lot = new SupplyRecord();
        // 预取主键同时作为批次流水的关联键。
        lot.id = ids.nextLongId();
        lot.lotId = lot.id;
        lot.kind = SupplyRecord.PROCESSED_LOT;
        lot.status = POSTED;
        lot.version = 1;
        lot.deleted = false;
        // 采用授权过的原入库单仓库和物料，库存不复制价格或跟单信息。
        lot.sourceId = line.id;
        lot.departmentId = doc.departmentId;
        lot.bizDate = doc.date;
        lot.warehouseId = doc.warehouseId;
        lot.binId = line.binId;
        lot.materialId = line.materialId;
        lot.spec = line.spec;
        lot.quantity = line.quantity;
        // 用当前库存单位建账，档案单位缺失时不产生不可使用的批次。
        lot.unit = dao.cooperationUnit(line.materialId);
        check(lot.unit != null && !lot.unit.isBlank(),"加工入库物料缺少有效的采购单位");
        // 加工批次在选项和库存页具有稳定且可搜索的标识。
        lot.number = numbers.generateOrderNo(BizOrderTypeEnum.SUPPLY_INBOUND);
        lot.batch = "加工-" + lot.number;
        check(dao.insert(lot) == 1,"加工入库批次创建失败");
        return lot;
    }

    /** 锁定原有效批次 -> 排除所有在用单和实存变化 -> 按批次版本及状态冲销。 */
    private SupplyRecord reverseLot(CooperationDocument doc, CooperationLine line) {
        // 只接受本行在原仓创建的有效库存批次。
        var lot = dao.lockProcessedLot(line.id);
        check(lot != null && Objects.equals(lot.warehouseId,doc.warehouseId)
                && Objects.equals(lot.binId,line.binId) && Objects.equals(lot.materialId,line.materialId),"本仓未找到可冲销的加工批次");
        // 即使实存尚未变动，草稿和已审领料仍占用库存。
        check(!dao.cooperationUsed(lot.id) && !dao.usedRecord(lot.id) && !dao.stockUsed(lot.id)
                && dao.balance(lot.id).compareTo(line.quantity) == 0,"加工批次已被占用或发生领用，不能冲销");
        // 主流程已核验原仓操作权限，写入条件再限制来源、仓库、有效状态与原始版本。
        lot.status = REVERSED;
        check(dao.update(lot,Wrappers.lambdaUpdate(SupplyRecord.class)
                .eq(SupplyRecord::getId,lot.id).eq(SupplyRecord::getSourceId,line.id)
                .eq(SupplyRecord::getWarehouseId,doc.warehouseId).eq(SupplyRecord::getKind,SupplyRecord.PROCESSED_LOT)
                .eq(SupplyRecord::getStatus,POSTED)) == 1,"批次状态已变化，请刷新");
        return lot;
    }

    /** 校验扣减余额 -> 按明细与主单新版本写唯一事件 -> 与原单事务一同提交。 */
    private void record(CooperationDocument doc, CooperationLine line, Long lot, String action, BigDecimal delta) {
        // 负数只能来自领用、退货或冲销入库，最后一次防止出现负库存。
        check(lot != null && (delta.signum() >= 0 || dao.balance(lot).add(delta).signum() >= 0),"过账后库存不足");
        // 复用库存事件字段，按外协明细主键及操作后单头版本保证一次过账只记一次。
        var entry = new SupplyRecord();
        entry.id = line.id;
        entry.lotId = lot;
        entry.version = Math.addExact(doc.version,1);
        // 流水由单据的受控状态变更产生，主流程版本失败时同一事务自动回滚。
        check(dao.event(ids.nextLongId(),entry,"coop-" + action,delta,RequestUtil.getRequestUserId(),DateUtil.now()) == 1,
                "外协库存流水写入失败");
        log.info("外协库存 - 登记流水, lineId: {}",line.id);
    }

    /** 校验失败时仅记录通用提示 -> 抛业务异常回滚整个单据。 */
    private static void check(boolean valid, String message) {
        if (valid) return;
        // 错误信息不包含其他部门单据号、数量、价格等受控业务字段。
        log.error("外协库存 - 校验失败, reason: {}",message);
        throw new BusinessException(UserErrorCode.PARAM_ERROR,message);
    }
}
