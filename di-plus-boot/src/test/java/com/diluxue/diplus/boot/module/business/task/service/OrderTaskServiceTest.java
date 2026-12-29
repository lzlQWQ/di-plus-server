package com.diluxue.diplus.boot.module.business.task.service;

import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Map;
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
        TableInfoHelper.initTableInfo(assistant, TradeOrderEntity.class);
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

    /** 两个来源逆序提交，事务必须先锁主键小的生产订单且保持响应顺序。 */
    private List<OrderTaskActionDTO.Command> batch(OrderTaskEntity first, OrderTaskEntity second) {
        second.setId(2L);
        second.setProductionId(1L);
        when(access.targets(anyBoolean())).thenAnswer(i -> Wrappers.lambdaQuery(OrderTaskEntity.class));
        when(access.target(eq(2L), anyBoolean())).thenAnswer(i -> Wrappers.lambdaQuery(OrderTaskEntity.class));
        when(dao.selectList(any())).thenReturn(List.of(second, first));
        when(dao.update(any(OrderTaskEntity.class), any())).thenAnswer(i -> {
            OrderTaskEntity row = i.getArgument(0);
            row.setVersion(row.getVersion() + 1);
            return 1;
        });
        return List.of(new OrderTaskActionDTO.Command(1L, 5), new OrderTaskActionDTO.Command(2L, 5));
    }

    /** 面料和辅料独立核权 -> 单据与办理仓均由任务读取 -> 预览不写状态。 */
    @Test
    void taskIssuesOnlyUseAuthorizedMaterialKind() {
        var task = row("ACCEPTED");
        task.setWarehouseId(60L);
        var fields = mock(FieldAccess.class);
        var source = new OrderTaskService(dao, access, audit, null, null, mock(UserService.class),
                fields, mock(PageDesignService.class), messages, null);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(access.granted(anyString())).thenReturn(true);
        when(access.granted("notice:accessory:add")).thenReturn(false);
        when(access.warehouse(60L, "fabricissue")).thenReturn("面料仓");
        var result = source.issue(1L, 5, NoticeKind.fabric);
        assertEquals(2L, result.productionId());
        assertEquals("面料仓", result.warehouseName());
        assertThrows(BusinessException.class, () -> source.issue(1L, 5, NoticeKind.accessory));
        assertThrows(BusinessException.class, () -> source.issue(1L, 4, NoticeKind.fabric));
        verify(dao, never()).update(any(OrderTaskEntity.class), any());
    }

    /** 只传入任务所属生产单 -> 读取实际报工余额 -> 撤销规格权限后拒绝再次查询。 */
    @Test
    void taskReceiptUsesLiveProgress() {
        var task = row("PENDING");
        task.setWarehouseId(60L);
        var fields = mock(FieldAccess.class);
        var stock = mock(StockReferences.class);
        var source = new OrderTaskService(dao, access, audit, null, null, mock(UserService.class),
                fields, mock(PageDesignService.class), messages, null);
        ReflectionTestUtils.setField(source, "stock", stock);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(access.granted(anyString())).thenReturn(true);
        when(access.warehouse(60L, "selfin")).thenReturn("成品仓");
        when(stock.visible(StockKind.selfin, "skuId")).thenReturn(true, false);
        when(stock.taskProgress(2L, "BG")).thenReturn(List.of(Map.of("value", "701", "label", "BG", "available", "7")));
        var result = source.receipt(1L, 5, "BG");
        assertEquals("成品仓", result.warehouseName());
        assertEquals("7", result.reports().getFirst().available());
        assertThrows(BusinessException.class, () -> source.receipt(1L, 5, "BG"));
        verify(stock).taskProgress(2L, "BG");
    }

    /** 两个任务批量换仓 -> 只更新实际变化的行 -> 旧版本重放拒绝。 */
    @Test
    void updateTaskWarehouse() {
        var first = row("PENDING");
        var second = row("ACCEPTED");
        first.setWarehouseId(60L);
        second.setWarehouseId(70L);
        var request = new OrderTaskActionDTO.Warehouses(batch(first, second), 70L);
        assertEquals(List.of("1", "2"), service.warehouses(request));
        assertEquals(70L, first.getWarehouseId());
        assertEquals(6, first.getVersion());
        assertEquals(5, second.getVersion());
        verify(access).warehouse(60L, null);
        verify(access).warehouse(70L, null);
        verify(audit).record(1L, 6, "PENDING", "PENDING", "设置任务办理仓库");
        assertThrows(BusinessException.class, () -> service.warehouses(request));
    }

    /** 选中非在办任务 -> 拒绝整批 -> 仓库和日志都保持原值。 */
    @Test
    void closedTaskCannotChangeWarehouse() {
        var first = row("PENDING");
        var second = row("COMPLETED");
        var request = new OrderTaskActionDTO.Warehouses(batch(first, second), 70L);
        assertThrows(BusinessException.class, () -> service.warehouses(request));
        verify(dao, never()).update(any(OrderTaskEntity.class), any());
        verifyNoInteractions(audit);
    }

    /** 个人任务批量接收和完成按版本逐项复核，说明仅向有权用户开放。 */
    @Test
    void batchReceiveAndComplete() {
        var first = row("PENDING");
        var second = row("PENDING");
        var selected = batch(first, second);
        assertEquals(List.of("1", "2"), service.batchReceive(new OrderTaskActionDTO.Batch(selected)));
        var order = inOrder(access);
        order.verify(access).lockSource(1L, true, true);
        order.verify(access).lockSource(2L, true, true);
        verify(audit, times(2)).record(anyLong(), eq(6), eq("PENDING"), eq("ACCEPTED"), eq("接收订单任务"));
        assertThrows(BusinessException.class, () -> service.batchReceive(new OrderTaskActionDTO.Batch(selected)));
        var next = selected.stream().map(c -> new OrderTaskActionDTO.Command(c.id(), 6)).toList();
        first.setNodeName("裁剪");
        var complete = new OrderTaskActionDTO.BatchComplete(next, "已核对");
        assertThrows(BusinessException.class, () -> service.batchComplete(complete));
        verifyNoInteractions(messages);
        second.setNodeName("裁剪");
        assertEquals(List.of("1", "2"), service.batchComplete(complete));
        verify(access, times(2)).writable("result", false);
        verify(messages, times(2)).sendMessage(any(BusinessMessageSendDTO.class));
        assertEquals("已核对", second.getResult());
        assertEquals("COMPLETED", first.getStatus());
    }

    /** 重复或部分不可见目标在写入和催办前拒绝。 */
    @Test
    void batchRejectsDuplicatesAndOutOfScope() {
        var command = new OrderTaskActionDTO.Command(1L, 5);
        var duplicate = new OrderTaskActionDTO.Batch(List.of(command, command));
        assertThrows(BusinessException.class, () -> service.batchRemind(duplicate));
        verifyNoInteractions(dao);
        var first = row("PENDING");
        var selected = batch(first, row("ACCEPTED"));
        when(dao.selectList(any())).thenReturn(List.of(first));
        assertThrows(BusinessException.class, () -> service.batchRemind(new OrderTaskActionDTO.Batch(selected)));
        verify(dao, never()).update(any(OrderTaskEntity.class), any());
        verifyNoInteractions(messages, audit);
    }

    /** 催办复用管理权限，站内信失败向事务外抛出，不能继续其余操作。 */
    @Test
    void batchReminderStopsOnDeliveryFailure() {
        var selected = batch(row("PENDING"), row("ACCEPTED"));
        doThrow(new IllegalStateException()).when(messages).sendMessage(any(BusinessMessageSendDTO.class));
        assertThrows(IllegalStateException.class, () -> service.batchRemind(new OrderTaskActionDTO.Batch(selected)));
        verify(access).require("remind");
        verify(access, times(2)).targets(false);
        verify(access).assignee(9L);
        verify(audit).record(1L, 6, "PENDING", "PENDING", "催办订单任务");
        verify(messages).sendMessage(any(BusinessMessageSendDTO.class));
    }

    /** 本人不能绕过来源待调整限制。 */
    @Test
    void pendingAdjustmentBlocksPersonalProcessing() {
        var orders = mock(TradeOrderDao.class);
        var permissions = new OrderTaskAccess(null, null, null, orders, null);
        var source = new TradeOrderEntity();
        source.setStatus("APPROVED");
        source.setAdjustmentStatus("PENDING");
        when(orders.selectOne(any())).thenReturn(source);
        assertThrows(BusinessException.class, () -> permissions.lockSource(1L, true, true));
        source.setAdjustmentStatus(null);
        assertSame(source, permissions.lockSource(1L, true, true));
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
