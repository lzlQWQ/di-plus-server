package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.basic.covenant.dao.BasicCovenantDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.*;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.bo.CooperationAdjustmentBO.*;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationAdjustmentDTO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.*;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationAdjustmentVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationAdjustmentVO.History;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationAdjustmentVO.Limit;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static java.math.BigDecimal.ZERO;

/**
 * 加工单已审调整。在现有单头锁内分别办理申请、审批，任何环节均不修改历史库存与结算。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CooperationAdjustmentService {
    private final CooperationService orders;
    private final CooperationDocumentDao documents;
    private final CooperationLineDao lines;
    private final CooperationAdjustmentDao adjustments;
    private final CooperationAllocationDao allocations;
    private final FinanceLineDao finance;
    private final BasicCovenantDao contracts;
    private final CooperationReferences references;
    private final ProcessingService processing;
    private final CooperationAudit audit;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final PageDesignService design;
    private static final String CRAFTS = "adjustmentCrafts", TERMS = "adjustmentTerms";

    /** 只有原单已审时允许申请，只有待审申请允许决策。 */
    private static final String APPROVED = "APPROVED", PENDING = "PENDING";
    /** 分期整组替换，须同时具备这三列的修改权才能避免覆盖无权值。 */
    private static final List<String> PAYMENT_FIELDS = List.of("installmentDate", "installmentAmount", "installmentNote");

    /** 断言未满足 -> 仅输出固定原因并抛出业务异常，确保整笔调整回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 保留无金额、无合同原文的失败原因。
            log.error("加工调整校验未通过，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 检查字段权限 -> 失败时拒绝整次操作，避免暴露无权资料。 */
    private static void require(boolean valid) {
        if (!valid) {
            // 拒绝信息不包含申请号或隐藏列名。
            log.error("加工调整字段或操作权限不足");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对加工调整操作和字段权限");
        }
    }

    /** 先限制单据类别和动作 -> 检查原单明细及状态 -> 按原单部门或建档人读取，写入时加锁。 */
    private CooperationDocument parent(CooperationKind kind, Long id, String action) {
        // 只有两种加工单具有产出和用料行，其他外协单不开放本入口。
        check(kind.bom(), "仅外协加工和物料加工可办理调整");
        // 动作和查询均由原单独立授权，审批不借用一般单据审核权。
        orders.require(kind, action);
        // 数量可见性同时要求行组与行类型可见。
        require(orders.authorized(kind, "quantity") && orders.authorized(kind, "status")
                && orders.authorized(kind, "adjustmentStatus"));
        // 只读允许人员关联查看，写入严格限定原单记录范围。
        boolean writing = !"query".equals(action);
        return orders.read(kind, id, writing, !writing);
    }

    /** 对每个实际提交字段先验查看 -> 再验原单修改权，任一失权即拒绝。 */
    private void editable(CooperationKind kind, String... keys) {
        for (var key : keys) {
            // 原单新增资源不能用于已审后调整。
            require(orders.authorized(kind, key) && fields.canEdit(kind.resource, key));
        }
    }

    /** 先聚合通知、领料及收货净占用 -> 对物料加工叠加有效转采购数量 -> 得到完整的数量下限。 */
    private Map<Long, BigDecimal> minimum(CooperationKind kind, Long id, List<CooperationLine> rows) {
        // 复用原转单占用，含草稿、已审、过账，只有已过账退货或退料释放。
        var used = new HashMap<Long, BigDecimal>();
        for (var line : allocations.reserved(id, null)) {
            // 退货与结算共用原入库余额，净入库量覆盖已结数量。
            used.put(line.id, line.quantity.max(ZERO));
        }
        if (kind == CooperationKind.material) {
            // 批量查询本单用料行，采购单可能按供应商拆成多张。
            var keys = rows.stream().filter(row -> "BOM".equals(row.lineType)).map(CooperationLine::getId).toList();
            if (!keys.isEmpty()) {
                // 已领料与已转采购分别占用计划数，采用与可转采购量一致的扣减方式。
                for (var order : documents.processingPurchases(keys, null)) {
                    // 已取消采购由共用 DAO 排除。
                    used.merge(order.getProcessingLineId(), order.getQuantity(), BigDecimal::add);
                }
            }
        }
        return used;
    }

    /** 核验合同引用和正文查看权 -> 仅对有效条款提供填写初值，已生效合同不随档案变化。 */
    private String template(CooperationKind kind, CooperationDocument doc) {
        // 条款主数据、关联列及拟填写的正文均须可见。
        if (doc.contractId == null || !orders.authorized(kind, "contractText")
                || !orders.authorized(kind, "contractId") || !fields.canView("basicCovenant", "covenant")
                || references.label(kind, "contractId", doc.contractId) == null) return null;
        // 同一条款可能已停用，不应用其正文作为新合同的起点。
        var contract = contracts.selectById(doc.contractId);
        return contract == null || Boolean.TRUE.equals(contract.getDisabledFlag()) ? null : contract.getCovenant();
    }

    /** 核验原单 -> 有可用数权限才汇总下限 -> 按原单版本倒序投影申请历史。 */
    @Transactional(readOnly = true)
    public CooperationAdjustmentVO history(CooperationKind kind, Long id) {
        // 读取原单版本供客户端在提交时校验。
        var doc = parent(kind, id, "query");
        // 仅对有可用数权限的原单行展示可调整边界。
        var limits = new ArrayList<Limit>();
        if (orders.authorized(kind, "available")) {
            // 按当前原单行键对齐，历史失效行不得生成新的操作入口。
            var rows = orders.children(id);
            // 无占用的行仍返回零值，便于明确区别于无权查看。
            var used = minimum(kind, id, rows);
            // 复核收退、领退的字段及仓库和部门范围，物料加工还需采购进度可见。
            var visible = kind == CooperationKind.material
                    ? processing.visibleMinimum(id) : processing.visibleProcessMinimum(rows);
            for (var row : rows) {
                // 隐藏组成列或有未体现在进度中的草稿、通知时，整行不返回下限，写入仍查全量。
                var value = used.getOrDefault(row.id, ZERO);
                if (equal(value, visible.get(row.id))) {
                    limits.add(new Limit(row.id, value));
                }
            }
        }
        // 主单版本在申请和审批均递增，同秒提交也有确定顺序。
        var history = adjustments.selectList(Wrappers.lambdaQuery(CooperationAdjustment.class)
                        .eq(CooperationAdjustment::getDocumentId, id)
                        .orderByDesc(CooperationAdjustment::getDocumentVersion))
                .stream().map(row -> project(kind, row)).toList();
        // 同一行在每次审批中的动态值独立。仅回填已授权的历史行，绝不从原单覆盖旧快照。
        var crafts = new LinkedHashMap<Long,List<Craft>>();
        var terms = new LinkedHashMap<Long,List<Installment>>();
        for (var row : history) {
            var visible = row.lines().stream().flatMap(line -> line.crafts().stream()).toList();
            if (!visible.isEmpty()) crafts.put(row.id(), visible);
            if (!row.installments().isEmpty()) terms.put(row.id(), row.installments());
        }
        design.fillSnapshots(kind.resource, CRAFTS, crafts, Craft::id);
        design.fillSnapshots(kind.resource, TERMS, terms, Installment::id);
        // 合同模板仅作为可选初值，实际合同始终取已审批记录。
        return new CooperationAdjustmentVO(doc.version, template(kind, doc), limits, history);
    }

    /** 核验审核权 -> 检查申请中实际变更的字段，避免在看不到价格或合同内容时盲批。 */
    private boolean canApprove(CooperationKind kind, CooperationAdjustment entry) {
        // 提交操作已冻结本次涉及的字段，授权则在查看与审核当下分别校验。
        if (!PENDING.equals(entry.status) || !CooperationService.granted(kind.permission + "approveAdjustment")) return false;
        var changed = entry.adjustmentData.changedFields();
        var extra = changed.stream().filter(key -> key.startsWith("ext_")).collect(Collectors.toSet());
        return changed.stream().filter(key -> !extra.contains(key)).allMatch(field -> orders.authorized(kind, field))
                && (extra.isEmpty() || design.snapshotVisible(kind.resource, entry.id, entry.documentId, extra));
    }

    /** 根据原单字段权限逐项裁剪 -> 保护工序合计和分期反推路径 -> 构造历史投影。 */
    private History project(CooperationKind kind, CooperationAdjustment entry) {
        // 合同、费用、总额、明细权限分别判断。
        var data = entry.adjustmentData;
        // 缺单价查看权时连同可还原单价的工序单价一并隐藏。
        boolean price = orders.authorized(kind, "price");
        // 单头费用独立于单行单价。
        boolean fee = orders.authorized(kind, "extraFee");
        // 合计依赖数量、单价、金额及单头费用。
        boolean total = orders.authorized(kind, "totalAmount");
        // 审计日期只读。
        boolean time = orders.authorized(kind, "adjustmentTime");
        // 工序名与工序单价分开裁剪。
        boolean craftName = orders.authorized(kind, "craftName");
        // 即使允许查看工序单价，也不能绕过原单价格权限。
        boolean craftPrice = price && orders.authorized(kind, "craftPrice");
        // 明细按原行键返回，无工序可见列时不泄露工序条数。
        var changed = data.lines().stream().map(row -> new Line(row.lineId(), row.oldQuantity(), row.quantity(),
                price ? row.oldPrice() : null, price ? row.price() : null,
                !craftName && !craftPrice ? List.of() : row.crafts().stream().map(craft ->
                        new Craft(craftName ? craft.name() : null, craftPrice ? craft.price() : null,
                                craft.id(), null)).toList())).toList();
        // 分期金额合计与原单总额一致，付款日期和备注独立受控。
        boolean date = orders.authorized(kind, "installmentDate");
        // 完整金额权限是返回任一分期金额的前提。
        boolean amount = total && orders.authorized(kind, "installmentAmount");
        // 文本备注不能随其他列自动放开。
        boolean note = orders.authorized(kind, "installmentNote");
        // 没有任何可见列时不返回全空记录。
        List<Installment> payments = !date && !amount && !note ? List.of() : data.installments().stream()
                .map(item -> new Installment(date ? item.date() : null, amount ? item.amount() : null,
                        note ? item.note() : null, item.id(), null)).toList();
        // 不暴露服务端用于再次审批的内部字段集合。
        return new History(entry.id, entry.status, canApprove(kind, entry),
                orders.authorized(kind, "adjustmentReason") ? entry.reason : null,
                time ? entry.getCreateTime() : null, time ? entry.getUpdateTime() : null,
                orders.authorized(kind, "contractText") ? data.contractText() : null,
                fee ? data.oldExtraFee() : null, fee ? data.extraFee() : null,
                total ? data.oldTotalAmount() : null, total ? data.totalAmount() : null, payments, changed);
    }

    /** 工序逐项去空格并校验重名 -> 累加单价 -> 检查是否与显式提交的行价一致。 */
    static BigDecimal craftPrice(List<Craft> crafts, BigDecimal price) {
        // 没有拆价时由显式行价或原单价决定。
        if (crafts.isEmpty()) return price;
        // 同一产出行的同名工序只允许出现一次。
        var names = new HashSet<String>();
        // 价格保持原单小数精度，禁止逐项先舍入造成汇总误差。
        var sum = ZERO;
        for (var item : crafts) {
            // 工序名称只是本行合同约定，不额外创建或变更生产工序档案。
            check(!item.name().isBlank() && names.add(item.name().strip()), "计价工序不能为空或重复");
            // 对服务内复用及审批再次复核金额范围。
            check(item.price().signum() >= 0, "工序单价不得为负数");
            sum = sum.add(item.price());
        }
        // 原单定点数最多十八位整数及八位小数。
        check(sum.scale() <= 8 && sum.precision() - sum.scale() <= 18, "工序合计超出单价范围");
        // 仅填写工序时直接以合计作为单价。
        check(price == null || sum.compareTo(price) == 0, "工序单价合计必须等于产出单价");
        return sum;
    }

    /** 按顺序解析真实日历日 -> 核对每期正金额 -> 全额覆盖产出金额和单头费用。 */
    static void validatePayments(List<Installment> payments, BigDecimal totalAmount) {
        // 未设置分期时允许部分原单行尚未计价。
        if (payments.isEmpty()) return;
        // 记录上一期日期，避免同日重复或倒序付款。
        LocalDate previous = null;
        // 全程使用精确定点累计。
        var sum = ZERO;
        for (var row : payments) {
            try {
                // 输入限定为四位年份和标准月日，排除不存在的日期。
                var day = LocalDate.parse(row.date());
                check(day.getYear() >= 1000 && (previous == null || day.isAfter(previous)), "分期付款日期须逐期递增");
                previous = day;
            } catch (DateTimeException ex) {
                // 不在日志中输出客户合同数据。
                check(false, "请填写有效的分期付款日期");
            }
            // 每期均应有明确的应付金额。
            check(row.amount().signum() > 0, "每期付款金额必须大于零");
            sum = sum.add(row.amount());
        }
        // 缺行价或差一分钱均不允许带着错误的分期计划审批。
        check(totalAmount != null && sum.compareTo(totalAmount) == 0, "付款分期合计必须等于调整后的加工单总金额");
    }

    /** 比较十进制数值而非小数位数 -> 未报价和零元保持区别。 */
    private static boolean equal(BigDecimal before, BigDecimal after) {
        // 数值相同但外部输入缺少尾零不应触发调价。
        return before == null ? after == null : after != null && before.compareTo(after) == 0;
    }

    /** 按行核对占用 -> 已超额历史行不得继续调整 -> 已执行行保留原价及拆价。 */
    static void validateLimit(Line line, BigDecimal minimum, boolean craftChanged) {
        // 领料、已收、已结、采购及通知占用不能因修改历史加工单而悬空。
        check(line.quantity().signum() > 0 && line.quantity().compareTo(minimum) >= 0,
                "调整后数量不得低于有效领料、入库、结算、通知或采购占用");
        // 已有执行时连同工序拆分一并锁定，禁止同价替换历史工序。
        check(minimum.signum() == 0 || !craftChanged && equal(line.oldPrice(), line.price()),
                "已占用的加工行不能变更单价或工序拆价");
    }

    /** 每组、每个产出行单独核对旧主键。新行不得自带主键，删除后重新添加使用新的身份。 */
    private Long bind(AdjustmentRow row, Set<Long> owned) {
        if (row.id() == null) return ids.nextLongId();
        check(owned.remove(row.id()), "调整行重复或不属于当前明细，请刷新");
        return row.id();
    }

    /** 只使用已批准快照中实际保存的行键。旧版无键行在首次重新提交该组时取得正式主键。 */
    private static Set<Long> keys(List<? extends AdjustmentRow> rows) {
        return rows.stream().map(AdjustmentRow::id).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** 校验动态值并冻结完整副本，业务 JSON 仅保留行键。 */
    private void freeze(CooperationKind kind, Long parent, Long request, String group,
                        List<? extends AdjustmentRow> before, List<? extends AdjustmentRow> rows, Set<String> changed) {
        if (before.isEmpty() && rows.isEmpty()) return;
        var owned = keys(before);
        var saved = rows.stream().filter(row -> row.id() != null).toList();
        var current = saved.stream().map(AdjustmentRow::id).toList();
        var old = current.stream().map(key -> owned.contains(key) ? key : null).toList();
        var modified = design.saveRowSnapshot(kind.resource, parent, request, group, saved, old, current);
        changed.addAll(modified);
        // 尚未审批，不能在单据快照 JSON、日志或未裁剪的历史投影中保留动态值。
        saved.forEach(row -> row.rowExtensions().clear());
        // 仅回传相同动态值不构成调整，审批范围从规范化后的实际差量确定。
        if (CRAFTS.equals(group) && !modified.isEmpty()) changed.addAll(List.of("craftName", "craftPrice", "price"));
        if (TERMS.equals(group) && (!modified.isEmpty() || !before.equals(rows))) {
            changed.addAll(PAYMENT_FIELDS);
            changed.add("totalAmount");
        }
    }

    /** 读取当前拆价 -> 仅对提交列验权 -> 保留未提交值，显式改行价时清理已失配拆价。 */
    private Line change(CooperationKind kind, CooperationLine row, CooperationAdjustmentDTO.Item item,
                        Map<Long, List<Craft>> current, Set<String> changed, BigDecimal minimum) {
        // 行组是所有行列操作的前置授权。
        editable(kind, "lines");
        // 不能通过提交原值绕过受限字段并从校验结果推测价格。
        if (item.quantity() != null) editable(kind, "quantity");
        if (item.price() != null || item.crafts() != null) {
            // 调价独立于普通差量申请。
            orders.require(kind, "price");
            editable(kind, "price");
        }
        // 只有产出行可拆分工序，BOM 单价不计入加工费。
        check(item.crafts() == null || "OUTPUT".equals(row.lineType), "仅产出行可以按工序计价");
        // 读取上一次已生效的工序，行价变动且未指定工序时移除旧拆价。
        var oldCrafts = current.getOrDefault(row.id, List.of());
        var owned = keys(oldCrafts);
        // 空数组表示显式取消拆价，保留上一手工单价。
        var crafts = item.crafts() == null
                ? item.price() != null && !equal(row.price, item.price()) ? List.<Craft>of() : oldCrafts
                : item.crafts().stream().map(craft -> new Craft(craft.name().strip(), craft.price(),
                        bind(craft, owned), craft.rowExtensions())).toList();
        // 比较数值时忽略小数尾零，保留工序顺序。
        boolean patched = crafts.stream().anyMatch(craft -> !craft.rowExtensions().isEmpty());
        boolean breakdownChanged = !sameCrafts(oldCrafts, crafts);
        boolean craftChanged = patched || breakdownChanged;
        if (item.crafts() != null || craftChanged) {
            // 拆价整体替换，不能丢弃隐藏工序。
            editable(kind, "craftName", "craftPrice");
        }
        // 没有提交拆价时不把沿用的拆价当作本次调价。
        var price = item.crafts() == null ? item.price() : craftPrice(crafts, item.price());
        // 无显式目标数价则保留原有字段。
        var delta = new Line(row.id, row.quantity, item.quantity() == null ? row.quantity : item.quantity(),
                row.price, price == null ? row.price : price, crafts, patched ? true : null);
        // 审批人必须能查看实际变动的字段。
        boolean changedQuantity = !equal(row.quantity, delta.quantity());
        // 不接受空行，避免无变更也产生申请。
        boolean changedPrice = !equal(row.price, delta.price());
        check(changedQuantity || changedPrice || craftChanged, "申请明细须包含实际变动的数量、单价或工序");
        // 第一次核验下限，审批时重读占用再核一次。
        validateLimit(delta, minimum, craftChanged);
        if (changedQuantity) changed.add("quantity");
        if (changedPrice) changed.add("price");
        if (craftChanged) {
            // 工序即便合计不变也需查看原单价及两项拆价字段。
            if (breakdownChanged) changed.addAll(List.of("craftName", "craftPrice", "price"));
            if (crafts.isEmpty()) current.remove(row.id);
            else current.put(row.id, crafts);
        }
        return delta;
    }

    /** 按工序顺序比较 -> 同名同价按相同处理，不受小数尾零影响。 */
    private static boolean sameCrafts(List<Craft> before, List<Craft> after) {
        // 工序增删直接认定为修改。
        if (before.size() != after.size()) return false;
        // 两组长度一致后逐项核对。
        for (int i = 0; i < before.size(); i++) {
            // 名称、顺序或单价改变都必须重新审核。
            if (!Objects.equals(before.get(i).id(), after.get(i).id())
                    || !before.get(i).name().equals(after.get(i).name())
                    || !equal(before.get(i).price(), after.get(i).price())) return false;
        }
        return true;
    }

    /** 验证各行归属及唯一性 -> 构建变动行 -> 更新内存中的目标值供整单复算。 */
    private List<Line> changes(CooperationKind kind, Long id, List<CooperationLine> rows,
                               List<CooperationAdjustmentDTO.Item> input, Set<String> changed,
                               Map<Long, List<Craft>> current) {
        // 仅调整合同或分期时无需读取全链路执行量。
        if (input == null || input.isEmpty()) return List.of();
        // 按原单主键绑定，移除后再次出现即视为重复。
        var byId = rows.stream().collect(Collectors.toMap(CooperationLine::getId, Function.identity()));
        // 单头锁内汇总当前真实占用。
        var used = minimum(kind, id, rows);
        // 只记载实际发生调整的行。
        var deltas = new ArrayList<Line>();
        for (var item : input) {
            // 拒绝跨单行、伪造行和同一行重复提交。
            var row = byId.remove(item.lineId());
            check(row != null, "调整明细重复或不属于当前加工单");
            // 先验证行权、工序和占用，再在工作副本上应用目标值。
            var line = change(kind, row, item, current, changed, used.getOrDefault(row.id, ZERO));
            deltas.add(line);
            row.quantity = line.quantity();
            row.price = line.price();
        }
        return deltas;
    }

    /** 重走原单审核校验 -> 复算合计 -> 校验计划和有效财务预付款占用，失败时整体回滚。 */
    private void verify(CooperationKind kind, CooperationDocument doc, List<CooperationLine> rows,
                        List<Installment> payments) {
        // 复核生产行、制单、工序、工厂和合同等引用，原单审核并不自动授权再次改动。
        orders.verify(kind, doc, rows, "approve");
        // 即使未显式修改分期，金额变化也必须与有效计划相符。
        validatePayments(payments, doc.totalAmount);
        // 预付款草稿也占额度，不按当前操作人的财务数据范围过滤。
        for (var used : finance.allocations(kind.name().toUpperCase(Locale.ROOT), List.of(doc.id), null)) {
            // 若已有有效预付款，禁止产生小于已分配金额的应付上限。
            check(doc.totalAmount != null && doc.totalAmount.compareTo(used.amount) >= 0,
                    "加工单总金额不得低于有效预付款占用");
        }
    }

    /** 按版本读取上一次生效记录 -> 仅继承已审批合同、分期和当前拆价，驳回内容不会被带入。 */
    private CooperationAdjustmentBO active(Long id) {
        // 在加工单锁内读取最后一次已批准的申请。
        var page = adjustments.selectPage(new Page<>(1, 1, false),
                Wrappers.lambdaQuery(CooperationAdjustment.class).eq(CooperationAdjustment::getDocumentId, id)
                        .eq(CooperationAdjustment::getStatus, APPROVED)
                        .orderByDesc(CooperationAdjustment::getDocumentVersion));
        // 首次申请还未形成已审批合同。
        return page.getRecords().isEmpty() ? null : page.getRecords().getFirst().adjustmentData;
    }

    /** 复核原单及导入动作 -> 仅读取当前已批准的拆价与分期 -> 按组授权装填工作簿动态值。 */
    @Transactional(readOnly = true)
    public CooperationDocument workbook(CooperationKind kind, Long id, String group, boolean writing) {
        // 导入仅预览。使用写入范围但不加行锁，实际提交在写事务中重读版本和占用。
        var doc = adjustmentSource(kind, id);
        orders.require(kind, writing ? "import" : "export");
        check(APPROVED.equals(doc.status), "请先审核加工单");
        check(CRAFTS.equals(group) || TERMS.equals(group), "未知调整分组");
        if (writing) {
            orders.require(kind, "adjust");
            editable(kind, "adjustmentReason");
            check(!adjustments.exists(Wrappers.lambdaQuery(CooperationAdjustment.class)
                    .eq(CooperationAdjustment::getDocumentId, id)
                    .eq(CooperationAdjustment::getStatus, PENDING)), "已有待审调整，不允许导入");
            if (CRAFTS.equals(group)) {
                orders.require(kind, "price");
                editable(kind, "lines", "price", "craftName", "craftPrice");
            } else {
                editable(kind, PAYMENT_FIELDS.toArray(String[]::new));
                require(orders.authorized(kind, "totalAmount"));
            }
        }
        var data = active(id);
        check(data != null, "尚无已批准的调整明细");
        var rows = orders.children(id);
        if (writing) verify(kind, doc, rows, data.installments());
        if (CRAFTS.equals(group)) {
            require(orders.authorized(kind, "craftName"));
            var index = craftIndex(data);
            var used = writing ? minimum(kind, id, rows) : Map.<Long,BigDecimal>of();
            // 与详情页按产出行顺序一致。导入时有下游占用的行一律排除，不得通过工作簿修改。
            doc.adjustmentCrafts = rows.stream().filter(row -> "OUTPUT".equals(row.lineType))
                    .filter(row -> used.getOrDefault(row.id, ZERO).signum() == 0)
                    .flatMap(row -> index.getOrDefault(row.id, List.of()).stream())
                    .map(row -> new Craft(null, null, row.id(), null)).toList();
            design.fillRows(kind.resource, id, CRAFTS, doc.adjustmentCrafts, Craft::id);
        } else {
            require(orders.authorized(kind, "installmentDate"));
            doc.adjustmentTerms = data.installments().stream()
                    .map(row -> new Installment(null, null, null, row.id(), null)).toList();
            design.fillRows(kind.resource, id, TERMS, doc.adjustmentTerms, Installment::id);
        }
        return doc;
    }

    /** 外发与工作簿按原单严格范围读取，不继承人员关联带来的额外查看范围。 */
    private CooperationDocument adjustmentSource(CooperationKind kind, Long id) {
        require(kind.bom() && orders.authorized(kind, "quantity") && orders.authorized(kind, "status")
                && orders.authorized(kind, "adjustmentStatus"));
        return orders.read(kind, id, false, false);
    }

    /** 仅映射已批准的稳定行键及可见动态值，不对外发送工价、付款金额、合同原文或申请历史。 */
    @Transactional(readOnly = true)
    public Map<String,Object> webhook(CooperationKind kind, Long id, Set<String> paths) {
        var doc = adjustmentSource(kind, id);
        var data = APPROVED.equals(doc.status) ? active(id) : null;
        Map<String,Object> result = new LinkedHashMap<>();
        if (paths.contains(CRAFTS) || paths.stream().anyMatch(path -> path.startsWith(CRAFTS + "."))) {
            require(orders.authorized(kind, "craftName"));
            var rows = data == null ? List.<Craft>of() : data.breakdowns().stream()
                    .flatMap(row -> row.crafts().stream()).filter(row -> row.id() != null)
                    .map(row -> new Craft(null, null, row.id(), null)).toList();
            design.fillRows(kind.resource, id, CRAFTS, rows, Craft::id);
            result.put(CRAFTS, rows);
        }
        if (paths.contains(TERMS) || paths.stream().anyMatch(path -> path.startsWith(TERMS + "."))) {
            require(orders.authorized(kind, "installmentDate"));
            var rows = data == null ? List.<Installment>of() : data.installments().stream().filter(row -> row.id() != null)
                    .map(row -> new Installment(null, null, null, row.id(), null)).toList();
            design.fillRows(kind.resource, id, TERMS, rows, Installment::id);
            result.put(TERMS, rows);
        }
        return result;
    }

    /** 获取前次完整有效拆价 -> 索引到原单行，未计价的行不生成虚拟工序。 */
    private static Map<Long, List<Craft>> craftIndex(CooperationAdjustmentBO previous) {
        // 按已审批顺序保留拆价，便于后续增量覆盖。
        var index = new LinkedHashMap<Long, List<Craft>>();
        if (previous != null) {
            // 每个原单行至多一组有效拆价。
            previous.breakdowns().forEach(row -> index.put(row.lineId(), row.crafts()));
        }
        return index;
    }

    /** 合同与费用逐项验权 -> 合并行差量 -> 在原单副本上复核 -> 冻结本次申请内容。 */
    private CooperationAdjustmentBO prepare(CooperationKind kind, CooperationDocument original,
                                             CooperationAdjustmentDTO input, Long request) {
        // 恢复上一轮有效合同，申请过程中不读取当前模板替换旧合同。
        var previous = active(original.id);
        // 未提交正文沿用上次约定，显式空文本允许清空。
        String text = previous == null ? null : previous.contractText();
        // 没有分期时为空数组，与显式清空沿用相同校验。
        List<Installment> payments = previous == null ? List.of() : previous.installments();
        // 只保存审批时需复核的真实变动列。
        var changed = new LinkedHashSet<String>();
        if (input.contractText() != null) {
            // 已审合同正文走原单修改字段权限。
            editable(kind, "contractText");
            if (!Objects.equals(input.contractText(), text)) changed.add("contractText");
            text = input.contractText();
        }
        if (input.installments() != null) {
            // 分期是整组替换，不可修改无权金额和备注。
            editable(kind, PAYMENT_FIELDS.toArray(String[]::new));
            require(orders.authorized(kind, "totalAmount"));
            var owned = keys(payments);
            payments = input.installments().stream().map(term -> new Installment(term.date(), term.amount(),
                    term.note(), bind(term, owned), term.rowExtensions())).toList();
        }
        // 新的单头只用于试算，申请阶段不允许把费用或数价写回原单。
        var target = new CooperationDocument();
        BeanUtils.copyProperties(original, target);
        if (input.extraFee() != null) {
            // 费用与工序调价共享独立动作授权，字段仍独立。
            orders.require(kind, "price");
            editable(kind, "extraFee");
            if (!equal(original.extraFee, input.extraFee())) changed.add("extraFee");
            target.extraFee = input.extraFee();
        }
        // 原单锁定后查询工作副本，提交阶段不持久化这些行。
        var rows = orders.children(original.id);
        // 绕过本次未提交的行，无论其扩展字段如何均予以保留。
        var current = craftIndex(previous);
        // 行变动只允许数量、单价和拆价。
        var deltas = changes(kind, original.id, rows, input.lines(), changed, current);
        // 两个分组均保留上一版未改动的行值。工序按全部产出行一起保存，不能覆盖其他产出行。
        var oldCrafts = craftIndex(previous).values().stream().flatMap(List::stream).toList();
        var crafts = current.values().stream().flatMap(List::stream).toList();
        freeze(kind, original.id, request, CRAFTS, oldCrafts, crafts, changed);
        freeze(kind, original.id, request, TERMS, previous == null ? List.of() : previous.installments(), payments, changed);
        check(!changed.isEmpty(), "请至少调整一项加工内容");
        // 原因本身没有业务效果，但所有审批人均需可见。
        changed.add("adjustmentReason");
        // 必须对调整后的整单试算，不能只检查发生变动的行。
        verify(kind, target, rows, payments);
        // 当前生效工序需覆盖未变动行，下一轮申请可直接沿用。
        var breakdowns = current.entrySet().stream().map(e -> new Breakdown(e.getKey(), e.getValue())).toList();
        return new CooperationAdjustmentBO(text, payments, deltas, original.extraFee, target.extraFee,
                original.totalAmount, target.totalAmount, changed, breakdowns);
    }

    /**
     * 验权和锁单 -> 排除未决申请 -> 试算并冻结差量 -> 只推进原单版本并登记申请。
     *
     * @param kind 原单类别
     * @param input 原单版本与拟调整值
     * @return 新申请主键
     * @throws BusinessException 原单失效、重复申请或任一约束未满足时回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(CooperationKind kind, CooperationAdjustmentDTO input) {
        // 当前版本只能有一笔待审申请，原单锁保护跨端并发。
        var original = parent(kind, input.id(), "adjust");
        check(APPROVED.equals(original.status) && Objects.equals(original.version, input.version()),
                "只允许调整当前版本的已审加工单，请刷新");
        // 原因独立授权，防止有动作权但不能填写原因的角色提交。
        editable(kind, "adjustmentReason");
        check(!adjustments.exists(Wrappers.lambdaQuery(CooperationAdjustment.class)
                .eq(CooperationAdjustment::getDocumentId, original.id)
                .eq(CooperationAdjustment::getStatus, PENDING)), "当前加工单已有待审调整");
        // 提交阶段只写申请，原单头承载乐观锁及操作审计。
        var entry = new CooperationAdjustment();
        entry.id = ids.nextLongId();
        entry.documentId = original.id;
        entry.status = PENDING;
        entry.reason = input.reason().strip();
        entry.version = 1;
        // 完成试算后才校验会话并推进原单版本。
        entry.adjustmentData = prepare(kind, original, input, entry.id);
        orders.persist(kind, original, APPROVED);
        // 绑定更新后的单据版本，避免以后审批时应用到已变更的原单。
        entry.documentVersion = original.version;
        check(adjustments.insert(entry) == 1, "提交调整失败，请刷新后重试");
        audit.record(original, "adjust", APPROVED);
        log.info("已提交加工单调整，单据 {} 申请 {}", original.id, entry.id);
        return entry.id.toString();
    }

    /** 重读原单和占用 -> 比对申请前值 -> 对目标值重新审核 -> 仅更新本次变动行，扩展明细保持不动。 */
    private void apply(CooperationKind kind, CooperationDocument doc, CooperationAdjustmentBO data) {
        // 拒绝把旧方案套用到其他金额版本的原单。
        check(equal(doc.extraFee, data.oldExtraFee()) && equal(doc.totalAmount, data.oldTotalAmount()),
                "加工单金额已变化，请驳回并重新申请");
        // 待审期间仍允许正常收发和办理采购，本次以审批时点重新汇总。
        var rows = orders.children(doc.id);
        // 原单主键与明细主键联合约束。
        var byId = rows.stream().collect(Collectors.toMap(CooperationLine::getId, Function.identity()));
        // 领退料和入退库合并净占用，含有效通知和采购。
        var used = minimum(kind, doc.id, rows);
        // 只有发生拆价变动的行才需锁定拆价，其他行可继续保留原工序。
        var previous = craftIndex(active(doc.id));
        for (var delta : data.lines()) {
            // 前值不一致则不能覆盖已执行变动。
            var row = byId.get(delta.lineId());
            check(row != null && equal(row.quantity, delta.oldQuantity()) && equal(row.price, delta.oldPrice()),
                    "加工明细已变化，请驳回并重新申请");
            // 审批时既复核已执行下限，也复核拆价合计。
            validateLimit(delta, used.getOrDefault(row.id, ZERO),
                    Boolean.TRUE.equals(delta.craftPatch())
                            || !sameCrafts(previous.getOrDefault(row.id, List.of()), delta.crafts()));
            craftPrice(delta.crafts(), delta.price());
            row.quantity = delta.quantity();
            row.price = delta.price();
        }
        // 采用审批记录中的费用，重算产出金额并复核分期及预付下限。
        doc.extraFee = data.extraFee();
        verify(kind, doc, rows, data.installments());
        check(equal(doc.totalAmount, data.totalAmount()), "加工单试算金额已变化，请重新申请");
        // 首次写入前复核等待行锁期间的会话、授权及原单版本，明细保存失败时随事务回滚。
        orders.persist(kind, doc, APPROVED);
        for (var delta : data.lines()) {
            // 清空读取的旧时间，让审计填充器在实际审批成功时写入当前时间。
            var row = byId.get(delta.lineId());
            row.setUpdateTime(null);
            // 原行主键不变，特别保留动态字段、来源和已记账的下游价格。
            check(lines.updateById(row) == 1, "加工明细已变化，请刷新");
        }
    }

    /**
     * 锁定单头 -> 读取该单待审申请 -> 通过时按最新下限重新校验，驳回时跳过试算 -> 原子推进申请与原单版本。
     *
     * @param kind 加工单类别
     * @param input 明确指定原单版本与待审申请
     * @param approve 是否通过
     * @return 已办理的申请主键
     * @throws BusinessException 重复决策、版本不符或审批校验失败时整笔回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String decide(CooperationKind kind, CooperationAdjustmentDTO.Decision input, boolean approve) {
        // 两种决策均要求独立审核权限，客户端不能传入任意目标状态。
        var doc = parent(kind, input.id(), "approveAdjustment");
        require(orders.authorized(kind, "adjustmentReason"));
        check(APPROVED.equals(doc.status) && Objects.equals(doc.version, input.version()),
                "原加工单状态或版本已变化，请刷新");
        // 申请查询始终受已授权的原单约束，拒绝跨单替换申请主键。
        var entry = adjustments.selectOne(Wrappers.lambdaQuery(CooperationAdjustment.class)
                .eq(CooperationAdjustment::getDocumentId, doc.id)
                .eq(CooperationAdjustment::getId, input.adjustmentId())
                .eq(CooperationAdjustment::getStatus, PENDING));
        check(entry != null && Objects.equals(entry.documentVersion, doc.version), "申请已处理或原单版本不符，请刷新");
        if (approve) {
            // 审核要求变动列可见，驳回不改变数价，因此不阻塞已失效来源的退出。
            require(canApprove(kind, entry));
            apply(kind, doc, entry.adjustmentData);
            // 只有本次实际修改了动态值才发布，历史旧版无动态快照不会误清原单。
            var extra = entry.adjustmentData.changedFields().stream()
                    .filter(key -> key.startsWith("ext_")).collect(Collectors.toSet());
            if (!extra.isEmpty()) design.publishRowSnapshot(kind.resource, doc.id, entry.id, extra);
        } else {
            // 驳回只推进原单版本，复用同一套会话和数据范围校验。
            orders.persist(kind, doc, APPROVED);
        }
        // 仅更新状态、版本和审计字段，合同及差量保持原样。
        var state = new CooperationAdjustment();
        state.id = entry.id;
        state.version = entry.version;
        state.status = approve ? APPROVED : "REJECTED";
        check(adjustments.updateById(state) == 1, "申请已处理，请刷新");
        // 日志不写入正文、金额、工序及分期详情。
        audit.record(doc, approve ? "approveAdjustment" : "rejectAdjustment", APPROVED);
        log.info("加工单调整已处理，单据 {} 申请 {} 状态 {}", doc.id, entry.id, state.status);
        return entry.id.toString();
    }
}
