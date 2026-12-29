package com.diluxue.diplus.boot.module.business.stock.packing.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.packing.dao.PackingBoxDao;
import com.diluxue.diplus.boot.module.business.stock.packing.dao.PackingDao;
import com.diluxue.diplus.boot.module.business.stock.packing.dao.PackingPieceDao;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingUpdateDTO.Action;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingEntity;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingPieceEntity;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService.Operation;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 无外部设备和数据库的装箱领域边界测试。
 * @author DiPlus
 * @since 2026/12/29
 */
class PackingServiceTest {
    /** 已撤销计划可按原范围回查单号。现办选单、字段撤权或原库存单失权均拒绝。 */
    @Test
    void cancelledPackingLabelsRetainSourceAndFieldChecks() {
        var plans = mock(PackingDao.class);
        var stock = mock(StockService.class);
        var fields = mock(FieldAccess.class);
        var service = new PackingService(plans, null, null, stock, null, null, null,
                mock(DataScopeOperations.class), null, null, null, fields, null, null);
        var plan = new PackingEntity();
        plan.id = 1L;
        plan.documentId = 2L;
        plan.kind = "otherin";
        plan.status = "CANCELLED";
        plan.number = "ZX1";
        when(plans.selectOne(any())).thenReturn(plan);
        when(fields.canView(eq("stockPacking"), anyString())).thenReturn(true);
        when(stock.packingSources(StockKind.otherin, List.of(2L), true)).thenReturn(List.of(new StockDocument()));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            assertEquals("ZX1", service.transportHistoryLabel(1L));
            assertThrows(BusinessException.class, () -> service.loadForTransport(1L));
            when(stock.packingSources(StockKind.otherin, List.of(2L), true)).thenReturn(List.of());
            assertThrows(BusinessException.class, () -> service.transportHistoryLabel(1L));
            when(fields.canView("stockPacking", "number")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.transportHistoryLabel(1L));
            verify(stock, times(3)).packingSources(StockKind.otherin, List.of(2L), true);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 扫码开始时有权 -> 等待库存来源锁时撤权 -> 在任何箱贴和件码变更前阻断。 */
    @Test
    void rejectsScanAfterRevocationDuringSourceLock() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var plans = mock(PackingDao.class);
        var boxes = mock(PackingBoxDao.class);
        var pieces = mock(PackingPieceDao.class);
        var stock = mock(StockService.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView("stockPacking", "status")).thenReturn(true);
        var plan = new PackingEntity();
        plan.id = 1L;
        plan.documentId = 2L;
        plan.kind = "sale";
        plan.status = "DRAFT";
        plan.version = 3;
        when(plans.selectOne(any())).thenReturn(plan);
        // 在锁返回时替换会话复核回调，仅锁后复核能观察到本次撤权。
        var revoked = new BusinessException(UserErrorCode.NO_PERMISSION);
        when(stock.packingSources(StockKind.sale, List.of(2L), true)).thenAnswer(call -> {
            RequestUtil.setSessionVerifier(() -> { throw revoked; });
            return List.of(new StockDocument());
        });
        var service = new PackingService(plans, boxes, pieces, stock, null, null, null,
                mock(DataScopeOperations.class), null, null, null, fields, null, null);
        try {
            RequestUtil.setRequestUser(user);
            var input = new Action(1L, 3, "BX1", "UC1", null, null, null, null);
            assertSame(revoked, assertThrows(BusinessException.class, () -> service.action(Operation.scan, input)));
            verifyNoInteractions(boxes, pieces);
            verify(plans).selectOne(any());
            verifyNoMoreInteractions(plans);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 三种库存来源各自匹配过账与冲销授权，单纯装箱不追加无关接口授权。 */
    @Test
    void verifiesOnlyTheActualStockOperation() {
        // 模拟应用只获授销售出库过账，其他来源及冲销均未获授。
        var keys = new ArrayList<String>();
        try {
            RequestUtil.setOpenAccount(7L);
            assertThrows(BusinessException.class, () -> PackingService.verifyStockRoute(StockKind.sale, Operation.post));
            RequestUtil.setOpenRouteVerifier(key -> {
                keys.add(key);
                if (!"POST /openapi/stock/sale/transitions/post".equals(key)) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION);
                }
            });
            // 装箱扫描无库存动作，过账不能顺带取得冲销或其他入库接口。
            PackingService.verifyStockRoute(StockKind.sale, Operation.scan);
            PackingService.verifyStockRoute(StockKind.sale, Operation.post);
            assertThrows(BusinessException.class, () -> PackingService.verifyStockRoute(StockKind.sale, Operation.reverse));
            for (var kind : List.of(StockKind.selfin, StockKind.otherin)) {
                assertThrows(BusinessException.class, () -> PackingService.verifyStockRoute(kind, Operation.post));
                assertThrows(BusinessException.class, () -> PackingService.verifyStockRoute(kind, Operation.reverse));
            }
            assertEquals(List.of("POST /openapi/stock/sale/transitions/post", "POST /openapi/stock/sale/transitions/reverse",
                    "POST /openapi/stock/selfin/transitions/post", "POST /openapi/stock/selfin/transitions/reverse",
                    "POST /openapi/stock/otherin/transitions/post", "POST /openapi/stock/otherin/transitions/reverse"), keys);
        } finally {
            // 不影响其他测试中的网页请求身份。
            RequestUtil.remove();
        }
        assertDoesNotThrow(() -> PackingService.verifyStockRoute(StockKind.sale, Operation.post));
    }

