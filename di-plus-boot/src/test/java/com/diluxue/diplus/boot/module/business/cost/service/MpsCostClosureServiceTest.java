package com.diluxue.diplus.boot.module.business.cost.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostClosureDao;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostClosureBO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostClosureDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostClosureEntity;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostVO;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostClosureService.Action;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService;
import java.util.ArrayList;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 只使用合成的两轮分摊，分别验证原确认值、写入顺序、错版和来源失权。 */
@ExtendWith(MockitoExtension.class)
class MpsCostClosureServiceTest {
    @Mock MpsCostService costs;
    @Mock CostShareService shares;
    @Mock MpsCostClosureDao events;
    @Mock FieldAccess fields;
    @InjectMocks MpsCostClosureService service;

    @BeforeAll
    static void metadata() {
        var type = MpsCostClosureEntity.class;
        if (TableInfoHelper.getTableInfo(type) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
        }
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    private void login(String... actions) {
        var keys = new ArrayList<>(List.of("mps:cost:query", "mps:cost:allocation", "cost:share:query"));
        for (String action : actions) keys.add("mps:cost:" + action);
        var grants = new UserPermission();
        grants.setPermissionList(keys);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
    }

    private static MpsCostVO basis() {
        var row = new MpsCostVO();
        row.setId(11L);
        row.setNumber("ZD-11");
        row.setRevision(7);
        row.setVersion(3);
        row.setTotalQuantity("3");
        row.setTotalAmount("4.00000001");
        row.setChanged(false);
        return row;
    }

    private static CostClosureBO data() {
        return new CostClosureBO("3", "4.00000001", List.of(
                new CostClosureBO.Source(101L, 120L, 4, "CS-1", "2026-11-28", "APPROVED", "0.01", null, null),
                new CostClosureBO.Source(102L, 140L, 5, "CS-2", "2026-12-28", "POSTED", "1.00", 41L, 6)));
    }

    private static MpsCostClosureDTO.Close input(int seq) {
        var body = new MpsCostClosureDTO.Close();
        body.setId(11L);
        body.setVersion(3);
        body.setRevision(7);
        body.setSeq(seq);
        body.setFingerprint(MpsCostClosureService.fingerprint(data()));
        body.setReason(" 已复核 ");
        return body;
    }

    private static MpsCostClosureEntity saved(String state, int seq) {
        var event = new MpsCostClosureEntity();
        event.setMpsId(11L);
        event.setState(state);
        event.setRevision(7);
        event.setSeq(seq);
        event.setResult(data());
        event.setFingerprint(MpsCostClosureService.fingerprint(data()));
        return event;
    }

    @Test
    void allocatedOnlyOnceAcrossPeriodsAndRoundedAtFinalDivision() {
        var row = MpsCostClosureService.project(basis(), data());
        assertEquals("4.00000001", row.getBaseAmount());
        assertEquals("1.01", row.getAllocated());
        assertEquals("5.01000001", row.getTotalAmount());
        assertEquals("1.67", row.getUnitCost());
        assertEquals("CS-2", row.getSources().getLast().getNumber());
        var empty = MpsCostClosureService.project(basis(), new CostClosureBO("3", "4.00000001", List.of()));
        assertEquals("0", empty.getAllocated());
        assertEquals("4.00000001", empty.getTotalAmount());
        assertEquals("1.33333334", empty.getUnitCost());
    }

    @Test
    void noSkippingReplayingOrClosingStaleVersion() {
        var collected = saved("COLLECTED", 1);
        var closed = saved("CLOSED", 2);
        var current = basis();
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(0), Action.CLOSED, current, null));
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(0), Action.COLLECTED, current, collected));
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(2), Action.COLLECTED, current, closed));
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(2), Action.CLOSED, current, closed));
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(1), Action.REOPENED, current, collected));
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(3), Action.CLOSED, current, saved("REOPENED", 3)));
        current.setRevision(8);
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(1), Action.CLOSED, current, collected));
        current.setRevision(7);
        current.setVersion(4);
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validate(input(1), Action.CLOSED, current, collected));
    }

    @Test
    void sameMoneyWithDifferentSourcesCannotClosePreviousCollection() {
        var collected = saved("COLLECTED", 1);
        var body = input(1);
        var first = data().sources().getFirst();
        var replacement = new CostClosureBO.Source(103L, 151L, 5, "CS-3", "2026-12-28", "POSTED", "1.00", 41L, 6);
        var changed = MpsCostClosureService.fingerprint(new CostClosureBO("3", "4.00000001", List.of(first, replacement)));
        assertThrows(BusinessException.class, () ->
                MpsCostClosureService.validateFingerprint(body, Action.COLLECTED, collected, body.getFingerprint()));
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validateFingerprint(body, Action.CLOSED, collected, changed));
        body.setFingerprint(changed);
        assertThrows(BusinessException.class, () -> MpsCostClosureService.validateFingerprint(body, Action.CLOSED, collected, changed));
        assertDoesNotThrow(() -> MpsCostClosureService.validateFingerprint(body, Action.COLLECTED, collected, changed));
    }

    @Test
    void collectCloseRejectStaleReverseAndReopenUnderOrderLock() {
        login("aggregate", "close", "reopen");
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var original = basis();
        when(costs.closureBasis(11L, true, null)).thenReturn(original);
        when(shares.collectForCost(11L, 7, "3", "4.00000001")).thenReturn(data().sources());
        var stored = new ArrayList<MpsCostClosureEntity>();
        when(events.selectOne(any())).thenAnswer(call -> stored.isEmpty() ? null : stored.getLast());
        when(events.insert(any(MpsCostClosureEntity.class))).thenAnswer(call -> {
            stored.add(call.getArgument(0));
            return 1;
        });
        service.change(input(0), Action.COLLECTED);
        assertThrows(BusinessException.class, () -> service.change(input(0), Action.COLLECTED));
        assertThrows(BusinessException.class, () -> service.change(input(1), Action.COLLECTED));
        var blank = input(1);
        blank.setReason(" ");
        assertThrows(BusinessException.class, () -> service.change(blank, Action.CLOSED));
        service.change(input(1), Action.CLOSED);
        assertEquals("已复核", stored.getLast().getReason());
        assertNull(stored.getFirst().getReason());
        assertThrows(BusinessException.class, () -> service.change(input(1), Action.CLOSED));
        original.setChanged(true);
        service.change(input(2), Action.REOPENED);
        assertEquals(List.of("COLLECTED", "CLOSED", "REOPENED"), stored.stream().map(MpsCostClosureEntity::getState).toList());
        assertEquals(3, stored.getLast().getSeq());
        assertEquals(data(), stored.getLast().getResult());
        verify(shares).verifyCostCollection(11L, 7, data());
        assertThrows(BusinessException.class, () -> service.change(input(3), Action.COLLECTED));
        verify(events, times(3)).insert(any(MpsCostClosureEntity.class));
    }

    @Test
    void collectionDeniedForOldAutomaticPermissionAndForMissingSourceField() {
        login("collect");
        assertThrows(BusinessException.class, () -> service.change(input(0), Action.COLLECTED));
        login("aggregate");
        when(fields.canView(anyString(), anyString())).thenAnswer(call -> !"sources".equals(call.getArgument(1)));
        assertThrows(BusinessException.class, () -> service.change(input(0), Action.COLLECTED));
        verifyNoInteractions(events, costs, shares);
    }

    @Test
    void secondSourceDenialAbortsWithoutSaving() {
        login("aggregate");
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(costs.closureBasis(11L, true, null)).thenReturn(basis());
        when(shares.collectForCost(11L, 7, "3", "4.00000001")).thenThrow(new BusinessException("来源受限"));
        assertThrows(BusinessException.class, () -> service.change(input(0), Action.COLLECTED));
        verify(events, never()).insert(any(MpsCostClosureEntity.class));
    }

    @Test
    void hiddenReasonAndTimeNeverDiscloseAndOldWageIsRechecked() {
        login("history");
        when(fields.canView(anyString(), anyString())).thenAnswer(call -> !List.of("reason", "operationTime").contains(call.getArgument(1)));
        var old = saved("CLOSED", 2);
        old.setReason("保留于原事件");
        old.setCreateTime(java.time.LocalDateTime.of(2026, 12, 29, 10, 0));
        when(events.selectList(any())).thenReturn(List.of(old));
        when(costs.closureBasis(11L, false, 7)).thenReturn(basis());
        var result = service.queryHistory(11L).getFirst();
        assertNull(result.getReason());
        assertNull(result.getOperationTime());
        assertNull(result.getFingerprint());
        assertNull(result.getVersion());
        assertEquals("5.01000001", result.getTotalAmount());
        doThrow(new BusinessException("工资失权")).when(shares).verifyCostCollection(11L, 7, data());
        assertThrows(BusinessException.class, () -> service.queryHistory(11L));
        verify(events, never()).insert(any(MpsCostClosureEntity.class));
    }
}
