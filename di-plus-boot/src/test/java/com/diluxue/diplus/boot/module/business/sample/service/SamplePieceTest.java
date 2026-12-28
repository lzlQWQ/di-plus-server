package com.diluxue.diplus.boot.module.business.sample.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleLineDao;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO.PieceQuery;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO.HistoryQuery;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleReturnDTO.Item;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import com.diluxue.diplus.boot.module.business.sample.domain.vo.SampleReturnVO;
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

    /** 构造无过滤条件的旧版分页请求，保留大数量及整码定位回归用例。 */
    private static SampleReturnVO.Pieces piecePage(String number,List<SampleLine> source,String code,long page,long size) {
        var query=new PieceQuery();
        query.setPageNum(page);
        query.setPageSize(size);
        return SampleService.piecePage(number,source,code,query);
    }

    /** 两个同色不同尺码的订单行跨页生成标签，页码不改变标签身份。 */
    @Test void pagingAndExactMatchUseOriginalLine() {
        var source=List.of(row(1,"S",3,null),row(2,"L",40,null));
        var page=piecePage(ORDER,source,"",2,2);
        assertEquals(43L,page.total());
        assertEquals("DEMO-01-1-3",page.list().getFirst().pieceCode());
        assertEquals("L",page.list().getLast().size());
        assertEquals(page.list().getLast(),piecePage(ORDER,source,"DEMO-01-2-1",1,20).list().getFirst());
        assertTrue(piecePage(ORDER,source,"DEMO-01-2-1",2,20).list().isEmpty());
        assertTrue(piecePage(ORDER,source,"",5,20).list().isEmpty());
        for (String bad:List.of("DEMO-01-1-4","DEMO-01-2-0","DEMO-01-2-01","DEMO-02-1-1","M","DEMO-01-3-1")) {
            assertEquals(0L,piecePage(ORDER,source,bad,1,20).total());
        }
    }

    /** 行件数接近上限时，精确定位不按总量展开，数量超出安全整数时阻止错误分页。 */
    @Test void hugeQuantitiesNeverExpandAllLabels() {
        var rows=List.of(row(1,"S",999_999_999_999_999_999L,null));
        assertEquals(1L,piecePage(ORDER,rows,"DEMO-01-1-999999999999999999",1,20).total());
        assertThrows(BusinessException.class,()->piecePage(ORDER,rows,"",1,20));
        assertEquals(20,piecePage(ORDER,List.of(row(1,"S",999_999_999L,null)),"",5000,20).list().size());
    }

    /** 生成普通表头条件，不向业务层传入任何数据库字段。 */
    private static PageParam.HeaderFilter filter(String field,String value) {
        var result=new PageParam.HeaderFilter();
        result.setField(field);
        result.setValue(value);
        return result;
    }

    /** 在整单上先过滤、排序，再按原行与原件序分页。整码扫描始终复核颜色和尺码。 */
    @Test void fullOrderFilterAndReversePagingPreservePieceIdentity() {
        var source=List.of(row(1,"M",400,null),row(2,"XL",24,null),row(3,"L",23,null));
        var query=new PieceQuery();
        query.setPageSize(3L);
        query.setPageNum(2L);
        query.setHeaderFilters(List.of(filter("color","焦"),filter("size","L"),filter("pieceCode","-2-1")));
        var sort=new PageParam.HeaderSort();
        sort.setField("pieceCode");
        sort.setAsc(false);
        query.setHeaderSort(sort);
        var page=SampleService.piecePage(ORDER,source,"",query);
        assertEquals(11L,page.total());
        assertEquals(List.of("DEMO-01-2-16","DEMO-01-2-15","DEMO-01-2-14"),
                page.list().stream().map(SampleReturnVO.Piece::pieceCode).toList());
        assertEquals(0L,SampleService.piecePage(ORDER,source,"DEMO-01-1-10",query).total());
        query.setHeaderFilters(List.of(filter("size","L")));
        query.setPageNum(1L);
        sort.setField("size");
        sort.setAsc(true);
        var bySize=SampleService.piecePage(ORDER,source,"",query);
        assertEquals(47L,bySize.total());
        assertEquals("DEMO-01-3-1",bySize.list().getFirst().pieceCode());
        sort.setField("pieceCode");
        sort.setAsc(false);
        assertEquals("DEMO-01-3-23",SampleService.piecePage(ORDER,source,"",query).list().getFirst().pieceCode());
    }

    /** 重叠数字、零和行前缀不会误计前导零。极大数量无需按件数展开。 */
    @Test void matchedPieceNumbersAgreeWithDirectFiltering() {
        for (String digits:List.of("0","00","5","101","11","112")) {
            for (boolean anchored:List.of(false,true)) {
                var matcher=new SamplePieceNumbers(digits,anchored);
                long hits=0;
                for (int i=1;i<=1220;i++) {
                    String text=String.valueOf(i);
                    if (anchored ? text.startsWith(digits) : text.contains(digits)) {
                        hits++;
                        assertEquals(i,matcher.serial(hits,1220));
                    }
                    assertEquals(hits,matcher.count(i));
                }
            }
        }
        var query=new PieceQuery();
        query.setHeaderFilters(List.of(filter("pieceCode","999999999999999999")));
        var page=SampleService.piecePage(ORDER,List.of(row(1,"XS",999_999_999_999_999_999L,null)),"",query);
        assertEquals(1L,page.total());
        assertEquals("DEMO-01-1-999999999999999999",page.list().getFirst().pieceCode());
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

    /** 历史筛选必须绑定借单和原借出行，按数值件数排序并保留稳定流水次序。 */
    @Test void returnHistoryUsesAuthorizedOriginalLines() throws Exception {
        var path="mapper/business/sample/SampleLineDao.xml";
        var config=new MybatisConfiguration();
        try (var in=getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in);
            new MybatisXMLMapperBuilder(in,config,path,config.getSqlFragments()).parse();
        }
        var history=new HistoryQuery();
        history.setHeaderFilters(List.of(filter("variant","藏蓝"),filter("pieceCode","DEMO"),filter("returnDate","2026")));
        var sort=new PageParam.HeaderSort();
        sort.setField("returnQuantity");
        sort.setAsc(false);
        history.setHeaderSort(sort);
        var sql=config.getMappedStatement(SampleLineDao.class.getName()+".returnHistory")
                .getBoundSql(Map.of("doc",55L,"query",history)).getSql().replaceAll("\\s+"," ");
        assertTrue(sql.contains("l.id = r.line_id AND l.document_id = r.document_id"));
        assertTrue(sql.contains("r.document_id = ?") && sql.contains("l.biz_seq") && sql.contains("l.biz_size"));
        assertTrue(sql.contains("l.piece_code") && !sql.contains("DEMO") && !sql.contains("藏蓝"));
        assertTrue(sql.contains("ORDER BY r.quantity DESC, r.document_version DESC, r.line_id, r.id"),sql);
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
            var history=new HistoryQuery();
            history.setHeaderFilters(List.of(filter("pieceCode","123")));
            when(fields.canView("sampleLoan","pieceCode")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.returnHistory(1L,history));
            when(fields.canView("sampleLoan","pieceCode")).thenReturn(true);
            for (String key:List.of("pieceCode","quantity","color","size","lines","status","number","styleId")) {
                when(fields.canView("sampleOrder",key)).thenReturn(false);
                assertFalse(service.authorized(SampleKind.loan,"pieceCode"));
                assertThrows(BusinessException.class,()->service.pieces(1L,null,new PieceQuery()));
                when(fields.canView("sampleOrder",key)).thenReturn(true);
            }
        } finally {
            RequestUtil.remove();
        }
    }
}