    /** 主单和明细定义 -> 验证授权目录没有冲突与缺失。 */
    @Test
    void registersDistinctFields() {
        var access = new FieldAccess(PackingVO.class, PackingVO.Box.class, PackingVO.Piece.class, PackingVO.Create.class);
        assertNotNull(access.definition("stockPacking", "weight"));
        assertNotNull(access.definition("stockPackingCreate", "capacity"));
        assertNotNull(access.definition("stockPacking", "pieceCode"));
        assertNotNull(access.definition("stockPacking", "bundleCode"));
    }

    /** 同类同仓同客户并箱，不能借第二份计划放宽首份计划的限额。 */
    @Test
    void requiresSameOwnerUnitWarehouseAndCapacity() {
        // 第一份计划只允许与一件尾箱合并。
        var first = new PackingEntity();
        first.quantity = 4;
        first.capacity = 5;
        var second = new PackingEntity();
        second.quantity = 1;
        second.capacity = 12;
        var left = new StockDocument();
        var right = new StockDocument();
        var docs = List.of(left, right);
        var group = List.of(first, second);
        for (var doc : docs) {
            doc.kind = "sale";
            doc.warehouseId = 30L;
            doc.customerId = 8L;
            doc.lines = List.of(new StockLine());
            doc.lines.getFirst().unit = "件";
        }
        PackingService.checkBundle(group, docs);
        second.quantity = 2;
        assertThrows(BusinessException.class, () -> PackingService.checkBundle(group, docs));
        second.quantity = 1;
        right.warehouseId = 31L;
        assertThrows(BusinessException.class, () -> PackingService.checkBundle(group, docs));
        right.warehouseId = 30L;
        right.customerId = 9L;
        assertThrows(BusinessException.class, () -> PackingService.checkBundle(group, docs));
        right.customerId = 8L;
        right.lines.getFirst().unit = "套";
        assertThrows(BusinessException.class, () -> PackingService.checkBundle(group, docs));
    }

    /** 预装柜须同时选齐全部原计划，拒绝少量、漏单或走销售原单。 */
    @Test
    void requiresEntireBundleForTransport() {
        // 定向测试未启动 Spring，初始化 Lambda 投影列映射。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "packing"), PackingEntity.class);
        // 第二份计划即使在另一部门仍需参与整箱检查。
        var plans = mock(PackingDao.class);
        var service = new PackingService(plans, null, null, null, null, null, null,
                null, null, null, null, null, null, null);
        var first = new PackingEntity();
        first.id = 1L;
        first.quantity = 4;
        first.bundleCode = "BX001";
        var second = new PackingEntity();
        second.id = 2L;
        second.quantity = 1;
        second.bundleCode = first.bundleCode;
        when(plans.selectList(any())).thenReturn(List.of(first, second));
        assertThrows(BusinessException.class, () -> service.requireWholeBundles(Map.of(1L, BigDecimal.valueOf(4)), Set.of()));
        assertThrows(BusinessException.class, () -> service.requireWholeBundles(Map.of(1L, BigDecimal.ONE, 2L, BigDecimal.ONE), Set.of()));
        service.requireWholeBundles(Map.of(1L, new BigDecimal("4.000"), 2L, BigDecimal.ONE), Set.of());
        when(plans.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requireWholeBundles(Map.of(), Set.of(42L)));
    }

    /** 按件精度 -> 拒绝分数、零数量和无界批量。 */
    @Test
    void validatesPieceCounts() {
        assertEquals(5, PackingService.count(new BigDecimal("5.000")));
        for (String amount : List.of("0", "0.1", "5001", "-2")) {
            assertThrows(BusinessException.class, () -> PackingService.count(new BigDecimal(amount)));
        }
    }

    /** 对账按集合核对 -> 验证重扫、漏扫、错箱和前导零。 */
    @Test
    void checksPhysicalScanAgainstActualIdentifiers() {
        var expected = List.of("0001", "0002");
        PackingService.exact(List.of("0002", "0001"), expected);
        assertThrows(BusinessException.class, () -> PackingService.exact(List.of("0001", "0001"), expected));
        assertThrows(BusinessException.class, () -> PackingService.exact(List.of("1", "0002"), expected));
        assertThrows(BusinessException.class, () -> PackingService.exact(List.of("0001"), expected));
        assertThrows(BusinessException.class, () -> PackingService.exact(List.of(), List.of()));
    }

    /** 验证停用、重启、扫码、撤扫顺序与反向幂等。 */
    @Test
    void enforcesPieceStateMachine() {
        var item = new PackingPieceEntity();
        item.stopped = false;
        item.packed = false;
        PackingService.move(item, Operation.stop);
        assertThrows(BusinessException.class, () -> PackingService.move(item, Operation.scan));
        PackingService.move(item, Operation.start);
        PackingService.move(item, Operation.scan);
        assertTrue(item.packed);
        assertThrows(BusinessException.class, () -> PackingService.move(item, Operation.scan));
        assertThrows(BusinessException.class, () -> PackingService.move(item, Operation.stop));
        PackingService.move(item, Operation.unpack);
        assertFalse(item.packed);
        assertThrows(BusinessException.class, () -> PackingService.move(item, Operation.unpack));
    }
}
