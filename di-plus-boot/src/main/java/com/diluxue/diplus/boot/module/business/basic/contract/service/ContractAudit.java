package com.diluxue.diplus.boot.module.business.basic.contract.service;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 合同主体、抬头、往来协议、产能计划共同的提交后审计。 */
@Service
@RequiredArgsConstructor
public class ContractAudit {
    private final AuditEventPublisher publisher;

    /** 记录原单、操作和版本 -> 区分应用及人工 -> 提交后发布，银行资料和条款不进入日志。 */
    void record(int business, Long id, String action, Integer version, boolean add) {
        // 版本与操作可以证明提交顺序，不记录受控表单的原始内容。
        var via = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var changes = List.of(AuditFieldChange.builder().field("version").label("版本")
                .before(add ? null : version.toString()).after(Integer.toString(add ? 0 : version + 1)).build());
        // 仅在业务提交后向统一日志组件投递不可变事件。
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), id, business,
                (add ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE).getValue(),
                via.getValue(), null, action, null, null, null, null, action, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 确认事务提交 -> 投递本条变更。 */
            @Override
            public void afterCommit() {
                // 由现有队列统一重试和落库。
                publisher.publish(event);
            }
        });
    }
}
