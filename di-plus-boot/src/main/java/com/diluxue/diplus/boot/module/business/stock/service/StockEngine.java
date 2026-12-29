package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 单据内集中核验批次、预占和有效上下限，沿用供货及外协的同一本不可变流水。
 * @author DiPlus
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockEngine {
    /** 工具与易耗品镜像只供库存引擎锁定，不加入供货领料和通知可用的内部批次。 */
    private static final String DEDICATED_LOT = "DedicatedLot";
    /** 已过账状态。 */
    private static final String POSTED = "POSTED";
    /** 冲销不删批次，重过账仍沿用同一行的原批次。 */
    private static final String REVERSED = "REVERSED";
    /** 这三类操作只释放占用或保留草稿，不重查已停用的业务来源。 */
    private static final Set<String> RELEASE = Set.of("delete", "void", "unapprove");

    private final StockLots lots;
    private final StockDocumentDao documents;
    private final StockLineDao lines;
    private final SupplyDao supply;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final StockPeriodGuard months;

    /**
     * 主流程先校验版本、状态、仓库和来源权限 -> 按批次顺序锁定并整单核量 -> 仅过账和冲销写实存。
     * 预占来自有效单据行，不另存余额。主流程持有单头锁，任一步失败时与单头状态一起回滚。
     * @param kind 服务端确定的单据类型
     * @param doc 已分配编号、仍持有操作前版本的单头
     * @param rows 经过字段权限合并、分配好行主键的明细
     * @param action 保存或已校验的状态操作
     * @throws BusinessException 期间漂移、可用量不足、批次被占用或并发修改
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void verify(StockKind kind, StockDocument doc, List<StockLine> rows, String action) {
        // 配货本身不记实存，历史必须沿已发销售行追溯。只有修改、删除会改变已存来源身份。
        var shipped = kind == StockKind.allocate && ("save".equals(action) || "delete".equals(action))
                ? Set.copyOf(lines.shippedLines(doc.id)) : Set.<Long>of();
        if ("delete".equals(action)) {
            check(shipped.isEmpty() && !lines.hasHistory(doc.id), "已有库存流水，请保留单据并作废");
        }
        if (RELEASE.contains(action)) return;
        check(!rows.isEmpty() && doc.warehouseId != null, "请选择仓库并添加库存明细");
        if (kind.warehouseTransfer()) {
            // 工具和易耗品只允许跨仓调拨，不能套用原物料同仓重分类。
            check(kind == StockKind.transfer || !doc.warehouseId.equals(doc.targetWarehouseId), "调出与调入仓库不能相同");
            check(doc.targetWarehouseId != null && (doc.targetWarehouseId.equals(doc.warehouseId)
                    ? doc.noticeAllotId == null : doc.reservationHoldId == null), "调拨仓库与来源不匹配");
        }
        // 单据为草稿时预占，已审未过账继续预占。反向操作以原过账数据为准。
        boolean reverse = "reverse".equals(action);
        // 当前单头已锁定，所有新增下游也必须持有这把锁。撤回销售或配货前不能留有有效下游。
        if (reverse && (kind == StockKind.allocate || kind == StockKind.sale)) {
            check(lines.sourceUsed(rows.stream().map(StockLine::getId).toList(), null).isEmpty(),
                    "下游销售出库或客户退货仍在使用，请先冲销并作废下游单据");
        }
        if (kind == StockKind.safety) {
            safety(doc, rows, "approve".equals(action));
            return;
        }
        // 卷号防重覆盖同单和历史卷，跨事务的最终保护由数据库唯一索引完成。
        Set<String> barcodes = new HashSet<>();
        for (StockLine row : rows) {
            quantity(kind, row);
            if (kind == StockKind.roll || kind == StockKind.frame || kind == StockKind.otherin && row.barcode != null) {
                // 期初建账共用卷匹条码唯一键，成品另走成品条码。
                check(kind != StockKind.otherin || row.materialId != null, "期初条码仅支持物料");
                check(row.barcode != null && !row.barcode.isBlank(), "请逐行填写唯一条码");
                row.barcode = row.barcode.strip();
                check(barcodes.add(row.barcode) && !lines.hasBarcode(row.id, row.barcode),
                        "条码已使用，请核对后重新登记");
                // 期初明确填写批号时保留，拆卷和辅料唯一码仍用条码建批。
                if (kind != StockKind.otherin || row.batch == null || row.batch.isBlank()) row.batch = row.barcode;
            } else if ((kind.warehouseTransfer() && !doc.warehouseId.equals(doc.targetWarehouseId) || kind.receipt())
                    && (row.batch == null || row.batch.isBlank())) {
                // 自动批号独立于业务单号，仓库查询权不代表可以读取来源单号。
                row.batch = "PC-" + row.id;
            }
            if (kind.receipt() && !reverse) unit(row, "save".equals(action));
            if (kind.lot()) check(row.lotId != null, "请选择库存批次");
        }
        if (kind == StockKind.allocate && ("close".equals(action) || "reopen".equals(action))) {
            // 流转不改实存，按原配货行而非同款、同批合并后的数量核算已发。
            reserveRemainder(doc, rows, "reopen".equals(action));
            return;
        }
        var sources = kind.lot() ? verifySources(kind, doc, rows, reverse) : Map.<Long, StockLots.Lot>of();
        if (kind == StockKind.transfer && doc.reservationHoldId != null) {
            // 抵扣单承接的是订单归属，同仓同批只变更预留，不派生虚假的新批次和出入实存流水。
            if (reverse || "post".equals(action)) months.requireMaterialOpen(doc.warehouseId, null, doc.date);
            return;
        }
        // 已冲销批次仍有历史流水，不能通过反审核、换行或换仓改写归属。
        boolean receipt = kind.receipt() || kind.warehouseTransfer() || kind == StockKind.roll || kind == StockKind.frame;
        if ("save".equals(action) && (!shipped.isEmpty() || lines.hasHistory(doc.id))) {
            // 已出库过的配货行与有实际流水的单据共用相同历史保护。
            protectHistory(doc, rows, shipped);
        }
        if (!reverse && !"post".equals(action)) return;
        // 对实际批次分别复核两侧仓库，混合单必须同时满足成品和物料期间。
        if (rows.stream().anyMatch(row -> row.styleId != null)) {
            months.requireOpen(doc.warehouseId, doc.targetWarehouseId, doc.date);
        }
        if (rows.stream().anyMatch(row -> row.materialId != null)) {
            months.requireMaterialOpen(doc.warehouseId, doc.targetWarehouseId, doc.date);
        }
        // 配货不记实存流水，已过账状态仅开放销售承接，冲销恢复待发状态并保留预占。
        if (kind == StockKind.allocate) return;
        // 先检查全部目标，再开始写入，避免同单上游和下游互相提供临时余额。
        if (reverse && receipt) {
            for (StockLine row : rows) verifyReceipt(kind, row);
        }
        for (StockLine row : rows) {
            if (kind.lot()) {
                BigDecimal delta = sourceDelta(kind, row);
                if (delta.signum() != 0) {
                    record(doc, row, row.lotId, delta, reverse);
                    if (kind.stocktake()) markCount(row);
                }
            }
            if (receipt) {
                if (row.materialId != null) materialReceipt(kind, doc, row, reverse, kind.lot() ? sources.get(row.lotId) : null);
                record(doc, row, row.id, row.quantity, reverse);
            }
        }
    }

    /** 取尚未分配行主键的空码 -> 一次批量发码 -> 与手输码统一走原单和历史唯一校验。 */
    void issueAccessoryCodes(List<StockLine> rows) {
        // 只能给新增行发号，已有行清空不得自动改码。
        var missing = rows.stream().filter(row -> row.id == null && row.barcode == null).toList();
        check(!missing.isEmpty(), "没有待发码的新增明细");
        // 按录入顺序分配系统编码，失败回滚时不回收已分配号段。
        var codes = numbers.generateOrderNos(BizOrderTypeEnum.STOCK_ACCESSORY_CODE, missing.size()).iterator();
        for (var row : missing) row.barcode = codes.next();
    }

    /** 按新批次主键升序持锁 -> 拒绝已有下游占用的整框调整，空批次只可清框。 */
    void verifyFrameLots(StockDocument doc, List<StockLine> rows, boolean packing) {
        for (var row : rows.stream().sorted(Comparator.comparing(StockLine::getId)).toList()) {
            // 持锁后复核实际可用量，不能通过清框或重装绕开下游待发。
            var lot = lots.lock(row.id, doc.id);
            check(lot != null && doc.id.equals(lot.originId) && doc.warehouseId.equals(lot.warehouseId)
                    && row.materialId.equals(lot.materialId) && Objects.equals(row.binId, lot.binId)
                    && (!packing || lot.balance.signum() > 0) && lot.available.compareTo(lot.balance) == 0,
                    "框内批次失效、已用尽或被占用，请先核对库存");
        }
    }

    /** 盘点允许实盘为零，调整按带符号数量，其余单据均为正向填写。 */
    private void quantity(StockKind kind, StockLine row) {
        check(row.quantity != null, "请填写明细数量");
        int sign = row.quantity.signum();
        switch (kind) {
            case count, toolcount, consumecount -> check(sign >= 0, "实盘数量不能为负数");
            case adjust -> check(sign != 0, "调整数量不能为零，增加填正数，减少填负数");
            default -> check(sign > 0, "数量必须大于零");
        }
    }

    /** 直接入库和安全库存统一取当前计量基准，审批和过账时防止档案单位悄然变化。 */
    private void unit(StockLine row, boolean save) {
        check((row.materialId != null) != (row.styleId != null), "每行请选择一种物料或一个成品款号");
        String current = row.styleId == null ? supply.cooperationUnit(row.materialId) : "件";
        check(current != null && !current.isBlank(), "请先维护物料采购单位");
        check(save || Objects.equals(row.unit, current), "计量单位已变更，请重新保存并核对数量");
        row.unit = current;
    }

    /** 同仓同商品下，两条规则是否可能同时覆盖一批库存。 */
    static boolean overlaps(StockLine row, StockLine other) {
        return Objects.equals(row.materialId, other.materialId) && Objects.equals(row.styleId, other.styleId)
                && (row.color == null || other.color == null || row.color.equals(other.color))
                && (row.spec == null || other.spec == null || row.spec.equals(other.spec));
    }

    /** 审核前独占仓库行 -> 校验本单去重和阈值 -> 查询同仓已生效设置，避免并发重复审核。 */
    private void safety(StockDocument doc, List<StockLine> rows, boolean approving) {
        if (approving) check(documents.lockWarehouse(doc.warehouseId) != null, "仓库不存在，请刷新");
        var previous = new java.util.ArrayList<StockLine>();
        for (StockLine row : rows) {
            unit(row, !approving);
            check(row.quantity != null && row.quantity.signum() >= 0, "安全库存下限不能为负数");
            // 采购明细只接收 180 字以内的颜色与规格，避免创建无法转单的物料安全线。
            check(row.materialId == null || (row.color == null || row.color.length() <= 180)
                    && (row.spec == null || row.spec.length() <= 180), "面辅料安全库存的颜色和规格各不能超过 180 字");
            check(row.upperQuantity == null || row.upperQuantity.compareTo(row.quantity) >= 0, "库存上限不能低于下限");
            // 全部颜色、全部规格与具体值有交集时，不能重复消费同一批次。
            check(previous.stream().noneMatch(other -> overlaps(row, other)), "同一商品的安全库存颜色和规格范围不能重叠");
            previous.add(row);
            if (approving) {
                check(!documents.hasSafety(doc.id, doc.warehouseId, row.materialId, row.styleId, row.color, row.spec),
                        "本仓已有与该商品颜色或规格重叠的安全库存，请先反审核原设置");
            }
        }
    }

    /**
     * 执行流程：在配货单锁内拦截待发销售 -> 原行减已发 -> 同批汇总，恢复时按批次升序重验可用量。
     * @param doc 已按仓库和操作范围锁定的配货单
     * @param rows 原始配货明细，不能采信调用方传入的已发数
     * @param reopen 关闭仅释放余量，恢复须重新占用
     * @throws BusinessException 有未过账承接单、已发异常、原批次变化或库存不足时整单回滚
     */
    private void reserveRemainder(StockDocument doc, List<StockLine> rows, boolean reopen) {
        // 待过账销售借用了配货预留，不能在没有实际出库的情况下释放。
        check(!lines.pendingSale(doc.id), "存在尚未过账的承接销售单，请先过账或解除关联");
        // 当前事务持有配货主单锁，新增或冲销承接销售也要持有同一把锁。
        var shipped = lines.sourceUsed(rows.stream().map(StockLine::getId).toList(), null).stream()
                .collect(Collectors.toMap(StockLine::getSourceLineId, StockLine::getQuantity));
        // 同批拆行必须合计核量，禁止多个单行分别通过可用量检查。
        var required = new TreeMap<Long, BigDecimal>();
        for (var row : rows) {
            // 全部已发的行不再占量，仍保留原销售来源。
            var remaining = row.quantity.subtract(shipped.getOrDefault(row.id, BigDecimal.ZERO));
            check(remaining.signum() >= 0, "配货已发数量异常，请核对原销售行");
            if (remaining.signum() > 0) required.merge(row.lotId, remaining, BigDecimal::add);
        }
        check(!required.isEmpty(), "配货已全部发出，没有未发余量");
        for (var entry : required.entrySet()) {
            // 沿用配货与销售的原批次锁；关闭只释放预占，不依赖当前可用量。
            var lot = lots.lock(entry.getKey(), doc.id);
            check(lot != null && doc.warehouseId.equals(lot.warehouseId) && lot.styleId != null,
                    "配货批次已失效或不属于当前仓库");
            if (reopen) {
                check(lot.available.compareTo(entry.getValue()) >= 0 && lot.balance.compareTo(entry.getValue()) >= 0,
                        "原批次可用库存不足，不能恢复未发配货");
            }
        }
    }

    /** 批次升序加锁 -> 从锁定快照回填维度 -> 以整单负向需求对比排除本单后的可用量。 */
    private Map<Long, StockLots.Lot> verifySources(StockKind kind, StockDocument doc, List<StockLine> rows, boolean reverse) {
        var sources = new TreeMap<Long, StockLots.Lot>();
        var groups = rows.stream().collect(Collectors.groupingBy(StockLine::getLotId, TreeMap::new, Collectors.toList()));
        for (var group : groups.entrySet()) {
            StockLots.Lot lot = lock(kind, group.getKey(), doc.id);
            check(lot != null && doc.warehouseId.equals(lot.warehouseId), "批次已失效或不属于当前仓库");
            sources.put(group.getKey(), lot);
            check(!kind.finishedOnly() || lot.styleId != null, "配货、销售与退货仅允许成品");
            check(kind != StockKind.roll || lot.materialId != null, "卷匹登记仅允许面料");
            check(kind != StockKind.frame || lot.materialId != null, "装框登记仅允许辅料");
            check(!kind.stocktake() || group.getValue().size() == 1, "同批次只能盘点一次");
            // 同单的正调整不能为本单其他负调整提前增加可用数，反冲同样按原消耗校验。
            BigDecimal required = BigDecimal.ZERO;
            // 仅配货已预留且经来源行核量的销售部分可使用原预占，普通出库不能借用。
            BigDecimal allocated = BigDecimal.ZERO;
            for (StockLine row : group.getValue()) {
                check(!Boolean.TRUE.equals(row.releaseTrack) || kind == StockKind.transfer && doc.reservationHoldId == null,
                        "仅物料调拨允许整批释放跟单");
                row.materialId = lot.materialId;
                row.styleId = lot.styleId;
                row.skuId = lot.skuId;
                // 以持锁批次为准，调拨后继续携带原制单，不另占制单入库额度。
                check(Objects.equals(row.mpsLineId, lot.mpsLineId), "批次制单来源已变化，请重新选批");
                row.binId = lot.binId;
                row.po = lot.po;
                row.color = lot.color;
                row.size = lot.size;
                row.spec = lot.spec;
                row.unit = lot.unit;
                if (kind == StockKind.transfer && doc.reservationHoldId != null) {
                    check(rows.size() == 1 && lot.materialId != null && Objects.equals(lot.binId, row.targetBinId),
                            "预留调拨只能使用原物料批次及原库位");
                    row.batch = lot.batch;
                    continue;
                }
                // 实际批次锁内识别同仓释放与重分类，严禁成品及普通调拨绕过仓库限制。
                if (kind == StockKind.transfer) verifyTransfer(doc, row, lot, reverse);
                if (kind.stocktake()) count(row, lot, reverse);
                BigDecimal delta = sourceDelta(kind, row);
                if (reverse) delta = delta.negate();
                if (delta.signum() < 0) {
                    // 过账仍核对总实存，配货承接仅减免公共可用量检查。
                    required = required.subtract(delta);
                    if (kind == StockKind.sale && row.sourceLineId != null) allocated = allocated.subtract(delta);
                }
            }
            if (required.signum() > 0) {
                check(lot.available.compareTo(required.subtract(allocated)) >= 0 && lot.balance.compareTo(required) >= 0,
                        "批次可用库存不足，已扣除其他单据的草稿、审核及预留占用");
            }
        }
        return sources;
    }

    /** 锁内读取原批次 -> 核对真实变更和库位 -> 跟单解锁只接受没有其他占用的整批。 */
    static void verifyTransfer(StockDocument doc, StockLine row, StockLots.Lot lot, boolean reverse) {
        // 普通跨仓可换色、换规格，成品不可改写物料维度。
        boolean same = doc.warehouseId.equals(doc.targetWarehouseId);
        // 调拨行保留原始维度，只把目标值投影给新批次。
        boolean change = row.targetColor != null || row.targetSpec != null || row.colorSeries != null;
        check(lot.materialId != null || !same && !change && row.releaseTrack == null && row.scanCode == null,
                "物料操作不能用于成品");
        // 放开跟单不允许跨仓，也不能把普通批次伪装成跟单批次。
        if (Boolean.TRUE.equals(row.releaseTrack)) {
            check(same && lot.tracked && !change && (reverse || lot.balance.compareTo(row.quantity) == 0),
                    "仅可同仓整批释放跟单库存，不能同时换色规");
        }
        if (!same) return;
        // 空库位按原值回填，不允许把改批当移库使用。
        check(row.targetBinId == null || row.targetBinId.equals(lot.binId), "同仓重分类不能变更库位");
        row.targetBinId = lot.binId;
        if (row.batch == null || row.batch.isBlank()) row.batch = lot.batch;
        // 同仓改色规与批次必须发生实际变化，纯释放保持原批号。
        boolean rebatch = !Objects.equals(row.batch, lot.batch);
        row.rebatch = rebatch;
        check(Boolean.TRUE.equals(row.releaseTrack) ? !rebatch : rebatch || row.colorSeries != null
                || row.targetColor != null && !row.targetColor.equals(lot.color)
                || row.targetSpec != null && !row.targetSpec.equals(lot.spec), "同仓仅支持换色规、色系记录、变批或单独释放跟单");
    }

    /** 实盘以首次选批的流水界标为准。余额相等但其间发生过领退料，同样要求重新盘点。 */
    private void count(StockLine row, StockLots.Lot lot, boolean reverse) {
        check(row.eventMark != null && row.eventMark.equals(lot.eventMark), "盘点期间库存发生变动，请重新核对批次");
        if (reverse) {
            check(row.bookQuantity != null && row.difference != null && row.quantity.compareTo(lot.balance) == 0
                    && row.quantity.subtract(row.bookQuantity).compareTo(row.difference) == 0, "盘点账面已变化，不能冲销");
            return;
        }
        check(row.bookQuantity == null || row.bookQuantity.compareTo(lot.balance) == 0, "账面数量已变化，请重新盘点");
        row.bookQuantity = lot.balance;
        row.difference = row.quantity.subtract(row.bookQuantity);
    }

    /** 源批次的正常过账方向。冲销时仅对原方向取反。 */
    private BigDecimal sourceDelta(StockKind kind, StockLine row) {
        return switch (kind) {
            case count, toolcount, consumecount -> row.difference;
            case adjust -> row.quantity;
            case salereturn -> row.quantity;
            // 配货只使用负方向核量，不产生实存流水。
            case allocate, factoryreject, sale, otherout, roll, frame, transfer,
                    toolout, consumeout, tooltransfer, consumetransfer -> row.quantity.negate();
            default -> throw new IllegalArgumentException("该单据没有源批次");
        };
    }

    /** 用自身最新流水推进盘点界标，冲销后可以再过账，不能跳过其他单据的变动。 */
    private void markCount(StockLine row) {
        check(lines.update(null, Wrappers.lambdaUpdate(StockLine.class)
                .eq(StockLine::getId, row.id).eq(StockLine::getDocumentId, row.documentId)
                .eq(StockLine::getVersion, row.version).eq(StockLine::getEventMark, row.eventMark)
                .set(StockLine::getVersion, Math.addExact(row.version, 1))
                .set(StockLine::getEventMark, Math.addExact(row.eventMark, 1L))) == 1, "盘点行已变化，请刷新");
    }

    /**
     * 执行流程：锁内核对原仓与往来单位 -> 按原行主键核对历史流水 -> 保护批次身份及销售来源行号。
     * @param doc 已锁定的当前单头
     * @param rows 拟保存的明细，按当前用户提交的顺序排列
     * @param shipped 曾供销售出库记账的配货行，其他业务使用自身流水判断
     * @throws BusinessException 历史批次归属或原销售来源发生变化时拒绝保存
     */
    private void protectHistory(StockDocument doc, List<StockLine> rows, Set<Long> shipped) {
        StockDocument old = documents.selectById(doc.id);
        check(old != null && Objects.equals(old.warehouseId, doc.warehouseId)
                && Objects.equals(old.targetWarehouseId, doc.targetWarehouseId) && Objects.equals(old.customerId, doc.customerId)
                && Objects.equals(old.factoryId, doc.factoryId),
                "已有库存流水，不可更换仓库、客户或加工厂");
        var current = rows.stream().collect(Collectors.toMap(StockLine::getId, row -> row));
        for (StockLine prior : lines.selectList(Wrappers.lambdaQuery(StockLine.class).eq(StockLine::getDocumentId, doc.id))) {
            // 配货行没有自身实存流水，其他已记账单据继续按本行事件判断。
            if (shipped.isEmpty() ? !lines.hasLineHistory(prior.id) : !shipped.contains(prior.id)) continue;
            // 原单号与行序共同组成下游可见名称，同一来源不能因重排改成其他行号。
            var row = current.get(prior.id);
            check(row != null && (shipped.isEmpty() || Objects.equals(prior.sequence, row.sequence))
                    && Objects.equals(prior.lotId, row.lotId)
                    && Objects.equals(prior.skuId, row.skuId) && Objects.equals(prior.salesLineId, row.salesLineId)
                    && Objects.equals(prior.progressId, row.progressId) && Objects.equals(prior.mpsLineId, row.mpsLineId)
                    && Objects.equals(prior.dispatchId, row.dispatchId) && Objects.equals(prior.rollCount, row.rollCount)
                    && (!StockKind.factoryreject.name().equals(doc.kind) || Objects.equals(prior.price, row.price)
                        || prior.price != null && row.price != null && prior.price.compareTo(row.price) == 0)
                    && Objects.equals(prior.sourceLineId, row.sourceLineId)
                    && Objects.equals(prior.materialId, row.materialId) && Objects.equals(prior.styleId, row.styleId)
                    && Objects.equals(prior.binId, row.binId) && Objects.equals(prior.targetBinId, row.targetBinId)
                    && Objects.equals(prior.po, row.po) && Objects.equals(prior.size, row.size)
                    && Objects.equals(prior.spec, row.spec) && Objects.equals(prior.color, row.color)
                    && Objects.equals(prior.targetColor, row.targetColor) && Objects.equals(prior.targetSpec, row.targetSpec)
                    && Objects.equals(prior.releaseTrack, row.releaseTrack) && Objects.equals(prior.colorSeries, row.colorSeries)
                    && Objects.equals(prior.scanCode, row.scanCode) && Objects.equals(prior.barcode, row.barcode)
                    && Objects.equals(prior.batch, row.batch) && Objects.equals(prior.unit, row.unit),
                    "已有库存流水，不能删除或更换批次资料，请保留原单并另开新单");
        }
    }

    /** 原料、工具、易耗品分账持锁，服务端类别不接受客户端覆盖。 */
    private StockLots.Lot lock(StockKind kind, Long id, Long documentId) {
        var ledger = kind.dedicatedLedger();
        return ledger == null ? lots.lock(id, documentId) : lots.lock(id, documentId, ledger);
    }

    /** 冲销入库必须锁定原批次。除实存、预留外，已被其他业务引用或净流转未撤回的批次也不能撤销。 */
    private void verifyReceipt(StockKind kind, StockLine row) {
        StockLots.Lot lot = lock(kind, row.id, row.documentId);
        check(lot != null && Objects.equals(lot.materialId, row.materialId) && Objects.equals(lot.styleId, row.styleId) && Objects.equals(lot.skuId, row.skuId)
                && Objects.equals(lot.mpsLineId, row.mpsLineId)
                && lot.balance.compareTo(row.quantity) == 0 && lot.available.compareTo(row.quantity) >= 0
                && !supply.stockUsed(row.id) && !lines.hasMovement(row.id)
                && (row.materialId == null || !supply.usedRecord(row.id) && !supply.cooperationUsed(row.id)),
                "目标批次已被使用、占用或库存已变化，不能冲销");
    }

    /** 物料批次沿用供货库存表，行主键即批次主键。重过账时按原批次版本恢复，不能覆盖采购或外协批次。 */
    private void materialReceipt(StockKind kind, StockDocument doc, StockLine row, boolean reverse, StockLots.Lot source) {
        String mirror = kind.dedicatedLedger() == null ? SupplyRecord.STOCK_LOT : DEDICATED_LOT;
        // 本单已持有单头锁。其他业务对既有物料批次也使用相同的供货记录锁。
        SupplyRecord lot = supply.lock(row.id) == null ? null : supply.selectById(row.id);
        boolean create = lot == null;
        if (create) {
            check(!reverse, "原物料批次不存在，无法冲销");
            lot = new SupplyRecord();
            lot.id = row.id;
            lot.lotId = row.id;
            lot.kind = mirror;
            lot.sourceId = row.id;
            lot.version = 1;
            lot.deleted = false;
            lot.number = numbers.generateOrderNo(BizOrderTypeEnum.SUPPLY_INBOUND);
        } else {
            check(mirror.equals(lot.kind) && row.id.equals(lot.sourceId)
                    && row.id.equals(lot.lotId) && row.materialId.equals(lot.materialId)
                    && (reverse ? POSTED : REVERSED).equals(lot.status), "物料批次来源或状态已变化，请刷新");
        }
        lot.status = reverse ? REVERSED : POSTED;
        if (!reverse) {
            lot.departmentId = doc.departmentId;
            lot.bizDate = doc.date;
            lot.warehouseId = doc.targetWarehouseId == null ? doc.warehouseId : doc.targetWarehouseId;
            lot.binId = doc.targetWarehouseId == null ? row.binId : row.targetBinId;
            lot.materialId = row.materialId;
            // 普通调拨、改批、拆卷和装框继承持锁原批归属。采购明细单独沿出库行追溯，不能重复参与在途预留。
            boolean inherit = source != null && !Boolean.TRUE.equals(row.releaseTrack);
            lot.orderId = inherit ? source.orderId : null;
            lot.mpsId = inherit ? source.mpsId : null;
            lot.purchaseId = null;
            lot.purchaseOrderId = null;
            // 物料调拨只改目标批次，原单维度和原批次永久保留。
            lot.spec = row.targetSpec == null ? row.spec : row.targetSpec;
            lot.color = row.targetColor == null ? row.color : row.targetColor;
            lot.unit = row.unit;
            lot.quantity = row.quantity;
            lot.batch = row.batch;
        }
        if (create) {
            check(supply.insert(lot) == 1, "库存批次创建失败");
        } else {
            check(supply.update(lot, Wrappers.lambdaUpdate(SupplyRecord.class)
                    .eq(SupplyRecord::getId, row.id).eq(SupplyRecord::getSourceId, row.id)
                    .eq(SupplyRecord::getKind, mirror)
                    .eq(SupplyRecord::getStatus, reverse ? POSTED : REVERSED)) == 1, "批次状态已变化，请刷新");
        }
    }

    /** 同一行调拨、卷匹可能同时出入两批，动作区分原方向，单头新版本防止重复记账。 */
    private void record(StockDocument doc, StockLine row, Long lot, BigDecimal original, boolean reverse) {
        var entry = new SupplyRecord();
        entry.id = row.id;
        entry.lotId = lot;
        entry.version = Math.addExact(doc.version, 1);
        String action = (reverse ? "stock-rev" : "stock-") + (original.signum() > 0 ? "in" : "out");
        BigDecimal delta = reverse ? original.negate() : original;
        Long eventId = ids.nextLongId();
        check(supply.event(eventId, entry, action, delta, RequestUtil.getRequestUserId(), DateUtil.now()) == 1,
                "库存流水写入失败，请刷新");
        log.info("库存记账 - {}, lineId: {}, eventId: {}", action, row.id, eventId);
    }

    /** 异常仅记录通用原因，不披露其他部门的单号、预留或余额。 */
    private static void check(boolean valid, String message) {
        if (valid) return;
        log.error("库存记账 - 校验失败, reason: {}", message);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
}
