package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockCountPolicies;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Flaw;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Roll;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.business.supply.service.InspectionPolicies.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InspectionPoliciesTest {
    /** 面料与辅料自动退货分开授权，不能只凭转单授权执行生成或联动冲销。 */
    @Test
    void automaticReturnIsIndependentlyAuthorizedForEachInspectionKind() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = new SupplyService(null, null, fields, null, null, null, null, null,
                null, null, null, null, null, null, null);
        var permission = new UserPermission();
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            for (var kind : List.of(SupplyKind.FabricQuality, SupplyKind.AccessoryQuality)) {
                var row = new SupplyRecord();
                var other = kind == SupplyKind.FabricQuality ? SupplyKind.AccessoryQuality : SupplyKind.FabricQuality;
                for (var target : List.of(SupplyKind.Reject, SupplyKind.Return)) {
                    row.sourceType = target == SupplyKind.Reject ? "RECEIPT" : "INBOUND";
                    permission.setPermissionList(List.of(kind.permission + "transfer", target.permission + "transfer",
                            target.permission + "query", other.permission + "autoReturn"));
                    assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                            "requireReturnAccess", kind, row, target));
                    permission.setPermissionList(List.of(kind.permission + "transfer", target.permission + "transfer",
                            target.permission + "query", kind.permission + "autoReturn"));
                    ReflectionTestUtils.invokeMethod(service, "requireReturnAccess", kind, row, target);
                }
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 退单直接操作依然需要原检验查询权限，包含草稿动态列和历史冲销。 */
    @Test
    void returnWithAnInboundSourceDoesNotBypassLostInspectionAccess() {
        var dao = mock(SupplyDao.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = new SupplyService(dao, null, fields, null, null, null, null, null,
                null, null, null, null, null, null, null);
        var inspection = new SupplyRecord();
        inspection.kind = SupplyKind.AccessoryQuality.name();
        inspection.id = 9L;
        inspection.sourceType = "INBOUND";
        when(dao.selectById(9L)).thenReturn(inspection);
        var returned = new SupplyRecord();
        returned.autoReturnOf = 9L;
        returned.sourceId = 1L;
        var grants = new UserPermission();
        grants.setPermissionList(List.of("supply:return:query", "supply:inbound:query", "supply:accessoryquality:autoReturn"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            for (var release : List.of(true, false)) {
                assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                        "verifyReturnInspection", SupplyKind.Return, returned, release));
            }
            verify(dao, never()).lock(anyLong());
            assertTrue(SupplyKind.Return.verifyExtensions());
            assertTrue(SupplyKind.Reject.verifyExtensions());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 同一批提交状态只读取一次配置，关闭配置后已提交历史仍可识别。 */
    @Test
    void submissionsAreProjectedInOneBatchAndHiddenWhenRevoked() {
        var fields = mock(FieldAccess.class);
        var automation = mock(AutomationService.class);
        var supply = new SupplyService(null, null, fields, null, null, null, null, null,
                null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(supply, "automation", automation);
        var draft = new SupplyRecord();
        draft.status = "DRAFT";
        var submitted = new SupplyRecord();
        submitted.submitted = true;
        submitted.status = "DRAFT";
        var rows = List.of(draft, draft, submitted);
        var output = rows.stream().map(row -> new HashMap<String, Object>()).toList();
        ReflectionTestUtils.invokeMethod(supply, "bindSubmissions", SupplyKind.FabricQuality, rows, output);
        assertTrue(output.stream().allMatch(row -> row.isEmpty()));
        verifyNoInteractions(automation);
        when(fields.canView("supplyFabricQuality", "submitted")).thenReturn(true);
        when(automation.get(SUBMIT)).thenReturn(true, false);
        ReflectionTestUtils.invokeMethod(supply, "bindSubmissions", SupplyKind.FabricQuality, rows, output);
        assertEquals(List.of("未提交", "未提交", "已提交"), output.stream().map(row -> row.get("submitted")).toList());
        verify(automation).get(SUBMIT);
        output.forEach(row -> row.clear());
        ReflectionTestUtils.invokeMethod(supply, "bindSubmissions", SupplyKind.FabricQuality, rows, output);
        assertTrue(output.getFirst().isEmpty());
        assertEquals("已提交", output.getLast().get("submitted"));
    }

    /** 核验未启用或前检不建单，目标仓库字段失权时中断，冲销不受现有开关影响。 */
    @Test
    void automaticReturnsRequireWarehouseVisibilityAndSkipNonStockSources() {
        var dao = mock(SupplyDao.class);
        var fields = mock(FieldAccess.class);
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("supplyReject", "warehouseId")).thenReturn(false);
        when(fields.canView("supplyReturn", "warehouseId")).thenReturn(false);
        var automation = mock(AutomationService.class);
        var service = new SupplyService(dao, null, fields, null, null, null, null, null,
                null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "automation", automation);
        var row = new SupplyRecord();
        row.id = 1L;
        row.sourceId = 2L;
        row.rejected = BigDecimal.ONE;
        when(automation.get(RETURN)).thenReturn(false);
        RequestUtil.setRequestUser(actor);
        try {
            ReflectionTestUtils.invokeMethod(service, "inspectionReturn", SupplyKind.AccessoryQuality, row, false);
            when(automation.get(RETURN)).thenReturn(true);
            for (var type : List.of("MATERIAL", "PURCHASE", "DELIVERY")) {
                row.sourceType = type;
                ReflectionTestUtils.invokeMethod(service, "inspectionReturn", SupplyKind.AccessoryQuality, row, false);
            }
            verifyNoInteractions(dao);
            for (var type : List.of("RECEIPT", "INBOUND")) {
                row.sourceType = type;
                assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(
                        service, "inspectionReturn", SupplyKind.AccessoryQuality, row, false));
            }
            clearInvocations(automation);
            ReflectionTestUtils.invokeMethod(service, "inspectionReturn", SupplyKind.AccessoryQuality, row, true);
            verifyNoInteractions(automation);
        } finally {
            RequestUtil.remove();
        }
    }

    @Test
    void disabledByDefaultAndReturnsRequireParents() {
        var keys = new InspectionPolicies().keys();
        assertEquals(16, keys.size());
        for (var flag : List.of(SUBMIT, SCORE, RETURN, APPROVE, POST, UNTESTED, DEVIATION, FINANCE,
                SHORTAGE_COUNT, SHORTAGE_APPROVE, SHORTAGE_POST)) {
            assertTrue(keys.contains(flag));
            assertFalse(flag.parse(flag.defaultValue()));
        }
        assertEquals(List.of(RETURN), APPROVE.dependencies());
        assertEquals(List.of(APPROVE), POST.dependencies());
        assertEquals(List.of(SHORTAGE_COUNT), SHORTAGE_APPROVE.dependencies());
        assertEquals(List.of(SHORTAGE_APPROVE), SHORTAGE_POST.dependencies());
        assertEquals("0", MODE.defaultValue());
        assertEquals(List.of("28", "34", "25", "18"),
                List.of(YARD.defaultValue(), METER.defaultValue(), KNIT.defaultValue(), WOVEN.defaultValue()));
        assertThrows(IllegalArgumentException.class, () -> KNIT.parse("0.5"));
        assertThrows(IllegalArgumentException.class, () -> MODE.parse("4"));
    }

    /** 盘点无需提交时只审核 -> 开启强制提交和过账后，按草稿、已提交、已审版本逐步推进。 */
    @Test
    void shortageApprovalRespectsStockPolicyAndSeparatePosting() {
        // 只关注原库存服务收到的动作和版本，不模拟实际库存。
        var service = new SupplyService(null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null);
        var settings = mock(AutomationService.class);
        var stock = mock(StockService.class);
        ReflectionTestUtils.setField(service, "automation", settings);
        when(settings.get(StockCountPolicies.SUBMIT)).thenReturn(false, true);
        when(settings.get(SHORTAGE_POST)).thenReturn(false, true);
        // 两张草稿的首版本均为零，第二张须先提交再审核并单独过账。
        ReflectionTestUtils.invokeMethod(service, "advanceShortageCount", stock, 11L);
        ReflectionTestUtils.invokeMethod(service, "advanceShortageCount", stock, 12L);
        var sequence = inOrder(stock);
        sequence.verify(stock).transition(StockKind.count, "approve", new StockUpdateDTO.Transition(11L, 0));
        sequence.verify(stock).transition(StockKind.count, "submit", new StockUpdateDTO.Transition(12L, 0));
        sequence.verify(stock).transition(StockKind.count, "approve", new StockUpdateDTO.Transition(12L, 1));
        sequence.verify(stock).transition(StockKind.count, "post", new StockUpdateDTO.Transition(12L, 2));
        verifyNoMoreInteractions(stock);
    }

    /** 审核被库存权限拒绝 -> 异常必须传回复检事务，不能继续过账。 */
    @Test
    void shortageStopsAtTheFirstRejectedStockAction() {
        // 模拟盘点审核失败，校验同事务异常不被吞掉。
        var service = new SupplyService(null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null);
        var settings = mock(AutomationService.class);
        var stock = mock(StockService.class);
        ReflectionTestUtils.setField(service, "automation", settings);
        when(settings.get(StockCountPolicies.SUBMIT)).thenReturn(false);
        when(stock.transition(eq(StockKind.count), eq("approve"), any())).thenThrow(BusinessException.class);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "advanceShortageCount", stock, 14L));
        verify(stock, never()).transition(eq(StockKind.count), eq("post"), any());
    }

    @Test
    void categoryAndCompanyHaveOppositeEqualityBoundaries() {
        assertFalse(passes(BigDecimal.TWO, BigDecimal.ONE, null, "0", BigDecimal.TWO, true));
        assertTrue(passes(BigDecimal.TWO, BigDecimal.ONE, null, "0", BigDecimal.TWO, false));
    }

    @Test
    void formulaAndFourPointTruncateOnlyAtTheEnd() {
        // 4×3600÷100÷10 为 14.4。四分制同一数据为 33.44，均截取整数。
        for (var mode : List.of("1", "3")) {
            var threshold = BigDecimal.valueOf("1".equals(mode) ? 14 : 33);
            assertTrue(passes(BigDecimal.valueOf(4), BigDecimal.TEN, BigDecimal.valueOf(100), mode, threshold, false));
            assertFalse(passes(BigDecimal.valueOf(4), BigDecimal.TEN, BigDecimal.valueOf(100),
                    mode, threshold.subtract(BigDecimal.ONE), false));
            assertThrows(BusinessException.class, () -> passes(BigDecimal.ONE, BigDecimal.ONE, null, mode, threshold, false));
        }
    }

    @Test
    void rollsAreIndependentExceptForWeaveAverage() {
        var detail = new InspectionDetailEntity();
        detail.setRolls(List.of(new Roll("A", "5", "0"), new Roll("B", "5", "0")));
        detail.setFlaws(List.of(new Flaw("A", "破洞", null, "2", "5", null),
                new Flaw(" A ", "断纱", null, "1", "3", null)));
        assertEquals("不合格（1/2 卷）", result(detail, BigDecimal.TEN, null, "0", BigDecimal.TWO, false));
        assertEquals("合格", result(detail, BigDecimal.TEN, null, "2", BigDecimal.valueOf(30), false));
        assertEquals("不合格", result(detail, BigDecimal.TEN, null, "2", BigDecimal.valueOf(29), false));
        assertEquals("合格", result(null, BigDecimal.TEN, null, "0", BigDecimal.ZERO, false));
    }

    @Test
    void submittedDocumentsCanBeWithdrawnAfterPolicyIsTurnedOff() {
        var row = new SupplyRecord();
        row.status = "DRAFT";
        assertThrows(BusinessException.class, () -> SupplyService.checkSubmission(row, "approve", true));
        assertThrows(BusinessException.class, () -> SupplyService.checkSubmission(row, "submit", false));
        SupplyService.checkSubmission(row, "approve", false);
        SupplyService.checkSubmission(row, "submit", true);
        row.submitted = true;
        for (String action : List.of("submit", "void", "update")) {
            assertThrows(BusinessException.class, () -> SupplyService.checkSubmission(row, action, true));
        }
        SupplyService.checkSubmission(row, "approve", true);
        SupplyService.checkSubmission(row, "unsubmit", false);
        row.status = "APPROVED";
        assertThrows(BusinessException.class, () -> SupplyService.checkSubmission(row, "unsubmit", true));
    }
}
