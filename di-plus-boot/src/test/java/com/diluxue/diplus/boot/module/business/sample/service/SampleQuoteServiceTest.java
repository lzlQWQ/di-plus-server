package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductSkuService;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleQuoteDTO.*;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.quote;

/** 多款制单与回写边界。公共保存、价格服务的行级权限仍由原业务服务执行。 */
class SampleQuoteServiceTest {
    private final SampleService samples=mock(SampleService.class);
    private final ProductSkuService prices=mock(ProductSkuService.class);
    private final SampleQuoteService service=new SampleQuoteService(samples,prices);

    @BeforeEach void login() {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
    }

    @AfterEach void logout() { RequestUtil.remove(); }

    /** 单张报价扩展值和大整数款号必须原样提交。 */
    private Batch batch() throws Exception {
        return new ObjectMapper().readValue("""
                {"entries":[
                  {"styleVersion":3,"quote":{"styleId":"9223372036854775800","customerId":"8","color":"蓝",
                    "lines":[{"materialId":"100","quantity":"1","price":"0.00000011"}]}},
                  {"styleVersion":5,"quote":{"styleId":"4","customerId":"8","size":"S","extensions":{"note":["原样"]},
                    "lines":[{"materialId":"101","quantity":"3","price":"10"}]}}
                ]}
                """,Batch.class);
    }

    /** 锁款顺序与请求无关，响应仍按用户选择顺序。 */
    @Test void orderedBatchUsesExistingSave() throws Exception {
        var request=batch();
        when(samples.authorized(quote,"customerId")).thenReturn(true);
        when(samples.quoteMaterials(4L,5)).thenReturn(Set.of(101L));
        when(samples.quoteMaterials(9223372036854775800L,3)).thenReturn(Set.of(100L));
        var first=request.entries().getFirst().quote();
        var last=request.entries().getLast().quote();
        when(samples.save(quote,first,true)).thenReturn("65");
        when(samples.save(quote,last,true)).thenReturn("66");
        assertEquals(List.of("65","66"),service.createBatch(request));
        var order=inOrder(samples);
        order.verify(samples).quoteMaterials(4L,5);
        order.verify(samples).quoteMaterials(9223372036854775800L,3);
        order.verify(samples).save(quote,first,true);
        order.verify(samples).save(quote,last,true);
        assertEquals(List.of("原样"),last.getExtensions().get("note"));
    }

    /** 非本款用料与重复款客色码拒绝，不能形成半批。 */
    @Test void rejectMixedMaterialsOrDuplicate() throws Exception {
        var request=batch();
        when(samples.authorized(quote,"customerId")).thenReturn(true);
        when(samples.quoteMaterials(4L,5)).thenReturn(Set.of(100L));
        assertThrows(BusinessException.class,()->service.createBatch(request));
        var entry=request.entries().getFirst();
        assertThrows(BusinessException.class,()->service.createBatch(new Batch(List.of(entry,entry))));
        verify(samples,never()).save(any(),any(),anyBoolean());
    }

    /** 缺独立操作权时不得接触源数据。 */
    @Test void deniedBeforeReading() throws Exception {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var request=batch();
        assertThrows(BusinessException.class,()->service.createBatch(request));
        assertThrows(BusinessException.class,()->service.transferPrices(new Transfers(List.of(new Transfer(1L,1,2L,2,true)))));
        verifyNoInteractions(samples,prices);
    }

    /** 同款两规格只锁一次已审来源，保留精确金额及各条确认。 */
    @Test void usesServerAmountAndVersionOnly() {
        var source=new SampleDocument();
        source.styleId=4L;
        source.color="蓝";
        source.version=7;
        source.amount=new BigDecimal("10.00010000");
        when(samples.pricingSource(1L)).thenReturn(source);
        var request=new Transfers(List.of(new Transfer(1L,7,10L,3,false),new Transfer(1L,7,11L,4,true)));
        assertEquals(List.of("10","11"),service.transferPrices(request));
        verify(samples).pricingSource(1L);
        verify(prices).applyQuotedPrices(4L,List.of(
                new ProductSkuService.QuotedPrice(10L,3,"蓝",null,new BigDecimal("10.0001"),false),
                new ProductSkuService.QuotedPrice(11L,4,"蓝",null,new BigDecimal("10.0001"),true)));
    }

    /** 禁止静默舍入、重复规格、使用旧报价。 */
    @Test void noSilentPrecisionLossOrDuplicateTarget() {
        var source=new SampleDocument();
        source.styleId=4L;
        source.version=7;
        when(samples.pricingSource(1L)).thenReturn(source);
        var row=new Transfer(1L,7,10L,3,false);
        var single=new Transfers(List.of(row));
        for (String bad:List.of("100000000000000","-1","0.00000011")) {
            source.amount=new BigDecimal(bad);
            assertThrows(BusinessException.class,()->service.transferPrices(single));
        }
        source.amount=BigDecimal.ZERO;
        assertThrows(BusinessException.class,()->service.transferPrices(new Transfers(List.of(row,row))));
        source.version++;
        assertThrows(BusinessException.class,()->service.transferPrices(single));
        verifyNoInteractions(prices);
    }
}
