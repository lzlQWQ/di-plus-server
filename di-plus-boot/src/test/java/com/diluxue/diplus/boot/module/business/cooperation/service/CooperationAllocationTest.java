package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationAllocationDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.Ratio;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 外协来源的权限、占用、释放与冲销测试。 */
class CooperationAllocationTest {
    private final CooperationDocumentDao docs = mock(CooperationDocumentDao.class);
    private final CooperationLineDao lines = mock(CooperationLineDao.class);
    private final CooperationAllocationDao quota = mock(CooperationAllocationDao.class);
    private final SupplyDao supply = mock(SupplyDao.class);
    private final CooperationReferences references = mock(CooperationReferences.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final CooperationStock stock = mock(CooperationStock.class);
    private final CooperationAllocation service = new CooperationAllocation(docs, lines, quota, supply,
            mock(DataScopeOperations.class), fields, references, stock);
    /** 模拟可见的入库单。 */
    private final CooperationDocument parent = new CooperationDocument();
    /** 模拟编辑中的结算或退货单。 */
    private final CooperationDocument doc = new CooperationDocument();

    /** 触发单跨仓和跨品类 -> 同页仅查一次授权来源 -> 手工单和直接触发单保留，错挂、越权均排除。 */
    @Test
    void onlyRowsWhoseReceiptBelongsToTheSameProcessSurvive() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), CooperationDocument.class);
        when(fields.canView(fabricin.resource, "number")).thenReturn(false);
        var receipt = new CooperationDocument();
        receipt.id = 22L;
        receipt.sourceId = 3L;
        receipt.warehouseId = 1L;
        when(docs.selectList(any())).thenReturn(List.of(receipt));
        var manual = new CooperationDocument();
        manual.sourceId = 3L;
        var direct = new CooperationDocument();
        direct.sourceId = direct.autoTriggerId = 3L;
        var valid = new CooperationDocument();
        valid.sourceId = 3L;
        valid.autoTriggerId = receipt.id;
        var hidden = new CooperationDocument();
        hidden.sourceId = 3L;
        hidden.autoTriggerId = 23L;
        var wrong = new CooperationDocument();
        wrong.sourceId = 50L;
        wrong.autoTriggerId = receipt.id;
        var rows = List.of(manual, valid, hidden, direct, wrong);
        assertEquals(List.of(manual, valid, direct), service.readableIssues(fabricissue, rows));
        when(fields.canView(accessoryin.resource, "warehouseId")).thenReturn(false);
        assertEquals(List.of(manual, direct), service.readableIssues(accessoryissue, rows));
        verify(docs, times(1)).selectList(any());
    }

    /** 设置已过账来源和其他部门的合计占用 -> 单行可用 6。 */
    @BeforeEach void prepare() {
        // 默认允许操作，每个拒绝用例再单独收回特定权限。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 真实的分组权限逻辑，避免用固定 true 掩盖遗漏的款色/尺码授权。
        var visibility = new CooperationReferences(fields, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null);
        when(references.visible(any(), anyString())).thenAnswer(call ->
                visibility.visible(call.getArgument(0), call.getArgument(1)));
        when(references.canSeeWarehouse(1L)).thenReturn(true);
        when(references.label(any(), anyString(), anyLong())).thenReturn("授权档案");
        // 明细主键 11 归属来源单 2，原加工单为 3。
        doc.id = 1L;
        doc.sourceId = 2L;
        doc.warehouseId = 1L;
        var manual = new SupplyRecord();
        manual.sourceId = 11L;
        when(supply.receiptSources(eq(2L), anyBoolean())).thenReturn(List.of(manual));
        parent.id = 2L;
        parent.sourceId = 3L;
        parent.number = "QA-01";
        parent.status = "POSTED";
        parent.warehouseId = 1L;
        when(docs.selectOne(any())).thenReturn(parent);
        when(docs.lock(anyLong())).thenAnswer(invocation -> invocation.getArgument(0));
        // 原入库明细指向加工单上的产出行。
        var source = row("10");
        source.documentId = 2L;
        source.sourceLineId = 12L;
        when(lines.selectById(11L)).thenReturn(source);
        var output = row("10");
        output.documentId = 3L;
        output.sourceLineId = null;
        when(lines.selectById(12L)).thenReturn(output);
        when(lines.selectList(any())).thenReturn(List.of(source));
        when(quota.reserved(2L, 1L)).thenReturn(List.of(row("4")));
        // 财务结算影响可退额度，但不直接变动实物库存。
        when(supply.balance(11L)).thenReturn(BigDecimal.TEN);
        when(supply.stockPending(11L, null)).thenReturn(BigDecimal.ZERO);
        when(supply.finishedReturnPending(eq(11L), any())).thenReturn(BigDecimal.ZERO);
    }

    /** 订单锁内复核冻结用料 -> 跨配码累计订单毛需求 -> 跨加工行校验超量，授权不足直接拒绝。 */
    @Test
    void checkOutputByFrozenBomAndUnits() {
        // 同一用料覆盖两组色码，分别占用 1 和 4 工艺单位，换算后一共 10 米。
        var plans = mock(MaterialPlanService.class);
        var settings = mock(AutomationService.class);
        ReflectionTestUtils.setField(service, "materialPlans", plans);
        ReflectionTestUtils.setField(service, "automation", settings);
        var plan = new MaterialPlanVO();
        var part = new MaterialPlanLineVO();
        part.setSourceBomId(120L);
        part.setItemId(9L);
        part.setSpec("150cm");
        part.setAccessoryFlag(false);
        part.setUnitName("码");
        part.setPlannedQty(BigDecimal.ONE);
        var other = new MaterialPlanLineVO();
        other.setSourceBomId(120L);
        other.setPlannedQty(BigDecimal.valueOf(4));
        plan.setLines(List.of(part, other));
        when(plans.assertProcessingAllowed(10L, Set.of(120L))).thenReturn(plan);
        when(supply.lockOrder(10L)).thenReturn(10L);
        when(references.outputRatio(any(), eq(9L), eq("码"))).thenReturn(new Ratio(BigDecimal.valueOf(2), BigDecimal.ONE));
        when(settings.get(ProcessingPolicies.LIMIT)).thenReturn(true);
        when(settings.get(ProcessingPolicies.FABRIC_PERCENT)).thenReturn(BigDecimal.TEN);
        when(settings.get(ProcessingPolicies.FABRIC_LIMIT)).thenReturn(BigDecimal.ONE);
        // 同 BOM 已审核 6 米，本次两行合计最多可再加工 5 米。
        var used = row("6");
        used.id = 120L;
        when(quota.processed(10L, doc.id)).thenReturn(List.of(used));
        doc.sourceId = null;
        doc.productionId = 10L;
        var output = row("3");
        var second = row("2");
        var rows = List.of(output, second);
        rows.forEach(line -> {
            line.sourceLineId = null;
            line.materialId = 9L;
            line.lineType = "OUTPUT";
            line.sourceBomId = 120L;
            line.spec = "150cm";
        });
        service.verify(material, doc, rows, "approve");
        second.quantity = new BigDecimal("2.00000001");
        assertThrows(BusinessException.class, () -> service.verify(material, doc, rows, "approve"));
        // 关闭超量限制仅取消上限，仍须校验实际来源。
        when(settings.get(ProcessingPolicies.LIMIT)).thenReturn(false);
        service.verify(material, doc, rows, "approve");
        second.spec = "150cm-改";
        assertThrows(BusinessException.class, () -> service.verify(material, doc, rows, "approve"));
        when(fields.canView("materialPlanLine", "spec")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.verify(material, doc, rows, "approve"));
    }

    /** 清除测试账号，避免线程复用污染下一测试。 */
    @AfterEach void clear() {
        RequestContextHolder.resetRequestAttributes();
        RequestUtil.remove();
    }

    /** 以相同尺寸与来源构造拆分行，按字符串保留十进制精度。 */
    private static CooperationLine row(String quantity) {
        var row = new CooperationLine();
        row.id = 11L;
        row.seq = 1;
        row.lineType = "OUTPUT";
        row.styleId = 13L;
        row.color = "蓝";
        row.size = "M";
        row.po = "海外";
        row.sourceLineId = 11L;
        row.quantity = new BigDecimal(quantity);
        row.price = BigDecimal.TEN;
        return row;
    }

    /** 实耗、损耗和退料共用同一笔已领数量，批次仅从真实来源继承。 */
    @Test void refundAndConsumptionShareOriginalIssue() {
        // 原领料十米，其他草稿已占四米。
        var original = row("10");
        original.lineType = "OUTPUT";
        original.styleId = null;
        original.materialId = 411L;
        original.stockId = 21L;
        original.sourceLineId = 12L;
        when(lines.selectList(any())).thenReturn(List.of(original));
        when(stock.visible(any())).thenReturn(true);
        var claim = row("5");
        claim.materialId = original.materialId;
        claim.styleId = null;
        claim.lossQuantity = BigDecimal.ONE;
        claim.stockId = 999L;
        service.verify(consume,doc,List.of(claim),"create");
        assertEquals(21L,claim.stockId);
        claim.lossQuantity = new BigDecimal("1.00000001");
        assertThrows(BusinessException.class, () -> service.verify(consume,doc,List.of(claim),"post"));
        // 冲销退料不能使已重新领料的上游行重新超额。
        claim.lossQuantity = null;
        when(quota.reserved(3L,1L)).thenReturn(List.of(row("11")));
        assertThrows(BusinessException.class, () -> service.verify(refund,doc,List.of(claim),"reverse"));
        doc.warehouseId = 2L;
        assertThrows(BusinessException.class, () -> service.verify(refund,doc,List.of(claim),"create"));
    }

    /** 原工单出现过领料流水即保留来源，冲销并作废也不能再改厂或换料。 */
    @Test void historicalIssuesKeepFactoryAndBom() {
        when(docs.hasIssueHistory(doc.id)).thenReturn(true);
        for (var kind : List.of(process, material)) {
            for (var action : List.of("unapprove", "delete", "update")) {
                assertThrows(BusinessException.class, () -> service.verify(kind, doc, List.of(row("1")), action));
            }
        }
    }

    /** 工单余量与生产余量取小，编辑时两层同时排除本单，失权时不再读取生产占用。 */
    @Test void receiptOptionsLimitByProductionAndCurrentDraft() {
        parent.status = "APPROVED";
        parent.productionId = 19L;
        parent.sourceId = null;
        var source = row("10");
        source.sourceLineId = null;
        source.productionLineId = 22L;
        when(lines.selectList(any())).thenReturn(List.of(source));
        var linked = new SupplyRecord();
        linked.sourceId = source.id;
        linked.orderId = parent.productionId;
        linked.productionId = source.productionLineId;
        linked.quantity = BigDecimal.TEN;
        var occupied = new SupplyRecord();
        occupied.productionId = linked.productionId;
        occupied.quantity = new BigDecimal("8.00000001");
        when(supply.receiptSources(parent.id,false)).thenReturn(List.of(linked));
        when(supply.finishedUsedBatch(any(),isNull(),isNull())).thenReturn(List.of(occupied));
        when(quota.reserved(2L,null)).thenReturn(List.of(row("6")));
        assertEquals("1.99999999",service.options(processin,"sourceLineId",null,parent.id).getFirst().get("available"));
        assertEquals("6",service.options(processin,"sourceLineId",null,parent.id,doc.id).getFirst().get("available"));
        verify(supply).finishedUsedBatch(eq(java.util.Set.of(22L)),isNull(),eq(doc.id));
        clearInvocations(supply);
        when(fields.canView(processin.resource,"available")).thenReturn(false);
        assertFalse(service.options(processin,"sourceLineId",null,parent.id).getFirst().containsKey("available"));
        when(fields.canView(processin.resource,"available")).thenReturn(true);
        when(references.label(process,"productionLineId",22L)).thenReturn(null);
        assertTrue(service.options(processin,"sourceLineId",null,parent.id).isEmpty());
        verifyNoInteractions(supply);
    }

    /** 退货与结算共用同一入库行 -> 可拆行但不能累计超量。 */
    @Test void sharedQuotaIncludesEverySplit() {
        for (var kind : List.of(processreturn, settle)) {
            service.verify(kind, doc, List.of(row("2.01"), row("3.99")), "update");
            assertThrows(BusinessException.class, () ->
                    service.verify(kind, doc, List.of(row("2.01"), row("3.99000001")), "approve"));
            assertThrows(BusinessException.class, () ->
                    service.verify(kind, doc, List.of(row("-1"), row("7")), "post"));
        }
    }

    /** 退货可用取两种额度的较小值 -> 编辑排除本退货单，不能忽略其他库存草稿。 */
    @Test void finishedReturnsShareInventoryButSettlementDoesNotConsumeStock() {
        // 已售三件，库存单据另预占两件，其他退货草稿占一件，本草稿占两件。
        when(supply.balance(11L)).thenReturn(BigDecimal.valueOf(7));
        when(supply.stockPending(11L, null)).thenReturn(BigDecimal.valueOf(2));
        when(supply.finishedReturnPending(11L, null)).thenReturn(BigDecimal.valueOf(3));
        when(supply.finishedReturnPending(11L, doc.id)).thenReturn(BigDecimal.ONE);
        for (var kind : List.of(buyreturn, processreturn)) {
            // 新建可退两件，编辑当前单最多四件；拆行不可绕过。
            assertEquals("2", service.options(kind, "sourceLineId", null, parent.id).getFirst().get("available"));
            service.verify(kind, doc, List.of(row("1.25"), row("2.75")), "update");
            for (String action : List.of("create", "update", "approve", "post")) {
                assertThrows(BusinessException.class, () ->
                        service.verify(kind, doc, List.of(row("1.25"), row("2.75000001")), action));
            }
        }
        // 结算仍以原入库可结额度为准，不能重复扣减销售量。
        service.verify(settle, doc, List.of(row("6")), "post");
    }

    /** 变更来源行、PO 或仓库均不能保留占用。 */
    @Test void mismatchedSnapshotOrWarehouseRejected() {
        var changed = row("1");
        changed.po = "其他";
        assertThrows(BusinessException.class, () -> service.verify(settle, doc, List.of(changed), "create"));
        changed.po = "海外";
        changed.sourceLineId = 12L;
        assertThrows(BusinessException.class, () -> service.verify(settle, doc, List.of(changed), "create"));
        doc.warehouseId = 8L;
        assertThrows(BusinessException.class, () -> service.verify(processreturn, doc, List.of(row("1")), "post"));
    }

    /** 原入库额度已经重新使用 -> 冲销失败，未再入库时允许冲销。 */
    @Test void reverseAfterReplacementIsBlocked() {
        when(quota.reserved(3L, 1L)).thenReturn(List.of(row("11")));
        assertThrows(BusinessException.class, () -> service.verify(processreturn, doc, List.of(row("1")), "reverse"));
        verify(docs).lock(3L);
        when(quota.reserved(3L, 1L)).thenReturn(List.of(row("10")));
        service.verify(processreturn, doc, List.of(row("1")), "reverse");
    }

    /** 外协入库过账取锁定加工单工序，冲销仍保留原判定，再次过账才按当前工序更新。 */
    @Test void wholeOutsourceIsCapturedOnlyOnReceiptPost() {
        // 由加工单指定工序，外协入库不接受客户端传来的整件判定。
        parent.status = "APPROVED";
        parent.sourceId = null;
        parent.warehouseId = null;
        parent.processId = 88L;
        var original = row("10");
        original.sourceLineId = null;
        when(lines.selectList(any())).thenReturn(List.of(original));
        when(references.wholeOutsourceAtPost(88L)).thenReturn(true, false);
        service.verify(processin, doc, List.of(row("1")), "approve");
        assertNull(doc.wholeOutsourceAtPost);
        service.verify(processin, doc, List.of(row("1")), "post");
        assertEquals(Boolean.TRUE, doc.wholeOutsourceAtPost);
        service.verify(processin, doc, List.of(row("1")), "reverse");
        assertEquals(Boolean.TRUE, doc.wholeOutsourceAtPost);
        verify(references).wholeOutsourceAtPost(88L);
        service.verify(processin, doc, List.of(row("1")), "post");
        assertEquals(Boolean.FALSE, doc.wholeOutsourceAtPost);
    }

    /** 只要有下游，即使不可见也不可撤销上游。 */
    @Test void hiddenChildrenAlsoBlockInvalidation() {
        when(docs.selectCount(any())).thenReturn(1L);
        for (String action : List.of("void", "delete", "reverse", "unapprove")) {
            assertThrows(BusinessException.class, () -> service.verify(processin, doc, List.of(row("1")), action));
        }
        verifyNoInteractions(quota);
    }

    /** 读到来源后若等待锁期间发生冲销 -> 不能沿用首次读取的已过账状态。 */
    @Test void statusIsRecheckedAfterWaitingForSourceLock() {
        // 另一事务先冲销，上游仍可见但不能结算。
        var reversed = new CooperationDocument();
        reversed.id = parent.id;
        reversed.status = "APPROVED";
        when(docs.selectOne(any())).thenReturn(parent, reversed);
        assertThrows(BusinessException.class, () -> service.verify(settle, doc, List.of(row("1")), "create"));
        verify(docs).lock(2L);
        verifyNoInteractions(quota);
    }

    /** 来源在原始建档范围之外 -> 不加锁、不取明细、不统计额度。 */
    @Test void hiddenSourceCannotBeLocked() {
        when(docs.selectOne(any())).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.verify(settle, doc, List.of(row("1")), "approve"));
        verify(docs, never()).lock(anyLong());
        verifyNoInteractions(lines, quota);
    }

    /** 仅有两侧查询权不能转单，隐藏明细组后标签也不可见。 */
    @Test void queryDoesNotGrantTransfer() {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of(settle.permission + "query", processin.permission + "query"));
        RequestUtil.setPermissionSource(() -> grants);
        assertEquals("QA-01", service.label(settle, "sourceId", 2L));
        assertThrows(BusinessException.class, () -> service.options(settle, "sourceLineId", null, 2L));
        assertThrows(BusinessException.class, () -> service.verify(settle, doc, List.of(row("1")), "update"));
        when(fields.canView(processin.resource, "lines")).thenReturn(false);
        assertNull(service.label(settle, "sourceLineId", 11L));
        verifyNoInteractions(quota);
    }

    /** 撤销字段权或仓库权 -> 无权值与标签不再回传。 */
    @Test void snapshotsAreFilteredOnBothSides() {
        when(fields.canView(processin.resource, "price")).thenReturn(false);
        when(fields.canView(settle.resource, "color")).thenReturn(false);
        when(quota.reserved(2L, null)).thenReturn(List.of(row("4")));
        var snapshot = service.options(settle, "sourceLineId", "第1行", 2L).getFirst();
        assertEquals("6", snapshot.get("available"));
        assertEquals("13", snapshot.get("styleId"));
        assertFalse(snapshot.containsKey("price"));
        assertFalse(snapshot.containsKey("color"));
        when(fields.canView(settle.resource, "available")).thenReturn(false);
        assertFalse(service.options(settle, "sourceLineId", null, 2L).getFirst().containsKey("available"));
        when(references.canSeeWarehouse(1L)).thenReturn(false);
        assertNull(service.label(settle, "sourceId", 2L));
        assertThrows(BusinessException.class, () -> service.verify(settle, doc, List.of(row("1")), "post"));
    }

    /** 已授予外协转单、来源及目标全列，单独撤销款号的款色或款码组 -> 快照与写入必须同时受限。 */
    @Test void productGroupsProtectSourceSnapshotsAndTransfer() {
        // 普通操作员有款号查询和两侧业务授权，唯独缺少指定分组查看。
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of(processin.permission + "query", processin.permission + "transfer",
                process.permission + "query", "product:item:query"));
        RequestUtil.setPermissionSource(() -> grants);
        parent.status = "APPROVED";
        parent.sourceId = null;
        parent.warehouseId = null;
        var original = row("10");
        original.sourceLineId = null;
        when(lines.selectList(any())).thenReturn(List.of(original));
        for (String key : List.of("color", "size")) {
            when(fields.canView("productItem", key + "s")).thenReturn(false);
            var option = service.options(processin, "sourceLineId", null, 2L).getFirst();
            assertFalse(option.containsKey(key));
            assertTrue(option.containsKey("color".equals(key) ? "size" : "color"));
            // 已隐藏的分组不能借关键词查询命中对应业务行。
            assertTrue(service.options(processin, "sourceLineId", "color".equals(key) ? "蓝" : "M", 2L).isEmpty());
            assertThrows(BusinessException.class, () -> service.verify(processin, doc, List.of(row("1")), "create"));
            when(fields.canView("productItem", key + "s")).thenReturn(true);
        }
        service.verify(processin, doc, List.of(row("1")), "create");
    }

    /** 单头与明细基础权独立，业务关键词必须在授权投影后匹配。 */
    @Test void onlySearchVisibleBusinessFields() {
        for (String text : List.of("授权档案", "海外", "蓝", "m", "qa-01", "第1行")) {
            assertEquals(1, service.options(settle, "sourceLineId", text, 2L).size());
        }
        // 不得通过行 ID 或价格反查该行。
        assertTrue(service.options(settle, "sourceLineId", "11", 2L).isEmpty());
        assertTrue(service.options(settle, "sourceLineId", "10", 2L).isEmpty());
        when(fields.canView(processin.resource, "po")).thenReturn(false);
        assertTrue(service.options(settle, "sourceLineId", "海外", 2L).isEmpty());
        when(fields.canView(processin.resource, "quantity")).thenReturn(false);
        assertTrue(service.visible(settle, "sourceId"));
        assertFalse(service.visible(settle, "sourceLineId"));
        when(fields.canView(processin.resource, "status")).thenReturn(false);
        assertFalse(service.visible(settle, "sourceId"));
    }

    /** 已关联生产行或上游外协行时，不能在来源撤权后用转单读取或复刻旧值。 */
    @Test void hiddenProductionOrOriginalSourceRejectsTheEntireRow() {
        // 先撤销入库单上游加工单的明细来源引用权。
        when(fields.canView(processin.resource, "sourceLineId")).thenReturn(false);
        assertTrue(service.options(settle, "sourceLineId", null, 2L).isEmpty());
        assertThrows(BusinessException.class, () -> service.verify(settle, doc, List.of(row("1")), "create"));
        when(fields.canView(processin.resource, "sourceLineId")).thenReturn(true);
        // 改用直接来自生产订单的加工行，只收回原始生产行的可见性。
        parent.status = "APPROVED";
        parent.productionId = 15L;
        parent.sourceId = null;
        parent.warehouseId = null;
        var original = row("10");
        original.sourceLineId = null;
        original.productionLineId = 17L;
        when(lines.selectList(any())).thenReturn(List.of(original));
        when(references.label(process, "productionLineId", 17L)).thenReturn(null);
        assertTrue(service.options(processin, "sourceLineId", null, 2L).isEmpty());
        assertThrows(BusinessException.class, () -> service.verify(processin, doc, List.of(row("1")), "update"));
    }

    /** 外购退货以及外协结算不能间接绕过根单的款号、PO、颜色与尺码权限。 */
    @Test void immutableDimensionsTraceRootPermissions() {
        for (var target : List.of(buyreturn, processreturn, settle)) {
            // 先单独收回原始单据的 PO 授权，入库单与退货单自己的字段保留全部权限。
            var root = target == buyreturn ? buy : process;
            when(fields.canView(root.resource, "po")).thenReturn(false);
            var option = service.options(target, "sourceLineId", null, 2L).getFirst();
            assertFalse(option.containsKey("po"));
            assertTrue(service.options(target, "sourceLineId", "海外", 2L).isEmpty());
            assertThrows(BusinessException.class, () -> service.verify(target, doc, List.of(row("1")), "update"));
            when(fields.canView(root.resource, "po")).thenReturn(true);
            // 撤销根单款号后，不能继续显示对应行的快照。
            when(fields.canView(root.resource, "styleId")).thenReturn(false);
            assertTrue(service.options(target, "sourceLineId", null, 2L).isEmpty());
            when(fields.canView(root.resource, "styleId")).thenReturn(true);
        }
    }

    /** 在工单上撤回原始生产明细授权 -> 退货历史回显、筛选快照和写入均不允许越权。 */
    @Test void nestedProductionLineMustRemainVisible() {
        var source = row("10");
        source.documentId = 3L;
        source.sourceLineId = null;
        source.productionLineId = 17L;
        parent.productionId = 15L;
        when(lines.selectById(12L)).thenReturn(source);
        assertNotNull(service.label(processreturn, "sourceLineId", 11L));
        when(references.label(process, "productionLineId", 17L)).thenReturn(null);
        assertNull(service.label(processreturn, "sourceLineId", 11L));
        assertTrue(service.options(processreturn, "sourceLineId", null, 2L).isEmpty());
        assertThrows(BusinessException.class, () -> service.verify(processreturn, doc, List.of(row("1")), "post"));
    }

    /** 列表与导出预载同一来源链，失权生产行必须缓存为不可见，禁止再次单行查询补回。 */
    @Test void projectionPreloadsOnlyAuthorizedChains() {
        // 仅初始化字段映射，不启动数据库或真实 HTTP 服务。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "cooperation-projection");
        TableInfoHelper.initTableInfo(assistant, CooperationDocument.class);
        TableInfoHelper.initTableInfo(assistant, CooperationLine.class);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        // 退货 -> 原入库 -> 工单 -> 已撤权的生产行。
        var root = new CooperationDocument();
        root.id = 3L;
        root.number = "QA-ROOT";
        root.productionId = 15L;
        var receipt = row("10");
        receipt.documentId = parent.id;
        receipt.sourceLineId = 12L;
        var output = row("10");
        output.id = 12L;
        output.documentId = root.id;
        output.sourceLineId = null;
        output.productionLineId = 17L;
        when(docs.selectList(any())).thenReturn(List.of(parent)).thenReturn(List.of(root));
        when(lines.selectList(any())).thenReturn(List.of(receipt)).thenReturn(List.of(output));
        when(references.label(process, "productionLineId", 17L)).thenReturn(null);
        service.preload(processreturn, List.of(doc), List.of(row("1")));
        assertEquals("QA-01", service.label(processreturn, "sourceId", 2L));
        assertNull(service.label(processreturn, "sourceLineId", 11L));
        verify(lines, never()).selectById(anyLong());
    }

    /** 同一工序的生产行分批累计 -> 原料行不参加产出件数。 */
    @Test void productionLineIsLockedAndGroupedByProcess() {
        doc.productionId = 88L;
        doc.sourceId = null;
        doc.processId = 6L;
        when(supply.lockOrder(88L)).thenReturn(88L);
        when(quota.productionAvailable(88L, 6L, 1L, true)).thenReturn(List.of(row("5")));
        var output = row("3");
        output.sourceLineId = null;
        output.productionLineId = 11L;
        var bom = row("100");
        bom.lineType = "BOM";
        bom.sourceLineId = null;
        service.verify(process, doc, List.of(output, bom), "update");
        verify(supply).lockOrder(88L);
        assertThrows(BusinessException.class, () -> service.verify(process, doc, List.of(output, output), "approve"));
        // 预览按同一工序，但不持写锁、不排除历史占用。
        when(quota.productionAvailable(88L, 6L, null, false)).thenReturn(List.of(row("2")));
        Map<String, Object> option = new HashMap<>(Map.of("value", "11", "quantity", "5"));
        service.productionAvailability(88L, 6L, List.of(option));
        assertEquals("2", option.get("available"));
    }

    private MpsLine mpsLine() {
        var line = new MpsLine();
        line.id = 51L;
        line.productionLineId = 11L;
        line.quantity = new BigDecimal("6");
        line.itemId = 13L;
        return line;
    }

    /** 已审外协的生产单即使暂停接单，撤审及释放也要按历史来源权限而非新增条件判断。 */
    @Test void releasingClaimsLocksHistoricalMpsWithoutCheckingActiveStatus() {
        var notices = mock(com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao.class);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "noticeDocuments", notices);
        doc.sourceId = null;
        doc.productionId = 88L;
        doc.mpsId = 90L;
        var output = row("1");
        output.sourceLineId = null;
        output.productionLineId = 11L;
        output.mpsLineId = 51L;
        for (var action : List.of("unapprove", "void", "delete")) {
            doc.status = "unapprove".equals(action) ? "APPROVED" : "DRAFT";
            service.verify(process, doc, List.of(output), action);
        }
        verify(references, times(3)).lockMpsHistory(doc);
        verify(references, never()).execution(anyLong(), anyLong(), anyBoolean());
    }

    @Test void mpsRestrictsLinesAndExcludesCurrentClaim() {
        var line = mpsLine();
        var used = row("4");
        used.id = 51L;
        var output = row("2");
        output.productionLineId = 11L;
        output.sourceLineId = null;
        when(references.execution(eq(90L), eq(88L), anyBoolean())).thenReturn(List.of(line));
        when(quota.mpsUsed(88L, 90L, 6L, 1L)).thenReturn(List.of(used));
        var choices = service.mpsOptions(88L, 90L, 6L, List.of(
                new HashMap<>(Map.of("value", "11", "available", "5")),
                new HashMap<>(Map.of("value", "12", "available", "5"))), 1L, List.of(line));
        assertEquals(1, choices.size());
        assertEquals("2", choices.getFirst().get("available"));
        when(supply.lockOrder(88L)).thenReturn(88L);
        when(quota.productionAvailable(88L, 6L, 1L, true)).thenReturn(List.of(row("5")));
        doc.sourceId = null;
        doc.productionId = 88L;
        doc.processId = 6L;
        doc.mpsId = 90L;
        service.verify(process, doc, List.of(output), "update");
        assertEquals(51L, output.mpsLineId);
        assertThrows(BusinessException.class, () -> service.verify(process, doc, List.of(output, output), "update"));
        output.mpsLineId = 52L;
        assertThrows(BusinessException.class, () -> service.verify(process, doc, List.of(output), "approve"));
        output.productionLineId = 12L;
        assertThrows(BusinessException.class, () ->
                CooperationAllocation.bindMps(List.of(output), List.of(line), List.of(), true));
    }

    /** 三套各需两件，已加工一件后可再加工五件。整套直转和其他子件都不能占用本配码。 */
    @Test void childUsesItsOwnPieceCountAndBlocksWholeSuit() {
        var child = mpsLine();
        child.setItemId = 72L;
        child.piecesPerSet = 2;
        var used = row("1");
        used.id = child.id;
        when(references.execution(90L, 88L, true)).thenReturn(List.of(child));
        when(references.splitProductionLines(Set.of(11L))).thenReturn(Set.of(11L));
        when(quota.mpsUsed(88L, 90L, 6L, 1L)).thenReturn(List.of(used));
        when(supply.lockOrder(88L)).thenReturn(88L);
        when(quota.productionAvailable(88L, 6L, 1L, true)).thenReturn(List.of(row("3")));
        var options = service.mpsOptions(88L, 90L, 6L, List.of(new HashMap<>(Map.of("value", "11", "available", "3"))),
                1L, List.of(child));
        assertEquals("5", options.getFirst().get("available"));
        doc.sourceId = null;
        doc.productionId = 88L;
        doc.processId = 6L;
        doc.mpsId = 90L;
        var output = row("5");
        output.sourceLineId = null;
        output.productionLineId = 11L;
        service.verify(process, doc, List.of(output), "update");
        assertEquals(51L, output.mpsLineId);
        output.quantity = BigDecimal.valueOf(6);
        assertThrows(BusinessException.class, () -> service.verify(process, doc, List.of(output), "approve"));
        output.quantity = BigDecimal.ONE;
        output.styleId = 99L;
        assertThrows(BusinessException.class, () -> service.verify(process, doc, List.of(output), "update"));
        doc.mpsId = null;
        output.styleId = child.setItemId;
        assertThrows(BusinessException.class, () -> service.verify(process, doc, List.of(output), "update"));
    }

    /** 原单三套。两个子件工序和自制共用同一配码，按实际件数入库且不可换用同色同码的其他规格。 */
    @Test void childReceiptRequiresAssignedSkuAndIgnoresSiblingReceipts() {
        var child = mpsLine();
        child.setItemId = 72L;
        child.childSkuId = 61L;
        child.piecesPerSet = 2;
        parent.status = "APPROVED";
        parent.sourceId = null;
        parent.productionId = 88L;
        parent.mpsId = 90L;
        var original = row("6");
        original.sourceLineId = null;
        original.mpsLineId = child.id;
        original.productionLineId = child.productionLineId;
        when(lines.selectList(any())).thenReturn(List.of(original));
        var source = new SupplyRecord();
        source.sourceId = original.id;
        source.orderId = parent.productionId;
        source.productionId = child.productionLineId;
        source.quantity = BigDecimal.valueOf(3);
        when(supply.receiptSources(2L, false)).thenReturn(List.of(source));
        when(supply.lockOrder(88L)).thenReturn(88L);
        when(references.execution(eq(90L), eq(88L), anyBoolean())).thenReturn(List.of(child));
        when(references.receiptSkus(any())).thenReturn(Map.of(61L, "子款规格"));
        when(quota.reserved(2L, 1L)).thenReturn(List.of());
        var prior = row("1");
        prior.id = child.id;
        when(quota.mpsReceived(Set.of(51L), null, 1L)).thenReturn(List.of(prior));
        var option = service.options(processin, "sourceLineId", "", 2L, 1L).getFirst();
        assertEquals("5", option.get("available"));
        assertEquals("61", option.get("skuId"));
        assertEquals("子款规格", option.get("skuName"));
        var receipt = row("5");
        receipt.skuId = child.childSkuId;
        service.verify(processin, doc, List.of(receipt), "post");
        receipt.quantity = BigDecimal.valueOf(6);
        assertThrows(BusinessException.class, () -> service.verify(processin, doc, List.of(receipt), "create"));
        receipt.quantity = BigDecimal.ONE;
        receipt.skuId = 62L;
        assertThrows(BusinessException.class, () -> service.verify(processin, doc, List.of(receipt), "post"));
        verify(supply, never()).finishedUsedBatch(any(), any(), any());
        when(references.receiptSkus(any())).thenReturn(Map.of());
        assertFalse(service.options(processin, "sourceLineId", "", 2L, 1L).getFirst().containsKey("skuId"));
    }

    /** 已退的一件被自制入库再次使用时，即使工序和生产行仍有空间，也不能冲销退货。 */
    @Test void reversalRestoresMpsQuotaOnlyIfNoReplacementReceipt() {
        var work = new CooperationDocument();
        work.id = 3L;
        work.productionId = 88L;
        work.mpsId = 90L;
        work.number = "QA-MPS";
        work.status = "APPROVED";
        var output = lines.selectById(12L);
        output.id = 12L;
        output.productionLineId = 11L;
        output.mpsLineId = 51L;
        var receipt = lines.selectById(11L);
        var source = new SupplyRecord();
        source.sourceId = 11L;
        source.productionId = 11L;
        source.orderId = 88L;
        source.quantity = BigDecimal.TEN;
        when(supply.receiptSources(2L, true)).thenReturn(List.of(source));
        when(supply.lockOrder(88L)).thenReturn(88L);
        when(references.execution(90L, 88L, true)).thenReturn(List.of(mpsLine()));
        var total = row("6");
        total.id = 51L;
        when(quota.mpsReceived(Set.of(51L), null, null)).thenReturn(List.of(total));
        for (int net : List.of(6, 5)) {
            total.quantity = BigDecimal.valueOf(net);
            // 锁前、锁后取入库单，再回查加工单。退货额度与制单配码都按加工行复核。
            when(docs.selectOne(any())).thenReturn(parent, parent, work);
            when(lines.selectList(any())).thenReturn(List.of(output)).thenReturn(List.of(receipt)).thenReturn(List.of(output));
            if (net == 6) {
                assertThrows(BusinessException.class, () -> service.verify(processreturn, doc, List.of(row("1")), "reverse"));
            } else {
                service.verify(processreturn, doc, List.of(row("1")), "reverse");
            }
        }
        verify(quota, times(2)).mpsReceived(Set.of(51L), null, null);
    }

    @Test void mpsNetReceiptsShareLimitAndRespectSourceRevocation() {
        var line = mpsLine();
        parent.status = "APPROVED";
        parent.mpsId = 90L;
        parent.productionId = 88L;
        parent.sourceId = null;
        var original = row("10");
        original.sourceLineId = null;
        original.mpsLineId = 51L;
        original.productionLineId = 11L;
        when(lines.selectList(any())).thenReturn(List.of(original));
        var src = new SupplyRecord();
        src.sourceId = 11L;
        src.productionId = 11L;
        src.orderId = 88L;
        src.quantity = BigDecimal.TEN;
        when(supply.receiptSources(2L, false)).thenReturn(List.of(src));
        when(supply.lockOrder(88L)).thenReturn(88L);
        when(references.execution(eq(90L), eq(88L), anyBoolean())).thenReturn(List.of(line));
        var prior = row("4");
        prior.id = 51L;
        when(quota.mpsReceived(Set.of(51L), null, 1L)).thenReturn(List.of(prior));
        var options = service.options(processin, "sourceLineId", "", 2L, 1L);
        assertEquals("2", options.getFirst().get("available"));
        service.verify(processin, doc, List.of(row("2")), "post");
        assertThrows(BusinessException.class, () -> service.verify(processin, doc, List.of(row("1"), row("2")), "create"));
        when(references.label(process, "mpsId", 90L)).thenReturn(null);
        assertTrue(service.options(processin, "sourceLineId", "", 2L).isEmpty());
        assertThrows(BusinessException.class, () -> service.verify(processin, doc, List.of(row("1")), "post"));
    }

    /** 材料领用只能引用对应类别的用料，不能跨成品或跨面辅料。 */
    @Test void issueSeparatesBomAndMaterialKind() {
        parent.status = "APPROVED";
        parent.warehouseId = null;
        var material = row("9");
        material.materialId = 15L;
        material.sourceLineId = null;
        material.spec = "150cm";
        material.styleId = null;
        when(lines.selectList(any())).thenReturn(List.of(material));
        var pick = row("4");
        pick.materialId = 15L;
        pick.spec = "150cm";
        assertThrows(BusinessException.class, () -> service.verify(fabricpick, doc, List.of(pick), "create"));
        material.lineType = "BOM";
        service.verify(fabricpick, doc, List.of(pick), "create");
        assertEquals(1, service.options(fabricpick, "sourceLineId", "授权档案", 2L).size());
        assertEquals(1, service.options(fabricpick, "sourceLineId", "150CM", 2L).size());
        when(fields.canView(process.resource, "spec")).thenReturn(false);
        assertTrue(service.options(fabricpick, "sourceLineId", "150CM", 2L).isEmpty());
        when(fields.canView(process.resource, "spec")).thenReturn(true);
        when(references.label(accessorypick, "materialId", 15L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.verify(accessorypick, doc, List.of(pick), "create"));
        pick.spec = "120cm";
        assertThrows(BusinessException.class, () -> service.verify(fabricpick, doc, List.of(pick), "create"));
    }
}
