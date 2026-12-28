package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO.Item;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 逐件标签与原借还算法共用款色数量，并单独核实每个标签。 */
class SamplePieceTest {
    /** 含连字符的历史单号也须原样识别。 */
    private static final String ORDER="DEMO-01";

    /** 构造原始样品行或借出行，用于验证条码归属及剩余件数。 */
    private static SampleLine row(int seq,String size,long quantity,String code) {
        var value=new SampleLine();
        value.id=(long)seq;
        value.seq=seq;
        value.color="焦糖";
        value.size=size;
        value.quantity=BigDecimal.valueOf(quantity);
        value.pieceCode=code;
        return value;
    }

    /** 两个同色不同尺码的订单行跨页生成标签，页码不改变标签身份。 */
    @Test void pagingAndExactMatchUseOriginalLine() {
        var source=List.of(row(1,"S",3,null),row(2,"L",40,null));
        var page=SampleService.piecePage(ORDER,source,"",2,2);
        assertEquals(43L,page.total());
        assertEquals("DEMO-01-1-3",page.list().getFirst().pieceCode());
        assertEquals("L",page.list().getLast().size());
        assertEquals(page.list().getLast(),SampleService.piecePage(ORDER,source,"DEMO-01-2-1",1,20).list().getFirst());
        assertTrue(SampleService.piecePage(ORDER,source,"DEMO-01-2-1",2,20).list().isEmpty());
        assertTrue(SampleService.piecePage(ORDER,source,"",5,20).list().isEmpty());
        for (String bad:List.of("DEMO-01-1-4","DEMO-01-2-0","DEMO-01-2-01","DEMO-02-1-1","M","DEMO-01-3-1")) {
            assertEquals(0L,SampleService.piecePage(ORDER,source,bad,1,20).total());
        }
    }

    /** 行件数接近上限时，精确定位不按总量展开，数量超出安全整数时阻止错误分页。 */
    @Test void hugeQuantitiesNeverExpandAllLabels() {
        var rows=List.of(row(1,"S",999_999_999_999_999_999L,null));
        assertEquals(1L,SampleService.piecePage(ORDER,rows,"DEMO-01-1-999999999999999999",1,20).total());
        assertThrows(BusinessException.class,()->SampleService.piecePage(ORDER,rows,"",1,20));
        assertEquals(20,SampleService.piecePage(ORDER,List.of(row(1,"S",999_999_999L,null)),"",5000,20).list().size());
    }

    /** 不能把同一标签借两次，也不能将其他规格的标签移给本行。原有数量借出仍共同占用。 */
    @Test void storedCodeMustMatchItsColorSizeAndQuantity() {
        var source=List.of(row(1,"S",3,null),row(2,"L",1,null));
        var scanned=row(1,"S",1,"DEMO-01-1-2");
        assertEquals(1,SampleService.checkPieceCodes(ORDER,source,List.of(scanned,row(3,"S",2,null))).size());
        for (var bad:List.of(scanned,row(2,"L",1,"DEMO-01-1-1"),row(2,"S",2,"DEMO-01-1-1"),
                row(2,"S",1,"DEMO-01-1-4"))) {
            assertThrows(BusinessException.class,()->SampleService.checkPieceCodes(ORDER,source,List.of(scanned,bad)));
        }
        assertThrows(BusinessException.class,()->SampleService.checkLoan(source,List.of(row(5,"S",3,null)),List.of(scanned)));
    }

    /** 混合借样不可用整单归还绕过核码。先还逐件，再一次归还无标签的剩余数量。 */
    @Test void scannedReturnCannotBeSkippedOrMoved() {
        var rows=List.of(row(1,"S",1,"DEMO-01-1-1"),row(2,"L",3,null));
        assertThrows(BusinessException.class,()->SampleReturns.allocate(rows,Map.of(),null));
        for (var bad:List.of(new Item(1L,"1"),new Item(1L,"1","DEMO-01-1-2"),new Item(2L,"1","DEMO-01-1-1"))) {
            assertThrows(BusinessException.class,()->SampleReturns.allocate(rows,Map.of(),List.of(bad)));
        }
        var scan=new Item(1L,"1","DEMO-01-1-1");
        var first=SampleReturns.allocate(rows,Map.of(),List.of(scan));
        assertFalse(first.complete());
        assertThrows(BusinessException.class,()->SampleReturns.allocate(rows,first.quantities(),List.of(scan)));
        assertTrue(SampleReturns.allocate(rows,first.quantities(),null).complete());
    }

    /** 多码冲突只针对本来源其他有效借单的未归还原行。验证码值均走绑定参数。 */
    @Test void occupancyQueryBindsEachCodeAndMatchesReturnsOnOriginalLine() throws Exception {
        var path="mapper/business/sample/SampleLineDao.xml";
        var config=new MybatisConfiguration();
        try (var in=getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in);
            new MybatisXMLMapperBuilder(in,config,path,config.getSqlFragments()).parse();
        }
        var query=config.getMappedStatement(SampleLineDao.class.getName()+".hasBorrowedPiece")
                .getBoundSql(Map.of("source",1L,"exclude",2L,"codes",java.util.Set.of("DEMO-1-1","DEMO-1-2")));
        assertEquals(4,query.getParameterMappings().size());
        var sql=query.getSql().replaceAll("\\s+"," ");
        assertFalse(sql.contains("DEMO"));
        assertTrue(sql.contains("h.source_id = ? AND h.id != ?"));
        assertTrue(sql.contains("h.status IN ('DRAFT','APPROVED')"));
        assertTrue(sql.contains("NOT EXISTS (SELECT 1 FROM sample_return r WHERE r.line_id = l.id AND r.document_id = h.id)"));
    }

    /** 任一来源字段无权时不可通过条码接口越过源明细授权。 */
    @Test void scanRequiresOrderAndLoanFields() {
        var fields=mock(FieldAccess.class);
        var service=new SampleService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null);
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            assertTrue(service.authorized(SampleKind.loan,"pieceCode"));
            for (String key:List.of("pieceCode","quantity","color","size","lines","status","number","styleId")) {
                when(fields.canView("sampleOrder",key)).thenReturn(false);
                assertFalse(service.authorized(SampleKind.loan,"pieceCode"));
                assertThrows(BusinessException.class,()->service.pieces(1L,null,1,10));
                when(fields.canView("sampleOrder",key)).thenReturn(true);
            }
        } finally {
            RequestUtil.remove();
        }
    }
}
