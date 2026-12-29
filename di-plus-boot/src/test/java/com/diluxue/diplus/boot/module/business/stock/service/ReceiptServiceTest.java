package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import org.springframework.beans.factory.ObjectProvider;
import org.mockito.ArgumentCaptor;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 验证入库联动的计价隔离、财审状态和公司配置依赖。 */
class ReceiptServiceTest {
    /** 建批发货 -> 审核过账 -> 冲销先于作废，人工改过的下游阻断自动撤回。 */
    @Test
    @SuppressWarnings("unchecked")
    void generatedSaleUsesOriginalBatchAndReversesInOrder() {
        var stock = mock(StockService.class);
        ObjectProvider<StockService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(stock);
        var automation = mock(AutomationService.class);
        var ids = mock(SnowflakeIdGenerator.class);
        var service = new ReceiptService(automation, mock(FileService.class), ids, provider, null);
        var doc = new StockDocument();
        doc.id = 31L;
        doc.warehouseId = 32L;
        doc.customerId = 33L;
        doc.date = LocalDate.of(2026, 12, 29);
        var row = new StockLine();
        row.id = 34L;
        row.quantity = new BigDecimal("1.25");
        row.price = new BigDecimal("3.88");
        when(automation.get(ReceiptPolicies.SELF)).thenReturn(false, true);
        when(automation.get(ReceiptPolicies.APPROVE)).thenReturn(true);
        when(automation.get(ReceiptPolicies.POST)).thenReturn(true);
        when(ids.nextLongId()).thenReturn(35L);
        service.prepare(doc, false);
        service.generate(doc, List.of(row));
        verifyNoInteractions(stock);
        try (var context = mockStatic(RequestUtil.class);
             var rights = mockStatic(StockService.class, CALLS_REAL_METHODS)) {
            rights.when(() -> StockService.granted("stock:selfin:autoSale")).thenReturn(true);
            service.prepare(doc, true);
            service.generate(doc, List.of(row));
            var captured = ArgumentCaptor.forClass(StockUpdateDTO.class);
            var order = inOrder(stock);
            order.verify(stock).save(eq(StockKind.sale), captured.capture(), eq(true));
            assertEquals(Map.of("lotId", "34", "quantity", "1.25"), captured.getValue().getLines().getFirst().getValues());
            assertEquals(35L, captured.getValue().getReceiptSaleId());
            assertEquals(31L, captured.getValue().getReceiptOriginId());
            order.verify(stock).transition(StockKind.sale, "approve", new StockUpdateDTO.Transition(35L, 0));
            order.verify(stock).transition(StockKind.sale, "post", new StockUpdateDTO.Transition(35L, 1));
            var target = new StockDocument();
            target.status = "POSTED";
            target.version = 3;
            when(stock.receiptSale(31L, 35L)).thenReturn(target);
            assertThrows(BusinessException.class, () -> service.release(31L, 35L, 2, "stock:selfin:"));
            verify(stock, never()).transition(eq(StockKind.sale), eq("reverse"), any());
            target.version = 2;
            service.release(31L, 35L, 2, "stock:selfin:");
            order.verify(stock).transition(StockKind.sale, "reverse", new StockUpdateDTO.Transition(35L, 2));
            order.verify(stock).transition(StockKind.sale, "void", new StockUpdateDTO.Transition(35L, 3));
            context.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/stock/sale/transitions/reverse"));
        }
    }

    /** 关配置允许无图 -> 开启后缺图拦截，已有图也不绕过操作权。 */
    @Test
    void imageAndSeparateApprovalRights() {
        var automation = mock(AutomationService.class);
        var service = new ReceiptService(automation, mock(FileService.class), null, null, null);
        when(automation.get(ReceiptPolicies.PROOF)).thenReturn(false, true);
        service.proof(null, false, "stock:selfin:");
        assertThrows(BusinessException.class, () -> service.proof(null, true, "stock:selfin:"));
        assertThrows(BusinessException.class, () -> service.proof(1L, false, "stock:selfin:"));
    }

