package com.diluxue.diplus.boot.module.support;

import com.diluxue.diplus.base.module.support.config.ConfigDao;
import com.diluxue.diplus.base.module.support.config.domain.ConfigEntity;
import com.diluxue.diplus.base.module.support.config.domain.dto.ConfigAddDTO;
import com.diluxue.diplus.base.module.support.config.impl.ConfigServiceImpl;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocDao;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.HelpDocAddDTO;
import com.diluxue.diplus.base.module.support.helpdoc.domain.entity.HelpDocEntity;
import com.diluxue.diplus.base.module.support.helpdoc.manager.HelpDocManager;
import com.diluxue.diplus.base.module.support.helpdoc.service.impl.HelpDocServiceImpl;
import com.diluxue.diplus.boot.module.system.position.dao.PositionDao;
import com.diluxue.diplus.boot.module.system.position.domain.dto.PositionAddDTO;
import com.diluxue.diplus.boot.module.system.position.domain.entity.PositionEntity;
import com.diluxue.diplus.boot.module.system.position.service.impl.PositionServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 新建回执应将当前记录切换为可定位的修改状态，避免长整型主键在浏览器中被舍入。 */
class SaveReceiptTest {
    private static final long ID = 9007199254740993211L;

    @Test
    void configReturnsTheInsertedRowAndRefreshesTheCache() {
        var dao = mock(ConfigDao.class);
        var service = new ConfigServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var dto = new ConfigAddDTO();
        dto.setConfigKey("save-receipt");
        dto.setConfigValue("abc");
        when(dao.insert(any(ConfigEntity.class))).thenAnswer(call -> {
            var row = call.getArgument(0, ConfigEntity.class);
            row.setId(ID);
            when(dao.selectById(ID)).thenReturn(row);
            return 1;
        });
        assertEquals(Long.toString(ID), service.add(dto));
        assertEquals("abc", service.getConfig("save-receipt").getConfigValue());
    }

    @Test
    void positionReturnsTheNewKeyAsText() {
        var dao = mock(PositionDao.class);
        var service = new PositionServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        when(dao.insert(any(PositionEntity.class))).thenAnswer(call -> {
            call.getArgument(0, PositionEntity.class).setId(ID);
            return 1;
        });
        assertEquals(Long.toString(ID), service.add(new PositionAddDTO()));
    }

    @Test
    void helpDocKeepsTheOrderAndRelationsOnTheFirstDetailRead() {
        var dao = mock(HelpDocDao.class);
        var manager = mock(HelpDocManager.class);
        var service = new HelpDocServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "helpDaoManager", manager);
        var dto = new HelpDocAddDTO();
        dto.setRelationList(List.of());
        dto.setSort(21);
        doAnswer(call -> {
            var row = call.getArgument(0, HelpDocEntity.class);
            row.setId(ID);
            when(dao.selectById(ID)).thenReturn(row);
            return null;
        }).when(manager).save(any(HelpDocEntity.class), same(dto.getRelationList()));
        assertEquals(Long.toString(ID), service.add(dto));
        var detail = service.getDetail(ID);
        assertEquals(ID, detail.getId());
        assertEquals(21, detail.getSort());
        assertEquals(List.of(), detail.getRelationList());
    }
}
