package com.diluxue.diplus.boot.module.business.task.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderApprovalEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 订单任务按实际动作与开放平台身份记录摘要，不记录人员、生产单号与说明正文。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class OrderTaskAudit {
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 与采购单、生产订单的近期变更窗口一致。 */
    private static final int HISTORY_LIMIT = 100;

    /**
     * 仅在业务层核验查询权、单头范围及状态查看权后使用。
     * 按核验后的单头定位审计记录 -> 取最近摘要 -> 仅投影时间和动作。
     *
     * @param id 已授权的单头主键
     * @return 最近的单据操作，查询失败交由统一异常链处理
     */
    List<OrderTaskVO.History> history(Long id) {
        // 固定日志类型与目标，不允许调用方附带其他日志条件。
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.ORDER_TASK_VALUE);
        query.setTargetDataId(id);
        // 不透传系统审计实体中的操作者身份或请求上下文。
        return logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                .map(row -> new OrderTaskVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 捕获已成功更新的状态和版本 -> 仅在业务事务提交后投递日志与事件。 */
    void record(Long id, int version, String previous, String status, String operation) {
        // 新增版本从零开始，工作簿递增版本后与普通编辑走相同日志路径。
        var action = version == 0 ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous, status)) {
            changes.add(AuditFieldChange.builder().field("status").label("任务状态").before(previous).after(status).build());
        }
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(version == 0 ? null : Integer.toString(version - 1)).after(Integer.toString(version)).build());
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN
                : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var event = new DataChangeAuditEventCommand(context(), id, DataChangeLogBusinessTypeEnum.ORDER_TASK_VALUE,
                action.getValue(), source.getValue(), null, operation, null, null, null, null, operation, changes);
        // 任务与审批共用事务完成后的投递边界。
        publish(event);
    }

    /** 按原单定位 -> 只保存审批事件序号及操作 -> 提交后发布变更记录。 */
    void approval(OrderApprovalEntity record) {
        // 记录状态变化之外的抄送、重启和失败动作，不记录人员、原因或姓名。
        var change = AuditFieldChange.builder().field("approvalRevision").label("审批事件序号")
                .before(Integer.toString(record.getRevision() - 1)).after(record.getRevision().toString()).build();
        // 记录是否来自第三方代办。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN
                : AuditChangeSourceTypeEnum.THIRD_PARTY;
        // 操作摘要只取受控中文文案。
        var title = record.getAction().getTitle();
        // 原单已有报告和授权，不另建审计目录。
        publish(new DataChangeAuditEventCommand(context(), record.getOrderId(), DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE,
                DataChangeLogActionEnum.UPDATE.getValue(), source.getValue(), null, title, null, null, null, null, title, List.of(change)));
    }

    /** 注册事务同步 -> 成功提交后向审计队列投递。 */
    private void publish(DataChangeAuditEventCommand event) {
        // 共用导入的外层事务，任意单据失败均不会留下成功事件。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 成功提交 -> 向系统异步审计队列投递一次。 */
            @Override
            public void afterCommit() {
                // 由统一发布器处理队列容量、重试和持久化。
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
