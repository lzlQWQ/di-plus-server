package com.diluxue.diplus.boot.module.business.order;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderImportDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderImporter;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 采购、生产共用业务引擎的授权和主从操作契约。 */
class TradeOrderContractTest {
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 执行流程：从生产单进入申购 -> 按面辅类型转采购 -> 正常和异常退出均恢复原编号类型。 */
    @Test
    void nestedTransfersUseTargetPrefixesAndRestoreTheSourceOnFailure() {
        // 使用不占号的统一预览核实来源、采购和回退三个阶段。
        assertNull(OrderKind.current());
        OrderKind.PRODUCTION_ORDER.withTarget(() -> {
            // 生产单转面料申购后，采购阶段应切换到面料采购前缀。
            assertTrue(BizNoUtil.example(OrderKind.current().number).matches("MO[0-9]{12}0000"));
            OrderKind.FABRIC_REQUISITION.withTarget(() -> {
                assertEquals("FR", OrderKind.current().number.getPrefix());
                String purchase = OrderKind.FABRIC_PURCHASE.withTarget(() -> BizNoUtil.example(OrderKind.current().number));
                assertTrue(purchase.matches("FC[0-9]{12}0000"));
                assertSame(OrderKind.FABRIC_REQUISITION, OrderKind.current());
                return null;
            });
            // 模拟辅料采购校验失败，异常不能污染外层申购和原生产单。
            OrderKind.ACCESSORY_REQUISITION.withTarget(() -> {
                assertEquals("AR", OrderKind.current().number.getPrefix());
                assertThrows(IllegalStateException.class, () -> OrderKind.ACCESSORY_PURCHASE.withTarget(() -> {
                    assertTrue(BizNoUtil.example(OrderKind.current().number).matches("AC[0-9]{12}0000"));
                    throw new IllegalStateException("模拟转采购失败");
                }));
                assertSame(OrderKind.ACCESSORY_REQUISITION, OrderKind.current());
                return null;
            });
            // 两个分支结束后仍处于原生产订单的权限和发号上下文。
            assertSame(OrderKind.PRODUCTION_ORDER, OrderKind.current());
            return null;
        });
        // 同一工作线程复用时不得继承上次采购的上下文。
        assertNull(OrderKind.current());
    }

    /** 执行流程：准备旧格式单号和外部参照 -> 展开采购导出 -> 验证并存且不补发新号。 */
    @Test
    void historicalPurchaseNumberAndExternalReferenceKeepTheirOriginalFormat() {
        // 历史已审采购单中原单号和厂方号码按文本分别维护。
        var historical = new TradeOrderVO();
        historical.setOrderNo("MP202512-0007");
        historical.setExternalNo("0001-旧/厂");
        historical.setStatus("APPROVED");
        // 业务输出使用原值，不按当前 FC 或 AC 格式重新拼装。
        var flat = TradeOrderExcelVO.flatten(List.of(historical), mock(FieldAccess.class));
        assertEquals("MP202512-0007", flat.getFirst().getOrderNo());
        assertEquals("0001-旧/厂", flat.getFirst().getExternalNo());
    }

    @Test
    void registrationSeparatesAllThreeKindsAndBothWriteModes() {
        var fields = MvcConfig.fieldAccess();
        for (var kind : List.of("fabricPurchase", "accessoryPurchase", "productionOrder")) {
            for (var key : List.of("orderNo", "status", "approvedBy", "financeBy", "createBy", "totalAmount")) {
                assertFalse(fields.definition(kind, key).editable());
                assertNull(fields.definition(kind + "Create", key));
            }
            for (var key : List.of("itemId", "price", "quantity", "note")) {
                assertTrue(fields.definition(kind + "Line", key).editable());
                assertTrue(fields.definition(kind + "LineCreate", key).editable());
            }
        }
    }

    /** 查询真实字段目录 -> 核对面辅采购新增及编辑独立定义 -> 确认生产、申购不继承。 */
    @Test
    void selectionPermissionBelongsToPurchaseOnly() {
        // 使用与启动时一致的注册表，防止单据共用 DTO 泄漏授权。
        var fields = MvcConfig.fieldAccess();
        for (var key : List.of("selectionConfirmed", "selectionReason")) {
            for (var kind : List.of("fabricPurchase", "accessoryPurchase")) {
                assertTrue(fields.definition(kind, key).editable());
                assertTrue(fields.definition(kind + "Create", key).editable());
            }
            for (var kind : List.of("fabricRequisition", "accessoryRequisition", "productionOrder")) {
                assertNull(fields.definition(kind, key));
                assertNull(fields.definition(kind + "Create", key));
            }
        }
    }

