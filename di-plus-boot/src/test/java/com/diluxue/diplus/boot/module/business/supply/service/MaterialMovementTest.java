package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.bo.MaterialMovementBO;
import java.util.stream.LongStream;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 批次流水单号、缺权回退、业务间同号和分段读取。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class MaterialMovementTest {
    /** 台账持久层，同时提供原三列和附带来源候选的流水。 */
    private final SupplyDao dao = mock(SupplyDao.class);
    /** 当前只读服务。 */
    private SupplyService service;
    /** 由业务物料档案裁剪得到的已授权主键。 */
    private final Map<String, Object> visible = Map.of("materialId", "31");
    /** 过账和冲销使用同一时间验证不会合并。 */
    private static final String TIME = "2026-12-31 08:10:00";
    /** 本次仓库范围与原单范围独立解析。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 按测试用例单独撤回原单字段授权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 本次台账已定位的原物料批次。 */
    private final SupplyRecord lot = new SupplyRecord();

    /** 释放请求级授权和开放账号。 */
    @AfterEach
    void clearSession() {
        RequestUtil.remove();
    }

    /** 执行流程：初始化字段映射 -> 准备独立的管理员请求 -> 设置可见的物料批次。 */
    @BeforeEach
    void initialize() {
        // 所有查询均由模拟 DAO 接收，单独运行也能构造真实的 MyBatis 查询条件。
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "material-movement");
        TableInfoHelper.initTableInfo(mapper, SupplyRecord.class);
        // 默认登录管理端，授权撤回和代办在各用例单独构造。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 批次、物料、原仓使用不同的主键，以便辨认错用维度的情况。
        lot.id = lot.lotId = 21L;
        lot.kind = "Inbound";
        lot.materialId = 31L;
        lot.warehouseId = 41L;
        service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                null, null, null, null, null, null, null, null, null);
    }

    /** 同一秒的反向记录不能合并，同号原行不能串用单据或展示内部主键。 */
    @Test
    @SuppressWarnings("unchecked")
    void preservesOrderAndSeparatesSupplyStockAndCooperationIds() {
        // 三类业务刻意共享同一原行键，分开注入两类实际原单授权结果。
        var stock = mock(StockService.class);
        ObjectProvider<StockService> stockProvider = mock(ObjectProvider.class);
        when(stockProvider.getObject()).thenReturn(stock);
        ReflectionTestUtils.setField(service, "inspectionStock", stockProvider);
        var cooperation = mock(CooperationService.class);
        ObjectProvider<CooperationService> cooperationProvider = mock(ObjectProvider.class);
        when(cooperationProvider.getObject()).thenReturn(cooperation);
        ReflectionTestUtils.setField(service, "movementCooperation", cooperationProvider);
        when(stock.materialMovementNumbers(StockKind.transfer, lot, List.of(17L)))
                .thenReturn(Map.of(17L, "库存调拨单 · 00008"));
        when(cooperation.materialMovementNumbers(CooperationKind.refund, lot, List.of(17L)))
                .thenReturn(Map.of(17L, "外协退料单 · 00009"));
        // 未命中、未知类型和空键仍应保留原来三列。
        var issue = new SupplyRecord();
        issue.id = 17L;
        issue.number = "00007";
        when(dao.selectList(any())).thenReturn(List.of(issue));
        when(dao.materialMovements(21L, 31L)).thenReturn(List.of(
                new MaterialMovementBO(17L, "Issue", "reverse", "2.300000", TIME),
                new MaterialMovementBO(17L, "Issue", "post", "-2.300000", TIME),
                new MaterialMovementBO(17L, "transfer", "stock-out", "-1", TIME),
                new MaterialMovementBO(17L, "refund", "coop-post", "1", TIME),
                new MaterialMovementBO(17L, null, "post", "0.001", TIME),
                new MaterialMovementBO(17L, "unknown", "post", "0.002", TIME),
                new MaterialMovementBO(null, "Issue", "post", "0.003", TIME)));
        var result = service.materialMovements(lot, visible);
        assertEquals(7, result.size());
        assertEquals(Map.of("time", TIME, "delta", "2.300000", "action", "reverse",
                "movementSource", "生产领料 · 00007"), result.get(0));
        assertEquals(Map.of("time", TIME, "delta", "-2.300000", "action", "post",
                "movementSource", "生产领料 · 00007"), result.get(1));
        assertEquals("库存调拨单 · 00008", result.get(2).get("movementSource"));
        assertEquals("外协退料单 · 00009", result.get(3).get("movementSource"));
        for (int index = 4; index < 7; index++) {
            assertEquals(Map.of("time", TIME, "delta", "0.00" + (index - 3), "action", "post"), result.get(index));
        }
        verify(dao).selectList(any());
        verify(resolver).resolve(SupplyKind.Issue.scope);
    }

    /** 开放应用、带应用账号的代办、物料越权、错仓或缺列时不读取内部来源。 */
    @Test
    void openAndIncompleteProjectionsKeepOriginalContract() {
        // 旧投影必须按原内容返回，不能因无原单权限丢失实存变化。
        List<Map<String, Object>> legacy = List.of(Map.of("action", "post", "delta", "2.100", "time", TIME));
        when(dao.history(21L, true)).thenReturn(legacy);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertEquals(legacy, service.materialMovements(lot, visible));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setOpenAccount(25L);
        assertEquals(legacy, service.materialMovements(lot, visible));
        RequestUtil.setOpenAccount(null);
        assertEquals(legacy, service.materialMovements(lot, Map.of("materialId", "32")));
        lot.warehouseId = null;
        assertEquals(legacy, service.materialMovements(lot, visible));
        lot.warehouseId = 41L;
        when(fields.canView(SupplyKind.Inbound.resource, "quantity")).thenReturn(false);
        assertEquals(legacy, service.materialMovements(lot, visible));
        verify(dao, never()).materialMovements(anyLong(), anyLong());
        verify(dao, never()).selectList(any());
    }

    /** 台账及仓库有权不能代替原单查询、单号查看权，内部批次也不属于采购入库。 */
    @Test
    void removesNumbersWhenOriginFieldsOrScopeAreDenied() {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of("supply:inbound:inventory", "basic:warehouse:query", "supply:inbound:query",
                "supply:extra:query", "supply:return:query"));
        RequestUtil.setPermissionSource(() -> grants);
        lot.kind = SupplyRecord.STOCK_LOT;
        lot.sourceId = lot.id;
        when(fields.canView(SupplyKind.Extra.resource, "number")).thenReturn(false);
        when(dao.materialMovements(21L, 31L)).thenReturn(List.of(
                new MaterialMovementBO(21L, "Inbound", "post", "2", TIME),
                new MaterialMovementBO(17L, "Issue", "post", "-1", TIME),
                new MaterialMovementBO(18L, "Extra", "post", "-0.1", TIME),
                new MaterialMovementBO(19L, "Return", "post", "-0.1", TIME)));
        // 仅采购退货允许按原范围核验，原单范围没有交集时不反推任何单号。
        when(dao.selectList(any())).thenReturn(List.of());
        var result = service.materialMovements(lot, visible);
        assertEquals(4, result.size());
        assertTrue(result.stream().allMatch(row -> row.size() == 3 && !row.containsKey("movementSource")));
        verify(dao).selectList(any());
        verify(resolver).resolve(SupplyKind.Return.scope);
    }

    /** 原键去重后超过单批上限时分两次查原单，保留全部事件。 */
    @Test
    void batchesDistinctKeysWithoutTruncatingTheTimeline() {
        var events = LongStream.rangeClosed(1, MaterialMovementBO.LOOKUP_SIZE + 1)
                .mapToObj(id -> new MaterialMovementBO(id, "Refund", "post", "0.001", TIME)).toList();
        when(dao.materialMovements(21L, 31L)).thenReturn(events);
        assertEquals(events.size(), service.materialMovements(lot, visible).size());
        verify(dao, times(2)).selectList(any());
    }
}
