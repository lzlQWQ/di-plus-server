package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationStock;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeAllocationDao;
import com.diluxue.diplus.boot.module.business.notice.domain.dto.NoticeUpdateDTO.Allocation;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeAllocation;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeSource.Demand;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeSource.Source;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 配库预占、释放和整单转领料。仓库可用量由原库存服务提供，与实存独立。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class NoticeStockTest {
    /** 仅模拟已知批次的行锁与原库存记录。 */
    private final SupplyDao lots = mock(SupplyDao.class);
    /** 提供经授权的批次、可用数及生产领料入口。 */
    private final SupplyService supply = mock(SupplyService.class);
    /** 验证外协来源始终通过原领料入口转单。 */
    private final CooperationService cooperation = mock(CooperationService.class);
    /** 配库关系表，不允许预占阶段生成下游领料。 */
    private final NoticeAllocationDao claims = mock(NoticeAllocationDao.class);
    /** 配库关系的稳定主键。 */
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);
    /** 各业务字段可见性独立设置。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 被测配库实现，使用真实数量计算与选批逻辑。 */
    private final com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao orders =
            mock(com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao.class);
    private final NoticeIndependent independent = mock(NoticeIndependent.class);
    private final NoticeStock stock = new NoticeStock(lots, supply, cooperation, claims, ids, fields, orders, independent);

    /** 历史十位精度库存只能向下分配八位，不得因舍入挤占其他通知。 */
    @Test
    void truncateLegacyLotAmount() {
        assertEquals(new BigDecimal("2.00000000"),NoticeStock.usable(new BigDecimal("2.0000000099")));
        assertEquals(new BigDecimal("0.00000000"),NoticeStock.usable(new BigDecimal("0.0000000009")));
    }

    /** 仅采购明细无色号且原色名一致时兼容旧单，不可按同名跨色号领料。 */
    @Test
    void fallbackOnlyOnUncodedPurchases() {
        var coded = new Demand("20/30/40", "PO-1", 2L, "棉布", "150cm", "R01", "米", BigDecimal.TEN,"红");
        assertFalse(stock.compatible(coded,red));
        red.purchaseId=71L;
        var purchase = new com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity();
        purchase.setColor("红");
        when(orders.selectById(71L)).thenReturn(purchase);
        assertTrue(stock.compatible(coded,red));
        purchase.setColorCode("R02");
        assertFalse(stock.compatible(coded,red));
    }
    /** 模拟当前一张通知，来源需求为三米面料。 */
    private final NoticeDocument doc = new NoticeDocument();
    /** 第一行的用料额度。 */
    private final NoticeLine first = line(1L, "3");
    /** 同物料红色批次，仓库和单位固定。 */
    private final SupplyRecord red = lot(11L, "红");
    /** 默认仅允许选择红色。 */
    private final Demand need = demand("红");
    /** 转单前已配库的关联，不含任何下游单据标识。 */
    private final NoticeAllocation claim = new NoticeAllocation();

    /** 建立通知、批次与权限 -> 允许在本仓领取三米 -> 具体用例另行改变限制条件。 */
    @BeforeEach
    void prepare() {
        doc.id = 10L;
        doc.sourceId = 20L;
        doc.warehouseId = red.warehouseId;
        // 固定业务日期，使下游命令可重复核对。
        doc.date = LocalDate.of(2026, 12, 28);
        doc.sourceType = NoticeKind.Source.plan.name();
        doc.lines = List.of(first);
        // 已配库档案按单头、行和真实批次跟踪。
        claim.id = 100L;
        claim.documentId = doc.id;
        claim.lineId = first.id;
        claim.lotId = red.id;
        claim.quantity = first.quantity;
        // 授予字段和仓库操作，其他仓库、物料、类型默认不可用。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(supply.canReadLots()).thenReturn(true);
        when(supply.canUseLot(red, MaterialArchive.FABRIC, true)).thenReturn(true);
        when(supply.availableForStock(red, null)).thenReturn(first.quantity);
        // 批次锁与数据库读取只接受通知单上的批次。
        when(lots.lock(red.id)).thenReturn(red.id);
        when(lots.selectById(red.id)).thenReturn(red);
        when(claims.selectList(any())).thenReturn(List.of(claim));
    }

    /** 用指定行号和十进制数量建立通知明细 -> 补齐生产需求的两个行键。 */
    private static NoticeLine line(long id, String quantity) {
        // 同一订单下用料和尺码行分开定位。
        var row = new NoticeLine();
        row.id = id;
        row.documentId = 10L;
        row.bomId = 30L;
        row.styleLineId = 40L;
        row.materialId = 2L;
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    /** 构造同一物料的不同批次 -> 仅改变批次与颜色。 */
    private static SupplyRecord lot(long id, String color) {
        // 通知按仓库与颜色从同物料的多个批次中选择。
        var result = new SupplyRecord();
        result.id = id;
        result.materialId = 2L;
        result.warehouseId = 3L;
        result.spec = "150cm";
        result.color = color;
        result.unit = "米";
        result.batch = "批次" + id;
        return result;
    }

    /** 输入颜色约束 -> 固定规格、单位和可领额度。 */
    private static Demand demand(String color) {
        // 空颜色可匹配任意批次，非空必须相等。
        return new Demand("20/30/40", "PO-1", 2L, "棉布", "150cm", color, "米", BigDecimal.TEN);
    }

    /** 按通知来源重建行键 -> 复用经过授权的计划行。 */
    private Source source() {
        // 生产用三元键，外协使用加工来源行。
        return new Source("来源单", null, Map.of(NoticeService.demandKey(doc, first), need));
    }

    /** 同一通知分两行 -> 先配限定颜色再拆分不限颜色行 -> 核对逐批余数。 */
    @Test
    void constrainedDemandGetsPriorityAndRemainderSplitsAcrossLots() {
        // 蓝色批次只允许不限颜色行使用。
        var blue = lot(12L, "蓝");
        // 将不限定颜色行放在首行，验证系统优先照顾匹配范围小的需求。
        var lines = List.of(line(2L, "5.25"), first);
        var needs = Map.of(1L, need, 2L, demand(null));
        var pool = Map.of(red.id, red, blue.id, blue);
        // 红色可用四米，蓝色可用五米；红色限定行领取三米后剩一米。
        var free = new HashMap<>(Map.of(red.id, new BigDecimal("4"), blue.id, new BigDecimal("5")));
        // 不限行继而取蓝色五米、红色零点二五米。
        var selected = NoticeStock.distribute(lines, needs, pool, free);
        assertEquals(List.of(new Allocation(1L, red.id, new BigDecimal("3")),
                new Allocation(2L, blue.id, new BigDecimal("5")),
                new Allocation(2L, red.id, new BigDecimal("0.25"))), selected);
        assertEquals(new BigDecimal("0.75"), free.get(red.id));
        assertEquals(0, free.get(blue.id).signum());
    }

    /** 两批可用量相同 -> 按主键稳定分配 -> 最小精度不舍入。 */
    @Test
    void tieBreakUsesSmallestLotAndRetainsEightDecimals() {
        // 第二批在输入映射中不保证处于尾部。
        var another = lot(12L, "红");
        // 八位小数的需求仅命中排序第一批。
        var tiny = line(1L, "0.00000011");
        var free = new HashMap<>(Map.of(11L, BigDecimal.ONE, 12L, BigDecimal.ONE));
        // 等额候选按小主键优先，严禁将小数转为零。
        assertEquals(List.of(new Allocation(1L, red.id, tiny.quantity)),
                NoticeStock.distribute(List.of(tiny), Map.of(1L, need), Map.of(12L, another, 11L, red), free));
    }

    /** 红色与蓝色分别有两个规格 -> 中间行只认规格 -> 经两次换批补足最后一行。 */
    @Test
    void exchangeAcrossTwoRowsHonorsDimensionsTotalsAndPrecision() {
        // 按红色、150cm、蓝色顺序直配时，前两行会先用完两批 150cm，最后一行短 1 米。
        var redWide = lot(12L, "红");
        redWide.spec = "180cm";
        var blue = lot(13L, "蓝");
        var blueNarrow = lot(14L, "蓝");
        blueNarrow.spec = "120cm";
        var pool = Map.of(red.id, red, redWide.id, redWide, blue.id, blue, blueNarrow.id, blueNarrow);
        var lines = List.of(first, line(2, "3"), line(3, "2"));
        var needs = Map.of(1L, new Demand("1", "红", 2L, "棉布", null, "红", "米", BigDecimal.TEN),
                2L, demand(null), 3L, new Demand("3", "蓝", 2L, "棉布", null, "蓝", "米", BigDecimal.TEN));
        var free = Map.of(red.id, first.quantity, redWide.id, new BigDecimal("1.0000000099"),
                blue.id, first.quantity, blueNarrow.id, BigDecimal.ONE);
        var remaining = new HashMap<>(free);
        // 重排后逐行足量、每批不超领，绝不能把不足八位的小数向上取整。
        var selected = NoticeStock.distribute(lines, needs, pool, remaining);
        NoticeStock.verify(lines, needs, selected, pool, free);
        assertEquals(6, selected.size());
        assertEquals(new BigDecimal("0.0000000099"), remaining.get(redWide.id));
        assertEquals(0, remaining.get(blue.id).signum());
        // 少一个最小可配单位时，找不到其他组合，仍须整单失败。
        var shortfall = new HashMap<>(free);
        shortfall.put(redWide.id, new BigDecimal("0.9999999999"));
        assertThrows(BusinessException.class, () -> NoticeStock.distribute(lines, needs, pool, shortfall));
    }

    /** 改变单个匹配维度 -> 只拒绝存在约束且不相等的批次。 */
    @Test
    void matchesEverySpecifiedDimension() {
        // 颜色、单位、规格、物料不一致都不得自动预占。
        assertTrue(NoticeStock.matches(need, red));
        assertFalse(NoticeStock.matches(demand("蓝"), red));
        red.unit = "码";
        assertFalse(NoticeStock.matches(need, red));
        red.unit = "米";
        red.spec = "200cm";
        assertFalse(NoticeStock.matches(need, red));
        red.spec = "150cm";
        red.materialId = 9L;
        assertFalse(NoticeStock.matches(need, red));
    }

    /** 两行共用批次 -> 两行分别合法但累计超额 -> 自动及手工均拒绝。 */
    @Test
    void sameLotCannotBeOverallocatedAcrossRows() {
        // 实际可用三米，单据合计四米。
        var lines = List.of(first, line(2L, "1"));
        var needs = Map.of(1L, need, 2L, need);
        var pool = Map.of(red.id, red);
        var free = Map.of(red.id, first.quantity);
        var selected = List.of(new Allocation(1L, red.id, first.quantity), new Allocation(2L, red.id, BigDecimal.ONE));
        // 验证两种配库使用同一上限。
        assertThrows(BusinessException.class, () -> NoticeStock.distribute(lines, needs, pool, new HashMap<>(free)));
        assertThrows(BusinessException.class, () -> NoticeStock.verify(lines, needs, selected, pool, free));
    }

    /** 在合法组合上变更行、批次或数量 -> 任一条件不符均拒绝。 */
    @Test
    void manualSelectionRejectsInvalidKeysDuplicatePairsAndWrongTotals() {
        // 同批分两次重复配给同一行，合计正确也不允许。
        var one = new Allocation(1L, red.id, BigDecimal.ONE);
        var two = new Allocation(1L, red.id, BigDecimal.valueOf(2));
        // 覆盖数量不足、超领、负数、不属于通知的行及伪造批次。
        var invalid = List.of(List.of(one, two), List.of(one),
                List.of(new Allocation(1L, red.id, BigDecimal.TEN)),
                List.of(new Allocation(1L, red.id, BigDecimal.ONE.negate())),
                List.of(new Allocation(2L, red.id, first.quantity)),
                List.of(new Allocation(1L, 99L, first.quantity)));
        // 实存充足不能绕开通知行限制。
        for (var inputs : invalid) {
            assertThrows(BusinessException.class, () -> NoticeStock.verify(doc.lines, Map.of(1L, need), inputs,
                    Map.of(red.id, red), Map.of(red.id, BigDecimal.TEN)));
        }
    }

    /** 手动配满 -> 仅插入未转出的配库记录 -> 不调用领料及过账。 */
    @Test
    void allocateOnlyReservesAndDoesNotIssue() {
        // 本次生成的分配记录需由同一主键贯穿转单过程。
        when(ids.nextLongId()).thenReturn(claim.id);
        when(claims.insert(any(NoticeAllocation.class))).thenReturn(1);
        // 锁定原入库批次再分配。
        stock.allocate(NoticeKind.fabric, doc, source(), List.of(new Allocation(1L, red.id, first.quantity)));
        // 仅一条未转出关系，必须挂靠当前单据和行。
        var saved = ArgumentCaptor.forClass(NoticeAllocation.class);
        verify(claims).insert(saved.capture());
        assertEquals(doc.id, saved.getValue().documentId);
        assertEquals(first.id, saved.getValue().lineId);
        assertEquals(red.id, saved.getValue().lotId);
        assertNull(saved.getValue().targetId);
        verify(supply, never()).execute(any(), any(), any());
        verifyNoInteractions(cooperation);
    }

    /** 跨仓批次、不同类别、来源字段撤权 -> 任一场景禁止落库。 */
    @Test
    void lotAccessIsEnforcedBeforeReservation() {
        // 面料的候选不能被辅料通知使用。
        var request = List.of(new Allocation(1L, red.id, first.quantity));
        assertThrows(BusinessException.class, () -> stock.allocate(NoticeKind.accessory, doc, source(), request));
        // 即使有别仓操作权，也必须属于原发料仓。
        doc.warehouseId = 999L;
        assertThrows(BusinessException.class, () -> stock.allocate(NoticeKind.fabric, doc, source(), request));
        // 原仓可见，入库数量字段撤权后不能借候选查看或新配库。
        doc.warehouseId = red.warehouseId;
        when(fields.canView(SupplyKind.Inbound.resource, "available")).thenReturn(false);
        assertThrows(BusinessException.class, () -> stock.options(NoticeKind.fabric, doc, need, ""));
        when(fields.canView(SupplyKind.Inbound.resource, "available")).thenReturn(true);
        when(fields.canView(SupplyKind.Inbound.resource, "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> stock.options(NoticeKind.fabric, doc, need, ""));
        assertThrows(BusinessException.class, () -> stock.allocate(NoticeKind.fabric, doc, source(), request));
        verify(claims, never()).insert(any(NoticeAllocation.class));
    }

    /** 应用仅获通知转单权 -> 逐一核对生产、外协及加工目标路由 -> 拒绝时不写入任何目标与追溯。 */
    @Test
    void openApplicationMustHaveTheActualIssueRoute() {
        // 记录网关收到的真实路由，拒绝全部目标写入。
        var routes = new java.util.ArrayList<String>();
        RequestUtil.setOpenAccount(100L);
        RequestUtil.setOpenRouteVerifier(route -> {
            routes.add(route);
            NoticeService.require(false);
        });
        try {
            // 同一应用切换来源与面辅料入口时，逐次验证目标，不复用前一个路由。
            assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source()));
            first.sourceLineId = 21L;
            doc.sourceType = NoticeKind.Source.process.name();
            assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source()));
            assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.accessory, doc, source()));
            doc.sourceType = NoticeKind.Source.material.name();
            assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source()));
            assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.accessory, doc, source()));
            assertEquals(List.of("POST /openapi/supply/Issue", "POST /openapi/cooperation/fabricpick",
                    "POST /openapi/cooperation/accessorypick", "POST /openapi/cooperation/fabricissue",
                    "POST /openapi/cooperation/accessoryissue"), routes);
            verify(supply, never()).execute(any(), any(), any());
            verifyNoInteractions(claims, cooperation);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 撤销扫码查看权限或改批后拒绝转出 -> 恢复原批号后才允许移交预占。 */
    @Test
    void scannedLotRequiresCurrentCodeAndReadAccess() {
        // 现场批号保留前导零和大小写，不能使用相似批号或只按主键取用。
        claim.scanCode = "000a";
        red.batch = "000A";
        assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source()));
        // 已匹配但扫码字段撤权，不能通过复核动作使用历史扫码值。
        red.batch = claim.scanCode;
        when(fields.canView(NoticeKind.fabric.resource, "scanCode")).thenReturn(false);
        assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source()));
        verify(supply, never()).execute(any(), any(), any());
        verify(claims, never()).updateById(claim);
        // 恢复查看权后由原领料动作接管预占，批号本身不写入目标单。
        when(fields.canView(NoticeKind.fabric.resource, "scanCode")).thenReturn(true);
        when(supply.execute(eq(SupplyKind.Issue), eq("add"), any())).thenReturn("101");
        when(claims.updateById(claim)).thenReturn(1);
        stock.transfer(NoticeKind.fabric, doc, source());
        assertEquals(101L, claim.targetId);
    }

    /** 独立通知在全部锁内校验后只建立其他出库追溯，禁止退回生产和外协逻辑。 */
    @Test
    void independentTransferChecksTheOriginalLotAndUsesOnlyOtherOutbound() {
        doc.sourceType = "stock";
        doc.sourceId = doc.warehouseId;
        red.version = 0;
        var key = "stock/" + red.id + "/0";
        NoticeService.bind(doc, first, key);
        var demand = new Demand(key, red.batch, first.materialId, "棉布", red.spec, red.color, red.unit,
                first.quantity, null, red.batch);
        var source = new Source("本仓", null, Map.of(key, demand));
        when(independent.eligible(eq(NoticeKind.fabric), same(doc), any())).thenReturn((d, l) -> false);
        assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source));
        verify(independent, never()).transfer(any(), any());
        when(independent.eligible(eq(NoticeKind.fabric), same(doc), any())).thenReturn(NoticeIndependent::matches);
        when(independent.transfer(doc, claim)).thenReturn(610L);
        when(claims.updateById(claim)).thenReturn(1);
        stock.transfer(NoticeKind.fabric, doc, source);
        assertEquals("otherout", claim.targetKind);
        assertEquals(610L, claim.targetId);
        when(independent.target(610L)).thenReturn(Map.of("number", "OUT1", "status", "POSTED"));
        assertEquals("OUT1", stock.target(claim));
        assertTrue(stock.posted(claim));
        assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source));
        verify(independent, times(1)).transfer(any(), any());
        verify(supply, never()).execute(any(), any(), any());
        verifyNoInteractions(cooperation);
    }

    /** 转单前可用数变少 -> 禁止生成下游 -> 恢复额度后只生成一次生产领料。 */
    @Test
    void transferRechecksCapacityAndBindsProductionIssueExactlyOnce() {
        doc.mpsId = 9007199254740993L;
        // 首次锁后不足三米，重试时恢复。
        when(supply.availableForStock(red, null)).thenReturn(BigDecimal.ONE, first.quantity);
        assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source()));
        verify(supply, never()).execute(any(), any(), any());
        // 转单成功后关联目标主键，禁止相同关系二次转出或释放。
        when(supply.execute(eq(SupplyKind.Issue), eq("add"), any())).thenReturn("101");
        when(claims.updateById(claim)).thenReturn(1);
        stock.transfer(NoticeKind.fabric, doc, source());
        assertThrows(BusinessException.class, () -> stock.transfer(NoticeKind.fabric, doc, source()));
        assertThrows(BusinessException.class, () -> stock.release(doc.id));
        // 转交原生产领料入口，确认传入生产需求复合键和批次。
        var command = ArgumentCaptor.forClass(SupplyService.Command.class);
        verify(supply).execute(eq(SupplyKind.Issue), eq("add"), command.capture());
        assertEquals("20/30/40", command.getValue().values().get("demand"));
        assertEquals("9007199254740993", command.getValue().values().get("mpsId"));
        assertEquals("11", command.getValue().values().get("sourceId"));
        assertEquals("Issue", claim.targetKind);
        assertEquals(101L, claim.targetId);
        verifyNoInteractions(cooperation);
    }

    /** 原外协加工单 -> 承接已配库批次 -> 生成外协领面料单且不走生产领料。 */
    @Test
    void processTransferKeepsOriginalMaterialLine() {
        // 外协原料行以单独主键定位，禁止混入订单 BOM 键。
        doc.sourceType = NoticeKind.Source.process.name();
        first.bomId = null;
        first.styleLineId = null;
        first.sourceLineId = 55L;
        // 原服务生成唯一领料单主键。
        when(cooperation.save(eq(CooperationKind.fabricpick), any(), eq(true))).thenReturn("102");
        when(claims.updateById(claim)).thenReturn(1);
        stock.transfer(NoticeKind.fabric, doc, source());
        // 下游草稿只从已锁定的行、批次和仓库提取数据。
        var command = ArgumentCaptor.forClass(CooperationUpdateDTO.class);
        verify(cooperation).save(eq(CooperationKind.fabricpick), command.capture(), eq(true));
        assertEquals("20", command.getValue().getValues().get("sourceId"));
        assertEquals("3", command.getValue().getValues().get("warehouseId"));
        assertEquals("55", command.getValue().getLines().getFirst().getValues().get("sourceLineId"));
        assertEquals("11", command.getValue().getLines().getFirst().getValues().get("stockId"));
        assertEquals("fabricpick", claim.targetKind);
        assertEquals(102L, claim.targetId);
        verify(supply, never()).execute(any(), any(), any());
    }

    /** 原料采购单位与批次一致 -> 转物料加工领辅料 -> 保留原加工用料行。 */
    @Test
    void accessoryMaterialProcessingUsesItsOwnIssueKind() {
        // 同一批次在本用例只作为有权的辅料候选。
        doc.sourceType = NoticeKind.Source.material.name();
        first.sourceLineId = 77L;
        first.bomId = null;
        first.styleLineId = null;
        when(supply.canUseLot(red, MaterialArchive.ACCESSORY, true)).thenReturn(true);
        when(lots.cooperationUnit(red.materialId)).thenReturn(red.unit);
        // 转出前必须按原单的辅料类型选择下游。
        when(cooperation.save(eq(CooperationKind.accessoryissue), any(), eq(true))).thenReturn("103");
        when(claims.updateById(claim)).thenReturn(1);
        stock.transfer(NoticeKind.accessory, doc, source());
        // 检验目标类型与唯一归属。
        assertEquals("accessoryissue", claim.targetKind);
        assertEquals(103L, claim.targetId);
        verify(cooperation).save(eq(CooperationKind.accessoryissue), any(), eq(true));
        verify(supply, never()).execute(any(), any(), any());
    }

    /** 完整释放与受并发影响的释放 -> 校验受影响行数并禁止误生成领料。 */
    @Test
    void releaseRequiresEveryUntransferredClaimToBeDeleted() {
        // 第一次完整释放，第二次模拟等待批次锁期间状态已变。
        when(claims.delete(any())).thenReturn(1, 0);
        stock.release(doc.id);
        assertThrows(BusinessException.class, () -> stock.release(doc.id));
        // 两次都要检查被释放的库存批次，不调用实际扣减。
        verify(lots, times(2)).lock(red.id);
        verifyNoInteractions(cooperation, supply);
    }

    /** 同物料两条加工需求 -> 专供批次仅给原用料行 -> 面料、辅料与外协分别调用目标策略。 */
    @Test
    void allocationRequiresMatchingProcessingSource() {
        // 原单号与用料键由来源服务校验，需求键必须与库批所属的加工行一致。
        var processing = mock(CooperationStock.class);
        ReflectionTestUtils.setField(stock, "processing", processing);
        doc.sourceType = NoticeKind.Source.material.name();
        var owned = new Demand("25", "原料", red.materialId, "棉布", red.spec, red.color, red.unit, BigDecimal.TEN);
        var other = new Demand("26", "原料", red.materialId, "棉布", red.spec, red.color, red.unit, BigDecimal.TEN);
        var pool = List.of(red);
        // 选项、手工和自动配库均使用该匹配条件。
        when(processing.eligible(CooperationKind.fabricissue, pool, doc.sourceId, false)).thenReturn((raw, lot) -> raw == 25L);
        var match = stock.eligible(NoticeKind.fabric, doc, pool);
        assertTrue(match.test(owned, red));
        assertFalse(match.test(other, red));
        // 跨仓计划采用辅料的领用策略，不能把外协加工来源号当作物料加工单。
        when(processing.eligible(CooperationKind.accessoryissue, pool, doc.sourceId, false)).thenReturn((raw, lot) -> false);
        assertFalse(stock.eligible(NoticeKind.accessory, doc, pool).test(owned, red));
        doc.sourceType = NoticeKind.Source.process.name();
        when(processing.eligible(CooperationKind.fabricpick, pool, null, false)).thenReturn((raw, lot) -> false);
        assertFalse(stock.eligible(NoticeKind.fabric, doc, pool).test(owned, red));
    }

    /** 物料相同而颜色或可用量不符 -> 隐藏不可选批次 -> 仅返回可见且满足维度的可用量。 */
    @Test
    void optionsFilterDimensionsAndZeroAvailableLots() {
        // 三个批次依次为颜色不符、可用数为零和满足需求。
        var blue = lot(12L, "蓝");
        var empty = lot(13L, "红");
        // 选择器只查当前仓与当前物料，归零的批次不再可选。
        when(supply.cooperationLots(eq(MaterialArchive.FABRIC), eq(doc.warehouseId), eq(red.materialId), isNull(), any()))
                .thenAnswer(call -> {
                    Function<List<SupplyRecord>, Stream<Map<String, Object>>> options = call.getArgument(4);
                    return options.apply(List.of(blue, empty, red)).toList();
                });
        when(supply.availableForStock(empty, null)).thenReturn(BigDecimal.ZERO);
        // 传输字符串主键和精确数量，不将整条库存记录暴露给选择器。
        var options = stock.options(NoticeKind.fabric, doc, need, null);
        assertEquals(1, options.size());
        assertEquals("11", options.getFirst().get("value"));
        assertEquals("3", options.getFirst().get("remaining"));
        verify(supply, never()).availableForStock(blue, null);
    }
}
