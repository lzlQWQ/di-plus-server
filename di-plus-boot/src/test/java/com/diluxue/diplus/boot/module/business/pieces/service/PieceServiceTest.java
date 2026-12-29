package com.diluxue.diplus.boot.module.business.pieces.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.pieces.dao.PieceDao;
import com.diluxue.diplus.boot.module.business.pieces.dao.PieceFlowDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.boot.module.business.pieces.constant.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.entity.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.vo.PieceVO;
import com.diluxue.diplus.boot.module.business.pieces.domain.dto.PieceAddDTO;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.diluxue.diplus.boot.module.business.pieces.constant.PieceStatus.*;
import static com.diluxue.diplus.boot.module.business.pieces.constant.PieceKind.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 检验工票两本账与每仓的正反向约束。
 * @author DiPlus
 * @since 2026/12/29
 */
class PieceServiceTest {
    /** 多仓只准授权交集，空范围不得视为全部。 */
    @Test
    void warehouseAuthorization() {
        var limited = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(1L));
        assertTrue(PieceService.allowed(limited, 1L));
        assertFalse(PieceService.allowed(limited, 2L));
        assertFalse(PieceService.allowed(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 1L, List.of()), 1L));
    }

    /** 版本条件未命中时零流水，命中后调拨两腿件数相反，冲销完整逆向。 */
    @Test
    void conditionalWriteBeforePosting() {
        var head = mock(PieceDao.class);
        var flow = mock(PieceFlowDao.class);
        var scopes = mock(DataScopeOperations.class);
        var service = new PieceService(head, flow, null, null, null, null, null, null, null, scopes, null, null, null, null, null);
        var transfer = doc(1L, cutTransfer, APPROVED, 4);
        transfer.setTargetWarehouseId(2L);
        assertThrows(BusinessException.class, () -> service.recordTransition(transfer, POSTED));
        verifyNoInteractions(flow);
        transfer.setStatus(APPROVED.name());
        when(head.update(eq(transfer), any())).thenReturn(1);
        when(flow.insert(any(PieceFlowEntity.class))).thenReturn(1);
        service.recordTransition(transfer, POSTED);
        service.recordTransition(transfer, REVERSED);
        var events = ArgumentCaptor.forClass(PieceFlowEntity.class);
        verify(flow, times(4)).insert(events.capture());
        assertEquals(List.of(-4, 4, 4, -4), events.getAllValues().stream().map(PieceFlowEntity::getDeltaQty).toList());
        assertEquals(List.of(1L, 2L, 1L, 2L), events.getAllValues().stream().map(PieceFlowEntity::getWarehouseId).toList());
        assertEquals(List.of(false, false, true, true), events.getAllValues().stream().map(PieceFlowEntity::getReversal).toList());
    }

    /** 全部单据使用同一工票和同一实物仓。 */
    private PieceEntity doc(long id, PieceKind kind, PieceStatus state, int qty) {
        var d = new PieceEntity();
        d.setId(id);
        d.setWarehouseId(1L);
        d.setTicketId(12L);
        d.setKind(kind.name());
        d.setStatus(state.name());
        d.setQuantity(qty);
        d.setDeltaQty(PieceService.movement(kind, qty, 9));
        return d;
    }

    /** 全部业务方向及无效数值。 */
    @Test
    void movementSemantics() {
        for (var kind : List.of(semiIn, cutIn, semiAdjust)) assertEquals(3, PieceService.movement(kind, 3, 0));
        for (var kind : List.of(cutOut, cutIssue, cutReturn, cutTransfer, semiOut, semiTransfer)) {
            assertEquals(-2, PieceService.movement(kind, 2, 5));
            assertThrows(BusinessException.class, () -> PieceService.movement(kind, -2, 5));
        }
        assertEquals(-9, PieceService.movement(semiCount, 0, 9));
        assertEquals(2, PieceService.movement(semiCount, 11, 9));
        assertEquals(-1, PieceService.movement(semiAdjust, -1, 9));
        assertThrows(BusinessException.class, () -> PieceService.movement(semiAdjust, 0, 9));
    }

    /** 模拟锁序与输入相反 -> 核实返回主键顺序 -> 缺工票或撤权时禁止写入。 */
    @Test
    void batchUsesSourceOrderAndRejectsMissingPermissions() {
        // 隔离工票、字段和当前请求，仅模拟已验证的单张写入边界。
        var cutting = mock(CuttingService.class);
        var fields = mock(FieldAccess.class);
        var service = spy(new PieceService(null, null, cutting, null, null, null, null, null, null, null, fields, null, null, null, null));
        var user = mock(RequestUser.class);
        // 管理员也必须逐字段复核箱码授权。
        when(user.getAdministratorFlag()).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("pieceStockCreate", "boxCode")).thenReturn(true);
        // 输入顺序和首个锁序相反，第二次模拟一张工票撤权。
        var first = receipt(111L, "001");
        var second = receipt(222L, "002");
        when(cutting.orderedTicketIds(anyCollection())).thenReturn(List.of(222L, 111L)).thenReturn(List.of(111L));
        // 用长主键验证前端所需的字符串数组契约。
        doReturn(999999999999999999L).when(service).create(cutIn, first);
        doReturn(200L).when(service).create(cutIn, second);
        try {
            // 绑定独立请求用户，执行批量入口。
            RequestUtil.setRequestUser(user);
            assertEquals(List.of("999999999999999999", "200"), service.createReceipts(cutIn, List.of(first, second)));
            // 顺序由来源决定，返回值按原勾选顺序。
            var order = inOrder(service);
            order.verify(service).create(cutIn, second);
            order.verify(service).create(cutIn, first);
            // 缺来源、缺箱码新增权均不得再次建单。
            assertThrows(BusinessException.class, () -> service.createReceipts(cutIn, List.of(first, second)));
            when(fields.canEdit("pieceStockCreate", "boxCode")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.createReceipts(cutIn, List.of(first, second)));
            verify(service, times(2)).create(eq(cutIn), any());
            verify(cutting, times(2)).orderedTicketIds(anyCollection());
        } finally {
            // 不向同线程后续测试保留身份。
            RequestUtil.setRequestUser(null);
        }
    }

    /** 同仓收货按票去重 -> 允许同箱多票和多箱 -> 拒绝跨仓、空码或非入库类型。 */
    @Test
    void receiptBatchIsOneWarehouseAndUniqueTickets() {
        // 首个箱中有两张不同工票，第二箱单独扫码。
        var first = receipt(10L, "0001");
        var second = receipt(11L, "0001");
        var third = receipt(12L, "0002");
        // 校验两本账均可处理合法的同仓多箱工票。
        assertEquals(3, PieceService.byTicket(cutIn, List.of(first, second, third)).size());
        assertEquals(2, PieceService.byTicket(semiIn, List.of(first, second)).size());
        // 重复工票不能自动合并，非收货不能借箱码建单。
        assertThrows(BusinessException.class, () -> PieceService.byTicket(cutIn, List.of(first, first)));
        assertThrows(BusinessException.class, () -> PieceService.byTicket(semiOut, List.of(first, second)));
        // 空白箱码和跨仓输入均使整批失败。
        assertThrows(BusinessException.class, () -> PieceService.byTicket(cutIn, List.of(first, receipt(14L, "   "))));
        third.setWarehouseId(2L);
        assertThrows(BusinessException.class, () -> PieceService.byTicket(semiIn, List.of(first, third)));
    }

    /** 构造收货清单 -> 绑定同一仓库与本次测试的工票、箱码。 */
    private PieceAddDTO receipt(Long ticketId, String box) {
        // 只设置整批约束所需的业务属性。
        var item = new PieceAddDTO();
        item.setTicketId(ticketId);
        item.setWarehouseId(1L);
        item.setBoxCode(box);
        return item;
    }

    /** 模拟有剩余工票额度 -> 同箱重复拒绝 -> 换箱可收且不突破原额度。 */
    @Test
    void boxReplayFailsEvenWhenTicketHasCapacity() {
        // 已收两件，原工票共十件。
        var earlier = doc(1, cutIn, POSTED, 2);
        earlier.setBoxCode("0001");
        // 第二次同仓同箱重复扫码，即使数量未超额也应拒绝。
        var current = doc(2, cutIn, DRAFT, 2);
        current.setBoxCode("0001");
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(current, List.of(earlier), 10, false));
        // 不同箱仍必须复核工票原数量。
        current.setBoxCode("0002");
        PieceService.verifyCapacity(current, List.of(earlier), 10, false);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(current, List.of(earlier), 3, false));
    }

    /** 已过账不能重复扣减，冲销和作废均为终态。 */
    @Test
    void stateTransitions() {
        assertEquals(APPROVED, PieceService.next(DRAFT, PieceAction.approve));
        assertEquals(DRAFT, PieceService.next(APPROVED, PieceAction.unapprove));
        assertEquals(POSTED, PieceService.next(APPROVED, PieceAction.post));
        assertEquals(REVERSED, PieceService.next(POSTED, PieceAction.reverse));
        assertEquals(VOID, PieceService.next(APPROVED, PieceAction.cancel));
        assertThrows(BusinessException.class, () -> PieceService.next(POSTED, PieceAction.post));
        for (var action : PieceAction.values()) {
            assertThrows(BusinessException.class, () -> PieceService.next(REVERSED, action));
            assertThrows(BusinessException.class, () -> PieceService.next(VOID, action));
        }
    }

    /** 待调出占用来源仓，待调入和已过账不占用。 */
    @Test
    void reservations() {
        var transfer = doc(2, semiTransfer, APPROVED, 3);
        transfer.setTargetWarehouseId(2L);
        var rows = List.of(transfer, doc(3, semiOut, DRAFT, 4), doc(4, semiIn, DRAFT, 10),
                doc(5, semiOut, POSTED, 1), doc(6, semiAdjust, APPROVED, -2), doc(7, semiOut, VOID, 8));
        assertEquals(9, PieceService.reserved(rows, 1L));
        assertEquals(0, PieceService.reserved(rows, 2L));
    }

    /** 仅已过账退仓释放原入库额度，超过单笔可退量或跨仓拒绝。 */
    @Test
    void returnLimit() {
        var original = doc(1, cutIn, POSTED, 10);
        var red = doc(2, cutReturn, DRAFT, 4);
        red.setSourceId(1L);
        var another = doc(3, cutReturn, APPROVED, 7);
        another.setSourceId(1L);
        PieceService.verifyCapacity(red, List.of(original), 10, false);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(another, List.of(original, red), 10, false));
        var receipt = doc(4, cutIn, DRAFT, 4);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(receipt, List.of(original, red), 10, false));
        red.setStatus(POSTED.name());
        PieceService.verifyCapacity(receipt, List.of(original, red), 10, false);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(red, List.of(original, receipt), 10, true));
        red.setWarehouseId(2L);
        assertThrows(BusinessException.class, () -> PieceService.verifyCapacity(red, List.of(original), 10, false));
    }

    /** 拒绝缺失流水、已被引用和下游尚未冲销的原单。 */
    @Test
    void reverseGuard() {
        var d = doc(1, cutIn, POSTED, 10);
        var event = new PieceFlowEntity();
        event.setId(100L);
        event.setDocumentId(1L);
        event.setWarehouseId(1L);
        event.setDeltaQty(10);
        event.setReversal(false);
        PieceService.requireReversible(d, List.of(event), List.of());
        var later = new PieceFlowEntity();
        later.setId(101L);
        later.setDocumentId(2L);
        later.setWarehouseId(1L);
        var issue = doc(2, cutIssue, POSTED, 2);
        assertThrows(BusinessException.class, () -> PieceService.requireReversible(d, List.of(event, later), List.of(issue)));
        assertThrows(BusinessException.class, () -> PieceService.requireReversible(d, List.of(), List.of()));
        var red = doc(3, cutReturn, DRAFT, 3);
        red.setSourceId(1L);
        assertThrows(BusinessException.class, () -> PieceService.requireReversible(d, List.of(event), List.of(red)));
    }

    /** 子件分别向下取整，零库存不可齐套，用量缺失不得推测。 */
    @Test
    void kits() {
        var top = new PieceVO();
        top.setAvailable(9);
        top.setPerSet(2);
        var bottom = new PieceVO();
        bottom.setAvailable(6);
        bottom.setPerSet(1);
        assertEquals(4, PieceService.kitsAvailable(List.of(top, bottom)));
        bottom.setAvailable(0);
        assertEquals(0, PieceService.kitsAvailable(List.of(top, bottom)));
        bottom.setPerSet(null);
        assertThrows(BusinessException.class, () -> PieceService.kitsAvailable(List.of(top, bottom)));
    }
}
