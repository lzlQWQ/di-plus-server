package com.diluxue.diplus.boot.module.business.finance.tradefee.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeQueryDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity;
import java.math.BigDecimal;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO.Allocation;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO.Source;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import static org.junit.jupiter.api.Assertions.*;

/** 进出口单据的审批边界、占用与计算。 */
class TradeFeeServiceTest {
    /** 发票共享出库单，重复占用任意一行或少认领一行都必须整体失败。 */
    @Test void reserveInvoiceLinesChecksEveryLineAndTheAffectedCount() {
        var dao = mock(TradeFeeDao.class);
        var service = new TradeFeeService(dao,null,null,null,null,null,null,null,null,null,null,null,
                null,null,null,null,null,null,null,null,null,null,null);
        var invoice = new TradeFeeEntity();
        invoice.kind = "出口发票";
        invoice.id = 27L;
        invoice.sourceLineId = 8L;
        when(dao.reserveInvoiceLines(27L,List.of(8L))).thenReturn(1);
        service.syncInvoiceClaims(invoice,true);
        verify(dao).reserveInvoiceLines(27L,List.of(8L));
        invoice.invoiceLineIds = List.of(8L,9L,11L);
        when(dao.reserveInvoiceLines(27L,invoice.invoiceLineIds)).thenReturn(3,2)
                .thenThrow(new DuplicateKeyException("stock line already claimed"));
        service.syncInvoiceClaims(invoice,true);
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,true));
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,true));
    }

    /** 同数量不同货品也不允许更新，作废只释放当前发票，不改历史引用。 */
    @Test void editsRequireExactClaimSetAndVoidingReleasesAllRows() {
        var dao = mock(TradeFeeDao.class);
        var service = new TradeFeeService(dao,null,null,null,null,null,null,null,null,null,null,null,
                null,null,null,null,null,null,null,null,null,null,null);
        var invoice = new TradeFeeEntity();
        invoice.kind = "进口费用";
        service.syncInvoiceClaims(invoice,true);
        verifyNoInteractions(dao);
        invoice.kind = "出口发票";
        invoice.id = 27L;
        invoice.status = "已审核";
        invoice.sourceLineId = 8L;
        invoice.invoiceLineIds = List.of(8L,9L);
        when(dao.lockInvoiceLines(27L)).thenReturn(List.of(8L,10L)).thenReturn(invoice.invoiceLineIds);
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,false));
        service.syncInvoiceClaims(invoice,false);
        verify(dao,never()).releaseInvoiceLines(anyLong());
        invoice.status = "已作废";
        when(dao.releaseInvoiceLines(27L)).thenReturn(1,2);
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,false));
        service.syncInvoiceClaims(invoice,false);
        assertEquals(List.of(8L,9L),invoice.invoiceLineIds);
    }

    @Test void multipleSalesLinesRequireAllRowsSameDocumentPriceAndUnit() {
        var doc = new TradeFeeEntity();
        doc.sourceId = 7L;
        doc.sourceLineId = 8L;
        assertEquals(List.of(8L),TradeFeeService.invoiceIds(doc));
        doc.invoiceLineIds = List.of(8L,9L);
        assertEquals(List.of(8L,9L),TradeFeeService.invoiceIds(doc));
        var a = new Source("7","8",1,"SO#1","白",new BigDecimal("1.1"),BigDecimal.TEN,"件");
        var b = new Source("7","9",1,"SO#2","蓝",new BigDecimal("2.9"),new BigDecimal("10.00"),"件");
        var merged = TradeFeeService.mergeInvoice(doc,List.of(a,b));
        assertEquals("SO",merged.sourceNumber());
        assertEquals(new BigDecimal("4.0"),merged.quantity());
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a)));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,a)));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,new Source("6","9",1,"XX","蓝",BigDecimal.ONE,BigDecimal.TEN,"件"))));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,new Source("7","9",1,"SO#2","蓝",BigDecimal.ONE,BigDecimal.TEN,"箱"))));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,new Source("7","9",1,"SO#2","蓝",BigDecimal.ONE,BigDecimal.ONE,"件"))));
    }

    @Test void tradeFieldsBindWithoutNewResourceOrUnclassifiedProperties() {
        assertDoesNotThrow(() -> new FieldAccess(TradeFeeVO.class,TradeFeeVO.Create.class));
    }

    @Test void volumeSharesPreserveAmountAndRejectUnpayablePortions() {
        var equal = List.of(new Allocation(1L,1,BigDecimal.ONE),new Allocation(2L,1,BigDecimal.ONE),
                new Allocation(3L,1,BigDecimal.ONE));
        assertEquals(List.of(new BigDecimal("3.33"),new BigDecimal("3.34"),new BigDecimal("3.33")),
                TradeFeeService.shares(BigDecimal.TEN,equal));
        var unequal = List.of(new Allocation(1L,1,new BigDecimal("2.000001")),new Allocation(2L,2,BigDecimal.ONE));
        assertEquals(List.of(new BigDecimal("6.67"),new BigDecimal("3.33")),TradeFeeService.shares(BigDecimal.TEN,unequal));
        assertThrows(BusinessException.class,()->TradeFeeService.shares(new BigDecimal("0.02"),equal));
    }

    @Test void protectedEvidenceCannotCrossDocumentOrBusinessBoundaries() {
        var file = new FileVO();
        var folder = FileFolderTypeEnum.FINANCE_EXPENSE;
        file.setFileType("jpg");
        file.setFileSize(512);
        file.setFolderType(folder.getValue());
        file.setFileKey(folder.getFolder()+"tradefee-new/photo.jpg");
        assertTrue(TradeFeeService.validImage(file,null));
        assertFalse(TradeFeeService.validImage(file,10L));
        file.setBusinessId(10L);
        assertTrue(TradeFeeService.validImage(file,10L));
        assertFalse(TradeFeeService.validImage(file,11L));
        file.setFileKey(folder.getFolder()+"imageFileId1-new/photo.jpg");
        assertFalse(TradeFeeService.validImage(file,10L));
        file.setFileKey(folder.getFolder()+"tradefee-10/photo.jpg");
        file.setFileType("svg");
        assertFalse(TradeFeeService.validImage(file,10L));
        file.setFileType("png");
        file.setFileSize(10*1024*1024);
        assertFalse(TradeFeeService.validImage(file,10L));
    }

    /** 已有核价标志不能代替当前差异说明，金额相等时不强求无关字段。 */
    @Test void staleVerificationCannotBypassPriceDifference() {
        var doc = new TradeFeeEntity();
        doc.price = new BigDecimal("1.12");
        doc.declarePrice = new BigDecimal("1.35");
        doc.verified = true;
        doc.remark = "已核实单位差异";
        assertDoesNotThrow(()->TradeFeeService.checkPrice(doc,true));
        assertThrows(BusinessException.class,()->TradeFeeService.checkPrice(doc,false));
        doc.remark = "  ";
        assertThrows(BusinessException.class,()->TradeFeeService.checkPrice(doc,true));
        doc.remark = null;
        assertThrows(BusinessException.class,()->TradeFeeService.checkPrice(doc,true));
        doc.declarePrice = new BigDecimal("1.120");
        assertDoesNotThrow(()->TradeFeeService.checkPrice(doc,false));
    }

    /** 分页扩展关联人员，导出必须重新应用非关联的记录范围。 */
    @Test @SuppressWarnings("unchecked")
    void exportDoesNotUseDisplayOnlyAccess() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var dao = mock(TradeFeeDao.class);
        var scopes = mock(DataScopeOperations.class);
        var fields = mock(FieldAccess.class);
        var design = mock(PageDesignService.class);
        when(fields.canView("financeTradeFee","number")).thenReturn(true);
        when(design.schema("financeTradeFee")).thenReturn(new PageDesignService.Schema(0,List.of(),List.of(),null));
        when(dao.selectPage(any(Page.class),any())).thenReturn(new Page<TradeFeeEntity>());
        var service = new TradeFeeService(dao,null,null,null,null,null,null,null,null,null,null,null,
                scopes,null,fields,design,null,null,null,null,null,null,null);
        var query = new TradeFeeQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        RequestUtil.setRequestUser(user);
        try {
            service.page(query);
            verify(scopes).read(any(LambdaQueryWrapper.class),eq(DataScopeTypeEnum.FINANCE_TRADE_FEE),any());
            clearInvocations(scopes);
            service.export(query);
            verify(scopes).query(any(LambdaQueryWrapper.class),eq(DataScopeTypeEnum.FINANCE_TRADE_FEE),any());
            verifyNoMoreInteractions(scopes);
        } finally {
            RequestUtil.remove();
        }
    }
    @Test void workshopFeesDoNotCollideWithInboundAndIndependentRequests() {
        var fee = new TradeFeeEntity();
        fee.kind = "费用申请";
        fee.feeId = 22L;
        fee.feeAmount = BigDecimal.TEN;
        TradeFeeService.calculate(fee);
        assertNull(fee.claimKey);
        fee.sourceId = 31L;
        TradeFeeService.calculate(fee);
        assertEquals("Q:31:22",fee.claimKey);
    }
    @Test void invoiceClaimUsesStableShipmentLineAndRoundsOnce() {
        var invoice = new TradeFeeEntity();
        invoice.kind = "出口发票";
        invoice.sourceLineId = 91L;
        invoice.quantity = new BigDecimal("3");
        invoice.declarePrice = new BigDecimal("1.335");
        TradeFeeService.calculate(invoice);
        assertEquals("S:91",invoice.claimKey);
        assertEquals(new BigDecimal("4.01"),invoice.amount);
        invoice.declarePrice = BigDecimal.ZERO;
        assertThrows(BusinessException.class,()->TradeFeeService.calculate(invoice));
    }

    @Test void importClaimUsesFeeAndLot() {
        var fee = new TradeFeeEntity();
        fee.kind = "进口费用";
        fee.sourceId = 31L;
        fee.feeId = 22L;
        assertThrows(BusinessException.class,()->TradeFeeService.calculate(fee));
        fee.feeAmount = new BigDecimal("12.50");
        TradeFeeService.calculate(fee);
        assertEquals("I:31:22",fee.claimKey);
        fee.feeId = 23L;
        TradeFeeService.calculate(fee);
        assertEquals("I:31:23",fee.claimKey);
    }

    @Test void rejectReturnAndReconfirm() {
        assertEquals("已退回",TradeFeeService.next("费用申请","已提交","reject"));
        assertEquals("已提交",TradeFeeService.next("费用申请","已退回","submit"));
        assertEquals("已确认",TradeFeeService.next("费用申请","已提交","confirm"));
        assertEquals("已提交",TradeFeeService.next("费用申请","已确认","unconfirm"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("费用申请","已退回","confirm"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("费用申请","已确认","confirm"));
    }

    @Test void rejectCrossKindOrSkippedApprovals() {
        assertThrows(BusinessException.class,()->TradeFeeService.next("出口发票","已审核","finance"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("进口费用","已提交","finance"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("进口费用","已财审","unapprove"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("出口发票","已作废","submit"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("费用申请","已提交","approve"));
        assertEquals("已财审",TradeFeeService.next("进口费用","已审核","finance"));
        assertEquals("已审核",TradeFeeService.next("进口费用","已财审","unfinance"));
        assertEquals("已退回",TradeFeeService.next("进口费用","已审核","reject"));
        assertEquals("已提交",TradeFeeService.next("出口发票","已审核","unapprove"));
    }
}
