package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.*;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status.*;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.check;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.permit;

/**
 * 应付复核、分组及对账明细。共享原单锁、范围、变更审计和来源占用，不接入资金通道。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
public class PayableService {
    private final FinanceService finance;
    private final FieldAccess fields;
    private final FinanceLineDao lines;

    /** 固定动作名与变更摘要。 */
    @RequiredArgsConstructor
    public enum Action implements BaseEnum {
        submit("提交", "submitTime"), withdraw("撤回提交", "submitTime"),
        financeCheck("财审", "financeApproveTime"), financeUndo("撤销财审", "financeApproveTime"),
        managerCheck("主管审批", "managerApproveTime"), managerUndo("撤销主管审批", "managerApproveTime"),
        cashierCheck("出纳复核", "cashierApproveTime"), cashierUndo("撤销出纳复核", "cashierApproveTime"),
        invoice("登记发票", "invoiceNo"), invoiceCheck("发票审核", "invoiceApproveTime"),
        invoiceUndo("撤销发票审核", "invoiceApproveTime"), confirmLines("确认明细", "confirmTime"),
        resetLines("撤销明细确认", "confirmTime"), price("批量调价", "originalAmount"),
        group("批量组单", "sourceId"), factoryBatch("工厂批量预付", "sourceId"),
        close("关单", "status"), purchaseRequest("采购付款申请", "submitTime");

        /** 原单变更日志操作名。 */
        final String title;
        /** 操作者必须能查看的目标字段。 */
        final String field;

        /** 取固定动作码 -> 对应按钮权限。 */
        public String getValue() { return name(); }
        /** 取动作说明 -> 用于原单历史。 */
        public String getDesc() { return title; }
    }

    /** 操作和金额授权 -> 锁原单核对版本 -> 重读来源并重算原币、本币。 */
    private FinanceDocument locked(FinanceKind kind, Action action, Long id, Integer version) {
        // 禁止通过共表主键变更其他往来类别。
        finance.require(kind, action.name());
        if (kind.linked()) finance.require(kind, "source");
        permit(kind.payable && finance.authorized(kind, action.field)
                && finance.authorized(kind, "status") && finance.authorized(kind, "baseAmount")
                && finance.authorized(kind, "date"));
        // 父单锁同时保护独占明细，额外人员展示范围不可写。
        var doc = finance.read(kind, id, true, false);
        check(version.equals(doc.version), "单据版本已变化，请刷新");
        check(DRAFT.name().equals(doc.status) || APPROVED.name().equals(doc.status), "仅草稿或已审核单据可复核");
        // 反向动作允许已停用但仍有查看权的上游。
        finance.verifyReview(kind, doc, switch (action) {
            case close, withdraw, financeUndo, managerUndo, cashierUndo, invoiceUndo, resetLines -> false;
            default -> true;
        });
        return doc;
    }

    /** 版本与状态条件更新 -> 提交成功后发布原单审计。 */
    private String finish(FinanceKind kind, FinanceDocument doc, Action action, String previous) {
        // 按原单范围复核会话，失败整批回滚。
        // 历史草稿一旦人工提交、调价或确认明细，后续撤回也须重新走完整审批流程。
        if (DRAFT.name().equals(previous)) doc.reviewRequired = true;
        finance.persist(kind, doc, previous);
        finance.record(doc, action.title, previous);
        log.info("应付复核 - {}, id: {}", action.title, doc.id);
        return doc.id.toString();
    }

    /** 先按主键排序 -> 逐张重验来源及状态 -> 任一失败整批回滚。 */
    public List<String> review(FinanceKind kind, Action action, FinanceUpdateDTO.Review input) {
        // 关单与原作废动作均需授权，保留来源行作为追溯依据。
        if (action == Action.close) finance.require(kind, "void");
        if (input.dueDate() != null) {
            permit((action == Action.submit || action == Action.purchaseRequest) && finance.authorized(kind, "dueDate")
                    && fields.canEdit(kind.resource, "dueDate"));
        }
        if (action == Action.invoiceCheck || action == Action.invoiceUndo) {
            permit(finance.authorized(kind, "invoiceNo") && finance.authorized(kind, "invoiceAmount"));
        }
        // 不接受同单重复执行。
        var sorted = input.items().stream().sorted(Comparator.comparing(FinanceUpdateDTO.Transition::id)).toList();
        check(sorted.stream().map(FinanceUpdateDTO.Transition::id).distinct().count() == sorted.size(), "同批单据重复");
        var ids = new ArrayList<String>();
        for (var item : sorted) {
            // 申请仅限真实面辅料采购来源，工厂预付走原预付款入口。
            var doc = locked(kind, action, item.id(), item.version());
            var previous = doc.status;
            if (action == Action.purchaseRequest) {
                check(finance.children(List.of(doc.id)).stream().allMatch(row ->
                        "FABRIC_PURCHASE".equals(row.sourceType) || "ACCESSORY_PURCHASE".equals(row.sourceType)),
                        "采购申请只能包含面辅料采购来源");
            }
            if (action == Action.submit && kind == payablestatement) {
                permit(finance.authorized(kind, "confirmTime"));
                check(finance.children(List.of(doc.id)).stream().allMatch(row -> row.confirmTime != null), "请确认全部明细");
            }
            // 服务端推进本轮状态，前端不可提交审批时间。
            apply(kind, action, doc, input.dueDate());
            ids.add(finish(kind, doc, action, previous));
        }
        return ids;
    }

    /** 草稿提交或撤回 -> 业务审核后依次财审、主管、出纳 -> 逆序撤销。 */
    static void apply(FinanceKind kind, Action action, FinanceDocument doc, LocalDate dueDate) {
        // 对账及预付多一级主管审核，付款单财审后即可复核。
        boolean manager = kind == payablestatement || kind == prepayment;
        boolean draft = DRAFT.name().equals(doc.status);
        boolean approved = APPROVED.name().equals(doc.status);
        // 整单审票需再次核实每张票与登记总额，不能只看摘要。
        if (action == Action.invoiceCheck) FinanceService.invoiceParts(doc);
        check(switch (action) {
            case submit, purchaseRequest -> draft && doc.submitTime == null;
            case withdraw -> draft && doc.submitTime != null;
            case close -> kind == prepayment && draft && doc.submitTime == null;
            case invoiceCheck -> approved && doc.invoiceNo != null && doc.invoiceApproveTime == null
                    && doc.invoiceAmount != null && doc.invoiceAmount.compareTo(doc.totalAmount.abs()) == 0;
            case invoiceUndo -> approved && doc.invoiceApproveTime != null && doc.financeApproveTime == null;
            case financeCheck -> approved && doc.financeApproveTime == null && (doc.invoiceNo == null || doc.invoiceApproveTime != null);
            case financeUndo -> approved && doc.financeApproveTime != null && doc.managerApproveTime == null && doc.cashierApproveTime == null;
            case managerCheck -> approved && doc.financeApproveTime != null && doc.managerApproveTime == null;
            case managerUndo -> approved && doc.managerApproveTime != null && doc.cashierApproveTime == null;
            case cashierCheck -> approved && doc.financeApproveTime != null && doc.cashierApproveTime == null
                    && (!manager || doc.managerApproveTime != null);
            case cashierUndo -> approved && doc.cashierApproveTime != null;
            default -> false;
        }, "请核对审批顺序、发票金额和单据状态，撤销须从末级开始");
        // 时间只采用系统业务时区，关单按原作废状态释放来源预占。
        switch (action) {
            case submit, purchaseRequest -> {
                doc.submitTime = DateUtil.now();
                if (dueDate != null) doc.dueDate = dueDate;
            }
            case withdraw -> doc.submitTime = null;
            case close -> doc.status = VOID.name();
            case financeCheck -> doc.financeApproveTime = DateUtil.now();
            case financeUndo -> doc.financeApproveTime = null;
            case managerCheck -> doc.managerApproveTime = DateUtil.now();
            case managerUndo -> doc.managerApproveTime = null;
            case cashierCheck -> doc.cashierApproveTime = DateUtil.now();
            case cashierUndo -> doc.cashierApproveTime = null;
            case invoiceCheck -> doc.invoiceApproveTime = DateUtil.now();
            case invoiceUndo -> doc.invoiceApproveTime = null;
            default -> check(false, "不支持此审批动作");
        }
    }

    /** 校验专属两列写权 -> 核对整单票额 -> 仅未审核票可更正。 */
    public List<String> invoice(FinanceKind kind, FinanceUpdateDTO.Invoice input) {
        // 登记在已保存单据上，仅使用编辑权限。
        permit(fields.canEdit(kind.resource, "invoiceNo") && fields.canEdit(kind.resource, "invoiceAmount")
                && finance.authorized(kind, "invoiceAmount"));
        var doc = locked(kind, Action.invoice, input.id(), input.version());
        check(APPROVED.name().equals(doc.status) && doc.invoiceApproveTime == null && doc.financeApproveTime == null,
                "发票仅可在业务审核后、票审与财审前维护");
        // 一张单据仅能选择一种登记方式。即使总额相同，各张票的分配也可能改变。
        if (input.invoiceParts() != null) {
            check(input.invoiceNo() == null && input.invoiceAmount() == null, "单票和分票不能同时登记");
            FinanceService.splitInvoice(doc, input.invoiceParts());
            return List.of(finish(kind, doc, Action.invoice, doc.status));
        }
        // 空字符串与空金额同时提交表示撤回登记，避免漏传误清空。
        check(input.invoiceNo() != null, "请提供发票号码，撤回登记请传空字符串");
        String number = input.invoiceNo().strip();
        check(number.isEmpty() ? input.invoiceAmount() == null :
                input.invoiceAmount() != null && input.invoiceAmount().compareTo(doc.totalAmount.abs()) == 0,
                "发票金额须等于原币合计绝对值");
        if (doc.invoiceAmounts == null && Objects.equals(doc.invoiceNo, number.isEmpty() ? null : number)
                && Objects.equals(doc.invoiceAmount, input.invoiceAmount())) return List.of(doc.id.toString());
        doc.invoiceAmounts = null;
        doc.invoiceNo = number.isEmpty() ? null : number;
        doc.invoiceAmount = input.invoiceAmount();
        return List.of(finish(kind, doc, Action.invoice, doc.status));
    }

    /** 复核父单与所选行归属 -> 金额调价或明细确认 -> 同事务更新单据合计、版本和历史。 */
    public List<String> details(FinanceKind kind, Action action, FinanceUpdateDTO.Details input) {
        // 调价不得绕过明细金额与父组修改权，明细确认状态由专用动作赋值。
        permit(kind == payablestatement && finance.authorized(kind, "confirmTime"));
        if (action == Action.price) permit(fields.canEdit(kind.resource, "amount") && fields.canEdit(kind.resource, "lines"));
        var doc = locked(kind, action, input.id(), input.version());
        check(DRAFT.name().equals(doc.status) && doc.submitTime == null, "仅未提交的对账草稿允许确认和调价");
        // 先核对所有请求主键，避免部分成功。
        var rows = finance.children(List.of(doc.id));
        var owned = rows.stream().collect(Collectors.toMap(FinanceLine::getId, row -> row));
        check(input.lines().stream().map(FinanceUpdateDTO.Price::id).distinct().count() == input.lines().size(), "明细重复");
        for (var item : input.lines()) {
            var row = owned.get(item.id());
            permit(row != null);
            change(row, action, item.amount());
            // 明细只允许在当前锁定父单下变更，框架自动校验行版本。
            var q = Wrappers.lambdaUpdate(FinanceLine.class).eq(FinanceLine::getDocumentId, doc.id)
                    .eq(FinanceLine::getId, row.id)
                    .set(row.confirmTime == null, FinanceLine::getConfirmTime, null)
                    .set(row.originalAmount == null, FinanceLine::getOriginalAmount, null);
            check(lines.update(row, q) == 1, "明细版本已变化");
        }
        // 调价后重新核对整单非零和本币折算，异常时回滚已更新行。
        FinanceService.calculate(kind, doc, rows);
        return List.of(finish(kind, doc, action, doc.status));
    }

    /** 明细确认可逆 -> 未确认行允许同方向调价 -> 还原原金额时解除调价锁。 */
    static void change(FinanceLine row, Action action, BigDecimal amount) {
        if (action == Action.price) {
            // 首次调整前金额永久用于来源占额，重复调整不得滚动改变基准。
            var original = Objects.requireNonNullElse(row.originalAmount, row.amount);
            check(row.confirmTime == null && amount != null && amount.signum() == original.signum()
                    && amount.compareTo(row.amount) != 0, "请仅对未确认行提交同方向的新金额");
            row.originalAmount = original.compareTo(amount) == 0 ? null : original;
            row.amount = amount;
        } else {
            check(amount == null && (action == Action.confirmLines && row.confirmTime == null
                    || action == Action.resetLines && row.confirmTime != null), "明细确认状态不符");
            row.confirmTime = action == Action.confirmLines ? DateUtil.now() : null;
        }
    }

    /** 按选择来源逐行拆单 -> 原建单服务复核版本和动态列 -> 任一失败全部撤销。 */
    public List<String> group(FinanceKind kind, Action action, FinanceUpdateDTO input) {
        return finance.group(kind, action.name(), input);
    }
}
