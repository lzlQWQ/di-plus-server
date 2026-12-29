package com.diluxue.diplus.boot.module.business.cooperation.service;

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
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 外协单据与系统审计的双向接入。统一保存、流转入口共用多个动作，按实际动作和 API 身份投递摘要。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class CooperationAudit {
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 与采购单、生产订单的近期变更窗口一致。 */
    private static final int HISTORY_LIMIT = 100;

    /** 将已校验的业务动作转换为统一日志动作，避免把用户输入当成摘要。 */
    @RequiredArgsConstructor
    private enum Operation {
        add("新建", DataChangeLogActionEnum.INSERT),
        generateFee("生成核销扣费", DataChangeLogActionEnum.UPDATE),
        adjustSettlement("结算调整", DataChangeLogActionEnum.UPDATE),
        reviewSettlement("结算财审", DataChangeLogActionEnum.UPDATE),
        unreviewSettlement("撤销结算财审", DataChangeLogActionEnum.UPDATE),
        paySettlement("内部支付登记", DataChangeLogActionEnum.UPDATE),
        reversePayment("冲销内部支付", DataChangeLogActionEnum.UPDATE),
        cancelSettlement("取消结算调整", DataChangeLogActionEnum.UPDATE),
        update("修改", DataChangeLogActionEnum.UPDATE),
        adjust("申请调整", DataChangeLogActionEnum.UPDATE),
        approveAdjustment("通过调整", DataChangeLogActionEnum.UPDATE),
        rejectAdjustment("驳回调整", DataChangeLogActionEnum.UPDATE),
        approve("审核", DataChangeLogActionEnum.UPDATE),
        approveNoIn("免入库审核", DataChangeLogActionEnum.UPDATE),
        financeApprove("入库财审", DataChangeLogActionEnum.UPDATE),
        financeReverse("撤销入库财审", DataChangeLogActionEnum.UPDATE),
        unapprove("反审核", DataChangeLogActionEnum.UPDATE),
        post("过账", DataChangeLogActionEnum.UPDATE),
        reverse("冲销", DataChangeLogActionEnum.UPDATE),
        delete("删除", DataChangeLogActionEnum.DELETE),
        cancel("作废", DataChangeLogActionEnum.UPDATE);

        /** 用于日志的中文动作前缀。 */
        private final String title;
        /** 持久化的变更分类，见 {@link DataChangeLogActionEnum}。 */
        private final DataChangeLogActionEnum action;
    }

    /**
     * 仅在业务层核验查询权、单头范围及状态查看权后使用。
     * 按核验后的单头定位审计记录 -> 取最近摘要 -> 仅投影时间和动作。
     *
     * @param id 已授权的单头主键
     * @param showExemption 仅物料加工单且拥有本次免入库字段查看权时显示免入库动作
     * @return 最近的单据操作，查询失败交由统一异常链处理
     */
    List<CooperationVO.History> history(Long id, boolean showExemption) {
        // 固定日志类型与目标，不允许调用方附带其他日志条件。
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.COOPERATION_VALUE);
        query.setTargetDataId(id);
        // 不透传系统审计实体中的操作者身份或请求上下文。
        return logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                .map(row -> {
                    // 缺少免入库字段授权时只返回普通审核，不能通过动作名称反推申请人的选择。
                    String operation = row.getOperation();
                    if (!showExemption && (Operation.approveNoIn.title + CooperationKind.material.title).equals(operation)) {
                        operation = Operation.approve.title + CooperationKind.material.title;
                    }
                    return new CooperationVO.History(row.getOccurTime(), operation);
                }).toList();
    }

    /**
     * 交易成功后登记日志。解析动作 -> 提取版本及状态 -> 冻结身份 -> 仅在整笔交易提交后入队。
     *
     * @param doc 保存或流转后的单头，主键由服务端生成
     * @param action 已通过业务白名单检查的动作
     * @param previous 锁定时的状态，仅新建时为空
     * @throws IllegalStateException 未启用事务同步时拒绝登记
     */
    void record(CooperationDocument doc, String action, String previous) {
        // void 是 Java 保留字，作废操作使用专用的枚举项。
        var op = "void".equals(action) ? Operation.cancel : Operation.valueOf(action);
        // 单据名称固定取自系统目录，单号、人员、业务内容及扩展字段均不进入事件。
        String operation = (op == Operation.add && doc.autoTriggerId != null ? "自动生成" : op.title)
                + CooperationKind.valueOf(doc.kind).title;
        // 删除时不传后值，以免把作废记录误记成再次流转。
        String after = op == Operation.delete ? null : doc.status;
        // 只记录系统状态、财审标记和版本，不构造完整单据快照。
        var changes = new ArrayList<AuditFieldChange>();
        if (op == Operation.financeApprove || op == Operation.financeReverse) {
            // 正反动作在原版本上互斥，原值必定与本次结果相反。
            changes.add(AuditFieldChange.builder().field("financeApproved").label("财审状态")
                    .before(Boolean.TRUE.equals(doc.financeApproved) ? "否" : "是")
                    .after(Boolean.TRUE.equals(doc.financeApproved) ? "是" : "否").build());
        }
        if (!Objects.equals(previous, after)) {
            // 相同状态的草稿编辑只体现版本变化。
            changes.add(AuditFieldChange.builder().field("status").label("状态").before(previous).after(after).build());
        }
        // 乐观锁成功更新后版本已由 MyBatis-Plus 自增，删除则仍持有删除前的版本。
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(switch (op.action) {
                    case INSERT -> null;
                    case DELETE -> doc.version.toString();
                    case UPDATE -> Integer.toString(doc.version - 1);
                })
                .after(op == Operation.delete ? null : doc.version.toString()).build());
        // 保留开放平台原始来源，不把应用经办误报为人工操作。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN
                : AuditChangeSourceTypeEnum.THIRD_PARTY;
        // 业务事务内冻结上下文和字段，避免回调时读到下一行的可变数据。
        var event = new DataChangeAuditEventCommand(context(), doc.id, DataChangeLogBusinessTypeEnum.COOPERATION_VALUE,
                op.action.getValue(), source.getValue(), null, operation, null, null, null, null, operation, changes);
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