    @Test
    void nestedEditDistinguishesOmittedClearedHiddenAndZero() throws Exception {
        var permission = new UserPermission();
        permission.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("fabricPurchaseLine", "price", true, true),
                new UserPermission.FieldGrant("fabricPurchaseLine", "note", true, true),
                new UserPermission.FieldGrant("fabricPurchaseLine", "quantity", true, false),
                new UserPermission.FieldGrant("fabricPurchaseLine", "spec", true, true)));
        RequestUtil.setPermissionSource(() -> permission);
        var original = new OrderLineUpdateDTO();
        original.setSpec("历史规格");
        original.setPrice(BigDecimal.TEN);
        original.setNote("清空此值");
        original.setQuantity(BigDecimal.ONE);
        var patch = new ObjectMapper().readValue("""
                {"price":0,"note":null,"quantity":81}
                """, OrderLineUpdateDTO.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var fields = MvcConfig.fieldAccess();
            fields.setValidator(factory.getValidator());
            var merged = fields.merge(original, patch);
            assertEquals("历史规格", merged.getSpec());
            assertNull(merged.getNote());
            assertEquals(BigDecimal.ZERO, merged.getPrice());
            assertEquals(BigDecimal.ONE, merged.getQuantity());
            assertEquals("清空此值", original.getNote());
        }
    }

    @Test
    void importGroupsByExplicitKeyOnlyAndFixesErrorsOnTheRightColumn() {
        var refs = mock(OrderReferences.class);
        when(refs.importItems(anySet())).thenReturn(Map.of("ML-01", 2L));
        when(refs.importParties()).thenReturn(Map.of("样例供应商", 3L));
        var service = mock(TradeOrderService.class);
        var fields = mock(FieldAccess.class);
        when(fields.canEdit(anyString(),anyString())).thenReturn(true);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        var rows = new ArrayList<ExcelImportRowDTO<TradeOrderImportDTO>>();
        for (int i = 0; i < 4; i++) {
            var v = new TradeOrderImportDTO();
            v.setOrderDate("2026-12-24");
            v.setDeliveryDate("2026-12-31");
            v.setPartyId("样例供应商");
            v.setItemId("ML-01");
            v.setQuantity("2");
            if (i < 2) v.setGroupKey("A");
            var row = new ExcelImportRowDTO<TradeOrderImportDTO>();
            row.setData(v);
            row.setRowNumber(i + 2);
            rows.add(row);
        }
        var request = new ExcelImportRequestDTO<TradeOrderImportDTO>();
        request.setRows(rows);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var importer = new TradeOrderImporter(factory.getValidator(), service, fields, refs);
            rows.get(1).getData().setPrice("x");
            var failed = importer.importRows(request);
            assertEquals(0, failed.getSavedCount());
            assertEquals(List.of("price"), failed.getRows().get(1).getInvalidFields());
            verify(service,never()).saveImported(anyList());
            rows.get(1).getData().setPrice("0");
            assertEquals(4, importer.importRows(request).getSavedCount());
            verify(service).saveImported(argThat(groups -> groups.size() == 3 && groups.getFirst().getLines().size() == 2));
        }
    }

    @Test
    void exportWithoutLineGroupReturnsOnlyOneHeaderAndNoPersonnelIds() {
        var row = new TradeOrderVO();
        row.setStatus("APPROVED");
        row.setTotalAmount(new BigDecimal("6.12000000"));
        row.setFinanceBy(100L);
        row.setFinanceByName("财务");
        var line = new OrderLineVO();
        line.setSpec("隐藏");
        row.setLines(List.of(line, line));
        var flat = TradeOrderExcelVO.flatten(List.of(row), mock(FieldAccess.class));
        assertEquals(1, flat.size());
        assertNull(flat.getFirst().getSpec());
        assertEquals("6.12", flat.getFirst().getTotalAmount());
        assertEquals("待财审", flat.getFirst().getStatus());
        assertEquals("财务", flat.getFirst().getFinanceByName());
        assertFalse(flat.getFirst().toString().contains("100"));
    }

    @Test
    void stateTransitionsAreBoundToOriginalStatus() {
        assertEquals("APPROVED",OrderRules.next("DRAFT","approve"));
        assertEquals("FINANCED",OrderRules.next("APPROVED","finance"));
        assertEquals("CLOSED",OrderRules.next("FINANCED","close"));
        assertEquals("FINANCED",OrderRules.next("CLOSED","reopen"));
        assertEquals("APPROVED",OrderRules.next("FINANCED","unfinance"));
        assertEquals("DRAFT",OrderRules.next("APPROVED","unapprove"));
        assertEquals("DRAFT",OrderRules.next("CANCELLED","restore"));
        assertThrows(BusinessException.class, () -> OrderRules.next("CANCELLED","approve"));
        assertThrows(BusinessException.class, () -> OrderRules.next("DRAFT","finance"));
        assertThrows(BusinessException.class, () -> OrderRules.next("CLOSED","unapprove"));
    }

    @Test
    void amountsRoundPerLineAndOnlyPurchasesAllowFractionalQuantities() {
        var row = new TradeOrderEntity();
        row.setExchangeRate(new BigDecimal("1.5"));
        var line = new OrderLineEntity();
        line.setQuantity(new BigDecimal("1.5"));
        line.setPrice(new BigDecimal("0.00000011"));
        OrderRules.calculate(row,List.of(line),false);
        assertEquals(new BigDecimal("0.00000017"),row.getTotalAmount());
        assertEquals(new BigDecimal("0.00000026"),row.getLocalAmount());
        assertThrows(BusinessException.class, () -> OrderRules.calculate(row,List.of(line),true));
    }
}
