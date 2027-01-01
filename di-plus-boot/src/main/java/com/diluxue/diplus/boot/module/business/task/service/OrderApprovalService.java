package com.diluxue.diplus.boot.module.business.task.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.task.constant.OrderApprovalAction;
import com.diluxue.diplus.boot.module.business.task.dao.OrderApprovalDao;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderApprovalUpdateDTO;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderApprovalEntity;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderApprovalVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static com.diluxue.diplus.boot.module.business.task.constant.OrderApprovalAction.*;
import static com.diluxue.diplus.boot.module.business.task.service.OrderTaskAccess.check;
import static com.diluxue.diplus.boot.module.business.task.service.OrderTaskAccess.permit;

/**
 * 按实际订单类型执行审批。原单及副作用必须一起回滚，回滚后仅可追加失败记录。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class OrderApprovalService {
    /** 审批意见不与原单其他说明共用授权。 */
    private static final String RESOURCE = "tradeApproval";
    /** 已办、失权和失效版本都需重新读取原单。 */
    private static final String STALE = "原单或审批进度已经变化，请刷新";
    /** 待办只含草稿和启用了提交的采购单。 */
    private static final Set<String> WAITING = Set.of("DRAFT", "SUBMITTED");
    /** 与原单近期变更窗口保持一致。 */
    private static final int LIMIT = 100;

    private final PlatformTransactionManager transactions;
    private final OrderApprovalDao events;
    private final TradeOrderDao orders;
    private final TradeOrderService trade;
    private final OrderTaskAccess access;
    private final OrderTaskAudit audit;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;
    private final UserService users;
    private final BusinessMessageService messages;
    private final PageDesignService pageFields;

    /** 先只取原单类型 -> 复核来源查询及目标动作 -> 以原始范围重新读单，写入时锁行。 */
    private TradeOrderEntity source(Long id, OrderApprovalAction action) {
        // 不信任客户端传入的单据类型，也不返回未核权的来源数据。
        permit(access.granted("order:task:query") && access.granted("order:task:approval") && fields.canView(RESOURCE, "action"));
        // 五类单据共表，按唯一主键确定原单授权和接口路径。
        var header = orders.selectOne(Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getKind)
                .eq(TradeOrderEntity::getId, id));
        // 未命中和未授权统一拒绝。
        permit(header != null);
        // 来自数据库的受控类型决定后续权限上下文。
        var kind = OrderKind.valueOf(header.getKind());
        // 原单资源键转换为各自菜单权限码与受控接口。
        var prefix = "order:" + kind.resource.toLowerCase(Locale.ROOT) + ":";
        // 枚举名称与原单地址一一对应。
        var path = "/openapi/order/" + kind.name().toLowerCase(Locale.ROOT).replace('_', '-');
        // 状态和单号不可见时，不对外提供审批进度。
        permit(access.granted(prefix + "query") && fields.canView(kind.resource, "orderNo")
                && fields.canView(kind.resource, "status"));
        // 开放平台还须被授权读取对应的原单。
        RequestUtil.requireOpenRoute("GET " + path + "/{id}");
        if (action != null) {
            // 新动作和原单动作分别复核，重试不能单独获得审核能力。
            permit(action != FAILED && access.granted("order:task:" + action.name().toLowerCase(Locale.ROOT)));
            if (action == APPROVE || action == RETRY || action == REJECT) {
                // 驳回走原单拒绝动作，重试和同意都使用原单审核。
                var operation = action == REJECT ? "reject" : "approve";
                // 当前身份和外部应用均须拥有实际原单入口。
                permit(access.granted(prefix + operation));
                RequestUtil.requireOpenRoute("PUT " + path + "/" + operation);
            }
        }
        // 受控查询不使用关联人员额外读权限。
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getKind, TradeOrderEntity::getStatus,
                        TradeOrderEntity::getVersion, TradeOrderEntity::getCreateBy)
                .eq(TradeOrderEntity::getKind, kind.name()).eq(TradeOrderEntity::getId, id);
        // 统一按照原单、审批记录顺序串行。
        scopes.query(query, kind.scope, TradeOrderEntity::getDepartmentId);
        // 读时间线不加写锁。
        var order = orders.selectOne(query.last(action != null, "FOR UPDATE"));
        // 不向越界人员泄露审批记录。
        permit(order != null);
        return order;
    }

    /** 按原单序号倒排 -> 跳过抄送时取实际办理记录，否则取最新事件。 */
    private OrderApprovalEntity last(Long id, boolean decision) {
        // 不按生成主键或时间排序，避免同秒和跨节点顺序偏差。
        return events.selectOne(Wrappers.lambdaQuery(OrderApprovalEntity.class).eq(OrderApprovalEntity::getOrderId, id)
                .ne(decision, OrderApprovalEntity::getAction, COPY).orderByDesc(OrderApprovalEntity::getRevision).last("LIMIT 1"));
    }

    /** 只认同一版本最后实际结果 -> 抄送不改变办理资格，旧版失败不能写回新版原单。 */
    static OrderApprovalAction current(TradeOrderEntity row, OrderApprovalEntity latest) {
        // 允许反审或修订后的原单重新走正常待办。
        return latest != null && Objects.equals(latest.getOrderVersion(), row.getVersion()) ? latest.getAction() : null;
    }

    /** 先确定原单及最近动作 -> 按员工范围批量取姓名 -> 裁剪意见和重启标记。 */
    @Transactional(readOnly = true)
    public OrderApprovalVO.History history(Long id) {
        // 同一只读事务读取版本和序号。
        var row = source(id, null);
        // 只显示最近窗口，实际状态不因大量抄送而丢失。
        var records = events.selectList(Wrappers.lambdaQuery(OrderApprovalEntity.class)
                .eq(OrderApprovalEntity::getOrderId, id).orderByDesc(OrderApprovalEntity::getRevision).last("LIMIT " + LIMIT));
        // 员工姓名仅在同时具备业务和人员授权时解析。
        var recipients = records.stream().map(OrderApprovalEntity::getCopyUserId).filter(Objects::nonNull).distinct().toList();
        // 控制抄送名单的跨资源可见性。
        Map<Long, String> names = !recipients.isEmpty() && access.granted("system:user:query")
                && fields.canView("systemUser", "realName") && fields.canView(RESOURCE, "copyUserName")
                ? users.visibleNames(recipients) : Map.of();
        // 驳回正文也写在原单拒绝原因中，不能降低查看要求。
        var kind = OrderKind.valueOf(row.getKind());
        // 每个事件均按本次读取者重新投影。
        var views = records.stream().map(record -> {
            // 不返回审批人或抄送人的内部主键。
            var view = new OrderApprovalVO();
            // 序号用于下次提交的并发校验。
            view.setRevision(record.getRevision());
            view.setAction(record.getAction().name());
            if (fields.canView(RESOURCE, "createTime")) view.setCreateTime(record.getCreateTime());
            if (record.getCopyUserId() != null) view.setCopyUserName(names.get(record.getCopyUserId()));
            if (fields.canView(RESOURCE, "opinion") && (record.getAction() != REJECT || fields.canView(kind.resource, "reason"))) {
                // 隐藏的驳回原因不能从时间线回显。
                view.setOpinion(record.getOpinion());
            }
            return view;
        }).toList();
        // 有效结论与抄送分开计算。
        var actual = current(row, last(id, true));
        // 仅本人创建的被驳回单可以重新发起。
        boolean waiting = WAITING.contains(row.getStatus());
        // 版本只用于前端乐观锁，不构成写授权。
        return new OrderApprovalVO.History(row.getVersion(), records.isEmpty() ? 0 : records.getFirst().getRevision(),
                waiting && actual == REJECT && row.getCreateBy().equals(RequestUtil.getRequestUserId()),
                waiting && actual == FAILED, waiting && actual != REJECT && actual != FAILED, views);
    }

    /**
     * 原单审批和成功事件同事务 -> 仅原审核调用失败时，完全回滚后重新核权并记失败事件 -> 原错误继续上抛。
     * @param input 服务端绑定的动作参数
     * @param action 控制器固定的动作
     * @return 原单主键
     */
    public String apply(OrderApprovalUpdateDTO input, OrderApprovalAction action) {
        // 每次审批占独立事务，原单的声明式事务加入该边界。
        var tx = new TransactionTemplate(transactions);
        // 审核失败后需要在已结束的业务事务之外追加失败轨迹。
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        // 只有实际调用审核写回时出现异常才把事件置为 FAILED。
        var event = new OrderApprovalEntity();
        try {
            // 同一事务核权、写回及追加成功记录。
            tx.executeWithoutResult(status -> process(input, action, event));
        } catch (RuntimeException failure) {
            // 不把原异常文本或受控内容写入日志和抄送。
            log.error("订单审批 - 办理失败, action: {}", action);
            if (event.getAction() == FAILED) {
                // 回滚后若原单被其他人修改，不得污染新的审批轮次。
                tx.executeWithoutResult(status -> {
                    // 对同一身份复查原始动作权限，避免撤权后再次写入。
                    var row = source(input.getId(), action);
                    // 按新事务中的版本和最新事件防并发插入。
                    if (matches(input, row, last(row.getId(), false))) append(event);
                });
            }
            throw failure;
        }
        // 成功后返回原单定位键。
        return input.getId().toString();
    }

    /** 同时核对原单版本和上一次事件序号，未办过时只接受零。 */
    static boolean matches(OrderApprovalUpdateDTO input, TradeOrderEntity row, OrderApprovalEntity latest) {
        // 防止两个不同入口携带同一原单版本覆盖进度。
        return input.getVersion().equals(row.getVersion())
                && input.getRevision() == (latest == null ? 0 : latest.getRevision().intValue());
    }

    /** 核对读到的原单与审批轮次 -> 对应动作执行原单流转或站内抄送 -> 追加只读事件。 */
    private void process(OrderApprovalUpdateDTO input, OrderApprovalAction action, OrderApprovalEntity event) {
        // 先锁定启用的抄送人，保持人员在业务单头之前的统一顺序。
        if (input instanceof OrderApprovalUpdateDTO.Copy copy) {
            // 抄送人和任务责任人使用不同业务授权。
            permit(action == COPY && fields.canView(RESOURCE, "copyUserName"));
            fields.requireEdit(RESOURCE, "copyUserName");
            access.lockVisibleUser(copy.getCopyUserId());
            event.setCopyUserId(copy.getCopyUserId());
        }
        // 当前原单的独占锁保证所有事件写入串行。
        var row = source(input.getId(), action);
        // 抄送也参与版本检查，防止同一份表单重复投递。
        check(matches(input, row, last(row.getId(), false)), STALE);
        // 统一设置不可伪造的事件属性。
        event.setOrderId(row.getId());
        event.setOrderVersion(row.getVersion());
        event.setRevision(input.getRevision() + 1);
        event.setAction(action);
        // 保证等待行锁期间撤权后无法执行。
        RequestUtil.verifyCurrentSession();
        if (action == COPY) {
            // 标记为抄送入口，不复制业务字段。
            copy(event);
        } else {
            // 业务处置与抄送分开判定。
            var latest = last(row.getId(), true);
            // 有效轮次内驳回要先重启，写回失败只能显式重试。
            var actual = current(row, latest);
            // 已审和作废订单只允许查看轨迹或抄送。
            check(WAITING.contains(row.getStatus()), STALE);
            if (action == RESTART) {
                // 只允许原单创建人重新发起。
                check(actual == REJECT && row.getCreateBy().equals(RequestUtil.getRequestUserId()), "仅原单创建人可重启已驳回的审批");
            } else {
                // 重试必须绑定原失败意见，不从请求重新接收。
                check(action == RETRY ? actual == FAILED : actual != REJECT && actual != FAILED, STALE);
                // 普通意见和拒绝原因分开授权。
                if (input instanceof OrderApprovalUpdateDTO.Decision decision && decision.getOpinion() != null) {
                    // 有意见时必须同时具备查看和写入权限。
                    permit(fields.canView(RESOURCE, "opinion"));
                    fields.requireEdit(RESOURCE, "opinion");
                    event.setOpinion(decision.getOpinion().strip());
                }
                if (action == REJECT) {
                    // 拒绝原因与原单共用正文，原单写入时还会核验修改权。
                    permit(fields.canView(OrderKind.valueOf(row.getKind()).resource, "reason"));
                    check(event.getOpinion() != null && !event.getOpinion().isBlank(), "请填写驳回意见");
                }
                if (action == RETRY) {
                    // 重试不允许绕过上次意见查看权。
                    permit(latest.getOpinion() == null || fields.canView(RESOURCE, "opinion"));
                    event.setOpinion(latest.getOpinion());
                }
                // 通过原单服务执行并完整保留预付款、扣料与制单等事务联动。
                transition(row, event);
            }
        }
        // 与原单成功状态或站内信一并提交。
        append(event);
    }

    /** 绑定已核实的原单类型 -> 调用原单代理 -> 取得实际保存的最新版本。 */
    private void transition(TradeOrderEntity row, OrderApprovalEntity event) {
        // 固定操作和原单版本，禁止利用审批更新其他业务属性。
        var command = new OrderActionDTO();
        // 写回直接使用持锁记录的数据。
        command.setId(row.getId());
        command.setVersion(row.getVersion());
        // 只有拒绝时写入原单原因。
        boolean reject = event.getAction() == REJECT;
        if (reject) command.setReason(event.getOpinion());
        // 在原始单据上下文中进行字段映射、状态流转与变更审计。
        OrderKind.valueOf(row.getKind()).withTarget(() -> {
            try {
                // Spring 代理将原单状态和下游联动加入当前事务。
                trade.transition(command, reject ? "reject" : event.getAction() == RETRY ? "retryApproval" : "approve");
            } catch (RuntimeException failure) {
                // 拒绝失败不能伪装为同意后的待重试。
                if (!reject) event.setAction(FAILED);
                throw failure;
            }
            // 该路径不经过原单控制器，按原审核或驳回动作登记事务提交后的通知。
            pageFields.notifySuccess(OrderKind.current().resource, reject ? "reject" : "approve", List.of(row.getId()));
            return null;
        });
        // 关联操作可能再更新原单，不能直接假定仅加一。
        var saved = orders.selectOne(Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getVersion)
                .eq(TradeOrderEntity::getId, row.getId()).eq(TradeOrderEntity::getKind, row.getKind()));
        // 持锁记录在同事务内丢失应整笔回滚。
        check(saved != null, STALE);
        event.setOrderVersion(saved.getVersion());
    }

    /** 按人员、原单和原单版本去重 -> 发送无正文的站内提醒。 */
    private void copy(OrderApprovalEntity event) {
        // 唯一键防并发，此处提供可读提示。
        check(!events.exists(Wrappers.lambdaQuery(OrderApprovalEntity.class)
                .eq(OrderApprovalEntity::getCopyUserId, event.getCopyUserId())
                .eq(OrderApprovalEntity::getOrderId, event.getOrderId())
                .eq(OrderApprovalEntity::getOrderVersion, event.getOrderVersion())), "该版本已抄送此人");
        // 不在消息正文带出单号、主键、姓名或意见。
        var message = new BusinessMessageSendDTO();
        // 站内类型无需投递任何外部渠道。
        message.setMessageChannel(BusinessMessageChannelEnum.MAIL.getValue());
        // 只提示收件人打开抄送列表，消息不附原单标识或操作凭据。
        message.setBusinessType(BusinessMessageBusinessTypeEnum.APPROVAL_COPY.getValue());
        message.setReceiverUserType(UserTypeEnum.ADMIN_USER.getValue());
        message.setReceiverUserId(event.getCopyUserId());
        message.setTitle("收到订单审批抄送");
        message.setContent("请到“订单任务与审批待办”的“抄送我的”页签，选择单据类型并查看审批记录。也可在原单列表勾选“抄送我的”。");
        messages.sendMessage(message);
    }

    /** 复核会话 -> 追加唯一事件 -> 提交后按原单记录无正文的变更摘要。 */
    private void append(OrderApprovalEntity event) {
        // 会话失效使本次写入作废。
        RequestUtil.verifyCurrentSession();
        // 单据锁与唯一键共同保证同一版轨迹只追加一次。
        check(events.insert(event) == 1, STALE);
        // 变更日志只保留操作摘要及事件序号。
        audit.approval(event);
        log.info("订单审批 - 记录操作, action: {}", event.getAction());
    }
}