    /** 销售出库绑定本人上传的图片 -> 独立复核凭图操作、字段查看和图片有效性。 */
    @Test
    void salePictureChecksOwnerThenSeparateApprovalPermission() {
        // 文件服务返回公共目录下的实际上传记录。
        var files = mock(FileService.class);
        var service = new ReceiptService(null, files, null, null, null);
        var image = new FileVO();
        image.setFolderType(1);
        image.setCreateBy(77L);
        image.setFileType("png");
        when(files.getFileListByIds(List.of(88L))).thenReturn(List.of(image));
        try (var context = mockStatic(RequestUtil.class);
             var rights = mockStatic(StockService.class, CALLS_REAL_METHODS)) {
            context.when(RequestUtil::getRequestUserId).thenReturn(66L);
            rights.when(() -> StockService.granted("support:file:upload")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.bind(null, 88L));
            image.setCreateBy(66L);
            service.bind(null, 88L);
            // 入库凭图授权不能代替出库凭图授权。
            rights.when(() -> StockService.granted("stock:selfin:proofApprove")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.proof(88L, true, "stock:sale:"));
            rights.when(() -> StockService.granted("stock:sale:proofApprove")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.proof(88L, false, "stock:sale:"));
            service.proof(88L, true, "stock:sale:");
            image.setFileType("pdf");
            assertThrows(BusinessException.class, () -> service.proof(88L, true, "stock:sale:"));
        }
    }

    /** 两行反序提交 -> 加锁按主键，重复主键直接失败。 */
    @Test
    void batchOrderAndDuplicates() {
        var a = new StockUpdateDTO.Transition(9L, 2);
        var b = new StockUpdateDTO.Transition(3L, 3);
        assertEquals(List.of(3L, 9L), List.copyOf(ReceiptService.versions(new StockUpdateDTO.ReceiptBatch(List.of(a, b))).keySet()));
        assertThrows(BusinessException.class, () -> ReceiptService.versions(new StockUpdateDTO.ReceiptBatch(List.of(a, a))));
    }

    /** 已过账支持财审和撤销 -> 重放、未过账、过期版本均拦截。 */
    @Test
    void onlyPostedAndCurrent() {
        ReceiptService.review(1, 1, "POSTED", false, true);
        ReceiptService.review(2, 2, "POSTED", true, false);
        assertThrows(BusinessException.class, () -> ReceiptService.review(1, 1, "POSTED", true, true));
        assertThrows(BusinessException.class, () -> ReceiptService.review(1, 1, "APPROVED", false, true));
        assertThrows(BusinessException.class, () -> ReceiptService.review(2, 1, "POSTED", true, false));
    }

    /** 按真实批次和件数 -> 不拷贝入库成本、匹数或退厂价。 */
    @Test
    void sourcePriceDoesNotBecomeSalesPrice() {
        assertEquals(Map.of("lotId", "9007199254740999", "quantity", "2.00000001"),
                ReceiptService.item(9007199254740999L, new BigDecimal("2.00000001")).getValues());
        // 退厂单价与金额属于本行，计算保留原始小数。
        var row = new StockLine();
        row.quantity = new BigDecimal("2");
        row.price = new BigDecimal("3.075");
        row.lotId = 4L;
        var doc = new StockDocument();
        doc.date = LocalDate.now();
        doc.warehouseId = 5L;
        doc.factoryId = 6L;
        StockService.calculate(StockKind.factoryreject, doc, List.of(row));
        assertEquals(0, new BigDecimal("6.15").compareTo(doc.totalAmount));
    }

    /** 仅自动审核无入口必拒绝 -> 选择外购才可启用。 */
    @Test
    void noApprovalWithoutSource() {
        var policies = new ReceiptPolicies();
        var values = mock(AutomationService.Values.class);
        for (var key : List.of(ReceiptPolicies.SELF, ReceiptPolicies.BUY, ReceiptPolicies.PROCESS, ReceiptPolicies.POST)) {
            when(values.get(key)).thenReturn(false);
        }
        when(values.get(ReceiptPolicies.APPROVE)).thenReturn(true);
        assertThrows(BusinessException.class, () -> policies.validate(values));
        when(values.get(ReceiptPolicies.BUY)).thenReturn(true);
        policies.validate(values);
    }
}
