package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.stock.service.StockPeriodGuard;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 复核外协的批次授权、共享额度、分批过账及反向流水。
 * @author Codex
 * @since 2026/12/28
 */
class CooperationStockTest {
    /** 同时注册真实库存服务及同名候选 -> 启动 Spring 容器 -> 核实外协批次依赖的是库存映射器。 */
    @Test
    void resolvesLotMapperEvenWhenStockLotsServiceIsPresent() {
        // 保留真实组件默认 bean 名，隔离数据库和库存写入依赖。
        try (var context = new AnnotationConfigApplicationContext()) {
            // 使用与应用一致的 Mapper 名称和类型。
            var beans = context.getBeanFactory();
            beans.registerSingleton("stockLotDao", lineage);
            beans.registerSingleton("cooperationDocumentDao", documents);
            // 补齐两个实际服务的其余构造依赖，测试不启动外部连接。
            beans.registerSingleton("supplyService", supply);
            beans.registerSingleton("supplyDao", dao);
            beans.registerSingleton("fieldAccess", fields);
            beans.registerSingleton("snowflakeIdGenerator", ids);
            beans.registerSingleton("bizNoUtil", numbers);
            beans.registerSingleton("stockPeriodGuard", months);
            // 使用注解处理器实际装配，保证同名服务不会被误当成 DAO 注入。
            context.register(StockLots.class, CooperationStock.class);
            context.refresh();
            assertSame(context.getBean(StockLots.class), context.getBean("stockLots"));
            assertSame(lineage, ReflectionTestUtils.getField(context.getBean(CooperationStock.class), "stockLotDao"));
        }
    }

    /** 两种追溯映射同时装载 -> 批量绑定首尾参数 -> 验证库存换批和二次加工使用同一出库方向。 */
    @Test
    void recursiveLotMappersBindOnlyRequestedLots() throws Exception {
        // 复用实际 MyBatis 资源，核对跨域 SQL 片段与逻辑删除保护。
        var config = new Configuration();
        for (var name : List.of("stock/StockLotDao", "cooperation/CooperationDocumentDao")) {
            // 只解析被测映射，其他业务的跨域引用由应用正常启动时装配。
            var path = "mapper/business/" + name + ".xml";
            try (var stream = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
            }
        }
        // 不同加工行、库存行的参数只能经绑定进入 SQL。
        for (var statement : List.of(StockLotDao.class.getName() + ".processingPurchases",
                CooperationDocumentDao.class.getName() + ".processingAncestors",
                CooperationDocumentDao.class.getName() + ".processingOverlap")) {
            // 采购抵扣额外按同一原料行再筛选一次。
            var bound = config.getMappedStatement(statement, false).getBoundSql(Map.of("ids", List.of(11L, 12L)));
            assertEquals(statement.endsWith("processingOverlap") ? 4 : 2, bound.getParameterMappings().size());
            // 改批、拆卷与装框均只能上溯已过账的真实出库行，不能通过批号猜测。
            var sql = bound.getSql();
            assertTrue(sql.contains("WITH RECURSIVE") && sql.contains("UNION DISTINCT") && sql.contains("p.id=l.lot_id"));
            assertTrue(sql.contains("'transfer','roll','frame'") && sql.contains("d.status='POSTED' AND d.deleted=0"));
            if (statement.endsWith("processingAncestors")) {
                // 草稿及审核未过账领料同样占用，忽略会允许两张待审单互相引用。
                assertTrue(sql.contains("i.source_id=h.source_id") && sql.contains("i.status IN ('DRAFT','APPROVED','POSTED')"));
            }
        }
    }

