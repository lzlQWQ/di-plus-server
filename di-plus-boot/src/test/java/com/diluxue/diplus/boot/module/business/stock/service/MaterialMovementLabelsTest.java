package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.supply.domain.bo.MaterialMovementBO;
import java.util.stream.LongStream;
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
 * 库存流水反查的双仓、真实批次、原单权限和来源档案保护。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
class MaterialMovementLabelsTest {
    /** 调拨单头与原始明细分开模拟，以便覆盖跨仓和断链。 */
    private final StockDocumentDao documents = mock(StockDocumentDao.class);
    private final StockLineDao lines = mock(StockLineDao.class);
    /** 物料、原批次和仓库的独立来源权限。 */
    private final StockReferences references = mock(StockReferences.class);
    /** 真实的库存单号复核服务。 */
    private StockService service;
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
        TableInfoHelper.initTableInfo(mapper, StockDocument.class);
        TableInfoHelper.initTableInfo(mapper, StockLine.class);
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
        service = new StockService(documents, lines, fields, null, new DataScopeOperations(resolver), resolver,
                null, references, null, null, null, null);
        when(references.visible(any(), anyString())).thenReturn(true);
        when(references.canSeeWarehouse(41L)).thenReturn(true);
        when(references.canSeeWarehouse(42L)).thenReturn(true);
        when(references.canSeeLot(any(), eq(21L))).thenReturn(true);
        when(references.label(any(), eq("materialId"), eq(31L))).thenReturn("已授权物料");
        // 调入批与原行共用主键，调出批由 lot_id 单独指定。
        var line = new StockLine();
        line.id = 22L;
        line.lotId = 21L;
        line.materialId = 31L;
        line.documentId = 81L;
        var doc = new StockDocument();
        doc.id = 81L;
        doc.number = "00012";
        doc.warehouseId = 41L;
        doc.targetWarehouseId = 42L;
        when(lines.selectList(any())).thenReturn(List.of(line));
        when(documents.selectList(any())).thenReturn(List.of(doc));
    }

    /** 同一调拨原行在不同仓有不同批次，任意一仓撤权均不出单号。 */
    @Test
    void verifiesBothWarehousesAndDistinctSourceAndTargetLots() {
        var expected = Map.of(22L, "库存调拨单 · 00012");
        var ids = List.of(22L);
        assertEquals(expected, service.materialMovementNumbers(StockKind.transfer, lot, ids));
        when(references.canSeeWarehouse(42L)).thenReturn(false);
        assertTrue(service.materialMovementNumbers(StockKind.transfer, lot, ids).isEmpty());
        when(references.canSeeWarehouse(42L)).thenReturn(true);
        // 源仓、来源行和内部批次身份缺一不可。
        lot.id = lot.lotId = 22L;
        lot.warehouseId = 42L;
        assertTrue(service.materialMovementNumbers(StockKind.transfer, lot, ids).isEmpty());
        lot.kind = SupplyRecord.STOCK_LOT;
        lot.sourceId = 22L;
        assertEquals(expected, service.materialMovementNumbers(StockKind.transfer, lot, ids));
        when(references.canSeeWarehouse(41L)).thenReturn(false);
        assertTrue(service.materialMovementNumbers(StockKind.transfer, lot, ids).isEmpty());
    }

    /** 调拨目标仓、盘差数量、唯一码和明细组失权时，不可进入原单查询。 */
    @Test
    void rejectsMissingFieldsUnrelatedKindsAndOversizedRequests() {
        when(fields.canView(StockKind.transfer.resource, "targetWarehouseId")).thenReturn(false);
        when(fields.canView(StockKind.count.resource, "difference")).thenReturn(false);
        when(fields.canView(StockKind.roll.resource, "barcode")).thenReturn(false);
        when(fields.canView(StockKind.adjust.resource, "lines")).thenReturn(false);
        for (var kind : List.of(StockKind.transfer, StockKind.count, StockKind.roll, StockKind.adjust, StockKind.sale)) {
            assertTrue(service.materialMovementNumbers(kind, lot, List.of(22L)).isEmpty());
        }
        var over = LongStream.rangeClosed(1, MaterialMovementBO.LOOKUP_SIZE + 1).boxed().toList();
        assertTrue(service.materialMovementNumbers(StockKind.otherout, lot, over).isEmpty());
        RequestUtil.setOpenAccount(83L);
        assertTrue(service.materialMovementNumbers(StockKind.otherout, lot, List.of(22L)).isEmpty());
        verify(lines, never()).selectList(any());
        verify(documents, never()).selectList(any());
    }

    /** 当前专账与建批来源由服务端库存投影确定，原行和单头分别校验。 */
    private StockLots.Lot dedicated(StockKind origin, Long id, Long warehouse) {
        var batch = new StockLots.Lot();
        batch.id = id;
        batch.materialId = 31L;
        batch.warehouseId = warehouse;
        batch.origin = "stock";
        batch.originKind = origin.name();
        batch.originId = 81L;
        return batch;
    }

    /** 两个专账各自支持入库、出库、盘点和调拨双向追溯，限定真实建批原单。 */
    @Test
    void verifiesDedicatedDocumentsAndTheirReceivingLot() {
        var ids = List.of(22L);
        for (var kind : StockKind.values()) {
            if (kind.dedicatedLedger() == null) continue;
            var origin = kind.dedicatedLedger() == StockReportKind.tool ? StockKind.toolin : StockKind.consumein;
            // 入库使用建批原行，盘点、出库和调出均在已存在的源批。
            var batch = dedicated(origin, kind.receipt() ? 22L : 21L, 41L);
            var label = Map.of(22L, kind.title + " · 00012");
            assertEquals(label, service.dedicatedMovementNumbers(kind, batch, ids));
            if (kind.warehouseTransfer()) {
                batch = dedicated(kind, 22L, 42L);
                assertEquals(label, service.dedicatedMovementNumbers(kind, batch, ids));
                when(references.canSeeWarehouse(41L)).thenReturn(false);
                assertTrue(service.dedicatedMovementNumbers(kind, batch, ids).isEmpty());
                when(references.canSeeWarehouse(41L)).thenReturn(true);
            }
            // 调入和入库必须指向实际建批单。不能用同仓同物料的另一张单替代。
            if (kind.receipt() || kind.warehouseTransfer()) {
                batch.originId = 900L;
                assertTrue(service.dedicatedMovementNumbers(kind, batch, ids).isEmpty());
            }
        }
    }

    /** 专账之间、专账与普通库存之间不能串用批次或借原单号绕过字段及操作权限。 */
    @Test
    void rejectsOtherLedgerAndHiddenDedicatedDocumentFields() {
        var batch = dedicated(StockKind.toolin, 21L, 41L);
        var ids = List.of(22L);
        lot.kind = "DedicatedLot";
        assertTrue(service.materialMovementNumbers(StockKind.otherout, lot, ids).isEmpty());
        assertTrue(service.materialMovementNumbers(StockKind.toolout, lot, ids).isEmpty());
        assertTrue(service.dedicatedMovementNumbers(StockKind.consumeout, batch, ids).isEmpty());
        assertTrue(service.dedicatedMovementNumbers(StockKind.otherout, batch, ids).isEmpty());
        when(fields.canView(StockKind.toolcount.resource, "difference")).thenReturn(false);
        when(fields.canView(StockKind.tooltransfer.resource, "targetWarehouseId")).thenReturn(false);
        when(fields.canView(StockKind.toolout.resource, "number")).thenReturn(false);
        for (var kind : List.of(StockKind.toolcount, StockKind.tooltransfer, StockKind.toolout)) {
            assertTrue(service.dedicatedMovementNumbers(kind, batch, ids).isEmpty());
        }
        // 当前登录人失去库存原单的查询权限。
        when(fields.canView(StockKind.toolout.resource, "number")).thenReturn(true);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        assertTrue(service.dedicatedMovementNumbers(StockKind.toolout, batch, ids).isEmpty());
        verify(lines, never()).selectList(any());
        verify(documents, never()).selectList(any());
    }

    /** 原行可见时还须复核物料档案与真实源批次。 */
    @Test
    void hidesMissingLotMaterialAndDocument() {
        var kind = StockKind.otherout;
        var ids = List.of(22L);
        assertEquals(Map.of(22L, "其他出库单 · 00012"), service.materialMovementNumbers(kind, lot, ids));
        when(references.canSeeLot(kind, 21L)).thenReturn(false);
        assertTrue(service.materialMovementNumbers(kind, lot, ids).isEmpty());
        when(references.canSeeLot(kind, 21L)).thenReturn(true);
        when(references.label(kind, "materialId", 31L)).thenReturn(null);
        assertTrue(service.materialMovementNumbers(kind, lot, ids).isEmpty());
        when(documents.selectList(any())).thenReturn(List.of());
        assertTrue(service.materialMovementNumbers(kind, lot, ids).isEmpty());
    }
}
