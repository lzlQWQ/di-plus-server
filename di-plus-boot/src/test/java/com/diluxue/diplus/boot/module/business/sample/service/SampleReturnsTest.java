package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO.Item;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 按原借单行核销，不改变原明细或已登记流水。 */
class SampleReturnsTest {
    /** 同色同码的两行仍属不同额度。 */
    private static SampleLine line(long id,String quantity) {
        var row=new SampleLine();
        row.id=id;
        row.color="白";
        row.size="L";
        row.quantity=new BigDecimal(quantity);
        return row;
    }

    private final List<SampleLine> lines=List.of(line(1,"3.00000000"),line(2,"2"));
    private final Map<Long,BigDecimal> prior=Map.of(1L,BigDecimal.ONE);

    /** 两个操作都必须停在款号范围复核，不能进入原明细读取或流水登记。 */
    @Test void outOfScopeStyleBlocksBothReturnModes() {
        var fields=mock(FieldAccess.class);
        var docs=mock(SampleDocumentDao.class);
        var styles=mock(ProductItemDao.class);
        var rows=mock(SampleLineDao.class);
        var scopes=mock(DataScopeOperations.class);
        var service=new SampleService(docs,rows,fields,null,scopes,null,styles,null,null,null,null,null,null,null);
        var loan=new SampleDocument();
        loan.id=10L;
        loan.version=2;
        loan.status="APPROVED";
        loan.sourceId=20L;
        var source=new SampleDocument();
        source.id=20L;
        source.status="APPROVED";
        source.styleId=30L;
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canEdit("sampleLoanCreate","returnQuantity")).thenReturn(true);
        when(docs.lock(anyLong())).thenAnswer(call -> call.getArgument(0));
        when(docs.selectOne(any())).thenReturn(loan,source,loan,source);
        when(styles.selectPage(any(),any())).thenReturn(new Page<>());
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            assertThrows(BusinessException.class,()->service.transition(SampleKind.loan,"return",new SampleUpdateDTO.Transition(10L,2)));
            assertThrows(BusinessException.class,()->service.recordReturn(10L,new SampleReturnDTO(2,List.of(new Item(1L,"1")))));
            verify(styles,times(2)).selectPage(any(),any());
            verifyNoInteractions(rows);
        } finally {
            RequestUtil.remove();
        }
    }

    @Test void partialThenWholeReleasesOnlyTheRemainder() {
        var first=SampleReturns.allocate(lines,prior,List.of(new Item(1L,"2"),new Item(2L,"1")));
        assertFalse(first.complete());
        assertEquals(2,first.quantities().size());
        var paid=Map.of(1L,new BigDecimal("3"),2L,BigDecimal.ONE);
        var last=SampleReturns.allocate(lines,paid,null);
        assertTrue(last.complete());
        assertEquals(Map.of(2L,BigDecimal.ONE),last.quantities());
        assertTrue(SampleReturns.allocate(lines,paid,List.of(new Item(2L,"1"))).complete());
        assertThrows(BusinessException.class,()->SampleReturns.allocate(lines,paid,List.of(new Item(1L,"1"))));
    }

    @Test void unchangedRowsPreventEarlyClose() {
        assertFalse(SampleReturns.allocate(lines,prior,List.of(new Item(1L,"2"))).complete());
        assertFalse(SampleReturns.allocate(lines,prior,List.of(new Item(1L,"1"),new Item(2L,"2"))).complete());
        assertTrue(SampleReturns.allocate(lines,prior,List.of(new Item(1L,"2"),new Item(2L,"2"))).complete());
    }

    @Test void invalidOrRepeatedRowsRejectEntireBatch() {
        assertThrows(BusinessException.class,()->SampleReturns.allocate(lines,prior,List.of()));
        for (var bad:List.of(new Item(1L,"3"),new Item(1L,"2.5"),new Item(1L,"-1"),new Item(1L,"0"),
                new Item(2L,"1"),new Item(999L,"1"))) {
            assertThrows(BusinessException.class,()->SampleReturns.allocate(lines,prior,List.of(new Item(2L,"1"),bad)));
        }
        assertThrows(BusinessException.class,()->SampleReturns.allocate(lines,Map.of(1L,new BigDecimal("4")),null));
        assertThrows(BusinessException.class,()->SampleReturns.allocate(lines,Map.of(1L,new BigDecimal("3"),2L,new BigDecimal("2")),null));
    }

    @Test void preservesEighteenDigitBalances() {
        var row=line(1,"999999999999999999");
        var last=SampleReturns.allocate(List.of(row),prior,null);
        assertEquals(new BigDecimal("999999999999999998"),last.quantities().get(1L));
    }
}
