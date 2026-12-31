package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.*;
import com.diluxue.diplus.base.module.support.datachangelog.constant.*;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.dao.*;
import com.diluxue.diplus.boot.module.business.order.dao.OrderInstallmentDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderInstallmentEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.*;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceVO;
import com.diluxue.diplus.boot.module.business.finance.voucher.service.VoucherService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Partner;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status.*;

/**
 * 应收与应付内部台账。业务入口、行身份、对象和币种由服务端复核，不调用任何资金通道。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FinanceService {
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private ReceivableService receivables;

    @Autowired
    @Lazy
    private VoucherService voucherService;

    /** 复核来源的常规范围、金额依赖列和上游档案 -> 写操作锁单后只接受已过账原单。 */
    public FinanceDocument voucherSource(FinanceKind kind, Long id, boolean lock, boolean fromApproval, boolean splitAdjustment) {
        // 查询时也不得利用额外人员查看权作为凭证来源授权。
        permit(authorized(kind, "number") && authorized(kind, "date") && authorized(kind, "status")
                && authorized(kind, "baseAmount"));
        var document = read(kind, id, lock, false);
        // 原单被冲销后历史凭证仍可追溯，不允许重新生成。
        // 仅审核同事务生成的应付凭证草稿可在过账前创建，手工制证和凭证审核均须已过账。
        if (lock) check(POSTED.name().equals(document.status) || fromApproval && kind == FinanceKind.payablestatement
                && APPROVED.name().equals(document.status), "请先过账原单，再制证或审核凭证");
        // 截取同一次读取的应付明细，原金额需要明细、来源与调价前金额的联合授权。
        var rows = children(List.of(id));
        // 所有制证路径都复核明细关联的可见性。
        verifySources(kind, document, rows, false);
        if (splitAdjustment) {
            // 非应付单据或无原价权限不能借拆分后的分录推算调价。
            permit(kind == FinanceKind.payablestatement && authorized(kind, "originalAmount"));
            document.lines = rows;
        }
        return document;
    }

    @Autowired
    private OrderInstallmentDao installmentDao;

    private final FinanceDocumentDao documents;
    private final FinanceLineDao lines;
    private final FinanceEntryDao ledger;
    private final FinanceSources sources;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;
    private final FinanceMatchDao matches;
    private final FinanceExpenseSources expenses;
    private final StatementSources statementSources;

    /** 各单据公用的只读主表列，余额需独立查账。 */
    private static final List<String> READ_ONLY = List.of("number", "status", "totalAmount", "baseAmount",
            "createTime", "updateTime", "approveTime", "postTime", "reverseTime");
    /** 审批投影仅在对应入口生效，普通保存不得接收这些键。 */
    static List<String> reviewFields(FinanceKind k) {
        // 固定单据类型 -> 选取已注册的字段 -> 非适用入口返回空集。
        return switch (k) {
            case payableadjust -> List.of("submitTime");
            case payableexpense -> List.of("submitTime", "financeApproveTime");
            case payablestatement -> List.of("submitTime", "financeApproveTime", "managerApproveTime", "invoiceNo", "invoiceAmount", "invoiceApproveTime");
            case prepayment -> List.of("submitTime", "financeApproveTime", "managerApproveTime", "cashierApproveTime", "dueDate", "invoiceNo", "invoiceAmount", "invoiceApproveTime");
            case payout -> List.of("submitTime", "financeApproveTime", "cashierApproveTime", "dueDate", "invoiceNo", "invoiceAmount", "invoiceApproveTime");
            case receivablestatement, advance -> List.of("financeApproveTime", "invoiceNo", "invoiceAmount", "invoiceApproveTime");
            case receipt -> List.of("financeApproveTime");
            case receivableexpense -> List.of("financeApproveTime");
            default -> List.of();
        };
    }

    /** 同一对象和币种只能合计有权查看金额、身份和状态的模块。 */
    private static final List<String> BALANCE_FIELDS = List.of("balance", "totalAmount", "status", "partnerType", "partnerId", "currencyId");
    /** 通用变更记录仅展示原单操作。跨单据的核销操作另走双方授权投影。 */
    private static final List<String> DOCUMENT_ACTIONS = List.of("新建", "修改", "修改动态字段", "审核", "反审核", "作废", "过账", "冲销", "结算", "撤销结算",
            "提交", "撤回提交", "财审", "撤销财审", "主管审批", "撤销主管审批", "出纳复核", "撤销出纳复核", "登记发票", "发票审核", "撤销发票审核", "确认明细", "撤销明细确认", "批量调价", "关单", "采购付款申请", "驳回", "开票", "撤销开票");
    /** 限制每张单据可保存的最大科目明细数。 */
    private static final int MAX_DOCUMENT_LINES = 500;
    /** 表头由静态属性映射，不接收外部 SQL 表达式。 */
    private static final Map<String, SFunction<FinanceDocument, ?>> HEADERS = Map.ofEntries(
            Map.entry("settled", FinanceDocument::getSettled),
            Map.entry("number", FinanceDocument::getNumber),
            Map.entry("status", FinanceDocument::getStatus),
            Map.entry("date", FinanceDocument::getDate),
            Map.entry("partnerType", FinanceDocument::getPartnerType),
            Map.entry("exchangeRate", FinanceDocument::getExchangeRate),
            Map.entry("totalAmount", FinanceDocument::getTotalAmount),
            Map.entry("baseAmount", FinanceDocument::getBaseAmount),
            Map.entry("remark", FinanceDocument::getRemark),
            Map.entry("receiptNo", FinanceDocument::getReceiptNo),
            Map.entry("createTime", FinanceDocument::getCreateTime),
            Map.entry("updateTime", FinanceDocument::getUpdateTime),
            Map.entry("submitTime", FinanceDocument::getSubmitTime),
            Map.entry("financeApproveTime", FinanceDocument::getFinanceApproveTime),
            Map.entry("managerApproveTime", FinanceDocument::getManagerApproveTime),
            Map.entry("cashierApproveTime", FinanceDocument::getCashierApproveTime),
            Map.entry("invoiceNo", FinanceDocument::getInvoiceNo),
            Map.entry("invoiceAmount", FinanceDocument::getInvoiceAmount),
            Map.entry("invoiceApproveTime", FinanceDocument::getInvoiceApproveTime),
            Map.entry("dueDate", FinanceDocument::getDueDate),
            Map.entry("approveTime", FinanceDocument::getApproveTime),
            Map.entry("postTime", FinanceDocument::getPostTime),
            Map.entry("reverseTime", FinanceDocument::getReverseTime));

    /** 校验财务条件 -> 失败仅返回可定位的规则说明，不包含受限金额。 */
    static void check(boolean valid, String message) {
        if (!valid) {
            // 日志只使用服务端的固定规则说明。
            log.error("往来财务 - 单据校验未通过, 原因: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 区分业务错误和越权 -> 拒绝时隐藏记录是否存在。 */
    static void permit(boolean valid) {
        if (!valid) {
            // 不泄露对象与账户标识。
            log.error("往来财务 - 拒绝访问, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对财务操作、字段、记录范围及来源权限");
        }
    }

    /** 获取当前身份 -> 校验管理员或当前请求的有效操作授权。 */
    static boolean granted(String permission) {
        // 不缓存权限，开放平台与网页共享有效身份。
        var user = RequestUtil.getRequestUser();
        if (user == null) return false;
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        // 非管理账号逐项核对本次授权。
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 入口查询权 -> 独立操作授权，两者缺一不可。 */
    public void require(FinanceKind k, String action) {
        // 不按其他同表单据的授权放行。
        permit(granted(k.permission + "query") && granted(k.permission + action));
    }

    /** 固定目录 -> 当前字段 -> 明细整组或对象类型，来源标签另由档案服务核验。 */
    public boolean authorized(FinanceKind k, String key) {
        if (List.of("advanceSalesId", "contractNo", "poolClosed").contains(key))
            return k == FinanceKind.advance && fields.canView(k.resource, key);
        // 专用动作字段仅作投影，明细时间和原金额还需整组、来源及金额查看权。
        if (reviewFields(k).contains(key)) return fields.canView(k.resource, key)
                && (!"invoiceAmount".equals(key) || authorized(k, "totalAmount"));
        if (key.equals("confirmTime") || key.equals("originalAmount")) return k == FinanceKind.payablestatement
                && fields.canView(k.resource, key) && authorized(k, "sourceAmount");
        // 跨入口的独有字段不能借同名权限读取。
        if (key.equals("settled")) return k.statement() && fields.canView(k.resource, key);
        if (key.equals("sourceAmount") || key.equals("sourceRemaining"))
            return k.linked() && authorized(k, "sourceId") && authorized(k, "sourceType")
                    && authorized(k, "amount") && fields.canView(k.resource, key);
        if (!k.headers.contains(key) && !k.columns.contains(key) && !READ_ONLY.contains(key)
                && !key.equals("lines") && !key.equals("balance")) return false;
        if (FinanceExpenseSources.extra(key)) {
            return fields.canView(k.resource, key) && (FinanceExpenseSources.IMAGES.contains(key)
                    || authorized(k, "partnerId") && expenses.visible(key));
        }
        // 合计与余额还原自明细金额，必须同时具备原值的查看权限，不能借导出、筛选或通知反推。
        if (key.equals("totalAmount") && !authorized(k, "amount")) return false;
        if (key.equals("baseAmount") && (!authorized(k, "totalAmount") || !authorized(k, "exchangeRate"))) return false;
        if (key.equals("balance") && BALANCE_FIELDS.stream().filter(f -> !f.equals("balance"))
                .anyMatch(f -> !authorized(k, f))) return false;
        // 先检查整组和对应类型，再允许导出与展示指定键。
        return fields.canView(k.resource, key)
                && (!k.columns.contains(key) || fields.canView(k.resource, "lines"))
                && (!key.equals("partnerId") || fields.canView(k.resource, "partnerType"));
    }

    /** 按单据字段 -> 二次验证档案来源 -> 返回可选标签。 */
    public List<SelectOptionVO> options(FinanceKind k, String field, String partnerType, String keyword, Long selectedId) {
        // 防止用关联选项探测隐藏的往来单位。
        require(k, "query");
        permit(authorized(k, field));
        return sources.options(k, field, partnerType, keyword, selectedId);
    }

    /** 对账与分次核销以来源为粒度。不可见的下游预占同样要扣除。 */
    private Map<Long,BigDecimal> reserved(FinanceKind k, String type, Collection<Long> ids, Long excluding) {
        var used = new HashMap<Long,BigDecimal>();
        if (ids.isEmpty()) return used;
        for (var row : lines.allocations(type, ids, excluding)) used.put(row.sourceId, row.amount);
        if (k.cash()) {
            FinanceMatchService.claims(FinanceKind.valueOf(type), ids, null, documents, matches)
                    .forEach((id, amount) -> used.merge(id, amount, BigDecimal::add));
        }
        return used;
    }

    /** 财务单号全局唯一，旧核销查询可同时含多个目标类别，逐类合并收付款占用。 */
    Map<Long,BigDecimal> cashOccupied(FinanceKind k, Collection<Long> ids) {
        var result = new HashMap<Long,BigDecimal>();
        if ((k.matchSource() && k != FinanceKind.payableexpense) || k.cash() || ids.isEmpty()) return result;
        for (var type : (k.payable ? FinanceKind.payout : FinanceKind.receipt).sourceTypes()) {
            for (var row : lines.allocations(type, ids, null)) result.merge(row.sourceId, row.amount, BigDecimal::add);
        }
        return result;
    }

    /** 原单已加排他锁，任何部门的核销占用都不能绕过。 */
    private void ensureFree(FinanceKind k, FinanceDocument doc) {
        var ids = List.of(doc.id);
        check(!matches.exists(FinanceMatchService.active(k, ids)) && cashOccupied(k, ids).isEmpty(),
                "存在核销或收付款占用，请先撤销相应业务");
    }

    /**
     * 只读引用定位。执行流程：核实由来源服务返回的真实单头 -> 仅管理端会话显示字符串键 ->
     * 开放应用、无法确定入口或无父档键时省略。
     * @param origin 已经由原业务核验范围、行归属与上游字段的来源
     * @return 仅供页面取扩展列的主键，和占用及保存用的来源行键相互独立
     */
    private static String sourceDocumentId(StatementSources.Origin origin) {
        // 不能凭单号或行键推断单头。即使由管理入口代办，开放应用也不增加返回字段。
        return origin.documentId() != null && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN
                && RequestUtil.getOpenAccount() == null ? origin.documentId().toString() : null;
    }

    /** 来源额由原单提供。退货保留负号，整行已被占用时一律不可再对账。 */
    static FinanceVO.Origin quote(String type, StatementSources.Origin origin, BigDecimal used, boolean statement) {
        var amount = origin.amount().setScale(2, RoundingMode.HALF_UP);
        var left = statement && used.signum() > 0 ? BigDecimal.ZERO : amount.subtract(used);
        return new FinanceVO.Origin(type, origin.id().toString(), origin.number(), origin.version(),
                amount.toPlainString(), left.toPlainString(), null, sourceDocumentId(origin));
    }

    /** 不开放未经查询授权的目标单据，不按无权查看的结算条件提供候选。 */
    private boolean canCollect(FinanceKind target) {
        return granted(target.permission + "query") && (!target.statement() || authorized(target, "settled"))
                && List.of("number", "partnerId", "currencyId", "totalAmount", "status")
                        .stream().allMatch(key -> authorized(target, key));
    }

    /** 对账金额直接复制上游原额。上游撤权后，核销及收付款均不能借财务单号继续读取。 */
    boolean statementReadable(FinanceKind k, FinanceDocument doc) {
        if (k == FinanceKind.advance && doc.advanceSalesId != null)
            return receivables.visible(List.of(doc)).containsKey(doc.advanceSalesId);
        if (k == FinanceKind.payableexpense) {
            // 异常费用被选入付款或核销时，原费用上挂接的采购与外协也须在范围内。
            try {
                expenses.verify(doc, false, doc);
                return true;
            } catch (BusinessException unavailable) {
                return false;
            }
        }
        if (!k.externalOrigin()) return true;
        if (!canReadOriginFields(k)) return false;
        var rows = children(List.of(doc.id));
        return !rows.isEmpty() && rows.stream().allMatch(row ->
                statementOrigin(doc, row, false) != null);
    }

    /**
     * 按批复核报表来源。单头均来自调用方同一类别、同一权限范围内的结果。
     * 执行流程：普通往来复用原有引用核验 -> 关联单集中读取子表 -> 对账及预付按业务来源复核，
     * 收付款按同对象的目标财务单复核，任一来源失权就不计入该单。
     */
    Set<Long> ledgerReadable(FinanceKind kind, List<FinanceDocument> docs) {
        // 无单时不允许退化成无条件子表查询。
        if (docs.isEmpty()) return Set.of();
        if (kind == FinanceKind.advance && docs.stream().anyMatch(d -> d.advanceSalesId != null)) {
            // 预收并非全部关联销售，按当前授权批量核对，人工预收仍保留原口径。
            var sales = receivables.visible(docs);
            return docs.stream().filter(doc -> doc.advanceSalesId == null || sales.containsKey(doc.advanceSalesId))
                    .map(FinanceDocument::getId).collect(Collectors.toSet());
        }
        if (!kind.linked()) {
            // 普通调账直接读取，异常费用另由原单核实采购和外协。
            return docs.stream().filter(doc -> statementReadable(kind, doc))
                    .map(FinanceDocument::getId).collect(Collectors.toSet());
        }
        // 科目组、来源类型和具体来源均需授权。
        if (!authorized(kind, "sourceType") || !authorized(kind, "sourceId")) return Set.of();
        // 以单头为边界批量加载，不按每笔过账或冲销重复读取同一组行。
        var rows = children(docs.stream().map(FinanceDocument::getId).toList());
        var groups = rows.stream().collect(Collectors.groupingBy(FinanceLine::getDocumentId));
        // 收付款只需要确认目标是否可追溯，避免逐行重新计算与台账无关的可用额度。
        var targets = kind.cash() ? ledgerTargets(kind, rows) : Map.<Long, FinanceDocument>of();
        var allowed = new HashSet<Long>();
        for (var doc : docs) {
            // 任何关联行无法复核时，隐藏整笔记账金额。
            var linked = groups.getOrDefault(doc.id, List.of());
            if (linked.isEmpty() || linked.stream().anyMatch(row -> row.sourceId == null
                    || row.sourceType == null || !kind.sourceTypes().contains(row.sourceType))) continue;
            if (kind.externalOrigin()) {
                // 沿用原业务的出入库、仓库、采购和外协引用校验。
                if (linked.stream().allMatch(row -> statementOrigin(doc, row, false) != null)) allowed.add(doc.id);
            } else if (linked.stream().allMatch(row -> sameTarget(doc, row, targets.get(row.sourceId)))) {
                allowed.add(doc.id);
            }
        }
        return allowed;
    }

    /** 筛出收付款允许的目标种类 -> 按源类型和权限分批查单 -> 复核业务来源与币种。 */
    private Map<Long, FinanceDocument> ledgerTargets(FinanceKind kind, List<FinanceLine> rows) {
        // 同一目标有多次分批收付，只校验一次。
        var allowed = new HashMap<Long, FinanceDocument>();
        for (var type : kind.sourceTypes()) {
            // 目标白名单来自财务入口枚举，不接受任意表名。
            var target = FinanceKind.valueOf(type);
            if (!canCollect(target)) continue;
            var ids = rows.stream().filter(row -> type.equals(row.sourceType)).map(FinanceLine::getSourceId)
                    .filter(Objects::nonNull).distinct().toList();
            for (int offset = 0; offset < ids.size(); offset += MAX_DOCUMENT_LINES) {
                // 原单过账有效，已冲销目标只允许被历史冲销单追溯，逐行再验证。
                var wrapper = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, type)
                        .in(FinanceDocument::getStatus, POSTED.name(), REVERSED.name())
                        .in(FinanceDocument::getId, ids.subList(offset, Math.min(offset + MAX_DOCUMENT_LINES, ids.size())));
                var docs = documents.selectList(scopes.query(wrapper, target.scope, FinanceDocument::getDepartmentId));
                if (docs.isEmpty()) continue;
                // 目标种类限定为期初、调账、费用和对账，均不包含收付款自身，不存在循环引用。
                var currencies = sources.names(target, "currencyId", null,
                        docs.stream().map(FinanceDocument::getCurrencyId).distinct().toList(), false);
                var readable = ledgerReadable(target, docs);
                for (var doc : docs) {
                    if (readable.contains(doc.id) && currencies.containsKey(doc.currencyId)) allowed.put(doc.id, doc);
                }
            }
        }
        return allowed;
    }

    /** 复核对象与原币 -> 按历史或现行业务状态分别验证被收付的单据。 */
    private static boolean sameTarget(FinanceDocument doc, FinanceLine row, FinanceDocument target) {
        // 两类关联必须在同一种类、往来身份与币种下。
        if (target == null || !target.kind.equals(row.sourceType) || !account(doc).equals(account(target))) return false;
        // 已冲销记录允许追溯此后撤销的原单；生效记录沿用可收付目标的条件。
        return historical(doc) || POSTED.name().equals(target.status) && target.totalAmount.signum() > 0
                && (!FinanceKind.valueOf(target.kind).statement() || Boolean.TRUE.equals(target.settled));
    }

    /** 终态历史追溯不能变成可选资格。 */
    private static boolean historical(FinanceDocument doc) {
        return VOID.name().equals(doc.status) || REVERSED.name().equals(doc.status);
    }

    /** 已释放的记录仍逐字段复核来源，显示原始对账金额。 */
    private StatementSources.Origin statementOrigin(FinanceDocument doc, FinanceLine row, boolean lock) {
        if (FinanceKind.prepayment.name().equals(doc.kind))
            return statementSources.prepaymentOrigin(doc, row, lock, !lock && historical(doc));
        if (!lock && historical(doc))
            return statementSources.history(row.sourceType, doc.partnerType, doc.partnerId, doc.currencyId, row.sourceId);
        return statementSources.resolve(row.sourceType, doc.partnerType, doc.partnerId, doc.currencyId, row.sourceId, lock);
    }

    /** 同对象同币种，已过账且已完成对账结算，期初与调账按正额收付。 */
    private LambdaQueryWrapper<FinanceDocument> collectible(FinanceKind target, String partnerType,
                                                            Long partnerId, String currencyCode) {
        var q = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, target.name())
                .eq(FinanceDocument::getPartnerType, partnerType).eq(FinanceDocument::getPartnerId, partnerId)
                .eq(FinanceDocument::getStatus, POSTED.name()).eq(FinanceDocument::getCurrencyCode, currencyCode)
                .eq(target.statement(), FinanceDocument::getSettled, true)
                .gt(FinanceDocument::getTotalAmount, BigDecimal.ZERO);
        return scopes.query(q, target.scope, FinanceDocument::getDepartmentId);
    }

    /** 固定来源白名单、选单授权与主体资料复核；先校验原始值权限再显示可用余额。 */
    private void selection(FinanceKind k, String type, String partnerType, Long partnerId, Long currencyId) {
        require(k, "source");
        check(type != null && k.sourceTypes().contains(type) && validType(k, partnerType)
                && partnerId != null && currencyId != null, "请核对来源类别、对象与币种");
        permit(List.of("partnerId","currencyId","sourceType","sourceId","sourceAmount","sourceRemaining","amount")
                .stream().allMatch(key -> authorized(k, key)));
        permit(sources.names(k, "partnerId", partnerType, List.of(partnerId), false).containsKey(partnerId)
                && sources.names(k, "currencyId", null, List.of(currencyId), false).containsKey(currencyId));
    }

    /** 仅查询可带入的采购单 -> 检查分期整组和日期权限 -> 提醒计划日期，不推算单期已付金额。 */
    List<FinanceVO.Origin> installmentDates(String type, List<FinanceVO.Origin> options) {
        // 候选已按采购记录范围、同户同币、状态和可用余额过滤。
        if (options.isEmpty() || !List.of("FABRIC_PURCHASE", "ACCESSORY_PURCHASE").contains(type)) return options;
        var resource = OrderKind.valueOf(type).resource;
        if (!authorized(FinanceKind.prepayment, "dueDate") || !fields.canView(resource, "installments")
                || !fields.canView(resource + "Installment", "payDate")) return options;
        var ids = options.stream().map(row -> Long.valueOf(row.sourceId())).toList();
        var dates = installmentDao.selectList(Wrappers.lambdaQuery(OrderInstallmentEntity.class)
                .select(OrderInstallmentEntity::getOrderId, OrderInstallmentEntity::getPayDate)
                .in(OrderInstallmentEntity::getOrderId, ids).isNotNull(OrderInstallmentEntity::getPayDate)
                .orderByAsc(OrderInstallmentEntity::getPayDate));
        // 不返回期号、金额、比例和备注，同一计划日只显示一次。
        var today = DateUtil.today();
        var hints = new HashMap<Long, Set<String>>();
        for (var row : dates) {
            var date = row.getPayDate();
            hints.computeIfAbsent(row.getOrderId(), ignored -> new LinkedHashSet<>())
                    .add(date + (date.isAfter(today) ? "" : "（已到期）"));
        }
        return options.stream().map(row -> {
            var hint = hints.get(Long.valueOf(row.sourceId()));
            return hint == null ? row : new FinanceVO.Origin(row.sourceType(), row.sourceId(), row.sourceLabel(),
                    row.sourceVersion(), row.sourceAmount(), row.sourceRemaining(), String.join("、", hint));
        }).toList();
    }

    /** 批量扣减全部有效占用，仅输出仍可使用的来源。 */
    private List<FinanceVO.Origin> candidates(FinanceKind k, String type, List<StatementSources.Origin> options) {
        var used = reserved(k, type, options.stream().map(StatementSources.Origin::id).toList(), null);
        return options.stream().map(v -> quote(type, v, used.getOrDefault(v.id(), BigDecimal.ZERO), k.statement()))
                .filter(v -> k.statement() ? new BigDecimal(v.sourceRemaining()).signum() != 0
                        : new BigDecimal(v.sourceRemaining()).signum() > 0).limit(100).toList();
    }

    /** 从来源单据挑选待对账或待核销行。输入按字面匹配，已占满的财务单据不会阻挡下一页。 */
    @Transactional(readOnly = true)
    public List<FinanceVO.Origin> origins(FinanceKind k, String type, String partnerType, Long partnerId,
                                          Long currencyId, String keyword) {
        selection(k, type, partnerType, partnerId, currencyId);
        if (k.externalOrigin()) {
            var rows = candidates(k, type, statementSources.options(type, partnerType, partnerId, currencyId, keyword));
            return k == FinanceKind.prepayment ? installmentDates(type, rows) : rows;
        }
        return cashOptions(k, type, partnerType, partnerId, currencyId, keyword, false);
    }

    /** 按原范围分批读取，工作簿使用精确单号。 */
    private List<FinanceVO.Origin> cashOptions(FinanceKind k, String type, String partnerType, Long partnerId,
                                             Long currencyId, String keyword, boolean exact) {
        var target = FinanceKind.valueOf(type);
        permit(canCollect(target));
        var code = sources.currencyCode(currencyId);
        var result = new ArrayList<FinanceVO.Origin>();
        for (int i = 1; result.size() < 100; i++) {
            var q = collectible(target, partnerType, partnerId, code);
            if (exact) q.eq(FinanceDocument::getNumber, keyword);
            else if (keyword != null && !keyword.isBlank()) q.like(FinanceDocument::getNumber,
                    keyword.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"));
            q.orderByDesc(FinanceDocument::getCreateTime, FinanceDocument::getId);
            var batch = documents.selectPage(new Page<>(i, 100, false), q).getRecords();
            if (batch.isEmpty()) break;
            var currencies = sources.names(target, "currencyId", null,
                    batch.stream().map(d -> d.currencyId).collect(Collectors.toSet()), false);
            result.addAll(candidates(k, type, batch.stream().filter(d -> currencies.containsKey(d.currencyId) && statementReadable(target, d))
                    .map(d -> new StatementSources.Origin(d.id, d.number, d.totalAmount, d.version)).toList()));
            if (batch.size() < 100) break;
        }
        return result.stream().limit(100).toList();
    }

    /** 整单导入只认已解析出唯一身份的来源业务号，保存阶段会再次加锁核验。 */
    FinanceVO.Origin importOrigin(FinanceKind k, String type, String number, Map<String,String> head) {
        var partner = head.get("partnerType");
        var id = (Long) parse(Long.class, head.get("partnerId"), "partnerId");
        var currency = (Long) parse(Long.class, head.get("currencyId"), "currencyId");
        if (type == null || !k.sourceTypes().contains(type) || id == null || currency == null || !validType(k, partner)) return null;
        selection(k, type, partner, id, currency);
        if (k.externalOrigin()) {
            var row = statementSources.find(type, partner, id, currency, number);
            return row == null ? null : candidates(k, type, List.of(row)).stream().findFirst().orElse(null);
        }
        return cashOptions(k, type, partner, id, currency, number, true).stream().findFirst().orElse(null);
    }

    /** 按当前业务类别复核来源字段 -> 同时检查往来方、币种及明细组。 */
    private boolean canReadOriginFields(FinanceKind k) {
        return authorized(k, "sourceType") && authorized(k, "sourceId")
                && authorized(k, "partnerId") && authorized(k, "currencyId");
    }

    /** 按正式范围定位来源。锁定时复核原状态，读取时无授权的引用直接隐藏。 */
    private FinanceVO.Origin resolve(FinanceKind k, FinanceDocument doc, FinanceLine row, boolean lock) {
        String type = row.sourceType;
        if (type == null || row.sourceId == null || !k.sourceTypes().contains(type)) return null;
        StatementSources.Origin origin;
        boolean history = !lock && historical(doc);
        if (k.externalOrigin()) {
            origin = statementOrigin(doc, row, lock);
        } else {
            var target = FinanceKind.valueOf(type);
            if (!canCollect(target)) return null;
            if (lock && documents.lock(type, row.sourceId, resolver.resolve(target.scope)) == null) return null;
            var code = lock ? sources.currencyCode(doc.currencyId) : doc.currencyCode;
            var q = collectible(target, doc.partnerType, doc.partnerId, code);
            if (history) {
                q = scopes.query(Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, type)
                        .eq(FinanceDocument::getPartnerId, doc.partnerId).eq(FinanceDocument::getPartnerType, doc.partnerType)
                        .eq(FinanceDocument::getCurrencyCode, code).in(FinanceDocument::getStatus, POSTED.name(), REVERSED.name()),
                        target.scope, FinanceDocument::getDepartmentId);
            }
            var d = documents.selectOne(q.eq(FinanceDocument::getId, row.sourceId));
            if (d == null || !statementReadable(target, d) || !sources.names(target, "currencyId", null, List.of(d.currencyId), false).containsKey(d.currencyId)) return null;
            origin = new StatementSources.Origin(d.id, d.number, d.totalAmount, d.version);
        }
        if (origin == null) return null;
        if (history) return new FinanceVO.Origin(type, row.sourceId.toString(), origin.number(), origin.version(),
                (k.statement() ? Objects.requireNonNullElse(row.originalAmount, row.amount) : origin.amount()).toPlainString(),
                "0.00", null, sourceDocumentId(origin));
        // 校验当前单据及编辑草稿时加回本单，其余页面显示实际可用额。
        var used = reserved(k, type, List.of(row.sourceId), lock || DRAFT.name().equals(doc.status) ? doc.id : null);
        return quote(type, origin, used.getOrDefault(origin.id(), BigDecimal.ZERO), k.statement());
    }

    /** 按统一键序锁定来源，避免两张草稿并发消费同一额度。 */
    private void verifyOrigins(FinanceKind k, FinanceDocument doc, List<FinanceLine> rows, boolean active) {
        permit(List.of("sourceType","sourceId","sourceAmount","sourceRemaining","amount")
                .stream().allMatch(key -> authorized(k, key)));
        var keys = new HashSet<List<Object>>();
        for (var row : rows) {
            check(row.sourceType != null && k.sourceTypes().contains(row.sourceType) && row.sourceId != null,
                    "请选择有效来源");
            check(keys.add(List.of(row.sourceType, row.sourceId)), "同一来源只能填写一行");
        }
        for (var row : rows.stream().sorted(Comparator.comparing(FinanceLine::getSourceType)
                .thenComparing(FinanceLine::getSourceId)).toList()) {
            var origin = resolve(k, doc, row, active);
            permit(origin != null);
            if (active) validateAllocation(k, row, origin);
        }
    }

    /** 对账必须整行，普通收付款允许分批但不得超过可用余额。 */
    static void validateAllocation(FinanceKind k, FinanceLine row, FinanceVO.Origin origin) {
        check(row.sourceVersion == null || row.sourceVersion.equals(origin.sourceVersion()), "来源版本已变更，请刷新");
        var remaining = new BigDecimal(origin.sourceRemaining());
        // 调价只影响本次应付款，锁定和释放始终按原来源整行金额计算。
        var reservedAmount = row.originalAmount == null ? row.amount : row.originalAmount;
        if (k.statement()) check(remaining.signum() != 0 && reservedAmount.compareTo(remaining) == 0, "请按未占用来源的整行金额对账");
        else check(row.amount.signum() > 0 && row.amount.compareTo(remaining) <= 0,
                k == FinanceKind.prepayment ? "预付金额超过来源可用额" : "收付款超过来源可用额");
    }

    /** 核对本单和有效往来对象，候选同时受来源查询和原始记录范围约束。 */
    public List<SelectOptionVO> expenseOptions(FinanceKind k, String key, String partnerType, Long partnerId,
                                                Long processId, String keyword, Long selectedId) {
        require(k, "query");
        permit(k == FinanceKind.payableexpense && partnerId != null && authorized(k, key)
                && FinanceExpenseSources.applicable(key, partnerType));
        if (processId != null) permit("processInId".equals(key) && authorized(k, "processId"));
        permit(sources.options(k, "partnerId", partnerType, null, partnerId).stream()
                .anyMatch(row -> partnerId.equals(row.getValue())));
        return expenses.options(key, partnerType, partnerId, processId, keyword, selectedId);
    }

    /** 整单导入仅接受单号和文件名。调用者先按当前用户的新增权限检查可填列。 */
    String resolveExpense(String key, String value, Map<String,String> changes) {
        return expenses.resolve(key, value, changes);
    }

    /** 核验本单和明细组 -> 再按来源档案的可见字段带出科目。 */
    public FinanceVO.Subject partnerSubject(FinanceKind k, Long id, String partnerType) {
        require(k, "query");
        permit(authorized(k, "partnerId") && authorized(k, "subjectId"));
        return sources.partnerSubject(k, id, partnerType);
    }

    /** 限定类型和主键 -> 写入时先在普通范围锁定 -> 读取时仅展示可使用人员扩展范围。 */
    FinanceDocument read(FinanceKind k, Long id, boolean lock, boolean display) {
        // 锁定、外发和展示的额外查看权分开处理。
        require(k, "query");
        if (lock) permit(documents.lock(k.name(), id, resolver.resolve(k.scope)) != null);
        // 同表记录不可错用另一模块的范围。
        var q = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, k.name()).eq(FinanceDocument::getId, id);
        // 锁定后重查原值，用于版本和合并校验。
        var doc = documents.selectOne(display ? scopes.read(q, k.scope, FinanceDocument::getDepartmentId)
                : scopes.query(q, k.scope, FinanceDocument::getDepartmentId));
        permit(doc != null);
        return doc;
    }

    /** 受控表头 -> 来源键复核 -> 动态字段及日期 -> 稳定排序后按当前范围计数。 */
    private LambdaQueryWrapper<FinanceDocument> query(FinanceKind k, FinanceQueryDTO input, boolean display) {
        // 导出和分页共用完全相同的过滤条件。
        require(k, "query");
        var q = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, k.name());
        // 受控字段不能用于无权限筛选或排序。
        applyHeaders(k, input, q, display);
        // 到期以业务时区当天为界，在分页、计数和导出前统一过滤。
        if (Boolean.TRUE.equals(input.getPendingOnly()) || Boolean.TRUE.equals(input.getDueOnly())) {
            permit((k == FinanceKind.prepayment || k == FinanceKind.payout) && authorized(k, "status"));
            q.in(FinanceDocument::getStatus, DRAFT.name(), APPROVED.name());
            if (Boolean.TRUE.equals(input.getDueOnly())) {
                permit(authorized(k, "dueDate"));
                q.le(FinanceDocument::getDueDate, DateUtil.today());
            }
        }
        // 关联键必须回到允许查询的档案，而非仅按任意 ID 过滤。
        if (input.getPartnerType() != null && !input.getPartnerType().isBlank()) {
            permit(authorized(k, "partnerType") && validType(k, input.getPartnerType()));
            q.eq(FinanceDocument::getPartnerType, input.getPartnerType());
        }
        if (input.getPartnerId() != null) {
            permit(authorized(k, "partnerId") && validType(k, input.getPartnerType())
                    && sources.names(k, "partnerId", input.getPartnerType(), Set.of(input.getPartnerId()), false).containsKey(input.getPartnerId()));
            q.eq(FinanceDocument::getPartnerId, input.getPartnerId());
        }
        if (input.getCurrencyId() != null) {
            permit(authorized(k, "currencyId") && sources.names(k, "currencyId", null,
                    Set.of(input.getCurrencyId()), false).containsKey(input.getCurrencyId()));
            q.eq(FinanceDocument::getCurrencyId, input.getCurrencyId());
        }
        // 账户仅限预收、预付、收款、付款，其他模块不得借筛选条件匹配记录数。
        if (input.getAccountId() != null) {
            permit(authorized(k, "accountId") && sources.names(k, "accountId", null,
                    Set.of(input.getAccountId()), false).containsKey(input.getAccountId()));
            q.eq(FinanceDocument::getAccountId, input.getAccountId());
        }
        // 单号用字面条件，日期包含首尾两日。
        if (input.getKeyword() != null && !input.getKeyword().isBlank()) {
            permit(authorized(k, "number"));
            q.like(FinanceDocument::getNumber, input.getKeyword().trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"));
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            permit(authorized(k, "status"));
            q.eq(FinanceDocument::getStatus, input.getStatus());
        }
        if (input.getStartDate() != null || input.getEndDate() != null) {
            permit(authorized(k, "date"));
            check(input.getStartDate() == null || input.getEndDate() == null || !input.getEndDate().isBefore(input.getStartDate()),
                    "日期区间无效");
            q.ge(input.getStartDate() != null, FinanceDocument::getDate, input.getStartDate())
                    .le(input.getEndDate() != null, FinanceDocument::getDate, input.getEndDate());
        }
        // 动态筛选先于总数、分页和导出。
        design.restrict(q, k.resource, input.getExtensionFilter());
        q.orderByDesc(FinanceDocument::getCreateTime, FinanceDocument::getId);
        return scoped(k, q, display);
    }

    /** 关联本人只扩充页面可读范围，批量导出与隐藏金额预检必须按同一授权口径。 */
    private LambdaQueryWrapper<FinanceDocument> scoped(FinanceKind k, LambdaQueryWrapper<FinanceDocument> q,
                                                        boolean display) {
        return display ? scopes.read(q, k.scope, FinanceDocument::getDepartmentId)
                : scopes.query(q, k.scope, FinanceDocument::getDepartmentId);
    }

    /** 表头白名单和权限 -> 中文名称匹配所有对应编码 -> 其他列及排序使用公共表头能力。 */
    private void applyHeaders(FinanceKind k, FinanceQueryDTO input, LambdaQueryWrapper<FinanceDocument> q, boolean display) {
        // 先验证整体请求，避免重复的枚举条件被拆分后逃过校验。
        PageUtil.validateHeaders(input);
        if (input.getHeaderSort() != null) permit(authorized(k, input.getHeaderSort().getField()));
        // 分批导出会再次使用原始条件，不在原 DTO 中替换用户提交的中文。
        var ordinary = new FinanceQueryDTO();
        ordinary.setHeaderSort(input.getHeaderSort());
        var filters = new ArrayList<PageParam.HeaderFilter>();
        if (input.getHeaderFilters() != null) for (var filter : input.getHeaderFilters()) {
            String field = filter.getField();
            permit(authorized(k, field));
            // 中文模糊匹配可能对应多个状态，如“已”对应已审核、已过账、已冲销和已作废。
            String text = filter.getValue().strip();
            if (field.equals("status")) {
                var codes = Arrays.stream(Status.values()).filter(s -> s.title.contains(text) || s.name().contains(text))
                        .map(Status::name).toList();
                q.in(FinanceDocument::getStatus, codes.isEmpty() ? List.of("") : codes);
            } else if (field.equals("settled")) {
                var flags = new ArrayList<Boolean>();
                if ("已结算".contains(text) || "true".equals(text) || "1".equals(text)) flags.add(true);
                if ("未结算".contains(text) || "false".equals(text) || "0".equals(text)) flags.add(false);
                if (flags.isEmpty()) q.isNull(FinanceDocument::getSettled);
                else q.in(FinanceDocument::getSettled, flags);
            } else if (field.equals("partnerType")) {
                var codes = Arrays.stream(Partner.values()).filter(p -> p.title.contains(text) || p.name().contains(text))
                        .map(Partner::name).toList();
                q.in(FinanceDocument::getPartnerType, codes.isEmpty() ? List.of("") : codes);
            } else {
                filters.add(filter);
            }
        }
        // 已撤权的原单不得借合计金额的排序或过滤探测。
        if ((k.linked() || k == FinanceKind.advance) && (ordinary.getHeaderSort() != null
                && Set.of("totalAmount","baseAmount","invoiceAmount").contains(ordinary.getHeaderSort().getField())
                || filters.stream().anyMatch(filter -> Set.of("totalAmount","baseAmount","invoiceAmount").contains(filter.getField())))) {
            var all = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, k.name());
            var groups = documents.selectList(scoped(k, all, display)).stream()
                    .collect(Collectors.groupingBy(FinanceDocument::getPartnerType));
            var hidden = new ArrayList<Long>();
            for (var group : groups.values()) {
                var labels = labels(k, group, List.of("partnerId", "currencyId"));
                // 按当前授权复核来源，避免每张预收都查询一次客户和明细。
                if (k == FinanceKind.advance || k.cash()) {
                    // 收付款与预收需回到原来源，未授权的金额不得借排序反推。
                    var readable = ledgerReadable(k, group);
                    for (var doc : group) if (!readable.contains(doc.id)
                            || !labels.getOrDefault("partnerId", Map.of()).containsKey(doc.partnerId)
                            || !labels.getOrDefault("currencyId", Map.of()).containsKey(doc.currencyId)) hidden.add(doc.id);
                } else for (var doc : group) if (!amountVisible(k, doc, labels)) hidden.add(doc.id);
            }
            if (!hidden.isEmpty()) q.notIn(FinanceDocument::getId, hidden);
        }
        // 非枚举列保留统一转义与字段映射。
        ordinary.setHeaderFilters(filters);
        PageUtil.applyHeaders(ordinary, q, HEADERS);
    }

    /** 头部按相同对象类型批量校验标签，避免逐单查询，也防止供应商和工厂同键串用。 */
    private Map<String,Map<Long,String>> labels(FinanceKind k, List<FinanceDocument> group, List<String> keys) {
        var result = new HashMap<String,Map<Long,String>>();
        for (var key : keys) {
            if (!key.endsWith("Id") || FinanceExpenseSources.extra(key) || !authorized(k, key)) continue;
            var ids = group.stream().map(d -> (Long) new BeanWrapperImpl(d).getPropertyValue(key))
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            result.put(key, sources.names(k, key, group.getFirst().partnerType, ids, false));
        }
        return result;
    }

    /** 列表回显、排序和表头筛选都须保留对象与币种可见性，不能用行数判断隐藏金额。 */
    private boolean amountVisible(FinanceKind k, FinanceDocument doc, Map<String,Map<Long,String>> labels) {
        return labels.getOrDefault("partnerId", Map.of()).get(doc.partnerId) != null
                && labels.getOrDefault("currencyId", Map.of()).get(doc.currencyId) != null
                && statementReadable(k, doc);
    }

    /** 先分页 -> 批量解析主表字段、标签及可见余额。 */
    @Transactional(readOnly = true)
    public FinanceVO.Listing page(FinanceKind k, FinanceQueryDTO input) {
        // 防止负页长绕过分页限制。
        check(input.getPageNum() > 0 && input.getPageSize() > 0, "请输入有效页码和每页条数");
        var page = documents.selectPage(new Page<>(input.getPageNum(), input.getPageSize()), query(k, input, true));
        return new FinanceVO.Listing(page.getTotal(), project(k, page.getRecords(), false, false).stream().map(FinanceVO::new).toList());
    }

    /** 读取完整筛选范围 -> 每批解析关联及行值 -> 按单消费，超限立即停止后续查询。 */
    @Transactional(readOnly = true)
    public void exportRows(FinanceKind k, FinanceQueryDTO input, Consumer<Map<String, Object>> consume) {
        // 检查整单导出动作，不接受页码缩窄范围。
        require(k, "export");
        // 限制中间批次的单据数，按单最多 500 行计算，原始明细最多暂存 25,000 行。
        final int batchSize = 50;
        // 同一事务内采用稳定顺序分批，任一工作表超限时回调抛错，中止后续查询。
        for (int i = 1; ; i++) {
            var batch = documents.selectPage(new Page<>(i, batchSize, false), query(k, input, false)).getRecords();
            project(k, batch, true, false).forEach(consume);
            if (batch.size() < batchSize) return;
        }
    }

    /** 原单展示范围 -> 按本单和来源权限裁剪明细。 */
    @Transactional(readOnly = true)
    public Map<String, Object> detail(FinanceKind k, Long id) {
        // 展示允许已获授的关联人员查看。
        var doc = read(k, id, false, true);
        // 应收、应付对账详情复用本次核验结果，导出、通知、余额汇总和写操作仍走原有独立核验。
        var rows = k.statement() && authorized(k, "lines") ? children(List.of(doc.id)) : null;
        return project(k, List.of(doc), true, false, rows).getFirst();
    }

    /** 通知使用原始范围 -> 已引用的关联档案不可见时整单拒发。 */
    @Transactional(readOnly = true)
    public Map<String, Object> snapshot(FinanceKind k, Long id) {
        // 不把额外人员查看权转为外发权。
        return project(k, List.of(read(k, id, false, false)), true, true).getFirst();
    }

    /** 仅按已授权父单查询 -> 以稳定行序排列。 */
    List<FinanceLine> children(List<Long> ids) {
        // 主键由上游受控查询产生，空列表不得退化为全表读取。
        if (ids.isEmpty()) return List.of();
        return lines.selectList(Wrappers.lambdaQuery(FinanceLine.class).in(FinanceLine::getDocumentId, ids)
                .orderByAsc(FinanceLine::getDocumentId, FinanceLine::getSeq));
    }

    /** 对象身份、主键和跨期币种编码 -> 同组余额键。 */
    private static List<Object> account(FinanceDocument doc) {
        // 同名供应商和加工厂各自记账。
        return List.of(doc.partnerType, doc.partnerId, doc.currencyCode);
    }

    /** 过滤不可见对象和币种 -> 各来源模块独立授权汇总 -> 按方向合并。 */
    private Map<List<Object>, BigDecimal> balances(FinanceKind k, List<FinanceDocument> docs) {
        // 金额与余额独立授权，缺一项则不允许用合计反推。
        var values = new HashMap<List<Object>, BigDecimal>();
        if (docs.isEmpty() || !BALANCE_FIELDS.stream().allMatch(key -> authorized(k, key))) return values;
        // 有权但暂无过账时应显示零余额。
        docs.forEach(d -> values.put(account(d), BigDecimal.ZERO));
        for (var source : FinanceKind.values()) {
            // 禁止仅凭当前模块的查询权汇总其他模块的往来。
            if (source.payable != k.payable || !granted(source.permission + "query")
                    || !BALANCE_FIELDS.stream().allMatch(key -> authorized(source, key))) continue;
            // 已入账对账单必须保留上游可见性，不能凭其他模块的余额反推被隐藏的销售或结算金额。
            if (source.linked() || source == FinanceKind.advance || source == FinanceKind.payableexpense) {
                var q = Wrappers.lambdaQuery(FinanceDocument.class).eq(FinanceDocument::getKind, source.name())
                        .eq(FinanceDocument::getStatus, POSTED.name())
                        .in(FinanceDocument::getPartnerId, docs.stream().map(d -> d.partnerId).distinct().toList())
                        .in(FinanceDocument::getCurrencyCode, docs.stream().map(d -> d.currencyCode).distinct().toList());
                // 仅关联销售的预收需要重新核对销售单可见性。
                if (source == FinanceKind.advance) q.isNotNull(FinanceDocument::getAdvanceSalesId);
                // 同对象同币种一次取齐来源，不逐笔查询上游销售。
                var posted = documents.selectList(scopes.query(q, source.scope, FinanceDocument::getDepartmentId));
                // 收付款、异常费用与预收预付全部重验来源，任何一张不可读都不能透过同户余额反推。
                var readable = ledgerReadable(source, posted);
                for (var d : posted) {
                    var account = account(d);
                    if (values.containsKey(account) && !readable.contains(d.id)) values.remove(account);
                }
            }
            // 每种单据分别应用其自身部门和创建人范围。
            for (var v : documents.balances(source.name(), docs, resolver.resolve(source.scope))) {
                values.computeIfPresent(account(v), (key, existing) -> existing.add(v.totalAmount));
            }
        }
        return values;
    }

    /** 读取授权字段 -> 关联主键和名称同时可见才输出 -> 金额按十进制文本返回。 */
    private Map<String, Object> visible(FinanceKind k, Object row, List<String> keys,
                                        Map<String, Map<Long, String>> labels, boolean strict) {
        // 只读模型由受控列生成，不直接序列化含敏感信息的实体。
        var result = new LinkedHashMap<String, Object>();
        var bean = new BeanWrapperImpl(row);
        result.put("id", bean.getPropertyValue("id").toString());
        for (var key : keys) {
            // 未授权列不输出键。
            if (!authorized(k, key)) continue;
            if ("sourceId".equals(key)) continue;
            var value = bean.getPropertyValue(key);
            if (value == null) continue;
            if (key.endsWith("Id")) {
                // 发送通知时引用失效不能以空值降级。
                var label = labels.getOrDefault(key, Map.of()).get(value);
                if (strict) permit(label != null);
                if (label == null) continue;
                result.put(key.substring(0, key.length() - 2) + "Name", label);
            }
            // 不丢失长整数和十进制精度。
            result.put(key, value instanceof BigDecimal n ? n.toPlainString() : value.toString());
        }
        return result;
    }

    /** 分票时保留可直接筛选的有序票号。旧单票不参与拆分。 */
    private static final String INVOICE_SEPARATOR = "、";

    /** 原单上锁后按整单登记，单据内去重，负向账单按原币绝对额核对。 */
    static void splitInvoice(FinanceDocument doc, List<FinanceUpdateDTO.InvoicePart> parts) {
        var numbers = new LinkedHashSet<String>();
        var amounts = new ArrayList<BigDecimal>();
        for (var part : parts) {
            check(numbers.add(part.invoiceNo().strip()), "同一单据不能重复登记相同票号");
            amounts.add(part.invoiceAmount().setScale(2, RoundingMode.UNNECESSARY));
        }
        // 不允许通过分票改变往来金额，避免按票分别四舍五入产生尾差。
        var total = amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        check(total.compareTo(doc.totalAmount.abs()) == 0, "分票金额之和须等于原币合计绝对值");
        doc.invoiceNo = String.join(INVOICE_SEPARATOR, numbers);
        doc.invoiceAmount = total;
        doc.invoiceAmounts = amounts;
    }

    /** 只解释有独立金额数组的分票。读取和审票时校验票号配对及金额完整性。 */
    static List<FinanceUpdateDTO.InvoicePart> invoiceParts(FinanceDocument doc) {
        if (doc.invoiceAmounts == null) return List.of();
        check(doc.invoiceNo != null && doc.invoiceAmount != null, "分票登记不完整");
        String[] numbers = doc.invoiceNo.split(INVOICE_SEPARATOR, -1);
        check(numbers.length == doc.invoiceAmounts.size() && numbers.length > 1
                && new HashSet<>(Arrays.asList(numbers)).size() == numbers.length, "分票票号与金额不匹配");
        var parts = new ArrayList<FinanceUpdateDTO.InvoicePart>();
        var total = BigDecimal.ZERO;
        for (int index = 0; index < numbers.length; index++) {
            var amount = doc.invoiceAmounts.get(index);
            check(!numbers[index].isBlank() && amount != null && amount.signum() > 0, "分票号码或金额无效");
            total = total.add(amount);
            parts.add(new FinanceUpdateDTO.InvoicePart(numbers[index], amount));
        }
        check(total.compareTo(doc.invoiceAmount) == 0 && total.compareTo(doc.totalAmount.abs()) == 0,
                "分票金额与原单不一致");
        return parts;
    }

    /** 批量准备档案标签 -> 裁剪单头 -> 按需填充授权明细和动态值。 */
    private List<Map<String, Object>> project(FinanceKind k, List<FinanceDocument> docs, boolean detail, boolean strict) {
        return project(k, docs, detail, strict, null);
    }

    /** 对账详情先按行核验全部原单 -> 仅整单通过时按本次明细主键回显已授权结果。 */
    private List<Map<String, Object>> project(FinanceKind k, List<FinanceDocument> docs, boolean detail, boolean strict,
                                              List<FinanceLine> detailRows) {
        if (docs.isEmpty()) return List.of();
        // 方法级局部值，不在不同用户、单据或请求间保留来源信息。
        var detailOrigins = new HashMap<Long, FinanceVO.Origin>();
        // 开放通知必须同时验证原始来源，不能使用历史回显作为授权依据。
        if (strict) verifySources(k, docs.getFirst(), children(List.of(docs.getFirst().id)), false);
        // 以对象类别隔离同一个主键在不同档案下的标签。
        var byType = docs.stream().collect(Collectors.groupingBy(FinanceDocument::getPartnerType));
        var result = new HashMap<Long, Map<String, Object>>();
        var hidden = new HashSet<Long>();
        var keys = new ArrayList<>(k.headers);
        // 异常费用来源需要同对象核验，图片需使用文件服务；两者一律不直接投影原始主键。
        keys.removeIf(FinanceExpenseSources::extra);
        keys.addAll(READ_ONLY);
        keys.addAll(reviewFields(k));
        // 一次读取本页预收来源，失权时不返回来源或单据金额。
        var sales = k == FinanceKind.advance && docs.stream().anyMatch(d -> d.advanceSalesId != null)
                ? receivables.visible(docs) : Map.<Long, String>of();
        // 按当前页复核收付款的全部来源，对不可见的目标同时隐藏票面金额与合计。
        var cashVisible = k.cash() ? ledgerReadable(k, docs) : Set.<Long>of();
        if (k.statement()) keys.add("settled");
        design.fill(k.resource, docs);
        for (var group : byType.values()) {
            // 每一类对象集中查询一次来源，不按单头逐条访问。
            var labels = labels(k, group, k.headers);
            for (var d : group) {
                // 版本为写入定位条件，扩展字段由设计模块单独裁剪。
                var out = visible(k, d, keys, labels, strict);
                if (d.advanceSalesId != null && sales.containsKey(d.advanceSalesId)) {
                    out.put("advanceSalesId", d.advanceSalesId.toString());
                    out.put("advanceSalesName", sales.get(d.advanceSalesId));
                    if (authorized(k, "contractNo")) out.put("contractNo", d.contractNo);
                }
                // 与列表保持相同的对象、币种、来源和明细授权。任一行不可见时整单隐藏金额。
                boolean originHidden = false;
                if (detailRows != null) {
                    originHidden = !out.containsKey("partnerId") || !out.containsKey("currencyId")
                            || !canReadOriginFields(k) || detailRows.isEmpty();
                    for (var row : detailRows) {
                        if (originHidden) break;
                        // 使用原有可用额计算、草稿排除和历史追溯逻辑，避免回显时再次逐笔查库存与结算。
                        var origin = resolve(k, d, row, false);
                        if (origin == null) originHidden = true;
                        else detailOrigins.put(row.id, origin);
                    }
                } else if (k.externalOrigin()) {
                    originHidden = !amountVisible(k, d, labels);
                }
                if (originHidden || k.cash() && (!cashVisible.contains(d.id) || !out.containsKey("partnerId") || !out.containsKey("currencyId"))
                        || d.advanceSalesId != null && !sales.containsKey(d.advanceSalesId)) {
                    if (strict) permit(false);
                    hidden.add(d.id);
                    out.remove("invoiceAmount");
                    out.remove("totalAmount");
                    out.remove("baseAmount");
                }
                // 先裁剪来源金额再组合分票，不能通过子项反推被隐藏的票面金额或原单总额。
                if (d.invoiceAmounts != null && out.containsKey("invoiceNo")) {
                    out.put("invoiceSplit", true);
                    if (out.containsKey("invoiceAmount") && out.containsKey("totalAmount")) {
                        out.put("invoiceParts", invoiceParts(d));
                    }
                }
                // 内部流程提示与状态共同授权，普通单据不能借此查看新审批时间。
                if (k.payable && !k.opening && authorized(k, "status")) out.put("reviewRequired", Boolean.TRUE.equals(d.reviewRequired));
                out.put("version", d.version);
                out.put("extensions", Objects.requireNonNullElse(d.extensions, Map.of()));
                result.put(d.id, out);
            }
        }
        if (k.headers.contains("imageFileId1")) expenses.project(docs, result, strict, detail);
        // 只有两项来源均可见才能取得该账户余额。
        var amounts = balances(k, docs.stream().filter(d -> result.get(d.id).containsKey("partnerId")
                && result.get(d.id).containsKey("currencyId")).toList());
        for (var d : docs) {
            var amount = amounts.get(account(d));
            if (amount != null && !hidden.contains(d.id)) result.get(d.id).put("balance", amount.toPlainString());
        }
        if (detail && authorized(k, "lines")) {
            // 同批加载明细与科目；页面明细扩展只在单据详情和工作簿中处理。
            var rows = detailRows != null ? detailRows : children(docs.stream().map(FinanceDocument::getId).toList());
            var grouped = rows.stream().collect(Collectors.groupingBy(FinanceLine::getDocumentId));
            var labels = new HashMap<String, Map<Long, String>>();
            if (authorized(k, "subjectId")) labels.put("subjectId", sources.names(k, "subjectId", null,
                    rows.stream().map(FinanceLine::getSubjectId).collect(Collectors.toSet()), false));
            for (var d : docs) {
                var items = grouped.getOrDefault(d.id, List.of());
                design.fillRows(k.resource, d.id, "lines", items, FinanceLine::getId);
                // 行主键只在整组可见后返回。
                var linesOut = new ArrayList<Map<String, Object>>();
                for (var row : items) {
                    var out = visible(k, row, k.columns, labels, strict);
                    if (hidden.contains(d.id)) out.remove("amount");
                    if (!hidden.contains(d.id) && k.linked() && authorized(k, "sourceType") && authorized(k, "sourceId")
                            && result.get(d.id).containsKey("partnerId") && result.get(d.id).containsKey("currencyId")) {
                        // 旧单失去来源范围后不暴露跨单主键及任何可推导金额。
                        var origin = detailRows == null ? resolve(k, d, row, false) : detailOrigins.get(row.id);
                        if (origin != null) {
                            if (k == FinanceKind.payablestatement) {
                                // 调价前金额和确认时间仅随仍可见的来源返回。
                                if (row.originalAmount != null && authorized(k, "originalAmount")) out.put("originalAmount", row.originalAmount.toPlainString());
                                if (row.confirmTime != null && authorized(k, "confirmTime")) out.put("confirmTime", row.confirmTime.toString());
                            }
                            out.put("sourceId", origin.sourceId());
                            // 仅本次对账详情可使用已核实的单头，不带入导出、通知或写入请求。
                            if (detailRows != null && origin.sourceDocumentId() != null) {
                                out.put("sourceDocumentId", origin.sourceDocumentId());
                            }
                            out.put("sourceLabel", origin.sourceLabel());
                            out.put("sourceVersion", origin.sourceVersion());
                            if (authorized(k, "sourceAmount")) out.put("sourceAmount", origin.sourceAmount());
                            if (authorized(k, "sourceRemaining")) out.put("sourceRemaining", origin.sourceRemaining());
                        }
                    }
                    out.put("rowExtensions", Objects.requireNonNullElse(row.rowExtensions, Map.of()));
                    linesOut.add(out);
                }
                result.get(d.id).put("lines", linesOut);
            }
        }
        // 输出顺序使用数据库稳定排序，不能按分类重排。
        return docs.stream().map(d -> result.get(d.id)).toList();
    }

    /** 往来方向 -> 允许的来源档案类型。 */
    static boolean validType(FinanceKind k, String type) {
        // 应付只接受供应商或加工厂，应收只接受客户。
        return k.payable ? Partner.SUPPLIER.name().equals(type) || Partner.FACTORY.name().equals(type)
                : Partner.CUSTOMER.name().equals(type);
    }

    /** 解析显式输入 -> 按字段校验精度和长度 -> 不允许日期或金额被数据库截断。 */
    static Object parse(Class<?> type, String value, String key) {
        if (value == null || value.isBlank()) return null;
        // 原始值仅用于当前字段的转换，不写入日志。
        String raw = value.strip();
        try {
            if (type == Long.class) {
                long id = Long.parseLong(raw);
                check(id > 0, "档案标识无效");
                return id;
            }
            if (type == LocalDate.class) {
                var day = LocalDate.parse(raw);
                check(day.getYear() >= 1000 && day.getYear() <= 9999, "日期超出范围");
                return day;
            }
            if (type == BigDecimal.class) {
                // 拒绝科学计数法及溢出，不做隐式舍入。
                if (key.equals("amount")) check(raw.matches("-?[0-9]{1,12}(\\.[0-9]{1,2})?"), "金额最多12位整数、2位小数");
                else check(raw.matches("[0-9]{1,6}(\\.[0-9]{1,6})?"), "汇率最多6位整数、6位小数");
                return new BigDecimal(raw);
            }
            // 参考号为外部文本，保留前导零。
            check(raw.length() <= (key.equals("receiptNo") ? 80 : 500), "财务单据文本超过长度限制");
            return raw;
        } catch (DateTimeException | NumberFormatException e) {
            log.error("往来财务 - 日期或档案标识无效, 字段: {}", key);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请检查日期或档案标识");
        }
    }

    /** 区分新增填写和编辑 -> 校验白名单 -> 仅覆盖实际提交的字段。 */
    private void patch(FinanceKind k, Object target, Map<String, String> changes, boolean add) {
        // 主表与独占明细的字段不可混用。
        var keys = target instanceof FinanceDocument ? k.headers : k.columns;
        var bean = new BeanWrapperImpl(target);
        for (var change : changes.entrySet()) {
            // 只对已授权目标属性执行类型转换。
            String key = change.getKey();
            permit(keys.contains(key) && authorized(k, key) && fields.canEdit(k.resource + (add ? "Create" : ""), key));
            bean.setPropertyValue(key, parse(bean.getPropertyType(key), change.getValue(), key));
        }
    }

    /** 根据稳定主键合并原行 -> 删除时核对所有列 -> 未提交明细则整组保留。 */
    List<FinanceLine> merge(FinanceKind k, FinanceUpdateDTO input, List<FinanceLine> stored, boolean add) {
        if (input.getLines() == null) return stored;
        // 禁止通过增删整行间接修改隐藏金额。
        permit(authorized(k, "lines") && fields.canEdit(k.resource + (add ? "Create" : ""), "lines"));
        var existing = stored.stream().collect(Collectors.toMap(FinanceLine::getId, v -> v));
        var result = new ArrayList<FinanceLine>();
        for (var item : input.getLines()) {
            // 单据内每个原行只能提交一次，新行不接受伪造的主键。
            var row = new FinanceLine();
            if (item.getId() != null) {
                var old = existing.remove(item.getId());
                check(old != null, "明细重复或不属于该单据");
                BeanUtils.copyProperties(old, row);
            }
            // 原科目只在已有行中存在。仅修改原因时无需金额查看权。
            Long oldSubject = row.subjectId;
            String oldType = row.sourceType;
            Long oldId = row.sourceId;
            patch(k, row, item.getValues(), add);
            if (k.linked()) {
                row.sourceVersion = item.getSourceVersion();
                if (!Objects.equals(oldId, row.sourceId) || !Objects.equals(oldType, row.sourceType)) {
                    permit(List.of("sourceType", "sourceId", "amount").stream().allMatch(key ->
                            authorized(k, key) && fields.canEdit(k.resource + (add ? "Create" : ""), key)));
                    check(row.sourceVersion != null, "请重新选择来源并提供来源版本");
                }
            } else permit(item.getSourceVersion() == null);
            // 实际改换科目才复核金额，禁止借原行标识转移无权查看的款项。
            if (item.getId() != null && !Objects.equals(oldSubject, row.subjectId)) permit(authorized(k, "amount"));
            row.seq = result.size() + 1;
            row.rowExtensions = item.getRowExtensions();
            result.add(row);
        }
        if (!existing.isEmpty()) {
            permit(k.columns.stream().allMatch(key -> authorized(k, key) && fields.canEdit(k.resource, key)));
        }
        return result;
    }

    /** 非空和正负规则 -> 原币合计 -> 按整单汇率四舍五入到本币分。 */
    static void calculate(FinanceKind k, FinanceDocument doc, List<FinanceLine> rows) {
        // 必填字段在合并后核对，兼容仅更新备注和动态列。
        check(doc.date != null && validType(k, doc.partnerType) && doc.partnerId != null && doc.currencyId != null,
                "请填写业务日期、有效往来对象和币种");
        check(doc.exchangeRate != null && doc.exchangeRate.signum() > 0, "汇率必须大于零");
        check(!k.hasAccount() || doc.accountId != null, "请选择收付账户");
        check(!rows.isEmpty() && rows.size() <= MAX_DOCUMENT_LINES, "请提交1至500行明细");
        // 期初、调账和异常费用保留正负方向。预收预付只录正数，过账时分别扣减应收和应付。
        BigDecimal sum = BigDecimal.ZERO;
        for (var row : rows) {
            check(row.subjectId != null && row.amount != null && row.amount.signum() != 0, "请填写明细科目和非零金额");
            if (k.positiveOnly()) check(row.amount.signum() > 0, "收付金额须为正数");
            if (k.required.contains("reason")) check(row.reason != null && !row.reason.isBlank(), "请填写每行的原因");
            sum = sum.add(row.amount);
        }
        // 不允许分录合计为零或换算到本币后没有有效金额。
        check(sum.signum() != 0, "单据合计不能为零");
        doc.totalAmount = sum;
        doc.baseAmount = sum.multiply(doc.exchangeRate).setScale(2, RoundingMode.HALF_UP);
        check(doc.baseAmount.signum() != 0, "折算本币后金额为零，请检查汇率和金额");
    }
    /** 复核对象、账户与币种 -> 按主键顺序复核科目 -> 历史冲销只需档案仍可查。 */
    private void verifySources(FinanceKind k, FinanceDocument doc, List<FinanceLine> rows, boolean active) {
        verifySources(k, doc, rows, active, doc);
    }

    /** 编辑时按旧单确认原引用，避免把已结案采购单作为新来源。 */
    private void verifySources(FinanceKind k, FinanceDocument doc, List<FinanceLine> rows, boolean active, FinanceDocument old) {
        if (doc.advanceSalesId != null) receivables.verify(doc, active);
        // 任何关联来源无权时，都不允许利用历史主键改写或外发。
        for (var key : k.headers) {
            if (!key.endsWith("Id") || FinanceExpenseSources.extra(key)) continue;
            var id = (Long) new BeanWrapperImpl(doc).getPropertyValue(key);
            // 币种有效期只约束新引用。已保存记录使用当时汇率，不能因月初结转而无法审核、结算。
            boolean existingCurrency = key.equals("currencyId") && old != null && Objects.equals(old.currencyId, id);
            permit(id != null && authorized(k, key)
                    && sources.names(k, key, doc.partnerType, List.of(id), active && !existingCurrency).containsKey(id));
        }
        if (k == FinanceKind.payableexpense) expenses.verify(doc, active, old);
        if (k.linked()) verifyOrigins(k, doc, rows, active);
        // 凭证科目按整组与明细列联合授权，整单的所有科目必须命中。
        var ids = rows.stream().map(FinanceLine::getSubjectId).collect(Collectors.toCollection(TreeSet::new));
        permit(!ids.isEmpty() && authorized(k, "subjectId") && sources.names(k, "subjectId", null, ids, active).keySet().containsAll(ids));
    }

    /** 锁定原单 -> 校验状态和来源，供通用页面动态列更新调用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void verifyExtensionUpdate(FinanceKind k, Long id) {
        // 额外人员查看权不得用于通用更新。
        require(k, "update");
        if (k.linked()) require(k, "source");
        permit(authorized(k, "status"));
        var doc = read(k, id, true, false);
        check(DRAFT.name().equals(doc.status) && doc.submitTime == null, "仅未提交草稿允许维护动态字段");
        verifySources(k, doc, children(List.of(id)), true);
    }

    /** 复核原单范围和行活动权限 -> 仅已保存明细可进入动态列工作簿。 */
    @Transactional(readOnly = true)
    public FinanceDocument workbook(FinanceKind k, Long id, boolean writing) {
        // 导入预览同样使用普通写范围。
        require(k, writing ? "import" : "export");
        permit(authorized(k, "lines"));
        // 人员关联只扩充界面展示范围，不允许用明细工作簿获取不可导出的动态值。
        var doc = read(k, id, false, false);
        doc.lines = children(List.of(id));
        if (doc.advanceSalesId != null) receivables.verify(doc, false);
        if (writing) {
            // 草稿预览不写数据库，提交时重查并加锁。
            require(k, "update");
            if (k.linked()) require(k, "source");
            permit(authorized(k, "status") && fields.canEdit(k.resource, "lines"));
            check(DRAFT.name().equals(doc.status) && doc.submitTime == null, "仅未提交草稿可预览导入");
            verifySources(k, doc, doc.lines, false);
        }
        design.fillRows(k.resource, id, "lines", doc.lines, FinanceLine::getId);
        return doc;
    }

    /** 登录部门与实际范围核验 -> 初始化草稿，单号仅在业务校验通过后生成。 */
    private FinanceDocument init(FinanceKind k) {
        // 不接受客户端指定部门或创建人。
        var doc = new FinanceDocument();
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId != null, "请先配置建档部门");
        var scope = resolver.resolve(k.scope);
        permit(switch (scope.kind()) {
            case ALL, SELF, SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.kind = k.name();
        doc.status = DRAFT.name();
        doc.version = 0;
        doc.deleted = false;
        doc.settled = false;
        return doc;
    }

    /** 再验会话 -> 创建或按状态与版本更新 -> 期初占位冲突则整单回滚。 */
    void persist(FinanceKind k, FinanceDocument doc, String previous) {
        // 清空可空列时不能依赖 MP 默认忽略空值的策略。
        RequestUtil.verifyCurrentSession();
        if (previous == null) {
            check(documents.insert(doc) == 1, "新建财务单据失败");
            return;
        }
        // 数据权限、状态和乐观锁必须在同一条更新中命中。
        var q = Wrappers.lambdaUpdate(FinanceDocument.class).eq(FinanceDocument::getId, doc.id)
                .eq(FinanceDocument::getKind, k.name()).eq(FinanceDocument::getStatus, previous)
                .set(doc.remark == null, FinanceDocument::getRemark, null)
                .set(doc.receiptNo == null, FinanceDocument::getReceiptNo, null)
                .set(doc.submitTime == null, FinanceDocument::getSubmitTime, null)
                .set(doc.financeApproveTime == null, FinanceDocument::getFinanceApproveTime, null)
                .set(doc.managerApproveTime == null, FinanceDocument::getManagerApproveTime, null)
                .set(doc.cashierApproveTime == null, FinanceDocument::getCashierApproveTime, null)
                .set(doc.invoiceNo == null, FinanceDocument::getInvoiceNo, null)
                .set(doc.invoiceAmount == null, FinanceDocument::getInvoiceAmount, null)
                .set(doc.invoiceAmounts == null, FinanceDocument::getInvoiceAmounts, null)
                .set(doc.invoiceApproveTime == null, FinanceDocument::getInvoiceApproveTime, null)
                .set(doc.dueDate == null, FinanceDocument::getDueDate, null)
                .set(doc.approveTime == null, FinanceDocument::getApproveTime, null);
        if (k.headers.contains("imageFileId1")) {
            // 只有经过显式字段授权合并后的空值才会清空数据库引用。
            q.set(doc.fabricPurchaseId == null, FinanceDocument::getFabricPurchaseId, null)
                    .set(doc.accessoryPurchaseId == null, FinanceDocument::getAccessoryPurchaseId, null)
                    .set(doc.processId == null, FinanceDocument::getProcessId, null)
                    .set(doc.processInId == null, FinanceDocument::getProcessInId, null)
                    .set(doc.imageFileId1 == null, FinanceDocument::getImageFileId1, null)
                    .set(doc.imageFileId2 == null, FinanceDocument::getImageFileId2, null);
        }
        try {
            // 使用带实体更新，版本由框架原子递增。
            check(documents.update(doc, scopes.update(q, k.scope, FinanceDocument::getDepartmentId)) == 1,
                    "单据版本、状态或授权已变化，请刷新");
        } catch (DuplicateKeyException error) {
            // 唯一约束拦截并发新增的第二张有效期初，不透露其他部门的单号。
            log.error("往来财务 - 单据唯一性冲突, id: {}", doc.id);
            if (k.opening && POSTED.name().equals(doc.status)) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "该对象和币种已有生效期初，请先核对原账");
            }
            throw error;
        }
    }

    /** 比较持久化明细 -> 保存变化列与新增行 -> 按主键同步授权动态列。 */
    private boolean persistLines(FinanceKind k, Long parent, List<FinanceLine> old, List<FinanceLine> rows, boolean add) {
        // 先保留原行键，用于动态列权限和移除校验。
        var keys = rows.stream().map(FinanceLine::getId).toList();
        var original = old.stream().collect(Collectors.toMap(FinanceLine::getId, v -> v));
        var removed = original.keySet().stream().filter(id -> !keys.contains(id)).toList();
        boolean changed = !removed.isEmpty();
        if (changed) check(lines.deleteByIds(removed) == removed.size(), "单据明细已变化");
        for (var row : rows) {
            // 新行由框架分配稳定主键，原行必须能匹配到本单。
            row.documentId = parent;
            if (row.id == null) {
                row.version = 0;
                row.deleted = false;
                check(lines.insert(row) == 1, "保存财务明细失败");
                changed = true;
            } else {
                // 只改动态列无须重写原始科目和金额。
                var before = original.get(row.id);
                if (Objects.equals(before.seq, row.seq) && Objects.equals(before.subjectId, row.subjectId)
                        && Objects.equals(before.sourceId, row.sourceId) && Objects.equals(before.sourceType, row.sourceType)
                        && before.amount.compareTo(row.amount) == 0 && Objects.equals(before.reason, row.reason)) continue;
                var q = Wrappers.lambdaUpdate(FinanceLine.class).eq(FinanceLine::getId, row.id)
                        .eq(FinanceLine::getDocumentId, parent).set(row.reason == null, FinanceLine::getReason, null);
                check(lines.update(row, q) == 1, "明细版本已更新，请刷新");
                changed = true;
            }
        }
        // 先同步明细动态列，再合并静态变化标志，禁止短路跳过保存。
        return design.saveRows(k.resource, parent, "lines", rows, keys, rows.stream().map(FinanceLine::getId).toList(), add) || changed;
    }

    /**
     * 拆单前先逐行解析来源，按和合单一致的类型、数值主键顺序占用。
     * 金额、来源版本和授权仍在原单锁内复核。
     *
     * @param kind 对账或工厂预付入口
     * @param items 本批实际勾选的来源
     * @return 整批无重复的原始输入行
     */
    static List<FinanceUpdateDTO.Item> orderedSources(FinanceKind kind, List<FinanceUpdateDTO.Item> items) {
        // 先核完整批次，避免重复信息在前几张已发号后才暴露。相同数字在不同来源类型下独立。
        var ordered = new TreeMap<String, TreeMap<Long, FinanceUpdateDTO.Item>>();
        for (var item : items) {
            // 同普通保存的解析口径，前导零、正号和空格不能把一条来源拆成多个业务键。
            var type = (String) parse(String.class, item.getValues().get("sourceType"), "sourceType");
            var id = (Long) parse(Long.class, item.getValues().get("sourceId"), "sourceId");
            check(type != null && kind.sourceTypes().contains(type) && id != null, "请选择有效来源");
            check(ordered.computeIfAbsent(type, ignored -> new TreeMap<>()).putIfAbsent(id, item) == null, "同批来源重复");
        }
        return ordered.values().stream().flatMap(group -> group.values().stream()).toList();
    }

    /** 按所选来源逐行生成独立草稿，单头和扩展沿用授权值，原单统一验证来源及占用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> group(FinanceKind kind, String action, FinanceUpdateDTO input) {
        permit(kind.statement() && "group".equals(action)
                || kind == FinanceKind.prepayment && "factoryBatch".equals(action));
        check(input.getAdvanceSalesId() == null && input.getAdvanceSalesVersion() == null
                        && input.getAdvancePoolVersion() == null && input.getContractNo() == null,
                "拆单不接受预收关联字段");
        // 原单提交与批量拆单独立授权，禁止把单一图片绑定到多个单据。
        require(kind, action);
        RequestUtil.requireOpenRoute("POST /openapi/finance/" + kind.name());
        check(input.getLines() != null && !input.getLines().isEmpty() && input.getLines().size() <= 100
                && input.getId() == null && input.getVersion() == null
                && input.getValues().keySet().stream().noneMatch(FinanceExpenseSources.IMAGES::contains),
                "请使用无图片的新增草稿，最多拆分一百个来源");
        if (kind == FinanceKind.prepayment) check("FACTORY".equals(input.getValues().get("partnerType")), "批量预付款仅限加工厂来源");
        // 同一来源只能选择一次。按来源键稳定排序，避免多组并发抢占。
        var ids = new ArrayList<String>();
        for (var item : orderedSources(kind, input.getLines())) {
            // 带入经原服务逐列审核的单头、明细和扩展，单号及部门由原建单逻辑决定。
            var draft = new FinanceUpdateDTO();
            input.getValues().forEach(draft::put);
            draft.setExtensions(input.getExtensions());
            draft.setLines(List.of(item));
            ids.add(saveDraft(kind, draft, true, false));
        }
        return ids;
    }

    /** 导入动作授权 -> 同事务逐单重验并保存 -> 任一失败整批回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void saveImported(FinanceKind k, List<FinanceUpdateDTO> inputs) {
        // 复用网页新建时的原始权限与来源检查。
        require(k, "import");
        for (var input : inputs) saveDraft(k, input, true, false);
    }

    /** 先确定单头身份 -> 合并授权字段 -> 重算金额并锁来源 -> 同事务保存单据和扩展。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(FinanceKind k, FinanceUpdateDTO input, boolean add) {
        // 入口统一使用事务内保存核心，导入和单张操作共享业务规则。
        return saveDraft(k, input, add, false);
    }

    /** 仅原采购审批事务可用 -> 区分自动审核与只生成草稿的策略。 */
    String savePurchaseDraft(FinanceUpdateDTO input, boolean autoApprove) {
        // 外层 PurchasePrepayment 已限定必须存在采购事务，仍经原授权与来源校验。
        return saveDraft(FinanceKind.prepayment, input, true, autoApprove);
    }

    /** 检查授权 -> 合并原单 -> 原子保存头行和动态字段；发生任意错误时由外层事务回滚。 */
    private String saveDraft(FinanceKind k, FinanceUpdateDTO input, boolean add, boolean autoApprove) {
        // 审核状态只允许查看，普通保存不能通过字段改状态。
        require(k, add ? "add" : "update");
        if (k.linked()) require(k, "source");
        permit(authorized(k, "status"));
        check(add ? input.getId() == null && input.getVersion() == null : input.getId() != null && input.getVersion() != null,
                "请核对单据标识和版本");
        // 先锁定旧版本，新增单据使用当前人的建档部门。
        var previous = add ? null : read(k, input.getId(), true, false);
        var doc = add ? init(k) : new FinanceDocument();
        // 只有锁定原单并验证版本后，才能使用原明细作为变更基线。
        List<FinanceLine> stored;
        if (add) {
            // 必填项缺新增权须直接拒绝，不能等到必填校验才反馈。
            permit(k.required.stream().allMatch(key -> authorized(k, key) && fields.canEdit(k.resource + "Create", key)));
            stored = List.of();
        } else {
            check(DRAFT.name().equals(previous.status) && Objects.equals(previous.version, input.getVersion()), "只允许修改当前版本的草稿");
            // 改绑、删除明细前先复核原单全部来源。停用仍可回查，但已撤权时不能借换绑转移原金额。
            check(previous.submitTime == null, "请撤回提交再修改");
            stored = children(List.of(previous.id));
            if (k == FinanceKind.payablestatement) {
                // 不允许普通编辑改换已调价来源或删除已确认行。
                check(stored.stream().noneMatch(row -> row.confirmTime != null || row.originalAmount != null),
                        "请先撤销明细确认并将调价还原到原金额");
            }
            verifySources(k, previous, stored, false);
            BeanUtils.copyProperties(previous, doc);
        }
        // 主键及只读合计不在可写白名单中。
        // 标记不可由普通 DTO 写入。历史草稿及自动草稿发生实际人工变更时纳入复核。
        if (k.payable && !k.opening) doc.reviewRequired = !autoApprove;
        patch(k, doc, input.getValues(), add);
        if (input.getAdvanceSalesId() != null || input.getAdvanceSalesVersion() != null
                || input.getAdvancePoolVersion() != null || input.getContractNo() != null) {
            permit(k == FinanceKind.advance);
            receivables.bind(doc, input, add);
        }
        if (k.headers.contains("imageFileId1")) expenses.verifyUploads(doc, previous);
        var rows = merge(k, input, stored, add);
        if (k == FinanceKind.receivablestatement && rows.size() > 1 && input.getLines() != null) require(k, "group");
        // 任何重新指定对象类型的操作都须同时确认对象主键，避免无权移账。
        if (!add && !Objects.equals(previous.partnerType, doc.partnerType)) permit(input.getValues().containsKey("partnerId"));
        calculate(k, doc, rows);
        verifySources(k, doc, rows, true, previous);
        doc.currencyCode = sources.currencyCode(doc.currencyId);
        design.validateRequired(k.resource, doc, previous);
        if (add) {
            // 仅新建分配单号，主键留给明细及扩展字段。
            doc.number = numbers.generateOrderNo(k.number);
            persist(k, doc, null);
            if (doc.advanceSalesId != null) receivables.claim(doc, false);
        }
        // 同事务中先识别明细和扩展的实际差异，避免重复保存改变版本。
        boolean changed = input.getLines() != null && persistLines(k, doc.id, stored, rows, add);
        changed = design.save(k.resource, doc.id, input.getExtensions(), add) || changed;
        if (!add) {
            // 十进制比较不受提交格式尾零影响。
            if (!changed && !headChanged(k, previous, doc)) return doc.id.toString();
            persist(k, doc, DRAFT.name());
            // 额度和合同变化会使其他经办人已打开的待预收候选失效。
            if (doc.advanceSalesId != null && (previous.totalAmount.compareTo(doc.totalAmount) != 0
                    || !Objects.equals(previous.contractNo, doc.contractNo))) receivables.claim(doc, false);
        }
        if (k.headers.contains("imageFileId1")) expenses.bindUploads(doc, previous);
        record(doc, add ? "新建" : "修改", add ? null : DRAFT.name());
        log.info("往来财务 - 保存草稿, id: {}", doc.id);
        return doc.id.toString();
    }

    /** 读取可写单头属性 -> 逐项比较规范化值，避免无变化刷新版本。 */
    private boolean headChanged(FinanceKind k, FinanceDocument old, FinanceDocument doc) {
        if (!Objects.equals(old.contractNo, doc.contractNo)) return true;
        // 使用相同白名单避免把由框架填充的审计数据纳入比较。
        var left = new BeanWrapperImpl(old);
        var right = new BeanWrapperImpl(doc);
        for (var key : k.headers) {
            var before = left.getPropertyValue(key);
            var after = right.getPropertyValue(key);
            if (before instanceof BigDecimal a && after instanceof BigDecimal b && a.compareTo(b) == 0) continue;
            if (!Objects.equals(before, after)) return true;
        }
        return false;
    }

    /** 校验原状态 -> 每个动作只允许一个前置状态 -> 返回不可由客户端指定的目标状态。 */
    static Status next(String previous, String action) {
        // 过账以后的单据只能追加冲销，禁止改回草稿或删除。
        return switch (action) {
            case "approve" -> { check(DRAFT.name().equals(previous), "仅草稿可审核"); yield APPROVED; }
            case "unapprove" -> { check(APPROVED.name().equals(previous), "仅已审核单据可反审核"); yield DRAFT; }
            case "post" -> { check(APPROVED.name().equals(previous), "仅已审核单据可过账"); yield POSTED; }
            case "reverse" -> { check(POSTED.name().equals(previous), "仅已过账单据可冲销"); yield REVERSED; }
            case "void" -> { check(DRAFT.name().equals(previous), "仅草稿可作废"); yield VOID; }
            default -> {
                log.error("往来财务 - 非法流转, 原状态: {}", previous);
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "无效财务动作");
            }
        };
    }

    /** 确定往来方向 -> 预收减少应收 -> 冲销以原金额的反向值入账。 */
    static FinanceEntry entry(FinanceKind k, FinanceDocument doc, Status target) {
        check(target == POSTED || target == REVERSED, "仅过账与冲销产生流水");
        // 原币与本币必须同向，冲销不使用当前汇率。
        boolean negate = k.positiveOnly() != (target == REVERSED);
        var row = new FinanceEntry();
        row.documentId = doc.id;
        row.eventType = target.name();
        row.amount = negate ? doc.totalAmount.negate() : doc.totalAmount;
        row.baseAmount = negate ? doc.baseAmount.negate() : doc.baseAmount;
        return row;
    }

    /** 区分历史与新增 -> 检查手工提交 -> 按入口检查审批顺序和逆向阻断。 */
    static void checkPayableReview(FinanceKind k, FinanceDocument doc, Status target) {
        // 提交后按次序复核。旧单和原采购自动预付沿用独立审核、过账授权。
        if (k.payable) {
            if (target == APPROVED || target == POSTED) {
                check(!Boolean.TRUE.equals(doc.reviewRequired) || doc.submitTime != null, "请先提交应付单据");
            }
            if (target == VOID) check(doc.submitTime == null, "请先撤回提交");
            if (target == DRAFT) check(doc.financeApproveTime == null && doc.invoiceNo == null, "请先撤销财审并清除发票");
            if (target == POSTED) {
                check(doc.invoiceNo == null || doc.invoiceApproveTime != null, "请先审核已登记发票");
                if (doc.submitTime != null || doc.financeApproveTime != null) {
                    if (reviewFields(k).contains("financeApproveTime")) check(doc.financeApproveTime != null, "请先财审");
                    if (reviewFields(k).contains("managerApproveTime")) check(doc.managerApproveTime != null, "请先主管审批");
                    if (reviewFields(k).contains("cashierApproveTime")) check(doc.cashierApproveTime != null, "请先出纳复核");
                }
            }
        }
    }

    /** 独立操作授权 -> 锁单校验状态、来源与金额 -> 条件更新成功后同事务追加唯一流水。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(FinanceKind k, String action, FinanceUpdateDTO.Transition input) {
        // 只允许受控动作，版本过旧时不执行任何资金变动。
        permit(k.transitions().contains(action) && authorized(k, "status"));
        require(k, action);
        var doc = read(k, input.id(), true, false);
        check(Objects.equals(doc.version, input.version()), "单据版本已变化，请刷新");
        String previous = doc.status;
        if (k.statement() && ("settle".equals(action) || "unsettle".equals(action))) {
            boolean settle = "settle".equals(action);
            permit(authorized(k, "settled") && authorized(k, "totalAmount") && authorized(k, "baseAmount"));
            check(POSTED.name().equals(previous) && Boolean.TRUE.equals(doc.settled) != settle, "请核对过账与结算状态");
            if (!settle) ensureFree(k, doc);
            verifySources(k, doc, children(List.of(doc.id)), settle);
            doc.settled = settle;
            persist(k, doc, previous);
            record(doc, settle ? "结算" : "撤销结算", previous);
            return doc.id.toString();
        }
        var target = next(previous, action);
        checkPayableReview(k, doc, target);
        // 即便管理员后来关闭自动制证，也必须先作废已生成的凭证。
        if (target == DRAFT && k == FinanceKind.payablestatement) voucherService.requireReleased(doc.id);
        if (k.receivableReview()) {
            // 财务复核独立于业务审核，禁止反审绕过财审和已开票记录。
            if (target == POSTED) {
                permit(authorized(k, "financeApproveTime"));
                check(doc.financeApproveTime != null, "请先完成财审");
                check(doc.invoiceNo == null || doc.invoiceApproveTime != null, "请先审核已登记发票");
            }
            if (target == DRAFT) check(doc.financeApproveTime == null && doc.invoiceNo == null, "请先撤销开票及财审");
            if (target == REVERSED) check(doc.invoiceNo == null, "请先撤销发票审核及开票");
        }
        // 两侧单据均与核销写入共用行锁。占用不受当前操作者对另一侧的可见范围影响。
        if (target == REVERSED) {
            // 与制证共用已锁定原单，所有账套释放凭证后方可冲销。
            voucherService.requireReleased(doc.id);
            if (k.statement()) {
                permit(authorized(k, "settled"));
                check(!Boolean.TRUE.equals(doc.settled), "请先撤销结算");
            }
            ensureFree(k, doc);
        }
        // 审核、过账必须重查可用来源；已停用档案仍可通过可见的原身份冲销。
        var rows = children(List.of(doc.id));
        verifySources(k, doc, rows, target == APPROVED || target == POSTED);
        if (k == FinanceKind.payablestatement && (target == APPROVED || target == POSTED)
                && (doc.submitTime != null || rows.stream().anyMatch(row -> row.confirmTime != null || row.originalAmount != null))) {
            // 调价后的原行和已开始明细确认的单据必须全部确认，不能走原快捷审核绕过。
            permit(authorized(k, "confirmTime"));
            check(rows.stream().allMatch(row -> row.confirmTime != null), "请先确认全部对账明细");
        }
        if (target == APPROVED || target == POSTED || target == REVERSED) {
            // 执行经济动作时必须可以核对原币、本币及明细。
            permit(authorized(k, "totalAmount") && authorized(k, "baseAmount") && authorized(k, "amount")
                    && authorized(k, "exchangeRate") && authorized(k, "date"));
            var original = doc.totalAmount;
            var base = doc.baseAmount;
            calculate(k, doc, rows);
            check(original.compareTo(doc.totalAmount) == 0 && base.compareTo(doc.baseAmount) == 0
                    && doc.currencyCode.equals(sources.currencyCode(doc.currencyId)), "单据金额或币种已变化，请核对");
        }
        // 动作名和时间只由服务端给出，反审清空本轮审核时间。
        doc.status = target.name();
        String operation = switch (target) {
            case APPROVED -> { doc.approveTime = DateUtil.now(); yield "审核"; }
            case DRAFT -> { doc.approveTime = null; yield "反审核"; }
            case POSTED -> { doc.postTime = DateUtil.now(); yield "过账"; }
            case REVERSED -> { doc.reverseTime = DateUtil.now(); yield "冲销"; }
            case VOID -> "作废";
        };
        // 单据前置状态和版本成功命中后才写流水，任一失败回滚。
        persist(k, doc, previous);
        // 对账审核成功后在同一事务按公司配置生成草稿，不进行凭证审核或上传。
        if (target == APPROVED && k == FinanceKind.payablestatement) voucherService.afterStatementApproval(doc.id, doc.version);
        if (target == POSTED || target == REVERSED) {
            check(ledger.insert(entry(k, doc, target)) == 1, "财务流水登记失败");
            // 已验证并锁定的对账来源只在首次过账留存季节，冲销及旧单均不读现档。
            if (target == POSTED && k.statement()) ledger.captureSeason(doc.id);
        }
        record(doc, operation, previous);
        if (doc.advanceSalesId != null && (target == REVERSED || target == VOID)) receivables.claim(doc, true);
        log.info("往来财务 - 单据流转, id: {}", doc.id);
        return doc.id.toString();
    }

    /** 批量复核与单据流转使用同一套来源校验，写入前重新核对科目、金额和币种。 */
    void verifyReview(FinanceKind k, FinanceDocument doc, boolean active) {
        // 锁定后加载单据当前所有明细，禁止信任客户端传递金额。
        var rows = children(List.of(doc.id));
        verifySources(k, doc, rows, active);
        // 重新计算汇率折算结果，以存储的原币和本币同时为基准。
        var total = doc.totalAmount;
        // 历史本币金额不得因档案变更在财审时重写。
        var base = doc.baseAmount;
        calculate(k, doc, rows);
        check(total.compareTo(doc.totalAmount) == 0 && base.compareTo(doc.baseAmount) == 0
                && doc.currencyCode.equals(sources.currencyCode(doc.currencyId)), "单据金额或币种已变化，请核对");
    }

    /** 校验日志和原单权限 -> 只返回可信主键下的最近百条动作摘要。 */
    public List<FinanceVO.History> history(FinanceKind k, Long id) {
        // 不能从通用审计查询反推单据状态。
        permit(granted("support:dataChangeLog:query") && authorized(k, "status"));
        var doc = read(k, id, false, true);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.FINANCE_VALUE);
        query.setTargetDataId(doc.id);
        // 通用日志投影没有核销行标识，不能凭本单日志权推断另一侧状态和时间。
        // 后台保留双边审计，核销页另按双方当前范围及字段权显示。
        var allowed = DOCUMENT_ACTIONS.stream()
                .filter(action -> switch (action) {
                    case "财审", "撤销财审" -> authorized(k, "financeApproveTime");
                    case "主管审批", "撤销主管审批" -> authorized(k, "managerApproveTime");
                    case "出纳复核", "撤销出纳复核" -> authorized(k, "cashierApproveTime");
                    case "提交", "撤回提交", "采购付款申请" -> authorized(k, "submitTime");
                    case "登记发票", "开票", "撤销开票" -> authorized(k, "invoiceNo");
                    case "发票审核", "撤销发票审核" -> authorized(k, "invoiceApproveTime");
                    case "批量调价" -> authorized(k, "originalAmount");
                    case "确认明细", "撤销明细确认" -> authorized(k, "confirmTime");
                    default -> true;
                })
                .filter(action -> !action.endsWith("结算") || authorized(k, "settled"))
                .map(action -> action + k.title).collect(Collectors.toSet());
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .filter(row -> allowed.contains(row.getOperation()))
                .map(row -> new FinanceVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 页面批量更新已校验范围和影响行数 -> 按实际变更后的版本登记审计。 */
    public void recordExtensionChange(FinanceKind k, Long id, Integer version) {
        // 仅记录经同一事务校验后的单据系统字段，不包含动态值。
        var doc = new FinanceDocument();
        doc.kind = k.name();
        doc.id = id;
        doc.version = version;
        doc.status = DRAFT.name();
        record(doc, "修改动态字段", doc.status);
    }

    /** 冻结已授权动作摘要 -> 事务提交后异步投递，失败或回滚不生成业务审计。 */
    void record(FinanceDocument doc, String verb, String previous) {
        // 单号、往来单位和金额均不进入日志。
        String operation = verb + FinanceKind.valueOf(doc.kind).title;
        var action = previous == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous, doc.status)) {
            changes.add(AuditFieldChange.builder().field("status").label("状态").before(previous).after(doc.status).build());
        }
        // 乐观锁由 MP 自动递增，仅保存系统版本差异。
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(previous == null ? null : Integer.toString(doc.version - 1)).after(doc.version.toString()).build());
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var event = new DataChangeAuditEventCommand(context(), doc.id, DataChangeLogBusinessTypeEnum.FINANCE_VALUE,
                action.getValue(), source.getValue(), null, operation, null, null, null, null, operation, changes);
        // 回调只持有冻结的摘要，不保留业务实体。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 交易提交 -> 统一异步审计。 */
            @Override
            public void afterCommit() {
                // 沿用系统审计重试机制。
                publisher.publish(event);
            }
        });
    }

    /**
     * 优先读取请求链的不可变快照 -> 若调用不经过 HTTP，按当前身份补齐日志归属。
     *
     * @return 事件使用的审计上下文
     */
    private AuditContext context() {
        // 网页与开放平台均由各自认证链绑定快照。
        var context = AuditContextHolder.get();
        if (context != null) return context;
        // 非 HTTP 的业务调用仍使用经过认证的当前用户。
        var user = RequestUtil.getRequestUser();
        // 新建事件关联标识，不保存登录凭据。
        return AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                .userId(user == null ? null : user.getUserId()).userName(user == null ? null : user.getUserName())
                .userType(user == null || user.getUserType() == null ? null : user.getUserType().getValue()).build();
    }
}
