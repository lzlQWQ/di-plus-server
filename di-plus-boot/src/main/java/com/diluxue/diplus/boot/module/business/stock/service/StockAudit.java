package com.diluxue.diplus.boot.module.business.stock.service;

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
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 库存单据与系统审计的双向接入。统一保存、流转入口共用多个动作，按实际动作和 API 身份投递摘要。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
@RequiredArgsConstructor
public class StockAudit {
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 与采购单、生产订单的近期变更窗口一致。 */
    private static final int HISTORY_LIMIT = 100;

    /** 将已校验的业务动作转换为统一日志动作，避免把用户输入当成摘要。 */
    @RequiredArgsConstructor
    private enum Operation {
        pack("装框", DataChangeLogActionEnum.UPDATE),
        unpack("清框", DataChangeLogActionEnum.UPDATE),
        add("新建", DataChangeLogActionEnum.INSERT),
        closeSettlement("关闭待结", DataChangeLogActionEnum.UPDATE),
        reopenSettlement("恢复待结", DataChangeLogActionEnum.UPDATE),
        transferSettlement("批转结算", DataChangeLogActionEnum.UPDATE),
        reviewSettlement("结算财审", DataChangeLogActionEnum.UPDATE),
        unreviewSettlement("撤销结算财审", DataChangeLogActionEnum.UPDATE),
        cancelSettlement("取消结算", DataChangeLogActionEnum.UPDATE),
        update("修改", DataChangeLogActionEnum.UPDATE),
        submit("提交", DataChangeLogActionEnum.UPDATE),
        withdraw("撤回", DataChangeLogActionEnum.UPDATE),
        approve("审核", DataChangeLogActionEnum.UPDATE),
        forceapprove("强制审核", DataChangeLogActionEnum.UPDATE),
        startcode("启用条码", DataChangeLogActionEnum.UPDATE),
        stopcode("停用条码", DataChangeLogActionEnum.UPDATE),
        unapprove("反审核", DataChangeLogActionEnum.UPDATE),
        post("过账", DataChangeLogActionEnum.UPDATE),
        reverse("冲销", DataChangeLogActionEnum.UPDATE),
        close("关闭未发余量", DataChangeLogActionEnum.UPDATE),
        reopen("恢复", DataChangeLogActionEnum.UPDATE),
        ship("批量转出", DataChangeLogActionEnum.UPDATE),
        shipByBox("按箱转出", DataChangeLogActionEnum.UPDATE),
        ratio("编辑配比", DataChangeLogActionEnum.UPDATE),
        clearRatio("清空配比", DataChangeLogActionEnum.UPDATE),
        ratioDispatch("按配比转出", DataChangeLogActionEnum.UPDATE),
        relocate("跨仓转调拨", DataChangeLogActionEnum.UPDATE),
        priceReview("审价", DataChangeLogActionEnum.UPDATE),
        undoPriceReview("撤销审价", DataChangeLogActionEnum.UPDATE),
        financeReview("财审", DataChangeLogActionEnum.UPDATE),
        undoFinanceReview("撤销财审", DataChangeLogActionEnum.UPDATE),
        receive("确认收货", DataChangeLogActionEnum.UPDATE),
        undoReceive("撤销收货", DataChangeLogActionEnum.UPDATE),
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
     * @return 最近的单据操作，查询失败交由统一异常链处理
     */
    List<StockVO.History> history(Long id) {
        // 固定日志类型与目标，不允许调用方附带其他日志条件。
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.STOCK_VALUE);
        query.setTargetDataId(id);
        // 不透传系统审计实体中的操作者身份或请求上下文。
        return logs.queryByTarget(new Page<>(1, HISTORY_LIMIT, false), query).stream()
                .map(row -> new StockVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /**
     * 交易成功后登记日志。解析动作 -> 提取版本及状态 -> 冻结身份 -> 仅在整笔交易提交后入队。
     *
     * @param doc 保存或流转后的单头，主键由服务端生成
     * @param action 已通过业务白名单检查的动作
     * @param previous 锁定时的状态，仅新建时为空
     * @throws IllegalStateException 未启用事务同步时拒绝登记
     */
    void record(StockDocument doc, String action, String previous) {
        // 状态流转和独立操作不接收新凭图，沿用当前文件避免误报附件变更。
        record(doc, action, previous, doc.receiptImage);
    }

    /**
     * 获取锁定的历史凭图 -> 按是否新增、移除或替换构造摘要 -> 和原单状态、版本一起在提交后发布。
     * @param doc 本次落库后的单头
     * @param action 已核准的业务动作
     * @param previous 原状态，新建为空
     * @param oldImage 锁定的原凭图，仅用于判断变更，不保存文件主键和地址
     * @throws IllegalStateException 未开启事务同步时禁止登记
     */
    void record(StockDocument doc, String action, String previous, Long oldImage) {
        // 未编辑附图的流转与原单图调用均保留既有附图，不误报更换。
        record(doc, action, previous, oldImage, doc.receiptImageExtras);
    }

    /** 比较原首图和有序附图 -> 只记录同一个授权字段的操作结果，不记录数量、标识或链接。 */
    void record(StockDocument doc, String action, String previous, Long oldImage, String oldExtras) {
        // void 是 Java 保留字，作废操作使用专用的枚举项。
        var op = "void".equals(action) ? Operation.cancel : Operation.valueOf(action);
        // 单据名称固定取自系统目录，单号、人员、业务内容及扩展字段均不进入事件。
        String operation = (op == Operation.add && doc.receiptOriginId != null ? "入库自动生成" : op.title)
                + StockKind.valueOf(doc.kind).title;
        // 删除时不传后值，以免把作废记录误记成再次流转。
        String after = op == Operation.delete ? null : doc.status;
        // 只记录系统状态、凭图变更摘要、财审标记和版本，不构造完整单据快照。
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(oldImage, doc.receiptImage) || !Objects.equals(oldExtras, doc.receiptImageExtras)) {
            // 普通单据历史只显示操作，独立审计也不保存凭图内容。
            changes.add(AuditFieldChange.builder().field("receiptImage").label("凭图")
                    .before(oldImage == null ? "未附图" : "已附图")
                    .after(doc.receiptImage == null ? "已移除" : oldImage == null ? "已附图" : "已更换").build());
        }
        if (StockKind.selfin.name().equals(doc.kind) && (op == Operation.financeReview || op == Operation.undoFinanceReview)) {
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
        var event = new DataChangeAuditEventCommand(context(), doc.id, DataChangeLogBusinessTypeEnum.STOCK_VALUE,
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

    /** 改批不改变余额，只记录原批次的版本变化 -> 原值在受控的业务追溯中按权限查看。 */
    void rebatch(Long lotId, long version) {
        // 应用接口保留代办用户与来源，历史中不写入批号原文。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var diff = AuditFieldChange.builder().field("revision").label("批次版本")
                .before(Long.toString(version - 1)).after(Long.toString(version)).build();
        // 与库存单据使用相同的提交后投递机制。
        var event = new DataChangeAuditEventCommand(context(), lotId, DataChangeLogBusinessTypeEnum.STOCK_REBATCH.getValue(),
                DataChangeLogActionEnum.UPDATE.getValue(), source.getValue(), null, "成品改批", null, null, null, null, "成品改批", List.of(diff));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 整批提交成功 -> 发布单批变更。 */
            @Override
            public void afterCommit() {
                // 使用公共审计队列。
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
