package com.diluxue.diplus.boot.module.business.cooperation.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.CooperationController;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.CooperationVO;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 加工入库只读追踪。使用实际实体和 MyBatis 列映射，所有单号和数量均为合成样本。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
class MaterialReceiptTraceTest {
    private final CooperationService cooperation = mock(CooperationService.class);
    private final CooperationDocumentDao documents = mock(CooperationDocumentDao.class);
    private final CooperationLineDao lines = mock(CooperationLineDao.class);
    private final CooperationReferences refs = mock(CooperationReferences.class);
    private final CooperationAllocationDao reservations = mock(CooperationAllocationDao.class);
    private final ProductionBomDao boms = mock(ProductionBomDao.class);
    private final ProcessingService service = new ProcessingService(cooperation, documents, lines, refs, null, null,
            null, null, null, null, reservations, boms);

    /** 含两条同料产出及一条辅料产出的加工单。 */
    private final CooperationDocument order = head(1, material, "APPROVED");
    /** 第一批已过账入库。 */
    private final CooperationDocument first = head(2, fabricin, "POSTED");
    /** 已保存未过账的第二批。 */
    private final CooperationDocument second = head(3, fabricin, "DRAFT");
    /** 另一个仓的辅料已审核。 */
    private final CooperationDocument third = head(4, accessoryin, "APPROVED");
    /** 仓、单号和种类均从当前单据还原。 */
    private final List<CooperationDocument> headers = new ArrayList<>(List.of(order, first, second, third));
    /** 原行 11 分两批，原行 12 同物料，原行 13 为另一品类。 */
    private final List<CooperationLine> entries = new ArrayList<>(List.of(
            line(11, 1, 1, null, "12"), line(12, 1, 2, null, "4"), line(13, 1, 3, null, "3.1"),
            line(21, 2, 1, 11L, "7.00000001"), line(22, 2, 2, 12L, "1"),
            line(31, 3, 1, 11L, "2"), line(41, 4, 1, 13L, "3.1")));
    /** 真实转单占用另含原料领用余额，不能把它当作产出收货。 */
    private final List<CooperationLine> used = new ArrayList<>(List.of(
            amount(11, "9.00000001"), amount(12, "1"), amount(13, "3.1"), amount(14, "200")));
    /** 模拟普通数据范围排除的一张或多张有效入库单。 */
    private final Set<Long> hidden = new HashSet<>();

    /** 仅产生核对所需数据，不设置任何真实业务资料。 */
    private static CooperationDocument head(long id, CooperationKind kind, String status) {
        var doc = new CooperationDocument();
        doc.id = id;
        doc.kind = kind.name();
        doc.number = "TRACE-" + id;
        doc.status = status;
        doc.version = 4;
        doc.sourceId = kind == material ? null : 1L;
        doc.date = LocalDate.of(2026, 12, 30);
        doc.warehouseId = kind == accessoryin ? 62L : 61L;
        doc.factoryId = 82L;
        return doc;
    }

