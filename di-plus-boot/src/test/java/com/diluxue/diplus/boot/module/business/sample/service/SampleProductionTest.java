package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 样单转生产的来源、配码与撤权回归。
 * @author Codex
 * @since 2026/12/29
 */
class SampleProductionTest {
    /** 生成同一款的目标配码，生产批量允许与样品件数不同。 */
    private OrderLineAddDTO target(String color, String size) {
        var line = new OrderLineAddDTO();
        line.setItemId(90L);
        line.setColor(color);
        line.setSizeName(size);
        line.setQuantity(BigDecimal.TEN);
        return line;
    }

    /** 生成一件样品，按原始文本匹配款色码。 */
    private SampleLine sample(String color, String size) {
        var line = new SampleLine();
        line.color = color;
        line.size = size;
        line.quantity = BigDecimal.ONE;
        return line;
    }

    /** 同色码重复行按次数核对，不将可重排的生产行当成任意换款入口。 */
    @Test
    void allowsBatchAndReorderingButProtectsCustomerAndVariantMultiplicity() {
        var source = new SampleDocument();
        source.customerId = 29L;
        source.styleId = 90L;
        var original = List.of(sample("白","S"), sample("白","S"), sample("深蓝","M"));
        var input = new TradeOrderAddDTO();
        input.setPartyId(29L);
        input.setLines(List.of(target("深蓝","M"), target("白","S"), target("白","S")));
        assertDoesNotThrow(() -> SampleService.checkProductionLines(source,original,input));
        input.getLines().getFirst().setItemId(91L);
        assertThrows(BusinessException.class, () -> SampleService.checkProductionLines(source,original,input));
        input.setLines(List.of(target("深蓝","M"), target("白","S"), target("深蓝","M")));
        assertThrows(BusinessException.class, () -> SampleService.checkProductionLines(source,original,input));
        input.setLines(List.of(target("白","S"), target("深蓝","M")));
        assertThrows(BusinessException.class, () -> SampleService.checkProductionLines(source,original,input));
        input.setLines(List.of(target("深蓝","M"), target("白","S"), target("白","S")));
        input.setPartyId(30L);
        assertThrows(BusinessException.class, () -> SampleService.checkProductionLines(source,original,input));
    }

    /** 撤掉来源或目标字段后，禁止先读样单再决定是否拒绝。 */
    @Test
    void checksBothSidesBeforeReadingTheSource() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        var fields = mock(FieldAccess.class);
        var documents = mock(SampleDocumentDao.class);
        var service = new SampleService(documents,null,fields,null,mock(DataScopeOperations.class),
                null,null,null,null,null,null,null,null,null);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canEdit(anyString(),anyString())).thenReturn(true);
        when(fields.canEdit("productionOrderLineCreate","sizeName")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.lockForProduction(1L,0,new TradeOrderAddDTO()));
        when(fields.canEdit("productionOrderLineCreate","sizeName")).thenReturn(true);
        when(fields.canView("sampleOrder","color")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.lockForProduction(1L,0,new TradeOrderAddDTO()));
        verifyNoInteractions(documents);
    }

    /** 清除认证上下文，避免污染其他测试。 */
    @AfterEach
    void clearSession() {
        RequestUtil.remove();
    }
}
