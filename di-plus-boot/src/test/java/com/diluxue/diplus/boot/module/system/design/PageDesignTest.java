package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PageDesignTest {
    private final PageDesignDao dao = mock(PageDesignDao.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignService service = new PageDesignService(dao,access,
            mock(SnowflakeIdGenerator.class),mock(PageNotifications.class));
    private static final String RESOURCE = "productItem";
    private static final String KEY = "ext_123";
    private static final String FILTER = """
            {"ext_123":["1"]}
            """;
    @BeforeEach void fixture() {
        var page = new PageDesignDao.Page(RESOURCE,1,"""
            {"fields":[{"code":"ext_123","name":"IP","kind":"MULTI","dictionary":"ip","anchor":"name",
            "searchable":true,"inList":true,"active":true}],"actions":[]}
            """);
        when(dao.pages()).thenReturn(List.of(page));
        when(dao.current(RESOURCE)).thenReturn(page);
        when(dao.choices(eq("ip"),anyBoolean())).thenReturn(List.of(new PageDesignDao.Choice("1","角色一","a")));
    }

    @Test void hiddenCannotReadProbeOrWrite() {
        var row = mock(Row.class);
        service.fill(RESOURCE,List.of(row));
        verifyNoInteractions(row);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.filters(RESOURCE,FILTER));
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,Map.of(KEY,List.of("1")),false));
        verify(dao,never()).clear(any(),any(),any());
    }

    @Test void creationAndUpdateDoNotGrantEachOther() {
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        var patch = Map.of(KEY,List.of("1","1"));
        when(access.canEdit(RESOURCE,KEY+"_new")).thenReturn(true);
        assertTrue(service.save(RESOURCE,3L,patch,true));
        verify(dao,times(1)).store(anyLong(),eq(RESOURCE),eq(3L),eq(KEY),eq(0),eq("1"),any());
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,patch,false));
        when(access.canEdit(RESOURCE,KEY+"_new")).thenReturn(false);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,patch,true));
        assertTrue(service.save(RESOURCE,3L,patch,false));
    }

    @Test void omissionPreservesAndEmptyExplicitlyClears() {
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        when(dao.cells(eq(RESOURCE),any(),any())).thenReturn(List.of(new PageDesignDao.Cell(3L,KEY,"1")));
        assertFalse(service.save(RESOURCE,3L,null,false));
        assertFalse(service.save(RESOURCE,3L,Map.of(KEY,List.of("1")),false));
        verify(dao,never()).clear(any(),any(),any());
        assertTrue(service.save(RESOURCE,3L,Map.of(KEY,List.of()),false));
        verify(dao).clear(RESOURCE,3L,KEY);
    }

    @Test void readOnlyAllowsFiltersButNotForeignValuesOrUpdates() {
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        assertEquals(List.of(new Filter(KEY,List.of("1"),false)),service.filters(RESOURCE,FILTER));
        assertThrows(BusinessException.class,() -> service.filters(RESOURCE,FILTER.replace("[","[\"234\",")));
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,Map.of(KEY,List.of()),false));
        assertThrows(BusinessException.class,() -> service.design(RESOURCE));
        assertThrows(BusinessException.class,() -> service.manual(RESOURCE,3L,1));
    }

    @Test void exactDecimalsAndValidDates() {
        assertEquals("0.00000011", canonical(Kind.NUMBER,"0.0000001100"));
        assertEquals("1000",canonical(Kind.NUMBER,"1000.00000"));
        assertThrows(BusinessException.class,() -> canonical(Kind.DATE,"2026-02-29"));
        assertEquals("2028-02-29",canonical(Kind.DATE,"2028-02-29"));
    }
}
