package com.diluxue.diplus.boot.module.business.task.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.task.dao.OrderApprovalDao;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderApprovalUpdateDTO;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderApprovalEntity;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderApprovalVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static com.diluxue.diplus.boot.module.business.task.constant.OrderApprovalAction.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 审批写回、回滚后补记及原单权限回归。
 * @author DiPlus
 * @since 2026/12/29
 */
class OrderApprovalServiceTest {
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final OrderApprovalDao events = mock(OrderApprovalDao.class);
    private final TradeOrderService trade = mock(TradeOrderService.class);
    private final OrderTaskAccess access = mock(OrderTaskAccess.class);
    private final BusinessMessageService messages = mock(BusinessMessageService.class);
    private final PageDesignService pageFields = mock(PageDesignService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final TradeOrderEntity row = new TradeOrderEntity();
    private final OrderApprovalUpdateDTO.Decision input = new OrderApprovalUpdateDTO.Decision();
    private final OrderApprovalEntity previous = new OrderApprovalEntity();
    private final OrderApprovalService service = new OrderApprovalService(tx, events, orders, trade, access,
            mock(OrderTaskAudit.class), mock(DataScopeOperations.class), fields, mock(UserService.class), messages, pageFields);

    /** 建立独立映射 -> 配置原单及会话 -> 准备事件写入。 */
    @BeforeEach
    void setup() {
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "approval");
        mapper.setCurrentNamespace(OrderApprovalDao.class.getName());
        TableInfoHelper.initTableInfo(mapper, OrderApprovalEntity.class);
        TableInfoHelper.initTableInfo(mapper, TradeOrderEntity.class);
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(8L);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(tx.getTransaction(any())).thenAnswer(i -> new SimpleTransactionStatus());
        when(access.granted(anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        row.setKind(OrderKind.ACCESSORY_REQUISITION.name());
        row.setId(4L);
        row.setCreateBy(8L);
        row.setVersion(5);
        row.setStatus("DRAFT");
        input.setVersion(5);
        input.setId(4L);
        input.setRevision(0);
        previous.setOrderVersion(5);
        previous.setRevision(1);
        when(orders.selectOne(any())).thenReturn(row);
        when(events.insert(any(OrderApprovalEntity.class))).thenReturn(1);
    }

    /** 清除模拟身份。 */
    @AfterEach
    void cleanup() {
        RequestUtil.remove();
    }

    @Test
    void directory() {
        var catalog = new FieldAccess(OrderApprovalVO.class);
        assertTrue(catalog.canEdit("tradeApproval", "copyUserName"));
        assertTrue(catalog.canEdit("tradeApproval", "opinion"));
        assertFalse(catalog.canEdit("tradeApproval", "action"));
        assertFalse(catalog.canEdit("tradeApproval", "createTime"));
    }

    @Test
    void originalKindAndStatusAreAppliedOnce() {
        doAnswer(i -> {
            assertEquals(OrderKind.ACCESSORY_REQUISITION, OrderKind.current());
            row.setVersion(6);
            return null;
        }).when(trade).transition(any(), eq("approve"));
        assertEquals("4", service.apply(input, APPROVE));
        verify(events).insert(argThat((OrderApprovalEntity e) -> e.getAction() == APPROVE && e.getOrderVersion() == 6));
        assertNull(OrderKind.current());
        assertThrows(BusinessException.class, () -> service.apply(input, APPROVE));
        verify(trade, times(1)).transition(any(), anyString());
        verify(pageFields).notifySuccess("accessoryRequisition", "approve", List.of(4L));
    }

    @Test
    void writeBackRollsBackBeforeFailureIsRecorded() {
        input.setOpinion("确认");
        doThrow(new IllegalStateException()).when(trade).transition(any(), eq("approve"));
        assertThrows(IllegalStateException.class, () -> service.apply(input, APPROVE));
        var order = inOrder(tx, events);
        order.verify(tx).rollback(any());
        order.verify(events).insert(argThat((OrderApprovalEntity e) -> e.getAction() == FAILED && "确认".equals(e.getOpinion())));
        order.verify(tx).commit(any());
        verifyNoInteractions(pageFields);
        assertNull(OrderKind.current());
    }

    @Test
    void concurrentVersionAfterRollbackIsNotContaminated() {
        doAnswer(i -> {
            row.setVersion(6);
            throw new IllegalStateException();
        }).when(trade).transition(any(), eq("approve"));
        assertThrows(IllegalStateException.class, () -> service.apply(input, APPROVE));
        verify(events, never()).insert(any(OrderApprovalEntity.class));
    }

    @Test
    void onlyLastFailedVersionCanRetry() {
        previous.setAction(FAILED);
        input.setRevision(1);
        when(events.selectOne(any())).thenReturn(previous);
        assertThrows(BusinessException.class, () -> service.apply(input, APPROVE));
        service.apply(input, RETRY);
        verify(trade).transition(any(), eq("retryApproval"));
        verify(pageFields).notifySuccess("accessoryRequisition", "approve", List.of(4L));
        previous.setOrderVersion(4);
        assertThrows(BusinessException.class, () -> service.apply(input, RETRY));
    }

    @Test
    void onlyCreatorCanRestartAndRestartDoesNotApprove() {
        previous.setAction(REJECT);
        input.setRevision(1);
        when(events.selectOne(any())).thenReturn(previous);
        row.setCreateBy(9L);
        assertThrows(BusinessException.class, () -> service.apply(input, RESTART));
        row.setCreateBy(8L);
        service.apply(input, RESTART);
        verifyNoInteractions(trade);
    }

    @Test
    void rejectionUsesTheOriginalNotificationBinding() {
        input.setOpinion("需要修改");
        service.apply(input, REJECT);
        verify(pageFields).notifySuccess("accessoryRequisition", "reject", List.of(4L));
    }

    @Test
    void rejectNeedsReasonAndNeverCreatesRetryOnFailure() {
        assertThrows(BusinessException.class, () -> service.apply(input, REJECT));
        input.setOpinion("不通过");
        doThrow(new IllegalStateException()).when(trade).transition(any(), eq("reject"));
        assertThrows(IllegalStateException.class, () -> service.apply(input, REJECT));
        verify(events, never()).insert(any(OrderApprovalEntity.class));
    }

    @Test
    void missingOriginalPermissionBlocksWriteBack() {
        when(access.granted("order:accessoryrequisition:approve")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.apply(input, APPROVE));
        verifyNoInteractions(trade, events);
    }

    @Test
    void copyDoesNotConferSourceOrPersonnelAccess() {
        previous.setAction(REJECT);
        previous.setOpinion("受限");
        previous.setCopyUserId(90L);
        when(fields.canView("accessoryRequisition", "reason")).thenReturn(false);
        when(fields.canView("systemUser", "realName")).thenReturn(false);
        when(events.selectList(any())).thenReturn(List.of(previous));
        var record = service.history(4L).records().getFirst();
        assertNull(record.getOpinion());
        assertNull(record.getCopyUserName());
    }

    /** 抄送实际经过原审批事务，消息服务只用模拟对象，不能改接收人或泄露原单。 */
    @Test
    void copyNotificationHasNoSourceOrDecisionAuthority() {
        // 原单版本及事件修订号沿用审批校验。
        var copy = new OrderApprovalUpdateDTO.Copy();
        copy.setId(row.getId());
        copy.setVersion(row.getVersion());
        copy.setRevision(0);
        copy.setCopyUserId(90L);
        // 只捕获内部抄送，不得调用原单审核写回。
        service.apply(copy, COPY);
        verifyNoInteractions(trade);
        ArgumentCaptor<BusinessMessageSendDTO> notification = ArgumentCaptor.captor();
        verify(messages).sendMessage(notification.capture());
        // 消息只定向到收件人可查的抄送列表，不能携带原单主键。
        var message = notification.getValue();
        assertEquals(copy.getCopyUserId(), message.getReceiverUserId());
        assertEquals(BusinessMessageChannelEnum.MAIL.getValue(), message.getMessageChannel());
        assertEquals(BusinessMessageBusinessTypeEnum.APPROVAL_COPY.getValue(), message.getBusinessType());
        assertNull(message.getDataId());
    }

    @Test
    void staleRevisionOrRepeatedCopyAreRejected() {
        var copy = new OrderApprovalUpdateDTO.Copy();
        copy.setId(4L);
        copy.setVersion(5);
        copy.setRevision(1);
        copy.setCopyUserId(90L);
        assertThrows(BusinessException.class, () -> service.apply(copy, COPY));
        copy.setRevision(0);
        when(events.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.apply(copy, COPY));
        verifyNoInteractions(messages, trade);
    }
}
