package com.diluxue.diplus.boot.module.business.task.service;

import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import org.mockito.ArgumentCaptor;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskActionDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskAddDTO;
import com.diluxue.diplus.boot.module.business.task.domain.dto.OrderTaskUpdateDTO;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderTaskEntity;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskExcelVO;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 任务动作与访问边界回归。
 * @author DiPlus
 * @since 2026/12/28
 */
class OrderTaskServiceTest {
    private final OrderTaskDao dao = mock(OrderTaskDao.class);
    private final OrderTaskAccess access = mock(OrderTaskAccess.class);
    private final BusinessMessageService messages = mock(BusinessMessageService.class);
    private final OrderTaskAudit audit = mock(OrderTaskAudit.class);
    private final OrderTaskService service = new OrderTaskService(dao, access, audit, null, null, mock(UserService.class),
            mock(FieldAccess.class), mock(PageDesignService.class), messages, null);

    /** 独立于 Spring 初始化列映射。 */
    @BeforeAll
    static void metadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "orderTask");
        assistant.setCurrentNamespace(OrderTaskDao.class.getName());
        TableInfoHelper.initTableInfo(assistant, OrderTaskEntity.class);
    }

    /** 当前责任人与创建人不同。 */
    @BeforeEach
    void login() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(user.getUserId()).thenReturn(9L);
        RequestUtil.setRequestUser(user);
    }

    /** 清理当前线程的请求信息。 */
    @AfterEach
    void cleanup() {
        RequestUtil.remove();
    }

    /** 模拟生产单锁内读取的任务和版本。 */
    private OrderTaskEntity row(String status) {
        var row = new OrderTaskEntity();
        row.setId(1L);
        row.setProductionId(2L);
        row.setProductionNo("MO");
        row.setAssigneeId(9L);
        row.setCreateBy(3L);
        row.setStatus(status);
        row.setVersion(5);
        row.setRemindCount(0);
        when(access.target(eq(1L), anyBoolean())).thenAnswer(i -> Wrappers.lambdaQuery(OrderTaskEntity.class));
        when(dao.selectOne(any())).thenReturn(row);
        when(dao.update(eq(row), any())).thenAnswer(i -> {
            row.setVersion(row.getVersion() + 1);
            return 1;
        });
        return row;
    }

    /** 验证注册完整性、来源仅新增可写、系统字段只读和独立动作字段可配置。 */
    @Test
    void directory() {
        var fields = new FieldAccess(OrderTaskVO.class, OrderTaskVO.Create.class, OrderTaskExcelVO.class,
                OrderTaskAddDTO.class, OrderTaskUpdateDTO.class);
        assertTrue(fields.canEdit("orderTaskCreate", "productionId"));
        assertFalse(fields.canEdit("orderTask", "productionId"));
        assertFalse(fields.canEdit("orderTask", "number"));
        assertFalse(fields.canEdit("orderTask", "status"));
        assertTrue(fields.canEdit("orderTask", "assigneeId"));
        assertTrue(fields.canEdit("orderTask", "result"));
        assertTrue(fields.canEdit("orderTask", "cancelReason"));
    }

    /** 不存在或属于其他单据的节点、重复绑定的节点均拒绝派发。 */
    @Test
    void milestoneMustBelongToSourceAndBeFree() {
        var milestones = mock(ProductionMilestoneDao.class);
        var source = new TradeOrderEntity();
        source.setOrderNo("MO");
        when(access.lockSource(2L, false, true)).thenReturn(source);
        when(access.nodeAllowed()).thenReturn(true);
        var create = new OrderTaskService(dao, access, audit, null, milestones, mock(UserService.class),
                mock(FieldAccess.class), mock(PageDesignService.class), messages, null);
        var input = new OrderTaskAddDTO();
        input.setTitle("核对");
        input.setProductionId(2L);
        input.setMilestoneId(12L);
        assertThrows(BusinessException.class, () -> create.create(input));
        var node = new ProductionMilestoneEntity();
        node.setNodeName("开裁");
        when(milestones.selectOne(any())).thenReturn(node);
        when(dao.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> create.create(input));
        verifyNoInteractions(messages, audit);
        verify(dao, never()).insert(any(OrderTaskEntity.class));
    }

    /** 到期当日不算逾期，终态退出待办逾期统计。 */
    @Test
    void overdueBoundary() {
        var today = LocalDate.of(2026, 12, 28);
        assertFalse(OrderTaskService.overdue("PENDING", today, today));
        assertTrue(OrderTaskService.overdue("ACCEPTED", today.minusDays(1), today));
        assertFalse(OrderTaskService.overdue("CANCELLED", today.minusDays(1), today));
        assertFalse(OrderTaskService.overdue("COMPLETED", today.minusDays(1), today));
    }

    /** 改派使用管理范围并清除上轮接收。 */
    @Test
    void reassignClearsReceipt() {
        var row = row("ACCEPTED");
        row.setReceivedAt(LocalDateTime.of(2026, 12, 20, 13, 0));
        assertThrows(BusinessException.class, () -> OrderTaskService.reassign(row, 9L));
        service.assign(new OrderTaskActionDTO.Assign(1L, 5, 10L));
        assertEquals(10L, row.getAssigneeId());
        assertEquals("PENDING", row.getStatus());
        assertNull(row.getReceivedAt());
        verify(access).writable("assigneeId", false);
        verify(access).lockSource(2L, false, true);
        verify(audit).record(1L, 6, "ACCEPTED", "PENDING", "改派订单任务");
    }

    /** 接收后可完成一次，重复完成拒绝。 */
    @Test
    void receiptAndCompletion() {
        var row = row("PENDING");
        assertThrows(BusinessException.class, () -> service.complete(new OrderTaskActionDTO.Complete(1L, 5, null)));
        service.receive(new OrderTaskActionDTO.Command(1L, 5));
        assertNotNull(row.getReceivedAt());
        service.complete(new OrderTaskActionDTO.Complete(1L, 6, "已核对"));
        assertEquals("COMPLETED", row.getStatus());
        assertEquals("已核对", row.getResult());
        verify(access).writable("result", false);
        assertThrows(BusinessException.class, () -> service.complete(new OrderTaskActionDTO.Complete(1L, 7, null)));
        verify(dao, times(2)).update(eq(row), any());
        verify(access, never()).target(1L, false);
    }

    /** 老版本、已撤销任务均不得发送催办。 */
    @Test
    void staleOrCancelled() {
        var row = row("PENDING");
        assertThrows(BusinessException.class, () -> service.remind(new OrderTaskActionDTO.Command(1L, 4)));
        row.setStatus("CANCELLED");
        assertThrows(BusinessException.class, () -> service.remind(new OrderTaskActionDTO.Command(1L, 5)));
        verifyNoInteractions(messages, audit);
    }

    /** 人工催办只推进一次次数与版本。 */
    @Test
    void reminder() {
        var row = row("ACCEPTED");
        row.setUpdateBy(33L);
        row.setUpdateTime(LocalDateTime.of(2026, 12, 21, 9, 30));
        service.remind(new OrderTaskActionDTO.Command(1L, 5));
        assertEquals(1, row.getRemindCount());
        // 模拟 DAO 不会运行自动填充器，入参必须先移除旧审计值。
        assertNull(row.getUpdateBy());
        assertNull(row.getUpdateTime());
        assertNotNull(row.getLastRemindAt());
        verify(access).assignee(9L);
        verify(audit).record(1L, 6, "ACCEPTED", "ACCEPTED", "催办订单任务");
        var message = ArgumentCaptor.forClass(BusinessMessageSendDTO.class);
        verify(messages).sendMessage(message.capture());
        assertEquals(1L, message.getValue().getDataId());
        assertEquals(9L, message.getValue().getReceiverUserId());
        assertEquals(1, message.getValue().getBusinessType());
        assertFalse(message.getValue().getContent().contains(row.getProductionNo()));
    }

    /** 终态撤销不能再次办理，消息仅发送给当前责任人。 */
    @Test
    void cancelStopsFurtherActions() {
        var row = row("PENDING");
        service.cancel(new OrderTaskActionDTO.Cancel(1L, 5, "订单计划取消"));
        assertEquals("CANCELLED", row.getStatus());
        assertNotNull(row.getCancelledAt());
        verify(access).writable("cancelReason", false);
        verify(access).lockSource(2L, false, false);
        assertThrows(BusinessException.class, () -> service.receive(new OrderTaskActionDTO.Command(1L, 6)));
        verify(dao).update(eq(row), any());
    }

    /** 局部编辑没有提交有效字段时保持原版本，不触发变更记录。 */
    @Test
    void noChangeSkipsAudit() {
        var row = row("PENDING");
        row.setTitle("核对");
        var fields = new FieldAccess(OrderTaskVO.class, OrderTaskVO.Create.class, OrderTaskUpdateDTO.class);
        var edit = new OrderTaskService(dao, access, audit, null, null, mock(UserService.class),
                fields, mock(PageDesignService.class), messages, null);
        var request = new OrderTaskUpdateDTO();
        request.setId(1L);
        request.setVersion(5);
        assertNull(edit.update(request));
        verify(dao, never()).update(any(OrderTaskEntity.class), any());
        verifyNoInteractions(messages, audit);
    }

    /** 只有本人办理使用责任人匹配，管理操作和工作簿保持原范围。 */
    @Test
    void scopeIncludesAssigneeOnlyForReading() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var resolver = mock(DataScopeResolver.class);
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 9L, List.of());
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.PRODUCTION_ORDER)).thenReturn(all);
        when(resolver.resolve(DataScopeTypeEnum.ORDER_TASK)).thenReturn(self);
        when(resolver.read(DataScopeTypeEnum.ORDER_TASK)).thenReturn(self);
        var permissions = new OrderTaskAccess(fields, new DataScopeOperations(resolver), resolver,
                mock(TradeOrderDao.class), mock(UserService.class));
        var read = permissions.scoped(true).eq(OrderTaskEntity::getId, 1L).getSqlSegment();
        assertTrue(read.contains("assignee_id") && read.contains("create_by") && read.contains(" OR "), read);
        assertFalse(permissions.scoped(false).getSqlSegment().contains("assignee_id"));
        assertTrue(permissions.target(1L, true).getSqlSegment().contains("assignee_id"));
        assertFalse(permissions.target(1L, false).getSqlSegment().contains("assignee_id"));
        assertTrue(read.contains("EXISTS") && read.contains("s.id=trade_order_task.production_id"), read);
        // 代办不得通过本人责任人例外逃逸应用与经办人的记录范围交集。
        RequestUtil.setOpenAccount(88L);
        assertFalse(permissions.scoped(true).getSqlSegment().contains("assignee_id"));
        var delegated = permissions.target(1L, true).getSqlSegment();
        assertTrue(delegated.contains("assignee_id") && delegated.contains("create_by"), delegated);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCTION_ORDER)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 9L, List.of(6L, 7L)));
        var restricted = permissions.scoped(true).getSqlSegment();
        assertTrue(restricted.contains("s.create_by=") && restricted.contains("s.department_id IN"), restricted);
        when(fields.canView("productionOrder", "orderNo")).thenReturn(false);
        assertThrows(BusinessException.class, () -> permissions.scoped(true));
        assertThrows(BusinessException.class, () -> permissions.lockSource(2L, true, true));
        RequestUtil.setOpenAccount(null);
        assertThrows(BusinessException.class, () -> permissions.scoped(false));
        assertTrue(permissions.scoped(true).getSqlSegment().contains("assignee_id"));
    }
}
