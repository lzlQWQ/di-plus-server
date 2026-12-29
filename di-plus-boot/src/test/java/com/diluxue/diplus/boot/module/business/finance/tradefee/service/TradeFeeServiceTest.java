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
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 进出口单据的审批边界、占用与计算。 */
class TradeFeeServiceTest {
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
                scopes,null,fields,design,null,null,null,null);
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
