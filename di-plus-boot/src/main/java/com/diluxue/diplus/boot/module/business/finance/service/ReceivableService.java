package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.ReceivableUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.ReceivableVO;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.*;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.SALES_ORDER;

/**
 * 销售待预收池、预收来源绑定和应收复核。开票只登记业务凭据，不调用税务或资金通道。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
public class ReceivableService {
    private final FinanceService finance;
    private final FinanceDocumentDao documents;
    private final SalesService sales;
    private final FieldAccess fields;
    private final DataScopeResolver scopes;
    private final BasicCurrencyDao currencies;

    /** 只允许列举的动作进入批量事务，名称和单据变更日志一致。 */
    private static final Map<String, String> OPERATIONS = Map.of(
            "reject", "驳回", "financeApprove", "财审", "financeRevoke", "撤销财审",
            "invoice", "开票", "invoiceApprove", "发票审核", "invoiceRevoke", "撤销发票审核", "invoiceClear", "撤销开票");

    /** 一次财务操作局限在同一单据类型，按主键加锁，任何一行失败整批回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ReceivableVO.Result review(FinanceKind kind, String action, ReceivableUpdateDTO input) {
        permit(kind.receivableReview() && OPERATIONS.containsKey(action));
        finance.require(kind, action);
        permit(List.of("status", "financeApproveTime", "totalAmount", "baseAmount", "date")
                .stream().allMatch(key -> finance.authorized(kind, key)));
        // 一次开票用同一张外部发票，禁止将不同客户或币种并入。
        boolean invoice = action.startsWith("invoice");
        if (invoice) {
            permit((kind == advance || kind == receivablestatement)
                    && finance.authorized(kind, "invoiceNo") && finance.authorized(kind, "invoiceApproveTime"));
            if (action.equals("invoice") || action.equals("invoiceClear")) permit(fields.canEdit(kind.resource, "invoiceNo"));
        }
        // 多单合开仍只登记一张外部票；一单多票按原单金额核对，不能把一组分票复制给多张单据。
        if (input.invoiceParts() != null) {
            check(action.equals("invoice") && input.invoiceNo() == null && input.documents().size() == 1,
                    "分票只能登记一张单据，不能同时传入单票号码");
        } else {
            check(action.equals("invoice") ? input.invoiceNo() != null && !input.invoiceNo().isBlank()
                    : input.invoiceNo() == null, "仅开票登记可填写发票号，且不能为空");
        }
        // 重复行在加锁前即拒绝，不能让同一单据以两个不同版本参与一次操作。
        var sorted = input.documents().stream().sorted(Comparator.comparing(FinanceUpdateDTO.Transition::id)).toList();
        check(sorted.stream().map(FinanceUpdateDTO.Transition::id).distinct().count() == sorted.size(), "同一单据不能重复选择");
        // 首张用于核对发票的客户、币种和原票号，不从请求读取。
        FinanceDocument first = null;
        for (var item : sorted) {
            // 写锁始终使用当前单据的普通范围。
            var doc = finance.read(kind, item.id(), true, false);
            check(item.version().equals(doc.version), "单据已变化，请刷新后重试");
            // 不改变历史单票授权。含分票的复核必须能逐张查看金额，撤销登记也要修改权。
            if (invoice && (input.invoiceParts() != null || doc.invoiceAmounts != null)) {
                permit(finance.authorized(kind, "invoiceAmount"));
                if (action.equals("invoice") || action.equals("invoiceClear")) permit(fields.canEdit(kind.resource, "invoiceAmount"));
                check(sorted.size() == 1, "分票单据请逐单复核");
            }
            if (invoice && first != null) {
                check(Objects.equals(doc.partnerId, first.partnerId) && Objects.equals(doc.currencyId, first.currencyId)
                        && Objects.equals(doc.invoiceNo, first.invoiceNo), "请按客户、币种和原发票分别操作");
            }
            if (first == null) {
                first = new FinanceDocument();
                first.partnerId = doc.partnerId;
                first.currencyId = doc.currencyId;
                first.invoiceNo = doc.invoiceNo;
            }
            // 过账后开票不再重占收款和出库来源。
            finance.verifyReview(kind, doc, "financeApprove".equals(action));
            // 状态和版本在同一条带范围的更新中复核。
            var previous = doc.status;
            apply(doc, action, input.invoiceNo(), input.invoiceParts());
            finance.persist(kind, doc, previous);
            finance.record(doc, OPERATIONS.get(action), previous);
        }
        return new ReceivableVO.Result(sorted.size());
    }

    /** 财审和开票均独立于过账，驳回退至可修订的草稿，不能越过已生效的后续动作。 */
    static void apply(FinanceDocument doc, String action, String number) {
        apply(doc, action, number, null);
    }

    /** 单票与分票均在财审之后登记，按整单审核和逆向撤销。 */
    private static void apply(FinanceDocument doc, String action, String number, List<FinanceUpdateDTO.InvoicePart> parts) {
        // 过账后只允许登记、审核或撤销发票，不可直接回退已入账凭据。
        boolean invoice = action.startsWith("invoice");
        check("APPROVED".equals(doc.status) || invoice && "POSTED".equals(doc.status), "请核对业务审核及过账状态");
        if (invoice) check(doc.financeApproveTime != null, "请先完成财审");
        switch (action) {
            case "reject" -> {
                check(doc.financeApproveTime == null && doc.invoiceNo == null, "请先撤销开票和财审");
                doc.approveTime = null;
                doc.status = "DRAFT";
            }
            case "financeApprove" -> {
                check(doc.financeApproveTime == null, "该单已财审");
                doc.financeApproveTime = DateUtil.now();
            }
            case "financeRevoke" -> {
                check(doc.financeApproveTime != null && doc.invoiceNo == null, "仅未开票的已财审单可撤销财审");
                doc.financeApproveTime = null;
            }
            case "invoice" -> {
                check(doc.invoiceNo == null, "已有发票，请先撤销开票");
                if (parts == null) doc.invoiceNo = number.strip();
                else FinanceService.splitInvoice(doc, parts);
            }
            case "invoiceApprove" -> {
                check(doc.invoiceNo != null && doc.invoiceApproveTime == null, "请核对发票及审核状态");
                FinanceService.invoiceParts(doc);
                doc.invoiceApproveTime = DateUtil.now();
            }
            case "invoiceRevoke" -> {
                check(doc.invoiceApproveTime != null, "发票尚未审核");
                doc.invoiceApproveTime = null;
            }
            case "invoiceClear" -> {
                check(doc.invoiceNo != null && doc.invoiceApproveTime == null, "请先撤销发票审核");
                doc.invoiceNo = null;
                doc.invoiceAmount = null;
                doc.invoiceAmounts = null;
            }
            default -> permit(false);
        }
    }

    /** 跨域读取必须能同时核实销售单号、状态、客户，以及逐行规格和金额。 */
    private boolean sourceAccess() {
        RequestUtil.requireOpenRoute("GET /openapi/sales/order/{id}");
        return granted("sales:order:query") && finance.authorized(advance, "advanceSalesId")
                && finance.authorized(advance, "partnerId") && finance.authorized(advance, "totalAmount")
                && List.of("number", "status", "customerId", "skuId", "totalAmount").stream().allMatch(sales::authorized);
    }

    /** 已绑定预收只回显当前可核实的同一销售来源，不借用本人扩展范围。 */
    Map<Long, String> visible(List<FinanceDocument> docs) {
        if (!sourceAccess()) return Map.of();
        // 同一销售单可能含已作废的历史预收，授权按来源主键批量复核。
        var ids = docs.stream().map(d -> d.advanceSalesId).filter(Objects::nonNull).distinct().toList();
        // 长时间跨度的台账按主键分批，避免单条 IN 超出参数上限。
        var visible = new HashMap<Long, String>();
        for (int offset = 0; offset < ids.size(); offset += 200) {
            for (var row : sales.advanceSources(ids.subList(offset, Math.min(offset + 200, ids.size())), null)) {
                visible.put(Long.valueOf((String) row.get("id")), (String) row.get("number"));
            }
        }
        return visible;
    }

    /** 按销售单锁定并验证客户、合同和币种，防止改草稿时换客户或放大金额。 */
    void verify(FinanceDocument doc, boolean active) {
        permit(sourceAccess());
        if (!active) {
            permit(visible(List.of(doc)).containsKey(doc.advanceSalesId));
            return;
        }
        // 下游审核与业务入账均重读销售来源，不信任草稿的客户或额度。
        var origin = sales.lockApproved(doc.advanceSalesId, null);
        check(origin.customerId.equals(doc.partnerId) && "CUSTOMER".equals(doc.partnerType), "客户与销售单不一致");
        permit(fields.canView("basicCurrency", "baseFlag"));
        // 销售订单使用本位币，不按当前汇率倒推。
        var currency = currencies.selectById(doc.currencyId);
        check(currency != null && Boolean.TRUE.equals(currency.getBaseFlag())
                && BigDecimal.ONE.compareTo(doc.exchangeRate) == 0, "销售预收只允许本位币，汇率应为 1");
        // 同一销售单锁内校验有效各期。修改、审核只排除当前单据，其他部门也不能重复占额。
        var state = state(doc.advanceSalesId, doc.id);
        if (state != null && state.installments() > 0) {
            permit(finance.authorized(advance, "contractNo") && finance.authorized(advance, "status"));
        }
        checkInstallment(doc, origin.totalAmount, state);
    }

    /** 仅按已锁定并已授权的销售单读取待收状态，未操作过的订单无状态行。 */
    private ReceivableVO.PoolState state(Long salesId, Long excluding) {
        var states = documents.poolStates(List.of(salesId), excluding, scopes.resolve(advance.scope));
        return states.isEmpty() ? null : states.getFirst();
    }

    /** 同一销售单不同期次沿用同一份合同。无完整范围时不能通过试填金额探测可用额。 */
    static void checkInstallment(FinanceDocument doc, BigDecimal salesAmount, ReceivableVO.PoolState state) {
        if (state != null) {
            permit(state.reservedAmount() != null);
            check(!state.closed(), "待预收已关闭，请先恢复");
            check(state.installments() == 0 || Objects.equals(doc.contractNo, state.contractNo()), "客户合同号须与其他有效期次一致");
        }
        var used = state == null ? BigDecimal.ZERO : state.reservedAmount();
        check(doc.totalAmount.add(used).compareTo(salesAmount) <= 0, "各期预收合计超出销售金额，请刷新待预收");
    }

    /** 首期兼容未传额度版本的原调用。已有有效期次时，必须从最新待收池另选一次。 */
    static void checkPoolVersion(Integer version, ReceivableVO.PoolState state) {
        if (state != null) permit(state.reservedAmount() != null);
        check(version == null ? state == null || state.installments() == 0
                : version.equals(state == null ? 0 : state.version()), "待预收额度已变化，请刷新后再生成本期");
    }

    /** 各期独立生成，更新不可更换原销售单。 */
    void bind(FinanceDocument doc, FinanceUpdateDTO input, boolean add) {
        permit(sourceAccess() && finance.authorized(advance, "contractNo")
                && fields.canEdit(advance.resource + (add ? "Create" : ""), "contractNo"));
        check(input.getContractNo() != null && !input.getContractNo().isBlank(), "请填写客户合同号");
        if (add) {
            finance.require(advance, "generate");
            finance.require(advance, "pool");
            RequestUtil.requireOpenRoute("GET /openapi/finance/advance/pool");
            permit(fields.canEdit(advance.resource + "Create", "advanceSalesId") && finance.authorized(advance, "poolClosed"));
            check(input.getAdvanceSalesId() != null && input.getAdvanceSalesVersion() != null, "请从待预收池重新选择来源");
            doc.advanceSalesId = sales.lockApproved(input.getAdvanceSalesId(), input.getAdvanceSalesVersion()).id;
            checkPoolVersion(input.getAdvancePoolVersion(), state(doc.advanceSalesId, null));
        } else {
            check(doc.advanceSalesId != null && input.getAdvanceSalesId() == null && input.getAdvanceSalesVersion() == null
                            && input.getAdvancePoolVersion() == null,
                    "已保存的预收单不能改绑来源");
        }
        doc.contractNo = input.getContractNo().strip();
    }

    /** 同事务刷新占用标识。释放一期后仍指向其他有效单据，最后一期退出后才允许销售反审。 */
    void claim(FinanceDocument doc, boolean release) {
        // 来源主键由财务草稿保存时核实。
        var id = doc.advanceSalesId;
        // 保存时已锁销售单，作废和冲销须额外锁定，避免两个期次同时释放留下过时指针。
        if (release) sales.lockAdvanceRelease(id);
        var state = state(id, null);
        check(state != null || !release, "销售预收状态缺失，请核对来源");
        var user = RequestUtil.getRequestUserId();
        // 写操作禁止使用额外查看范围。
        var scope = scopes.resolve(SALES_ORDER);
        // 仅首期首次使用插入，后续各期均按销售范围和额度版本条件更新。
        int count = state == null
                ? documents.insertClaim(id, doc.id, user, scope)
                : documents.updateClaim(id, release ? state.latestId() : doc.id, state.version(), release, user, scope);
        check(count == 1, "销售来源已关闭、额度或授权已变化，请刷新");
    }

    /** 仅展示销售与已有各期均可见的候选。可用金额按分向下取整，禁止尾差产生超额。 */
    public List<ReceivableVO> pool(String keyword) {
        finance.require(advance, "pool");
        permit(sourceAccess() && finance.authorized(advance, "poolClosed"));
        // 候选按原销售单排序，固定最多一百条，可按单号继续缩小。
        var rows = sales.advanceSources(null, keyword);
        if (rows.isEmpty()) return List.of();
        // 状态仅附着在当前有权的销售来源。
        var ids = rows.stream().map(row -> Long.valueOf((String) row.get("id"))).toList();
        // 初次关单版本从零开始，恢复后沿用递增版本。
        var states = documents.poolStates(ids, null, scopes.resolve(advance.scope)).stream()
                .collect(Collectors.toMap(ReceivableVO.PoolState::salesId, v -> v));
        boolean showPeriods = finance.authorized(advance, "status") && finance.authorized(advance, "contractNo");
        return rows.stream().map(row -> {
            // 主键按字符串原样返回。
            var id = (String) row.get("id");
            // 尚未操作过的来源没有状态行。
            var state = states.get(Long.valueOf(id));
            if (state != null && (state.reservedAmount() == null || state.installments() > 0 && !showPeriods)) return null;
            var total = (String) row.get("totalAmount");
            var reserved = state == null ? BigDecimal.ZERO : state.reservedAmount();
            var remaining = new BigDecimal(total).subtract(reserved).setScale(2, RoundingMode.DOWN);
            if (remaining.signum() <= 0 && (state == null || !state.closed())) return null;
            return new ReceivableVO(id, (Integer) row.get("version"), (String) row.get("number"),
                    (String) row.get("customerId"), (String) row.get("customerName"), total,
                    state != null && state.closed(), state == null ? 0 : state.version(),
                    reserved.toPlainString(), remaining.toPlainString(), state == null ? 0 : state.installments(),
                    state == null ? null : state.contractNo());
        }).filter(Objects::nonNull).toList();
    }

    /** 关闭与恢复按销售版本及来源状态版本双检，保留原单和历史记录。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ReceivableVO.Result changePool(ReceivableUpdateDTO.Pool input, boolean closed) {
        finance.require(advance, "pool");
        RequestUtil.requireOpenRoute("GET /openapi/finance/advance/pool");
        finance.require(advance, closed ? "closePool" : "reopenPool");
        permit(sourceAccess() && finance.authorized(advance, "poolClosed"));
        sales.lockApproved(input.id(), input.version());
        check(!documents.activeAdvances(input.id()), "已有有效预收占用");
        // 销售来源锁防止首次关单和首次生成同时成功。
        var state = state(input.id(), null);
        check(state == null ? closed && input.poolVersion() == 0 :
                state.closed() != closed && state.version().equals(input.poolVersion()), "待预收状态已变化");
        RequestUtil.verifyCurrentSession();
        // 更新限制为当前销售单记录范围。
        var scope = scopes.resolve(SALES_ORDER);
        // 身份只从当前会话取值。
        var user = RequestUtil.getRequestUserId();
        // 关闭和恢复作为销售来源的状态变更，不改销售主单任何字段。
        int count = state == null ? documents.closePool(input.id(), user, scope)
                : documents.changePool(input.id(), input.poolVersion(), closed, user, scope);
        check(count == 1, "待预收状态已变化");
        sales.recordAdvancePool(input.id(), input.poolVersion() + 1, closed);
        return new ReceivableVO.Result(count);
    }
}
