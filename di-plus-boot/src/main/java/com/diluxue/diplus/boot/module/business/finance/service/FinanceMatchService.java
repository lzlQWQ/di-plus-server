package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceExcelVO;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceMatchDao;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceMatch;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.MatchStatus;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status.POSTED;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status.REVERSED;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.*;

/**
 * 异常费用挂账、预收和预付核销。双方均已入账，匹配只改变未核金额，绝不新增收付款流水。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class FinanceMatchService {
    /** 候选按单号搜索，单次至多展示百条。 */
    private static final int LIMIT = 100;
    /** 草稿、已确认均占用额度，撤回和作废仅留历史。 */
    private static final List<String> RESERVED = List.of(MatchStatus.DRAFT.name(), MatchStatus.CONFIRMED.name());
    /** 用于计算和选择的字段缺任意一项，不能借余额或候选反推。 */
    private static final List<String> REQUIRED = List.of("matchTargetId", "matchAmount", "matchStatus", "matchRemaining");
    /** URL 动作名固定映射到角色操作，不接受自由权限标识。 */
    private static final Map<String,String> OPERATIONS = Map.of("confirm", "matchConfirm", "withdraw", "matchWithdraw", "void", "matchVoid");
    private final FinanceService finance;
    private final FinanceSources sources;
    private final FinanceDocumentDao documents;
    private final FinanceMatchDao matches;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;

    /** 校验该类单据的查询、核销及双方可见字段，原币合计含行组与金额授权。 */
    private boolean visible(FinanceKind k) {
        return visible(k, finance, fields);
    }

    /** 未结构成与原单核销页必须复用相同的双方授权，不允许借余额推断隐藏的核销。 */
    static boolean visible(FinanceKind k, FinanceService finance, FieldAccess fields) {
        return !k.cash() && (!k.statement() || finance.authorized(k,"settled"))
                && granted(k.permission + "query") && granted(k.permission + "matchQuery")
                && finance.authorized(k, "number") && finance.authorized(k, "status")
                && finance.authorized(k, "partnerId") && finance.authorized(k, "currencyId")
                && finance.authorized(k, "totalAmount")
                && REQUIRED.stream().allMatch(key -> fields.canView(k.resource, key));
    }

    /** 按方向建立所属单据条件，两个主键均来自已校验的单据。 */
    private static LambdaQueryWrapper<FinanceMatch> related(FinanceKind k, Collection<Long> ids) {
        check(!ids.isEmpty(), "请先选择往来单据");
        var q = Wrappers.lambdaQuery(FinanceMatch.class);
        return k.matchSource() ? q.in(FinanceMatch::getSourceId, ids) : q.in(FinanceMatch::getTargetId, ids);
    }

    /** 草稿和已确认占用必须参与冲销控制，即使操作者不能查看对方单据。 */
    static LambdaQueryWrapper<FinanceMatch> active(FinanceKind k, Collection<Long> ids) {
        return related(k, ids).in(FinanceMatch::getStatus, RESERVED);
    }

    /** 正数费用已通过原单过账。转单仅重新分配付款资格，不改变账面应付。 */
    static boolean surcharge(FinanceDocument source) {
        return FinanceKind.payableexpense.name().equals(source.kind) && source.totalAmount.signum() > 0;
    }

    /** 同一核销在发起侧始终占额。正向加费确认后扩大目标可付金额，草稿不产生付款资格。 */
    static BigDecimal targetClaim(boolean surcharge, FinanceMatch row) {
        if (!surcharge) return row.amount;
        return MatchStatus.CONFIRMED.name().equals(row.status) ? row.amount.negate() : BigDecimal.ZERO;
    }

    /** 核销与普通收付款共用一套符号规则，不能因查看人、入口或部门不同而释放下游金额。 */
    static Map<Long,BigDecimal> claims(FinanceKind k, Collection<Long> ids, Long excluding,
                                       FinanceDocumentDao documents, FinanceMatchDao matches) {
        var q = active(k, ids).ne(excluding != null, FinanceMatch::getId, excluding)
                .select(FinanceMatch::getSourceId, FinanceMatch::getTargetId, FinanceMatch::getAmount, FinanceMatch::getStatus);
        var rows = matches.selectList(q);
        var additions = new HashSet<Long>();
        if (k.payable && !k.matchSource() && !rows.isEmpty()) {
            var keys = rows.stream().map(FinanceMatch::getSourceId).distinct().toList();
            var fees = documents.selectList(Wrappers.lambdaQuery(FinanceDocument.class).select(FinanceDocument::getId)
                    .in(FinanceDocument::getId, keys).eq(FinanceDocument::getKind, FinanceKind.payableexpense.name())
                    .gt(FinanceDocument::getTotalAmount, BigDecimal.ZERO));
            for (var fee : fees) additions.add(fee.id);
        }
        var totals = new HashMap<Long,BigDecimal>();
        for (var row : rows) {
            if (k.matchSource()) totals.merge(row.sourceId, row.amount, BigDecimal::add);
            else totals.merge(row.targetId, targetClaim(additions.contains(row.sourceId), row), BigDecimal::add);
        }
        return totals;
    }

    /** 计算可用额仅使用行金额和当前单据标识，不返回其他部门的单号或明细。 */
    private Map<Long, BigDecimal> occupied(FinanceKind k, Collection<Long> ids, Long excluding) {
        if (ids.isEmpty()) return Map.of();
        var totals = claims(k, ids, excluding, documents, matches);
        // 另一条扣减路径是普通收付款，所有部门的草稿、审核、过账都应占用。
        if (!k.matchSource() || k == FinanceKind.payableexpense) finance.cashOccupied(k, ids).forEach((id, value) -> totals.merge(id, value, BigDecimal::add));
        return totals;
    }

    /** 额度以已过账原币绝对额计，应收核销不接受负数目标。 */
    static BigDecimal available(FinanceDocument doc, Map<Long, BigDecimal> used) {
        if (!POSTED.name().equals(doc.status)) return BigDecimal.ZERO;
        var k = FinanceKind.valueOf(doc.kind);
        if (k.statement() && !Boolean.TRUE.equals(doc.settled)) return BigDecimal.ZERO;
        var limit = k.payable ? doc.totalAmount.abs() : doc.totalAmount.max(BigDecimal.ZERO);
        return limit.subtract(used.getOrDefault(doc.id, BigDecimal.ZERO));
    }

    /** 对象须同身份且同主键。币种按已入账的币种编码跨汇率期间匹配。 */
    static boolean sameAccount(FinanceDocument a, FinanceDocument b) {
        return a.partnerType.equals(b.partnerType) && a.partnerId.equals(b.partnerId)
                && a.currencyCode.equals(b.currencyCode);
    }

    /** 查询已授权双方共用的往来对象、币种，不借联动接口传递其他科目或账户资料。 */
    private void references(FinanceKind kind, FinanceDocument doc) {
        if (kind.externalOrigin() || doc.advanceSalesId != null || kind == FinanceKind.payableexpense) permit(finance.statementReadable(kind, doc));
        permit(sources.names(kind, "partnerId", doc.partnerType, List.of(doc.partnerId), false).containsKey(doc.partnerId));
        permit(sources.names(kind, "currencyId", null, List.of(doc.currencyId), false).containsKey(doc.currencyId));
    }

    /** 只按服务端固定的另一侧类别和授权范围查询，不能用传入主键跨模块探测。 */
    private LambdaQueryWrapper<FinanceDocument> query(FinanceKind kind, FinanceDocument doc, boolean display) {
        var q = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, kind.name())
                .eq(FinanceDocument::getPartnerId, doc.partnerId).eq(FinanceDocument::getPartnerType, doc.partnerType)
                .eq(FinanceDocument::getCurrencyCode, doc.currencyCode);
        return display ? scopes.read(q, kind.scope, FinanceDocument::getDepartmentId)
                : scopes.query(q, kind.scope, FinanceDocument::getDepartmentId);
    }

    /** 按双边数据范围和来源币种回查关联单据。授权不足的历史行不返回任何关联信息。 */
    private Map<Long,FinanceDocument> counterparts(FinanceKind k, FinanceDocument doc, Set<Long> ids, boolean export) {
        var result = new HashMap<Long,FinanceDocument>();
        if (ids.isEmpty()) return result;
        for (var kind : k.counterparts()) {
            if (!visible(kind) || (export && !granted(kind.permission + "export"))) continue;
            var others = documents.selectList(query(kind, doc, !export).in(FinanceDocument::getId, ids));
            var currencies = sources.names(kind, "currencyId", null, others.stream().map(d -> d.currencyId).distinct().toList(), false);
            for (var other : others) {
                if (currencies.containsKey(other.currencyId) && (!(kind.externalOrigin() || other.advanceSalesId != null || kind == FinanceKind.payableexpense)
                        || finance.statementReadable(kind, other))) result.put(other.id, other);
            }
        }
        return result;
    }

    /** 加载当前单据和另一侧可见单据 -> 区分已确认及预占 -> 裁剪备注及审计时间。 */
    @Transactional(readOnly=true)
    public FinanceVO.MatchPage page(FinanceKind k, Long id) {
        return readPage(k, id, false);
    }

    /** 双侧独立复核导出权和原始记录范围 -> 按已授权字段输出整单可见关联。 */
    @Transactional(readOnly=true)
    public FinanceExcelVO export(FinanceKind k, Long id) {
        finance.require(k, "export");
        var view = readPage(k, id, true);
        var rows = new ArrayList<Map<String,String>>();
        for (var row : view.list()) {
            // 工作表不包含行主键、版本、人员标识或任何未授权金额。
            var cells = new LinkedHashMap<String,String>();
            cells.put("来源类型", FinanceKind.valueOf(row.sourceKind()).title);
            cells.put("来源单号", row.sourceNumber());
            cells.put("来源可用额", row.sourceRemaining());
            cells.put("目标类型", FinanceKind.valueOf(row.targetKind()).title);
            cells.put("目标单号", row.targetNumber());
            cells.put("目标可用额", row.remaining());
            cells.put("核销金额", row.amount());
            cells.put("核销状态", MatchStatus.valueOf(row.status()).getDesc());
            if (row.remark() != null) cells.put("核销备注", row.remark());
            rows.add(cells);
        }
        var columns = rows.stream().flatMap(row -> row.keySet().stream()).distinct()
                .map(key -> new DynamicColumn(key, rows.stream().<Object>map(row -> row.get(key)).toList())).toList();
        return new FinanceExcelVO(rows, columns);
    }

    /** 展示与导出复用关联投影，人员关联增加的只读范围仅用于页面展示。 */
    private FinanceVO.MatchPage readPage(FinanceKind k, Long id, boolean export) {
        permit(visible(k));
        var doc = finance.read(k, id, false, !export);
        check(POSTED.name().equals(doc.status) || REVERSED.name().equals(doc.status), "请先过账再查看核销");
        references(k, doc);
        permit(!k.statement() || finance.statementReadable(k, doc));
        var rows = matches.selectList(related(k, List.of(id)).orderByDesc(FinanceMatch::getId));
        var keys = new HashSet<Long>();
        for (var row : rows) keys.add(k.matchSource() ? row.targetId : row.sourceId);
        var others = counterparts(k, doc, keys, export);
        var used = occupied(k, List.of(id), null);
        // 发起侧需要知道目标可用额，用于编辑时计算本行可重新分配的金额。
        var otherUsed = occupied(k.counterparts().getFirst(), others.keySet(), null);
        var targetUsed = k.matchSource() ? otherUsed : used;
        var sourceUsed = k.matchSource() ? used : otherUsed;
        var list = new ArrayList<FinanceVO.Match>();
        for (var row : rows) {
            var source = k.matchSource() ? doc : others.get(row.sourceId);
            var target = k.matchSource() ? others.get(row.targetId) : doc;
            if (source == null || target == null) continue;
            var sourceKind = FinanceKind.valueOf(source.kind);
            var targetKind = FinanceKind.valueOf(target.kind);
            boolean remark = fields.canView(sourceKind.resource, "matchRemark") && fields.canView(targetKind.resource, "matchRemark");
            list.add(new FinanceVO.Match(row.id.toString(), row.version,
                    source.id.toString(), source.kind, source.number, source.version,
                    target.id.toString(), target.kind, target.number, target.version,
                    row.amount.toPlainString(), available(source, sourceUsed).toPlainString(),
                    available(target, targetUsed).toPlainString(), row.status,
                    remark ? row.remark : null,
                    finance.authorized(sourceKind, "createTime") && finance.authorized(targetKind, "createTime") ? row.getCreateTime() : null,
                    finance.authorized(sourceKind, "updateTime") && finance.authorized(targetKind, "updateTime") ? row.getUpdateTime() : null));
        }
        return new FinanceVO.MatchPage(doc.version, available(doc, used).toPlainString(), list);
    }

    /** 校验新增核销的目标和金额写权，不能以选项接口绕过新增限制。 */
    private void canAdd(FinanceKind kind) {
        finance.require(kind, "matchAdd");
        permit(fields.canEdit(kind.resource + "Create", "matchTargetId") && fields.canEdit(kind.resource + "Create", "matchAmount"));
    }

    /** 同币种同对象下按单号检索尚可核销的已过账目标。 */
    @Transactional(readOnly=true)
    public List<FinanceVO.Match> candidates(FinanceKind k, Long id, String keyword) {
        permit(k.matchSource() && visible(k));
        canAdd(k);
        var doc = finance.read(k, id, false, false);
        references(k, doc);
        var sourceRemaining = available(doc, occupied(k, List.of(id), null));
        if (!POSTED.name().equals(doc.status) || sourceRemaining.signum() <= 0) return List.of();
        boolean addition = surcharge(doc);
        var result = new ArrayList<FinanceVO.Match>();
        String term = StringUtils.trimToNull(keyword);
        for (var kind : k.counterparts()) {
            if (!visible(kind)) continue;
            // 采用主键游标，避免首批均已核销时无法选择后续单据。
            Long before = null;
            while (result.size() < LIMIT) {
                var q = query(kind, doc, false).eq(FinanceDocument::getStatus, POSTED.name())
                        .eq(kind.statement(), FinanceDocument::getSettled, true)
                        .like(term != null, FinanceDocument::getNumber, term)
                        .gt(!kind.payable || k == FinanceKind.prepayment || addition, FinanceDocument::getTotalAmount, BigDecimal.ZERO)
                        .lt(before != null, FinanceDocument::getId, before).orderByDesc(FinanceDocument::getId);
                var batch = documents.selectPage(new Page<>(1, LIMIT, false), q).getRecords();
                if (batch.isEmpty()) break;
                var currencies = sources.names(kind, "currencyId", null, batch.stream().map(d -> d.currencyId).distinct().toList(), false);
                var used = occupied(kind, batch.stream().map(d -> d.id).toList(), null);
                for (var target : batch) {
                    var remaining = available(target, used);
                    if ((!addition && remaining.signum() <= 0) || !currencies.containsKey(target.currencyId)
                            || kind.statement() && !finance.statementReadable(kind, target)) continue;
                    result.add(new FinanceVO.Match(null, null, doc.id.toString(), doc.kind, doc.number, doc.version,
                            target.id.toString(), target.kind, target.number, target.version,
                            null, sourceRemaining.toPlainString(), remaining.toPlainString(), null, null, null, null));
                    if (result.size() == LIMIT) break;
                }
                if (batch.size() < LIMIT) break;
                before = batch.getLast().id;
            }
        }
        return result;
    }

    /** 固定来源先锁、目标后锁，避免并发跨来源抢占同一目标。 */
    private FinanceDocument lockTarget(FinanceKind k, FinanceDocument source, Long targetId) {
        for (var kind : k.counterparts()) {
            if (!visible(kind)) continue;
            var q = query(kind, source, false).eq(FinanceDocument::getId, targetId);
            if (!documents.exists(q)) continue;
            var target = finance.read(kind, targetId, true, false);
            permit(sameAccount(source, target) && k.counterparts().contains(FinanceKind.valueOf(target.kind)));
            check(POSTED.name().equals(source.status) && POSTED.name().equals(target.status), "核销双方须均已过账");
            permit(!kind.statement() || finance.statementReadable(kind, target));
            check(!kind.statement() || Boolean.TRUE.equals(target.settled), "请先结算对账单");
            references(k, source);
            references(kind, target);
            return target;
        }
        permit(false);
        throw new IllegalStateException("核销目标不可用");
    }

    /** 排除本行原预占后，双边可分配额度均不得透支。 */
    private void verifyLimit(FinanceDocument doc, FinanceMatch row) {
        var used = occupied(FinanceKind.valueOf(doc.kind), List.of(doc.id), row.id);
        check(row.amount.signum() > 0 && row.amount.compareTo(available(doc, used)) <= 0, "核销金额超过可用额，请刷新后重试");
    }

    /** 写入关系 -> 两端推进版本并分别留痕，任何环节失败均回滚。 */
    private String persistMatch(FinanceDocument source, FinanceDocument target, FinanceMatch row, String action) {
        if (RESERVED.contains(row.status)) {
            verifyLimit(source, row);
            boolean addition = surcharge(source);
            if (addition || FinanceKind.prepayment.name().equals(source.kind))
                check(target.totalAmount.signum() > 0, "预付款及加费仅可核销正额应付单据");
            if (!addition) verifyLimit(target, row);
        } else if (surcharge(source) && MatchStatus.WITHDRAWN.name().equals(row.status)) {
            // 去掉本行确认的加费后要能覆盖全部付款、预付抵扣和扣费草稿。
            var used = occupied(FinanceKind.valueOf(target.kind), List.of(target.id), row.id);
            check(available(target, used).signum() >= 0, "加费已用于付款或抵扣，请先撤销相关业务");
        }
        var sourceKind = FinanceKind.valueOf(source.kind);
        var targetKind = FinanceKind.valueOf(target.kind);
        // 原单版本也参与乐观锁，防止旧页面重复提交占用。
        finance.persist(sourceKind, source, source.status);
        finance.persist(targetKind, target, target.status);
        // 确认及草稿修改只能从草稿发起，撤回只能从已确认发起；MP 同时校验原版本。
        var prior = MatchStatus.WITHDRAWN.name().equals(row.status) ? MatchStatus.CONFIRMED : MatchStatus.DRAFT;
        int changed = row.id == null ? matches.insert(row) : matches.update(row, Wrappers.lambdaUpdate(FinanceMatch.class)
                .eq(FinanceMatch::getId, row.id).eq(FinanceMatch::getStatus, prior.name()));
        check(changed == 1, "核销记录已变化，请刷新后重试");
        finance.record(source, action, source.status);
        finance.record(target, action, target.status);
        return row.id.toString();
    }

    /** 核验双侧授权和版本 -> 仅允许编辑草稿 -> 预占双方金额。 */
    @Transactional(rollbackFor=Exception.class, isolation=Isolation.READ_COMMITTED)
    public String save(FinanceKind kind, FinanceUpdateDTO.Match input, boolean add) {
        permit(kind.matchSource() && visible(kind));
        if (add) {
            canAdd(kind);
            check(input.id() == null && input.version() == null && input.amount() != null, "新增核销请填写金额，不可指定行号或版本");
        } else {
            finance.require(kind, "matchUpdate");
            check(input.id() != null && input.version() != null, "修改核销请提供原记录和版本");
        }
        // 关联主键只用于核对，不允许编辑时改挂到其他记录。
        var source = finance.read(kind, input.sourceId(), true, false);
        var target = lockTarget(kind, source, input.targetId());
        check(source.version.equals(input.sourceVersion()) && target.version.equals(input.targetVersion()), "关联单据已变更，请刷新");
        var row = add ? new FinanceMatch() : matches.selectById(input.id());
        if (add) {
            row.sourceId = source.id;
            row.targetId = target.id;
            row.status = MatchStatus.DRAFT.name();
            row.version = 0;
        } else {
            permit(row != null && source.id.equals(row.sourceId) && target.id.equals(row.targetId));
            check(input.version().equals(row.version) && MatchStatus.DRAFT.name().equals(row.status), "仅可修改当前版本的核销草稿");
        }
        String resource = kind.resource + (add ? "Create" : "");
        boolean changed = false;
        if (input.amount() != null) {
            permit(fields.canEdit(resource, "matchAmount"));
            changed = add || input.amount().compareTo(row.amount) != 0;
            row.amount = input.amount();
        }
        if (input.remark() != null) {
            permit(fields.canEdit(resource, "matchRemark") && fields.canView(kind.resource, "matchRemark")
                    && fields.canView(FinanceKind.valueOf(target.kind).resource, "matchRemark"));
            var value = StringUtils.trimToNull(input.remark());
            changed |= !Objects.equals(value, row.remark);
            row.remark = value;
        }
        check(changed, "核销草稿没有变化");
        return persistMatch(source, target, row, add ? "新增核销·" : "修改核销·");
    }

    /** 核销流转只允许三个显式边，撤回与作废均不得再次参与确认。 */
    static MatchStatus nextMatch(String status, String action) {
        if (MatchStatus.DRAFT.name().equals(status)) {
            if ("confirm".equals(action)) return MatchStatus.CONFIRMED;
            if ("void".equals(action)) return MatchStatus.VOID;
        }
        if (MatchStatus.CONFIRMED.name().equals(status) && "withdraw".equals(action)) return MatchStatus.WITHDRAWN;
        check(false, "当前核销状态不允许此操作");
        throw new IllegalStateException("不支持的核销操作");
    }

    /** 校验动作、关联方向及双边原始范围 -> 版本控制下确认、撤回或作废。 */
    @Transactional(rollbackFor=Exception.class, isolation=Isolation.READ_COMMITTED)
    public String transition(FinanceKind kind, String action, FinanceUpdateDTO.Transition input) {
        permit(kind.matchSource() && visible(kind) && OPERATIONS.containsKey(action));
        finance.require(kind, OPERATIONS.get(action));
        // 首次查询仅定位锁，不能用未校验记录生成响应。
        var row = matches.selectById(input.id());
        permit(row != null);
        var source = finance.read(kind, row.sourceId, true, false);
        var target = lockTarget(kind, source, row.targetId);
        // 行版本由数据库更新条件再次确认。状态变化不会改变双方主键。
        check(row.version.equals(input.version()), "核销记录已变化，请刷新后重试");
        var next = nextMatch(row.status, action);
        // 记账流水和核销均以秒为最小粒度；同秒确认后立即撤回不产生有效区间。
        if (next == MatchStatus.CONFIRMED) row.confirmedTime = DateUtil.now().withNano(0);
        if (next == MatchStatus.WITHDRAWN) row.withdrawnTime = DateUtil.now().withNano(0);
        row.status = next.name();
        return persistMatch(source, target, row, next.getDesc() + "核销·");
    }
}
