package com.diluxue.diplus.boot.module.system.design;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 记录原业务下的动态列增删改。事件仅含字段码、行标识、变更前后数量，不带原始值或人员标识。
 * @author Codex
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class PageExtensionAudit {
    /** 主表不是明细行，用零作为内部标记，展示层转换为空。 */
    static final long HEADER = 0L;
    private final AuditEventPublisher publisher;

    /** 主表按本次提交的白名单列比较，缺键不当作删除。 */
    void header(String resource, Long parent, boolean create, Map<String,List<String>> before,
                Map<String,List<String>> after) {
        var changes = new ArrayList<AuditFieldChange>();
        after.forEach((code, values) -> append(changes, HEADER, code, before.getOrDefault(code,List.of()), values));
        schedule(resource, parent, create ? "新增主表动态字段" : "修改主表动态字段", create, changes);
    }

    /** 重建明细时将旧值按业务服务核验的旧行和新行一一对应，纯换键不构造增删事件。 */
    static Map<Long,Map<String,List<String>>> align(Map<Long,Map<String,List<String>>> before,
                                                   List<Long> previous, List<Long> current) {
        if (previous.equals(current)) return before;
        var keys = new HashMap<Long,Long>();
        for (int i = 0; i < previous.size(); i++) {
            if (previous.get(i) != null) keys.put(previous.get(i), current.get(i));
        }
        var aligned = new LinkedHashMap<Long,Map<String,List<String>>>();
        before.forEach((row,values) -> {
            if (aligned.put(keys.getOrDefault(row,row), values) != null) {
                throw new IllegalStateException("动态字段原行映射冲突");
            }
        });
        return aligned;
    }

    /** 删行、显式清空、等数量替换都按实际值比较。申请与审批写回各用自己的操作名。 */
    void rows(String resource, Long parent, String operation, Map<Long,Map<String,List<String>>> before,
              Map<Long,Map<String,List<String>>> after) {
        var rows = new LinkedHashSet<>(before.keySet());
        rows.addAll(after.keySet());
        var changes = new ArrayList<AuditFieldChange>();
        for (var row : rows) {
            var left = before.getOrDefault(row,Map.of());
            var right = after.getOrDefault(row,Map.of());
            var codes = new LinkedHashSet<>(left.keySet());
            codes.addAll(right.keySet());
            for (var code : codes) {
                append(changes,row,code,left.getOrDefault(code,List.of()),right.getOrDefault(code,List.of()));
            }
        }
        schedule(resource, parent, operation, "新增明细动态字段".equals(operation), changes);
    }

    /** 明细键置于内部标签位。读取时按当前可见的字段定义重建标签，不依赖过期名称。 */
    private void append(List<AuditFieldChange> changes, Long row, String code, List<String> before, List<String> after) {
        if (before.equals(after)) return;
        changes.add(AuditFieldChange.builder().field(code).label(row.toString()).masked(true)
                .before(Integer.toString(before.size())).after(Integer.toString(after.size())).build());
    }

    /** 在写事务内冻结上下文，复用系统审计队列，回滚不能产生成功事件。 */
    private void schedule(String resource, Long parent, String operation, boolean create, List<AuditFieldChange> changes) {
        if (changes.isEmpty()) return;
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("动态字段变更必须在业务写事务内执行");
        }
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN
                : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var action = create ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var event = new DataChangeAuditEventCommand(context(), parent, DataChangeLogBusinessTypeEnum.PAGE_EXTENSION_VALUE,
                action.getValue(), source.getValue(), resource, operation, null, null, null, null, operation, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.publish(event);
            }
        });
    }

    /** 非 HTTP 调用保留业务操作人和发生时间，避免提交后从其他线程读取。 */
    private AuditContext context() {
        var context = AuditContextHolder.get();
        if (context != null) return context;
        var actor = RequestUtil.getRequestUser();
        return AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                .userId(actor == null ? null : actor.getUserId()).userName(actor == null ? null : actor.getUserName())
                .userType(actor == null || actor.getUserType() == null ? null : actor.getUserType().getValue()).build();
    }
}
