package com.diluxue.diplus.boot.module.business.finance.service;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO.Transition;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.prepayment;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 只衔接系统内预付款。由采购事务调用，沿用财务入口的授权、来源占用、动态列、审计和过账。 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class PurchasePrepayment {
    /** 财务单据工作流。 */
    private final FinanceService finance;

    /** 采购全额按预付来源上限截到分，禁止将采购直接转成付款单。 */
    static FinanceUpdateDTO draft(TradeOrderEntity order, String subject) {
        check(order.getBankAccountId() != null && order.getCurrencyId() != null && order.getExchangeRate() != null,
                "自动预付需要填写采购本方账户、币种和汇率");
        check(order.getTotalAmount() != null && order.getTotalAmount().setScale(2, RoundingMode.DOWN).signum() > 0,
                "采购金额不足一分，不能生成预付款");
        var input = new FinanceUpdateDTO();
        input.put("date", LocalDate.now().toString());
        input.put("partnerType", "SUPPLIER");
        input.put("partnerId", order.getPartyId().toString());
        input.put("currencyId", order.getCurrencyId().toString());
        input.put("exchangeRate", order.getExchangeRate().stripTrailingZeros().toPlainString());
        input.put("accountId", order.getBankAccountId().toString());
        var item = new FinanceUpdateDTO.Item();
        item.put("sourceType", order.getKind());
        item.put("sourceId", order.getId().toString());
        item.setSourceVersion(order.getVersion());
        item.put("subjectId", subject);
        item.put("amount", order.getTotalAmount().setScale(2, RoundingMode.DOWN).toPlainString());
        input.setLines(List.of(item));
        return input;
    }

    /** 只使用已审核、可见的供应商科目。单据创建与状态流转分别复核开放应用白名单。 */
    public Transition create(TradeOrderEntity order, boolean approve, boolean post) {
        check(!post || approve, "自动过账须先启用自动审核");
        check(order.getPartyId() != null, "自动预付需要供应商");
        RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment");
        RequestUtil.requireOpenRoute("GET /openapi/finance/prepayment/partners/{id}/subject");
        var subject = finance.partnerSubject(prepayment, order.getPartyId(), "SUPPLIER");
        check(subject != null && subject.subjectId() != null, "请维护供应商的有效凭证科目");
        var id = Long.valueOf(finance.savePurchaseDraft(draft(order, subject.subjectId()), approve));
        if (approve) transition(id, "approve", 0);
        if (post) transition(id, "post", 1);
        var created = finance.read(prepayment, id, true, false);
        return new Transition(id, created.version);
    }

    /** 撤销时复核与生成结束时相同的版本。人工处理过的有效单据必须由财务自行处理。 */
    public void cancel(TradeOrderEntity order) {
        finance.require(prepayment, "source");
        check(finance.authorized(prepayment, "status"), "请检查预付款状态权限");
        var doc = finance.read(prepayment, order.getAutoPrepaymentId(), true, false);
        if ("VOID".equals(doc.status) || "REVERSED".equals(doc.status)) return;
        check(!"POSTED".equals(doc.status), "自动预付款已过账，请先在财务模块冲销");
        check(Objects.equals(doc.version, order.getAutoPrepaymentVersion()), "预付款已经变更，请先在财务模块处理");
        int version = doc.version;
        if ("APPROVED".equals(doc.status)) {
            transition(doc.id, "unapprove", version);
            version++;
        }
        transition(doc.id, "void", version);
    }

    /** 每个动作都进入原财务状态机，审核与过账互不代授权。 */
    private void transition(Long id, String action, int version) {
        RequestUtil.requireOpenRoute("POST /openapi/finance/prepayment/transitions/" + action);
        finance.transition(prepayment, action, new Transition(id, version));
    }
}