    /** 领料预览过滤自身 -> 等锁期间新增第二层回流 -> 拒绝过账且不记流水 -> 保留冲销出口。 */
    @Test
    void rejectRecursiveProcessingAfterLockRefresh() {
        // 领料单使用另一加工单生成的批次，后者并发引用当前单的产出。
        lot.kind = SupplyRecord.PROCESSED_LOT;
        doc.sourceId = 61L;
        // 两条路径共享同一份实物库存。
        var other = line(1, 1);
        other.documentId = 62L;
        var self = line(2, 1);
        self.documentId = doc.sourceId;
        // 预览直接回领，以及提交时等锁前后不同的多级上游。
        when(documents.processingAncestors(List.of(lot.id))).thenReturn(List.of(self))
                .thenReturn(List.of(other)).thenReturn(List.of(other, self));
        when(documents.lock(other.documentId)).thenReturn(other.documentId);
        when(supply.cooperationLots(eq(MaterialArchive.FABRIC), eq(doc.warehouseId), eq(lot.materialId), isNull(), any()))
                .thenAnswer(call -> {
                    Function<List<SupplyRecord>, Stream<Map<String, Object>>> options = call.getArgument(4);
                    return options.apply(List.of(lot)).toList();
                });
        assertTrue(service.options(CooperationKind.fabricissue, null, doc.warehouseId, lot.materialId, 4L, doc.sourceId).isEmpty());
        // 即使可用库存足够，闭环仍不得记账。
        assertThrows(BusinessException.class, () -> service.verify(CooperationKind.fabricissue, doc, List.of(line(3, 1)), "post"));
        verify(documents).lock(62L);
        verify(dao, never()).event(anyLong(), any(), any(), any(), any(), any());
        // 历史问题单可由原权限和流水反向退出，不受正向新限制阻断。
        service.verify(CooperationKind.fabricissue, doc, List.of(line(3, 1)), "reverse");
        verify(documents, times(3)).processingAncestors(any());
    }

    /** 调拨批次追到专供采购 -> 原加工用料允许选批 -> 其他行和外协不得误用，原库存镜像不变。 */
    @Test
    void derivedLotsRetainProcessingOwnership() {
        // 调拨后的批次没有复制采购键，实际归属只通过链路取得。
        lot.kind = SupplyRecord.STOCK_LOT;
        var origin = new SupplyRecord();
        origin.id = lot.id;
        origin.purchaseId = 99L;
        var purchase = new OrderLineEntity();
        purchase.setId(99L);
        purchase.setProcessingLineId(25L);
        // 对应加工用料 25 领用，其他行和同物料外协均不能占用。
        when(lineage.processingPurchases(List.of(lot.id))).thenReturn(List.of(origin));
        when(documents.boundPurchases(any())).thenReturn(List.of(purchase));
        var permitted = service.eligible(CooperationKind.fabricissue, List.of(lot), 83L, true);
        assertTrue(permitted.test(25L, lot));
        assertFalse(permitted.test(26L, lot));
        assertFalse(service.eligible(CooperationKind.fabricpick, List.of(lot), null, false).test(25L, lot));
        assertNull(lot.purchaseId);
    }
    /** 采购专用批次只允许原加工行领用 -> 同物料其他加工、成品外协不许代领 -> 普通批继续可用。 */
    @Test
    void respectProcessingPurchaseOwner() {
        // 同物料仅靠批号不能跨用料行领用。
        lot.purchaseId = 91L;
        var bound = Map.of(91L, 25L);
        assertTrue(CooperationStock.belongs(CooperationKind.fabricissue, lot, 25L, bound));
        assertFalse(CooperationStock.belongs(CooperationKind.fabricissue, lot, 26L, bound));
        assertFalse(CooperationStock.belongs(CooperationKind.fabricissue, lot, null, bound));
        assertFalse(CooperationStock.belongs(CooperationKind.fabricpick, lot, 25L, bound));
        // 历史未绑定批次不按物料反推归属。
        assertTrue(CooperationStock.belongs(CooperationKind.fabricpick, lot, null, Map.of()));
    }

