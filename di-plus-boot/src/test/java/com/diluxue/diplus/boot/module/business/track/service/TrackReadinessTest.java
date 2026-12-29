package com.diluxue.diplus.boot.module.business.track.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.business.track.domain.vo.OrderTrackVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 只检查已落实用料。覆盖预留转领、退款回仓、范围裁剪和同色同码两行不串用料。
 * @author DiPlus
 * @since 2026/12/28
 */
class TrackReadinessTest {
    @Test
    void completeSetsUseWholeUnitsWithoutRoundingUp() {
        assertEquals(3, TrackReadiness.availableSets(new BigDecimal("0.79999999"), new BigDecimal("0.2")).intValueExact());
        assertEquals(0, TrackReadiness.availableSets(BigDecimal.TEN, BigDecimal.ZERO).intValueExact());
        assertEquals(0, TrackReadiness.availableSets(new BigDecimal("-1"), BigDecimal.ONE).intValueExact());
    }

    /** 生产单范围和用料依赖由原计划核验。 */
    private final MaterialPlanService plans = mock(MaterialPlanService.class);
    /** 将实际数量与完整性检查键分成两次读取。 */
    private final SupplyDao supply = mock(SupplyDao.class);
    /** 库存入口权。 */
    private final SupplyService inventory = mock(SupplyService.class);
    /** 只读字段。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 仓库范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 保留查询条件，按模拟结果验证越界处理。 */
    private final TrackReadiness readiness = new TrackReadiness(plans, supply, inventory, mock(MpsService.class),
            mock(TradeOrderDao.class), mock(OrderLineDao.class), fields,
            mock(DataScopeOperations.class, call -> call.getArgument(0)), resolver);