    /** 按原行键及原计量准备转单占用。 */
    private static CooperationLine amount(long id, String quantity) {
        var row = new CooperationLine();
        row.id = id;
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    /** 用相同名称、不同产出行及超过安全整数范围的物料键防止按文本归并。 */
    private static CooperationLine line(long id, long doc, int seq, Long parent, String quantity) {
        var row = amount(id, quantity);
        row.documentId = doc;
        row.seq = seq;
        row.materialId = id == 13 || doc == 4 ? 9007199254741003L : 9007199254741001L;
        row.spec = "S";
        row.lineType = "OUTPUT";
        row.sourceLineId = parent;
        return row;
    }

    /** 仅用于模拟按类别、头键和批次范围取数。拒绝非业务字段或金额查询。 */
    private static Set<Object> params(LambdaQueryWrapper<?> query) {
        query.getSqlSegment();
        assertFalse(query.getSqlSelect().matches("(?i).*(price|amount|remark|receipt_image).*"));
        return new HashSet<>(query.getParamNameValuePairs().values());
    }

    /** 准备受控单头、明细和授权范围。 */
    @BeforeEach
    void before() {
        // 使用真实 MyBatis 实体元数据，整个测试不创建连接。
        for (var type : List.of(CooperationDocument.class, CooperationLine.class, ProductionBomEntity.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
        }
        RequestUtil.setRequestUser(mock(RequestUser.class));
        when(cooperation.authorized(any(), anyString())).thenReturn(true);
        when(cooperation.criteria(any())).thenAnswer(call -> Wrappers.lambdaQuery(CooperationDocument.class)
                .eq(CooperationDocument::getKind, ((CooperationKind) call.getArgument(0)).name()));
        when(cooperation.scoped(any(), any(), eq(false))).thenAnswer(call -> call.getArgument(1));
        when(cooperation.readableIssues(eq(material), anyList())).thenAnswer(call -> call.getArgument(1));
        when(refs.canSeeWarehouse(anyLong())).thenReturn(true);
        when(refs.label(any(), anyString(), anyLong())).thenReturn("已授权档案");
        when(refs.accessory(9007199254741003L)).thenReturn(true);
        when(reservations.reserved(1L, null)).thenReturn(used);
        when(documents.selectOne(any())).thenAnswer(call -> {
            // 当前入口和上游同时依赖类别及原键。
            var keys = params(call.getArgument(0));
            return headers.stream().filter(h -> keys.contains(h.id) && keys.contains(h.kind) && !hidden.contains(h.id))
                    .findFirst().orElse(null);
        });
        when(documents.selectList(any())).thenAnswer(call -> {
            // 主键集合先查完整性，业务列再按模拟的部门范围和当前分段返回。
            LambdaQueryWrapper<CooperationDocument> query = call.getArgument(0);
            var keys = params(query);
            boolean restricted = query.getSqlSelect().contains("number");
            return headers.stream().filter(h -> keys.contains(h.kind) && keys.contains(h.sourceId))
                    .filter(h -> restricted ? keys.contains(h.id) && !hidden.contains(h.id) : !keys.contains(h.status)).toList();
        });
        when(lines.selectList(any())).thenAnswer(call -> {
            // 每次返回本次请求的单头子行，跨批次不得重复。
            var keys = params(call.getArgument(0));
            return entries.stream().filter(r -> keys.contains(r.documentId))
                    .filter(r -> !keys.contains("OUTPUT") || "OUTPUT".equals(r.lineType)).toList();
        });
    }

    /** 释放测试的请求上下文。 */
    @AfterEach
    void after() {
        RequestUtil.remove();
    }

    /** 从物料加工单追踪。 */
    private CooperationVO.MaterialReceipts query() {
        return service.queryMaterialReceipts(material, order.id, order.version);
    }

    /** 手工单无需生产用料，原料领退和另一个同料行不改变第一行。 */
    @Test
    void separatesOriginalLineAndReceiptSequences() {
        var input = line(14, 1, 4, null, "200");
        input.lineType = "BOM";
        entries.add(input);
        var result = query();
        assertEquals("TRACE-1", result.number());
        assertEquals(3, result.lines().size());
        var line = result.lines().getFirst();
        assertEquals("7.00000001", line.receivedQty());
        assertEquals("2", line.pendingQty());
        assertEquals("2.99999999", line.remainingQty());
        assertEquals(2, line.receipts().size());
        assertEquals(2, result.lines().get(1).receipts().getFirst().seq());
        assertEquals("1", result.lines().get(1).receivedQty());
        assertEquals("3.1", result.lines().get(2).pendingQty());
        assertEquals("0", result.lines().get(2).remainingQty());
        assertTrue(result.lines().get(2).accessoryFlag());
        assertFalse(result.lines().stream().flatMap(r -> r.receipts().stream()).anyMatch(CooperationVO.Receipt::current));
        verifyNoInteractions(boms);
    }

    /** 两类入库都可定位真实原行，同单进入多条原行时各自标记。 */
    @Test
    void tracesFromBothKindsOfReceipt() {
        var fabric = service.queryMaterialReceipts(fabricin, 2L, 4);
        assertEquals(2, fabric.lines().stream().flatMap(r -> r.receipts().stream()).filter(CooperationVO.Receipt::current).count());
        var accessory = service.queryMaterialReceipts(accessoryin, 4L, 4);
        assertTrue(accessory.lines().getLast().receipts().getFirst().current());
        assertFalse(accessory.lines().getFirst().receipts().getFirst().current());
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(accessoryin, 2L, 4));
    }

    /** 冲销回到已审核仍占用，作废后才释放入库额度。 */
    @Test
    void separatesReverseFromVoidAndEmpty() {
        first.status = "APPROVED";
        var reversed = query().lines().getFirst();
        assertEquals("0", reversed.receivedQty());
        assertEquals("9.00000001", reversed.pendingQty());
        assertEquals("2.99999999", reversed.remainingQty());
        first.status = "VOID";
        used.get(0).quantity = new BigDecimal("2");
        used.removeIf(r -> r.id == 12L);
        assertEquals("10", query().lines().getFirst().remainingQty());
        second.status = "VOID";
        third.status = "VOID";
        used.clear();
        var empty = query().lines();
        assertTrue(empty.stream().allMatch(row -> row.receipts().isEmpty()));
        assertEquals("12", empty.getFirst().remainingQty());
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(fabricin, 2L, 4));
    }

