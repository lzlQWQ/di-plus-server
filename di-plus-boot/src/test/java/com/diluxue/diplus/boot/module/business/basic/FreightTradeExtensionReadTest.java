package com.diluxue.diplus.boot.module.business.basic;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.freight.dao.BasicFreightDao;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.query.BasicFreightQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import com.diluxue.diplus.boot.module.business.basic.freight.service.impl.BasicFreightServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.trade.dao.BasicTradeDao;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.query.BasicTradeQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.entity.BasicTradeEntity;
import com.diluxue.diplus.boot.module.business.basic.trade.service.impl.BasicTradeServiceImpl;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 运价和港口费用没有通用工作簿入口，列表及详情必须返回本业务真实动态值。
 *
 * @author Codex
 * @since 2026/12/30
 */
class FreightTradeExtensionReadTest {
    private final PageDesignService design = mock(PageDesignService.class);
    private final FieldAccess fields = mock(FieldAccess.class);

    /** 安装真实实体元数据 -> 固定数据库替身 -> 用记录键区分模拟的授权字段。 */
    private void fixture(Object service, Object dao, Class<?> mapperType, Class<?> entityType, String resource) {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), resource), entityType);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "mapperClass", mapperType);
        ReflectionTestUtils.setField(service, "entityClass", entityType);
        ReflectionTestUtils.setField(service, "auditUsers", mock(UserService.class));
        when(design.restrict(any(), eq(resource), any())).thenAnswer(call -> call.getArgument(0));
        // 保留原始范围、顺序和权限，不按同名标识重排。
        doAnswer(call -> {
            List<PageDesignService.Row> rows = call.getArgument(1);
            for (var row : rows) {
                row.setExtensions(Map.of("note", List.of(resource + "-" + row.getId())));
            }
            return null;
        }).when(design).fill(eq(resource), anyList());
    }

    /** 清理应用账号 -> 排除跨测试串用。 */
    @AfterEach
    void clearAccount() {
        RequestUtil.setRequestUser(null);
    }

    /** 两条同名运价分页 -> 详情按真实键回填 -> 开放应用不新增字段。 */
    @Test
    void freightKeepsVisibleValuesOnPageAndDetail() {
        var dao = mock(BasicFreightDao.class);
        var service = new BasicFreightServiceImpl(design, null, fields, null, null);
        fixture(service, dao, BasicFreightDao.class, BasicFreightEntity.class, "basicFreight");
        var first = new BasicFreightEntity();
        first.setId(71L);
        first.setName("北线");
        var second = new BasicFreightEntity();
        second.setId(51L);
        second.setName("北线");
        var page = new Page<BasicFreightEntity>(1, 20, 2);
        page.setRecords(List.of(first, second));
        when(dao.selectPage(any(Page.class), any())).thenReturn(page);
        when(dao.selectOne(any())).thenReturn(second);
        var query = new BasicFreightQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        var list = service.queryPage(query).getList();
        assertEquals(List.of("basicFreight-71"), list.getFirst().getExtensions().get("note"));
        assertEquals(List.of("basicFreight-51"), list.get(1).getExtensions().get("note"));
        assertEquals(list.get(1).getExtensions(), service.queryDetail(51L).getExtensions());
        RequestUtil.setOpenAccount(61L);
        assertNull(service.queryDetail(51L).getExtensions());
        verify(design, times(2)).fill(eq("basicFreight"), anyList());
    }

    /** 港口费用使用自身动态值 -> 应用调用仍不附带网页编辑扩展。 */
    @Test
    void tradeReadsItsOwnFieldsAndPreservesTheExistingAppResponse() {
        var dao = mock(BasicTradeDao.class);
        var service = new BasicTradeServiceImpl(design, null, fields);
        fixture(service, dao, BasicTradeDao.class, BasicTradeEntity.class, "basicTrade");
        var only = new BasicTradeEntity();
        only.setId(51L);
        var page = new Page<BasicTradeEntity>(1, 20, 1);
        page.setRecords(List.of(only));
        when(dao.selectPage(any(Page.class), any())).thenReturn(page);
        when(dao.selectOne(any())).thenReturn(only);
        var query = new BasicTradeQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        var list = service.queryPage(query).getList();
        assertEquals(List.of("basicTrade-51"), list.getFirst().getExtensions().get("note"));
        assertEquals(list.getFirst().getExtensions(), service.queryDetail(51L).getExtensions());
        RequestUtil.setOpenAccount(61L);
        assertNull(service.queryPage(query).getList().getFirst().getExtensions());
        verify(design, times(2)).fill(eq("basicTrade"), anyList());
    }
}