    /** 不连接数据库 -> 仅在构造 Lambda 投影时需要表元数据。 */
    @BeforeAll
    static void registerTable() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "readiness"), SupplyRecord.class);
    }

    /** 授予操作权 -> 用模拟的来源字段和仓库范围分别测试收敛。 */
    @BeforeEach
    void access() {
        // 操作权由请求身份决定。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        // 仅显式替换的检查项不可见。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(inventory.canReadLots()).thenReturn(true);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
    }

    /** 测试结束 -> 清除模拟授权。 */
    @AfterEach
    void clear() {
        RequestUtil.setRequestUser(null);
    }

    /** 构造一条领退或抵扣数据 -> 限定为同一订单同一用料。 */
    private static SupplyRecord record(long id, String kind, String status, String qty, Long hold) {
        // 同一订单、BOM、物料、仓库和内部库存批次。
        var row = new SupplyRecord();
        row.id = id;
        row.kind = kind;
        row.status = status;
        row.quantity = new BigDecimal(qty);
        row.reservationId = hold;
        row.warehouseId = 77L;
        row.materialId = 44L;
        row.sourceId = row.lotId = 99L;
        row.orderId = 1L;
        row.styleLineId = 11L;
        row.bomId = 3L;
        return row;
    }

    /** 抵扣 30 -> 转领 20、退料 3 -> 实际 17 加剩余 10，忽略在途和冲销。 */
    @Test
    void avoidsDoubleCountingIssuedReservationAndReturns() {
        assertEquals(new BigDecimal("27"), TrackReadiness.supplied(List.of(
                record(1, "Hold", "APPROVED", "30", null),
                record(2, "Issue", "POSTED", "20", 1L),
                record(3, "Refund", "POSTED", "3", null),
                record(4, "Transit", "APPROVED", "5", null),
                record(5, "Issue", "REVERSED", "8", 1L),
                record(6, "Refund", "DRAFT", "1", null),
                record(7, "Extra", "POSTED", "1", null))));
    }

    /** 同一预留分批转领料 -> 草稿仅占原额度，不能提前计入净领用。 */
    @Test
    void onlyUnclaimedApprovedHoldsCount() {
        assertEquals(new BigDecimal("7.00000001"), TrackReadiness.supplied(List.of(
                record(1, "Hold", "APPROVED", "10.00000001", null),
                record(2, "Issue", "POSTED", "4", 1L),
                record(3, "Issue", "APPROVED", "1", 1L),
                record(4, "Issue", "DRAFT", "2", 1L),
                record(5, "Hold", "DRAFT", "100", null))));
    }

    /** 生产订单关联两行 -> 使用同一 BOM 但不同订单行主键。 */
    private Map<Long, OrderTrackVO> demands() {
        // 制造相同物料、相同 BOM、不同生产行的计划。
        var head = new MaterialPlanVO();
        head.setId(1L);
        head.setLines(List.of("11", "12").stream().map(id -> {
            // 每行单独核对实际用量，不能依款号或色码拼接。
            var line = new MaterialPlanLineVO();
            line.setSourceBomId(3L);
            line.setSourceLineIds(List.of(id));
            line.setItemId(44L);
            line.setPlannedQty(BigDecimal.TEN);
            line.setItemName("测试面料");
            return line;
        }).toList());
        when(plans.completeDemand(Set.of(1L))).thenReturn(Map.of(1L, head));
        // 仅传入受权的生产订单行标识。
        var rows = Map.of(11L, new OrderTrackVO(), 12L, new OrderTrackVO());
        rows.forEach((id, row) -> {
            row.setId(id);
            row.setOrderId(1L);
        });
        return rows;
    }

    /** 已授权第一行领料 10 -> 仅该行已齐，另一行仍缺 10 -> 原计划隐藏的名称不输出。 */
    @Test
    void sameBomButSeparateOrderLines() {
        // 模拟完整性检查、可见领料、无采购批次及内部批次。
        var issue = record(3, "Issue", "POSTED", "10", null);
        var lot = record(99, "StockLot", "POSTED", "30", null);
        when(supply.selectList(any())).thenReturn(List.of(issue)).thenReturn(List.of(issue))
                .thenReturn(List.of()).thenReturn(List.of(lot));
        when(fields.canView("materialPlanLine", "itemName")).thenReturn(false);
        // 分色分码结果只允许对应生产行满足需求。
        var rows = demands();
        readiness.fill(rows);
        assertTrue(rows.get(11L).getMaterials().getFirst().getReady());
        assertNull(rows.get(11L).getMaterials().getFirst().getItemName());
        assertEquals("10", rows.get(12L).getMaterials().getFirst().getShortageQty());
        assertEquals("3:12", rows.get(12L).getMaterials().getFirst().getId());
    }

    /** 部门外的退料不可见 -> 不能取局部数量误报齐料。 */
    @Test
    void hiddenRefundInvalidatesAllRows() {
        // 退料有完整性标识但不在可见范围。
        var refund = record(9, "Refund", "POSTED", "3", null);
        when(supply.selectList(any())).thenReturn(List.of(refund)).thenReturn(List.of());
        var rows = demands();
        readiness.fill(rows);
        rows.values().forEach(row -> assertNull(row.getMaterials()));
    }

    /** 没有仓库查询范围 -> 领料不能构成有效的齐料依据。 */
    @Test
    void noWarehouseAccessLeavesReadinessUnknown() {
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
        when(supply.selectList(any())).thenReturn(List.of(record(3, "Issue", "POSTED", "10", null)));
        var rows = demands();
        readiness.fill(rows);
        rows.values().forEach(row -> assertNull(row.getMaterials()));
    }

    /** 无仓库且无发生量 -> 所有配码行保持未知 -> 不能用齐料状态探测仓库是否有领退料。 */
    @Test
    void noWarehousesCannotRevealAbsenceOfMovements() {
        // 有操作和字段权限，但没有任何仓库范围。
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
        // 原计划有两条需求，供应记录为空。
        var rows = demands();
        // 缺少仓库权限时，在查询计划和实际发生量之前结束。
        readiness.fill(rows);
        // 与存在受限领料时保持一致，禁止输出零或未齐料。
        rows.values().forEach(row -> assertNull(row.getMaterials()));
        // 连完整性检测也不能执行。
        verifyNoInteractions(plans, supply);
    }

    /** 获准查看指定仓库 -> 全部仓库均无发生量 -> 已满足为零且缺料为完整需求量。 */
    @Test
    void authorizedWarehouseKeepsZeroWhenNoMovementsExist() {
        // 指定一个真实仓库范围，供应记录为空。
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(77L)));
        // 两条需求均为 10。
        var rows = demands();
        // 依据完整可核验的空发生量计算。
        readiness.fill(rows);
        // 有权查看的零值应参与未齐料筛选。
        rows.values().forEach(row -> {
            // 分别核对每条配码行的需求及状态。
            var material = row.getMaterials().getFirst();
            assertEquals("0", material.getSuppliedQty());
            assertEquals("10", material.getShortageQty());
            assertFalse(material.getReady());
        });
    }

    /** 缺失领退数量字段 -> 不允许读取计划和供应单据。 */
    @Test
    void hiddenQuantityDoesNotLoadData() {
        when(fields.canView("supplyIssue", "quantity")).thenReturn(false);
        readiness.fill(Map.of(11L, new OrderTrackVO()));
        verifyNoInteractions(plans, supply);
    }
}
