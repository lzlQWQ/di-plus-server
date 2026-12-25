package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;

class PageWorkbookTest {
    private Visible field(Kind kind) {
        return new Visible(new Field("ext_1","渠道",kind,"channel","record",true,true,true,false,true),true,true,
                List.of(new PageDesignDao.Choice("1","线下","A"),new PageDesignDao.Choice("2","线下","B")));
    }

    @Test void roundTripsDictionaryAndRejectsAmbiguousLabels() {
        var f=field(Kind.MULTI);
        assertEquals(List.of("1","2"),PageWorkbook.parse(f,PageWorkbook.display(f,List.of("1","2")),2));
        assertThrows(BusinessException.class,()->PageWorkbook.parse(f,"线下",2));
        assertThrows(BusinessException.class,()->PageWorkbook.parse(f,"A\nA",2));
    }

    @Test void clearIsExplicitAndEscapedInExport() {
        var f=field(Kind.TEXT);
        assertEquals(List.of(),PageWorkbook.parse(f,"#清空",2));
        assertEquals(List.of("#清空"),PageWorkbook.parse(f,PageWorkbook.display(f,List.of("#清空")),2));
        assertEquals(List.of("0.00000011"),PageWorkbook.parse(field(Kind.NUMBER),"0.000000110",2));
    }

    @Test void sourcesHaveNoIndependentStorage() {
        for (PageModule m:PageModule.values()) {
            var source=PageModule.valueOf(m.source);
            assertFalse(source.projection());
            assertEquals(source.table,m.table);
            assertEquals(source.scope(),m.scope());
            assertEquals(source.kind,m.kind);
        }
    }
}