    /** 仓储读写及跨业务占用。 */
    private final SupplyDao dao = mock(SupplyDao.class);
    /** 供货预留逻辑。 */
    private final SupplyService supply = mock(SupplyService.class);
    /** 单列查看授权。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 预取批次和事件主键。 */
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);
    /** 统一入库号池。 */
    private final BizNoUtil numbers = mock(BizNoUtil.class);
    /** 外协成品与仓储共用的期间限制。 */
    private final StockPeriodGuard months = mock(StockPeriodGuard.class);
    /** 加工采购与批次上游关系查询。 */
    private final CooperationDocumentDao documents = mock(CooperationDocumentDao.class);
    /** 派生批次追溯映射器。 */
    private final StockLotDao lineage = mock(StockLotDao.class);
    /** 通过生产构造函数注入所有依赖。 */
    private final CooperationStock service = new CooperationStock(documents, lineage, supply, dao, fields, ids, numbers, months);
    /** 同一仓库下的外协单。 */
    private final CooperationDocument doc = new CooperationDocument();
    /** 供领料选择的已入库批次。 */
    private final SupplyRecord lot = new SupplyRecord();

    /** 初始化仓库、批次、单号 -> 默认授权批次可用六米 -> 各分支覆盖独立限制。 */
    @BeforeEach
    void prepare() {
        doc.id = 10L;
        doc.warehouseId = 12L;
        doc.version = 8;
        lot.id = 40L;
        lot.materialId = 2L;
        lot.lotId = lot.id;
        lot.warehouseId = doc.warehouseId;
        lot.kind = SupplyKind.Inbound.name();
        lot.batch = "A-1";
        lot.unit = "米";
        lot.spec = "50cm";
        // 只模拟本仓与本料的通过条件。
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(dao.lock(lot.id)).thenReturn(lot.id);
        when(dao.selectById(lot.id)).thenReturn(lot);
        when(dao.cooperationUnit(lot.materialId)).thenReturn(lot.unit);
        when(supply.canReadLots()).thenReturn(true);
        when(supply.canUseLot(eq(lot),eq(MaterialArchive.FABRIC),anyBoolean())).thenReturn(true);
        when(supply.cooperationAvailable(lot,doc.id)).thenReturn(BigDecimal.valueOf(6));
        // 实际余额与可用额度分开设定，检测误用实存数的路径。
        when(dao.balance(lot.id)).thenReturn(BigDecimal.TEN);
        when(ids.nextLongId()).thenReturn(500L,501L,502L);
        when(dao.event(anyLong(),any(),anyString(),any(),any(),any())).thenReturn(1);
    }

    /** 按明细主键构造同批不同原料行 -> 以给定数量领用。 */
    private CooperationLine line(long id, int quantity) {
        // 单据、批次和物料沿用单测准备阶段的授权数据。
        var row = new CooperationLine();
        row.id = id;
        row.documentId = doc.id;
        row.materialId = lot.materialId;
        row.spec = lot.spec;
        row.stockId = lot.id;
        row.quantity = BigDecimal.valueOf(quantity);
        return row;
    }

    /** 退料回到原批次 -> 冲销计负流水，累计数量不得挤占库存 -> 核销只影响在外。 */
    @Test
    void refundReversalChecksWholeBatchAndConsumptionNeverPostsTwice() {
        when(supply.canUseLot(lot,null,true)).thenReturn(true);
        // 同批次可用 6 米，不能把两条合计 7 米的退料一起冲回。
        assertThrows(BusinessException.class, () -> service.verify(CooperationKind.refund,doc,
                List.of(line(11,3),line(12,4)),"reverse"));
        var rows = List.of(line(11,4));
        service.verify(CooperationKind.consume,doc,rows,"post");
        service.verify(CooperationKind.consume,doc,rows,"reverse");
        service.verify(CooperationKind.refund,doc,rows,"approve");
        verify(dao,never()).event(anyLong(),any(),anyString(),any(),any(),any());
        service.verify(CooperationKind.refund,doc,rows,"post");
        service.verify(CooperationKind.refund,doc,rows,"reverse");
        verify(dao).event(anyLong(),argThat(record -> lot.id.equals(record.lotId)),eq("coop-post"),eq(BigDecimal.valueOf(4)),any(),any());
        verify(dao).event(anyLong(),argThat(record -> lot.id.equals(record.lotId)),eq("coop-reverse"),eq(BigDecimal.valueOf(-4)),any(),any());
    }

    /** 同批整单重算 -> 超额拒绝 -> 额度内存草稿不记实存。 */
    @Test
    void sumBeforeClaims() {
        // 两行各自在六米以内，合并后七米超过本单可用额度。
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.fabricpick,doc,
                List.of(line(11,3),line(12,4)),"update"));
        // 额度刚好相等时允许保存，未过账时不写事件。
        service.verify(CooperationKind.fabricissue,doc,List.of(line(11,3),line(12,3)),"create");
        verify(dao,never()).event(anyLong(),any(),anyString(),any(),any(),any());
    }

    /** 通过实际供货可用量算法验证加工批次、生产草稿、抵扣及外协占用共享同一池。 */
    @Test
    void shareWithSupplyReservations() {
        // 同一加工批次十米实存，生产补料草稿占一米、库存抵扣占二米。
        var extra = new SupplyRecord();
        extra.kind = SupplyKind.Extra.name();
        extra.status = "DRAFT";
        extra.id = 601L;
        extra.quantity = BigDecimal.ONE;
        extra.sourceId = lot.id;
        // 已生效的抵扣仍占用库存，即使未生成领料单。
        var hold = new SupplyRecord();
        hold.kind = SupplyKind.Hold.name();
        hold.status = "APPROVED";
        hold.id = 602L;
        hold.quantity = BigDecimal.valueOf(2);
        hold.sourceId = lot.id;
        // 非采购批次只能在同批来源中统计抵扣，不使用空采购行做跨批汇总。
        lot.kind = SupplyRecord.PROCESSED_LOT;
        when(dao.children(lot.id)).thenReturn(List.of(extra,hold));
        when(dao.cooperationPending(lot.id,null)).thenReturn(BigDecimal.valueOf(5));
        when(dao.cooperationPending(lot.id,doc.id)).thenReturn(BigDecimal.valueOf(2));
        when(dao.stockPending(lot.id,null)).thenReturn(BigDecimal.ZERO);
        // 直接查询可用二米，修改原单可取回原占三米。
        var actual = new SupplyService(dao,null,fields,null,null,null,null,null,null,null,null,null,null,null,null);
        assertEquals(BigDecimal.valueOf(2), actual.cooperationAvailable(lot,null));
        assertEquals(BigDecimal.valueOf(5), actual.cooperationAvailable(lot,doc.id));
        // 同样的占用发生在调拨生成的批次，库存单再预占一米。
        lot.kind = SupplyRecord.STOCK_LOT;
        when(dao.stockPending(lot.id,null)).thenReturn(BigDecimal.ONE);
        when(dao.stockPending(lot.id,77L)).thenReturn(BigDecimal.ZERO);
        assertEquals(BigDecimal.ONE, actual.availableForStock(lot,null));
        assertEquals(BigDecimal.valueOf(2), actual.availableForStock(lot,77L));
        assertEquals(BigDecimal.valueOf(4), actual.cooperationAvailable(lot,doc.id));
        // 超配时查询口径统一为零，不显示负可用。
        when(dao.stockPending(lot.id,null)).thenReturn(BigDecimal.valueOf(3));
        assertEquals(BigDecimal.ZERO, actual.availableForStock(lot,null));
        assertEquals(BigDecimal.ZERO, actual.cooperationAvailable(lot,null));
        verify(dao,never()).reservations(any());
    }

    /** 分别改变仓库、规格与类别 -> 每种伪造都应拒绝。 */
    @Test
    void denyCrossWarehouseAndMismatches() {
        // 跨仓不能靠合法物料批次绕过。
        doc.warehouseId = 13L;
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.fabricpick,doc,List.of(line(1,1)),"post"));
        doc.warehouseId = lot.warehouseId;
        // 任意录入的其他规格不能直接领用。
        var row = line(1,1);
        row.spec = "80cm";
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.fabricpick,doc,List.of(row),"approve"));
        // 辅料单不能选择面料批次。
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.accessoryissue,doc,List.of(line(1,1)),"create"));
        assertNull(service.label(CooperationKind.accessoryissue,lot.id));
    }

    /** 校验授权标签 -> 隐去可用数与规格 -> 批次字段撤权时整组不返回。 */
    @Test
    void hideRestrictedFields() {
        // 不借候选名称泄露规格或可用数。
        when(fields.canView("supplyInbound","available")).thenReturn(false);
        when(fields.canView("supplyInbound","spec")).thenReturn(false);
        when(supply.cooperationLots(eq(MaterialArchive.FABRIC), eq(doc.warehouseId), eq(lot.materialId), isNull(), any()))
                .thenAnswer(call -> {
                    Function<List<SupplyRecord>, Stream<Map<String, Object>>> options = call.getArgument(4);
                    return options.apply(List.of(lot)).toList();
                });
        // 仍允许复制授权的批次号与单位。
        var options = service.options(CooperationKind.fabricpick,null,doc.warehouseId,lot.materialId);
        assertEquals("A-1 · 米",options.getFirst().get("label"));
        assertFalse(options.getFirst().containsKey("available"));
        // 收回目标字段权限，历史详情和选择器一起隐藏。
        when(fields.canView(CooperationKind.fabricpick.resource,"stockId")).thenReturn(false);
        assertNull(service.label(CooperationKind.fabricpick,lot.id));
        assertTrue(service.options(CooperationKind.fabricpick,null,doc.warehouseId,lot.materialId).isEmpty());
    }

    /** 领料过账 -> 冲销回复实存 -> 保留行主键及各自新版本。 */
    @Test
    void pickAndReverse() {
        // 同一行反向记账，冲销不可因库存已被领完而失败。
        var lines = List.of(line(15,6));
        service.verify(CooperationKind.fabricpick,doc,lines,"post");
        doc.version = 9;
        when(supply.cooperationAvailable(lot,doc.id)).thenReturn(BigDecimal.ZERO);
        service.verify(CooperationKind.fabricpick,doc,lines,"reverse");
        // 事件唯一标识对应业务行和单头新版本。
        var captures = ArgumentCaptor.forClass(SupplyRecord.class);
        verify(dao).event(eq(500L),captures.capture(),eq("coop-post"),eq(BigDecimal.valueOf(-6)),any(),any());
        assertEquals(15L,captures.getValue().id);
        assertEquals(9,captures.getValue().version);
        verify(dao).event(eq(501L),captures.capture(),eq("coop-reverse"),eq(BigDecimal.valueOf(6)),any(),any());
        assertEquals(10,captures.getValue().version);
    }

    /** 加工入库 -> 获取专用批次和流水 -> 草稿占用时不能冲销。 */
    @Test
    void processingCreatesIndependentLot() {
        // 不使用原加工单或领料批次作为入库号。
        when(numbers.generateOrderNo(BizOrderTypeEnum.SUPPLY_INBOUND)).thenReturn("IN123");
        when(dao.insert(any(SupplyRecord.class))).thenReturn(1);
        var rows = List.of(line(21,8));
        service.verify(CooperationKind.fabricin,doc,rows,"post");
        // 校验批次关联和数值。
        var capture = ArgumentCaptor.forClass(SupplyRecord.class);
        verify(dao).insert(capture.capture());
        var created = capture.getValue();
        assertEquals(500L,created.id);
        assertEquals(21L,created.sourceId);
        assertEquals("加工-IN123",created.batch);
        assertEquals(SupplyRecord.PROCESSED_LOT,created.kind);
        verify(dao).event(eq(501L),argThat(r -> r.lotId.equals(created.id)),eq("coop-post"),eq(BigDecimal.valueOf(8)),any(),any());
        // 下游草稿占用时即使未发生实扣也不能冲销。
        when(dao.lockProcessedLot(21L)).thenReturn(created);
        when(dao.cooperationUsed(created.id)).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.fabricin,doc,rows,"reverse"));
        // 即使没有外协领料，下游库存调拨草稿也应阻止入库冲销。
        when(dao.cooperationUsed(created.id)).thenReturn(false);
        when(dao.balance(created.id)).thenReturn(created.quantity);
        when(dao.stockUsed(created.id)).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.fabricin,doc,rows,"reverse"));
    }

    /** 库存草稿或余额变动阻止外协及外购入库冲销，撤销占用后可正常冲销。 */
    @Test
    void finishedReceiptsCannotReverseUnderDownstreamDocuments() {
        var rows = List.of(line(48,5));
        when(dao.balance(48L)).thenReturn(BigDecimal.valueOf(5));
        when(dao.stockUsed(48L)).thenReturn(true);
        for (var kind : List.of(CooperationKind.buyin, CooperationKind.processin)) {
            assertThrows(BusinessException.class,() -> service.verify(kind,doc,rows,"reverse"));
        }
        when(dao.stockUsed(48L)).thenReturn(false);
        when(dao.balance(48L)).thenReturn(BigDecimal.valueOf(6));
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.processin,doc,rows,"reverse"));
        verify(dao,never()).event(anyLong(),any(),anyString(),any(),any(),any());
        when(dao.balance(48L)).thenReturn(BigDecimal.valueOf(5));
        service.verify(CooperationKind.processin,doc,rows,"reverse");
        verify(dao).event(eq(500L),argThat(r -> r.lotId.equals(48L)),eq("coop-reverse"),
                eq(BigDecimal.valueOf(-5)),any(),any());
    }

    /** 加工出入、外协领料与退料均按物料期间控制，任何一侧拒绝后不产生部分流水。 */
    @Test
    void closedMaterialPeriodBlocksPicksReceiptsAndRefunds() {
        doThrow(BusinessException.class).when(months).requireMaterialOpen(doc.warehouseId, null, doc.date);
        for (var kind : List.of(CooperationKind.fabricpick, CooperationKind.accessorypick,
                CooperationKind.fabricissue, CooperationKind.accessoryissue, CooperationKind.fabricin,
                CooperationKind.accessoryin, CooperationKind.refund)) {
            for (String action : List.of("post", "reverse")) {
                assertThrows(BusinessException.class, () -> service.verify(kind, doc, List.of(line(22, 5)), action));
            }
        }
        verify(months, times(14)).requireMaterialOpen(doc.warehouseId, null, doc.date);
        verify(dao, never()).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 已封账拒绝外协及外购入库、退货 -> 正反两个方向都不会写入流水。 */
    @Test
    void closedPeriodsBlockReceiptsAndReturns() {
        // 模拟过账期间已封账。
        doThrow(BusinessException.class).when(months).requireOpen(doc.warehouseId, null, doc.date);
        for (var kind : List.of(CooperationKind.buyin, CooperationKind.processin,
                CooperationKind.buyreturn, CooperationKind.processreturn)) {
            // 相同的月结约束必须覆盖正向和冲销。
            for (String action : List.of("post", "reverse")) {
                assertThrows(BusinessException.class, () -> service.verify(kind, doc, List.of(line(22, 5)), action));
            }
        }
        // 校验在逐行记账前进行，不能留下部分流水。
        verify(months, times(8)).requireOpen(doc.warehouseId, null, doc.date);
        verify(dao, never()).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 退货走来源入库行 -> 余额不足拦截 -> 反向记账仍指向原入库行。 */
    @Test
    void finishedGoodsFollowSourceLine() {
        // 成品没有采购库存批次，使用上游入库行作为账本主键。
        var row = line(22,5);
        row.sourceLineId = 31L;
        when(dao.balance(row.sourceLineId)).thenReturn(BigDecimal.valueOf(4));
        assertThrows(BusinessException.class,() -> service.verify(CooperationKind.processreturn,doc,List.of(row),"post"));
        // 退货冲销增加原入库行账面数量。
        service.verify(CooperationKind.buyreturn,doc,List.of(row),"reverse");
        verify(dao).event(eq(500L),argThat(r -> r.lotId.equals(row.sourceLineId)),eq("coop-reverse"),
                eq(BigDecimal.valueOf(5)),any(),any());
    }
}