    /** 收货单号、状态、可见权限、仓库和工厂缺一不可。 */
    @Test
    void rejectsIncompleteScopeEvenFromVisibleReceipt() {
        hidden.add(4L);
        assertThrows(BusinessException.class, this::query);
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(fabricin, 2L, 4));
        hidden.clear();
        when(refs.canSeeWarehouse(62L)).thenReturn(false);
        assertThrows(BusinessException.class, this::query);
        when(refs.canSeeWarehouse(62L)).thenReturn(true);
        when(refs.label(accessoryin, "warehouseId", 62L)).thenReturn(null);
        assertThrows(BusinessException.class, this::query);
        when(refs.label(accessoryin, "warehouseId", 62L)).thenReturn("仓乙");
        when(refs.label(material, "factoryId", 82L)).thenReturn(null);
        assertThrows(BusinessException.class, this::query);
        verifyNoInteractions(reservations);
    }

    /** 未授权字段或缺进度权时，不得查询单头和库存。 */
    @Test
    void blocksBeforeAnyDataLookup() {
        for (var kind : List.of(material, fabricin, accessoryin)) {
            for (var key : List.of("number", "status", "lineType", "lines", "spec", "quantity", "materialId", "available")) {
                when(cooperation.authorized(kind, key)).thenReturn(false);
                assertThrows(BusinessException.class, this::query);
                when(cooperation.authorized(kind, key)).thenReturn(true);
            }
        }
        when(cooperation.authorized(material, "receivedQty")).thenReturn(false);
        assertThrows(BusinessException.class, this::query);
        when(cooperation.authorized(material, "receivedQty")).thenReturn(true);
        when(cooperation.authorized(fabricin, "sourceLineId")).thenReturn(false);
        assertThrows(BusinessException.class, this::query);
        when(cooperation.authorized(fabricin, "sourceLineId")).thenReturn(true);
        doThrow(BusinessException.class).when(cooperation).require(material, "progress");
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(accessoryin, 4L, 4));
        verifyNoInteractions(documents, lines, reservations);
    }

    /** 非入口、过期版本、未审加工单和已失效来源全部拒绝。 */
    @Test
    void rejectsStaleAndUnapprovedSources() {
        for (var kind : CooperationKind.values()) {
            if (kind == material || kind == fabricin || kind == accessoryin) continue;
            assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(kind, 1L, 4));
        }
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(material, 1L, -1));
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(fabricin, 2L, 3));
        order.status = "DRAFT";
        assertThrows(BusinessException.class, this::query);
        order.status = "VOID";
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(fabricin, 2L, 4));
        order.status = "APPROVED";
        first.sourceId = 100L;
        assertThrows(BusinessException.class, () -> service.queryMaterialReceipts(fabricin, 2L, 4));
        verifyNoInteractions(reservations);
    }

    /** 单头和行键必须与真实来源、品类、实际规格及所属工单相符。 */
    @Test
    void rejectsMixedLinesOrMalformedHistory() {
        var receipt = entries.get(3);
        receipt.sourceLineId = 91L;
        assertThrows(BusinessException.class, this::query);
        receipt.sourceLineId = 11L;
        receipt.spec = "M";
        assertThrows(BusinessException.class, this::query);
        receipt.spec = "S";
        receipt.materialId = 9007199254741003L;
        assertThrows(BusinessException.class, this::query);
        receipt.materialId = 9007199254741001L;
        receipt.seq = 2;
        assertThrows(BusinessException.class, this::query);
        receipt.seq = 1;
        when(refs.accessory(9007199254741001L)).thenReturn(true);
        assertThrows(BusinessException.class, this::query);
        when(refs.accessory(9007199254741001L)).thenReturn(false);
        first.status = "UNKNOWN";
        assertThrows(BusinessException.class, this::query);
        first.status = "POSTED";
        entries.removeLast();
        assertThrows(BusinessException.class, this::query);
    }

    /** 阶段汇总与真实转单占用双重验证，超额、缺行、重复、负量不截断。 */
    @Test
    void reconcilesFullReservationWithoutMaskingAbnormalBalance() {
        used.getFirst().quantity = new BigDecimal("9");
        assertThrows(BusinessException.class, this::query);
        used.getFirst().quantity = new BigDecimal("9.00000001");
        entries.getFirst().quantity = new BigDecimal("9");
        assertThrows(BusinessException.class, this::query);
        entries.getFirst().quantity = new BigDecimal("12");
        used.add(amount(11, "0"));
        assertThrows(BusinessException.class, this::query);
        used.removeLast();
        entries.get(3).quantity = BigDecimal.ZERO;
        assertThrows(BusinessException.class, this::query);
    }

    /** 多批与首批共用原行，最后一笔超出 300 仍必须参与计量和范围检查。 */
    @Test
    void includesEveryBatchAndRejectsHiddenTail() {
        for (int i = 0; i <= 300; i++) {
            headers.add(head(1000L + i, fabricin, "APPROVED"));
            entries.add(line(5000L + i, 1000L + i, 1, 11L, "0.001"));
        }
        used.getFirst().quantity = new BigDecimal("9.30100001");
        var line = query().lines().getFirst();
        assertEquals(303, line.receipts().size());
        assertEquals("2.301", line.pendingQty());
        assertEquals("2.69899999", line.remainingQty());
        hidden.add(1300L);
        assertThrows(BusinessException.class, this::query);
    }

    /** 构造已冻结生产订单用料。 */
    private static ProductionBomEntity bom(long id, long materialId, boolean accessory) {
        var source = new ProductionBomEntity();
        source.setId(id);
        source.setOrderId(500L);
        source.setMaterialId(materialId);
        source.setAccessoryFlag(accessory);
        source.setSpecName("S");
        return source;
    }

    /** 原订单绑定时同一用料可拆两行，跨订单、隐藏用料或历史资料缺失时拒绝。 */
    @Test
    void verifiesFrozenProductionSourceWithoutRebuildingIt() {
        order.productionId = 500L;
        assertThrows(BusinessException.class, this::query);
        entries.getFirst().sourceBomId = 501L;
        entries.get(1).sourceBomId = 501L;
        entries.get(2).sourceBomId = 502L;
        var fabric = bom(501L, 9007199254741001L, false);
        var accessory = bom(502L, 9007199254741003L, true);
        when(boms.selectList(any())).thenReturn(List.of(fabric, accessory));
        assertEquals(3, query().lines().size());
        accessory.setOrderId(8888L);
        assertThrows(BusinessException.class, this::query);
        accessory.setOrderId(500L);
        when(refs.label(material, "sourceBomId", 501L)).thenReturn(null);
        assertThrows(BusinessException.class, this::query);
        when(refs.label(material, "sourceBomId", 501L)).thenReturn("已核用料");
        when(cooperation.authorized(material, "sourceBomId")).thenReturn(false);
        assertThrows(BusinessException.class, this::query);
        when(cooperation.authorized(material, "sourceBomId")).thenReturn(true);
        when(cooperation.readableIssues(eq(material), anyList())).thenReturn(List.of());
        assertThrows(BusinessException.class, this::query);
    }

    /** 入口未授权与已撤权场景须走同一五项交集，只读事务避免按不同时间读取。 */
    @Test
    void usesExplicitPermissionsAndOneReadOnlySnapshot() throws NoSuchMethodException {
        var args = new Class<?>[]{CooperationKind.class, Long.class, Integer.class};
        var controller = CooperationController.class.getMethod("queryMaterialReceipts", args);
        assertEquals("/{id}/material-receipt-trace", controller.getAnnotation(GetMapping.class).value()[0]);
        assertEquals(Set.of("cooperation:material:query", "cooperation:material:progress", "cooperation:fabricin:query",
                "cooperation:accessoryin:query", "basic:warehouse:query"), Set.of(controller.getAnnotation(SaCheckPermission.class).value()));
        var transaction = ProcessingService.class.getMethod("queryMaterialReceipts", args).getAnnotation(Transactional.class);
        assertTrue(transaction.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, transaction.isolation());
    }
}
