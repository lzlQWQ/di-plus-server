package com.diluxue.diplus.boot.module.business.notice.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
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
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.controller.admin.NoticeController.OptionQuery;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeSourceDao;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanVO;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.order.service.impl.OrderBomPolicies;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.notice.service.NoticeKind.fabric;
import static java.math.BigDecimal.ONE;
import static java.math.BigDecimal.TEN;
import static java.math.BigDecimal.ZERO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证来源权限、跨模块余额、编辑加回、制单分批及撤权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class NoticeSourceTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final OrderLineDao details = mock(OrderLineDao.class);
    private final ProductionBomDao bom = mock(ProductionBomDao.class);
    private final MaterialPlanService plans = mock(MaterialPlanService.class);
    private final MpsService mps = mock(MpsService.class);
    private final CooperationDocumentDao cooperation = mock(CooperationDocumentDao.class);
    private final CooperationLineDao lines = mock(CooperationLineDao.class);
    private final CooperationAllocationDao allocations = mock(CooperationAllocationDao.class);
    private final MaterialItemDao materials = mock(MaterialItemDao.class);
    private final NoticeSourceDao usage = mock(NoticeSourceDao.class);
    private final AutomationService automation = mock(AutomationService.class);
    private final MaterialPlanVO header = new MaterialPlanVO();
    /** 本次测试只模拟来源 DAO 与当前账号，使用实际的通知来源服务。 */
    private final NoticeSource service = new NoticeSource(fields, mock(DataScopeOperations.class), orders,
            details, bom, plans, mps, cooperation, lines, mock(CooperationReferences.class),
            allocations, materials, usage, automation, mock(NoticeIndependent.class));
    /** 生产订单 7 分配给制单 8，通知 2 正在编辑。 */
    private final NoticeDocument doc = new NoticeDocument();

    /** 初始化无数据库测试用的实体元数据 -> 允许真实 Lambda 字段解析。 */
    @BeforeAll static void metadata() {
        // 不替换集成测试已建好的元数据。
        for (var type : List.of(TradeOrderEntity.class, OrderLineEntity.class, ProductionBomEntity.class,
                MaterialItemEntity.class, CooperationDocument.class, CooperationLine.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                // 单测只使用实体字段映射，不会触发真实连接。
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    /** 建立同一物料的生产行和 BOM 行 -> 固定原序号用于精确标签校验。 */
    @BeforeEach void prepare() {
        // 标准场景允许操作，拒绝场景独立撤权。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 本通知和来源上下文。
        doc.id = 2L;
        doc.sourceType = "plan";
        doc.sourceId = 7L;
        doc.mpsId = 8L;
        // 生产单与制单按同一条生产行关联。
        var source = new TradeOrderEntity();
        source.setId(7L);
        source.setOrderNo("MO-TEST");
        when(orders.selectPage(any(), any())).thenReturn(new Page<TradeOrderEntity>().setRecords(List.of(source)));
        when(usage.lockPlan(7L)).thenReturn(7L);
        // 授权物料名称。
        var material = new MaterialItemEntity();
        material.setId(9L);
        material.setCode("M01");
        material.setName("棉");
        when(materials.selectList(any())).thenReturn(List.of(material));
        // 当前可见行并非实际第一行。
        var line = new OrderLineEntity();
        line.setId(10L);
        line.setPositionNo(3);
        when(details.selectList(any())).thenReturn(List.of(line));
        var row = new ProductionBomEntity();
        row.setId(11L);
        row.setPositionNo(5);
        when(bom.selectList(any())).thenReturn(List.of(row));
        // 计划总量十，制单下达四。
        var demand = new MaterialPlanLineVO();
        demand.setAccessoryFlag(false);
        demand.setItemId(9L);
        demand.setSourceBomId(11L);
        demand.setSourceLineIds(List.of("10"));
        demand.setPlannedQty(TEN);
        demand.setSpec("S");
        demand.setColorCode("C01");
        demand.setColor("天蓝");
        when(automation.get(OrderBomPolicies.APPROVAL)).thenReturn(false);
        header.setLines(List.of(demand));
        var page = new PageResult<MaterialPlanVO>();
        page.setList(List.of(header));
        when(plans.queryPage(any())).thenReturn(page);
        when(mps.source(eq(8L), anyBoolean())).thenReturn(new MpsService.Source(8L, "ZD-TEST", 7L,
                List.of(new MpsService.Bom(11L, 10L, new BigDecimal("4")))));
        // 其他有效通知及下游领料占五，本制单占一。
        when(usage.occupied(7L, null, 2L)).thenReturn(List.of(booked("5")));
        when(usage.occupied(7L, 8L, 2L)).thenReturn(List.of(booked("1")));
    }

    /** 组装与原需求相同的来源键 -> 设置汇总占用。 */
    private NoticeLine booked(String quantity) {
        // 不提供任何实际下游单号。
        var used = new NoticeLine();
        used.styleLineId = 10L;
        used.bomId = 11L;
        used.quantity = new BigDecimal(quantity);
        return used;
    }

    /** 清除测试用户 -> 避免线程共享授权。 */
    @AfterEach void clear() {
        // 管理员模拟身份仅在本测试有效。
        RequestUtil.remove();
    }

    /** 先锁原订单再锁制单 -> 分批可领量不得超过该制单或整单剩余。 */
    @Test void batchCannotBypassEitherLimit() {
        // 有效制单剩余三，少于订单剩余五。
        var row = service.load(fabric, doc, true).rows().get("7/11/10");
        assertEquals(new BigDecimal("3"), row.remaining());
        assertEquals("MO-TEST · 第3行 · 用料5", row.label());
        assertEquals("C01", row.color());
        assertEquals("天蓝", row.colorName());
        // 核查来源串行顺序。
        var sequence = inOrder(usage, mps);
        sequence.verify(usage).lockPlan(7L);
        sequence.verify(mps).source(8L, true);
        // 其他未绑定制单的领料仍占总额。
        when(usage.occupied(7L, null, 2L)).thenReturn(List.of(booked("9")));
        assertEquals(ONE, service.load(fabric, doc, true).rows().get("7/11/10").remaining());
        assertEquals(ZERO, NoticeSource.remaining(TEN, TEN, TEN, ZERO));
    }

    /** 开启审核时只允许逐行已审或整单已审来源，授权撤回不能被当作免审。 */
    @Test void requireReviewedDemandWhenChoosingOrSavingButKeepHistory() {
        when(automation.get(OrderBomPolicies.APPROVAL)).thenReturn(true);
        var query = new OptionQuery("demand", "plan", 7L, 8L, null, null, null, 2L);
        var line = header.getLines().getFirst();
        header.setApproved(false);
        line.setApproved(false);
        assertTrue(service.options(fabric, query).isEmpty());
        assertTrue(service.load(fabric, doc, true).rows().isEmpty());
        assertTrue(service.load(fabric, doc, false).rows().containsKey("7/11/10"));
        // 同一制单上的需求已审后可读，保存前撤审仍会在锁内拒绝。
        line.setApproved(true);
        assertEquals("3", service.options(fabric, query).getFirst().get("remaining"));
        line.setApproved(false);
        doc.lines = List.of(booked("1"));
        var changed = service.load(fabric, doc, true);
        assertThrows(BusinessException.class, () -> NoticeService.validateLines(doc, changed));
        when(fields.canView("materialPlanLine", "approved")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.options(fabric, query));
        // 历史整单审核不强求逐行状态查看，仍须核实单头审核权。
        header.setApproved(true);
        assertTrue(service.load(fabric, doc, true).rows().containsKey("7/11/10"));
        when(fields.canView("materialPlan", "approvalRequired")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.load(fabric, doc, true));
        when(automation.get(OrderBomPolicies.APPROVAL)).thenReturn(false);
        assertTrue(service.load(fabric, doc, true).rows().containsKey("7/11/10"));
    }

    /** 无制单的辅料通知也按计划审批，但不放宽另一物料类别的候选。 */
    @Test void accessorySourceUsesTheSameReviewGateWithoutUsingAnotherBatch() {
        doc.mpsId = null;
        var line = header.getLines().getFirst();
        line.setAccessoryFlag(true);
        line.setApproved(false);
        when(automation.get(OrderBomPolicies.APPROVAL)).thenReturn(true);
        assertTrue(service.load(NoticeKind.accessory, doc, true).rows().isEmpty());
        line.setApproved(true);
        assertEquals(new BigDecimal("5"), service.load(NoticeKind.accessory, doc, true).rows().get("7/11/10").remaining());
        assertTrue(service.load(fabric, doc, true).rows().isEmpty());
        verifyNoInteractions(mps);
    }

    /** 映射不连数据库。核对生产通知的接管状态和计划逆向所需的待过账领料范围。 */
    @Test void pendingClaimsOnlyIncludeUntransferredNoticesAndOpenIssues() throws Exception {
        var config = new MybatisConfiguration();
        String path = "mapper/business/notice/NoticeSourceDao.xml";
        try (var input = org.apache.ibatis.io.Resources.getResourceAsStream(path)) {
            new org.apache.ibatis.builder.xml.XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement(NoticeSourceDao.class.getName() + ".pendingIssues");
        var query = statement.getBoundSql(java.util.Map.of("order", 7L));
        var sql = query.getSql();
        assertTrue(sql.contains("d.source_type='plan'") && sql.contains("d.source_id=?"));
        assertTrue(sql.contains("d.status IN ('DRAFT','APPROVED','ALLOCATED')"));
        assertTrue(sql.contains("s.order_id=?") && sql.contains("s.kind='Issue'"));
        assertTrue(sql.contains("s.status IN ('DRAFT','APPROVED')"));
        assertFalse(sql.contains("TRANSFERRED") || sql.contains("POSTED"));
        assertEquals(2, query.getParameterMappings().size());
    }

    /** 制单行与计划不一致 -> 拒绝跨批使用，禁止兜底成整单余量。 */
    @Test void missingOrForeignBatch() {
        // 同订单的其他制单行并不覆盖本需求。
        when(mps.source(8L, true)).thenReturn(new MpsService.Source(8L, "OTHER", 7L, List.of()));
        assertTrue(service.load(fabric, doc, true).rows().isEmpty());
        // 来自其他订单的制单不能伪造关联。
        when(mps.source(8L, true)).thenReturn(new MpsService.Source(8L, "OTHER", 88L, List.of()));
        assertThrows(BusinessException.class, () -> service.load(fabric, doc, true));
    }

    /** 无权生产单不可锁定 -> 来源字段撤权后拒绝计划明细，通知单自身字段撤权后选项不暴露。 */
    @Test void restrictedOrderAndFields() {
        // 受限来源查询无行。
        when(orders.selectPage(any(), any())).thenReturn(new Page<TradeOrderEntity>());
        assertThrows(BusinessException.class, () -> service.load(fabric, doc, true));
        verify(usage, never()).lockPlan(any());
        // 未授权数量时不能由候选余量推测。
        when(fields.canView("noticeFabric", "quantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.options(fabric,
                new OptionQuery("demand", "plan", 7L, null, null, null, null, null)));
    }

    /** 候选项独立隐藏规格列 -> 原用量维度撤权后禁止选单。 */
    @Test void selectorRedactsNoticeFieldAndRequiresSourceDimensions() {
        // 只裁剪目标字段，不把隐藏列作为搜索文本。
        when(fields.canView("noticeFabric", "spec")).thenReturn(false);
        var query = new OptionQuery("demand", "plan", 7L, null, null, null, null, null);
        assertFalse(service.options(fabric, query).getFirst().containsKey("spec"));
        // 原计划规格不可见时禁止错误地把所有批次视作匹配。
        when(fields.canView("materialPlanLine", "spec")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.options(fabric, query));
    }

    /** 制单撤审不影响已作废通知查看，回显不能推导本批可领数。 */
    @Test void voidedSourceUsesHistoryWithoutCreatingQuota() {
        // 历史制单只提供有权查看的单号，不带用量。
        doc.status = "VOID";
        when(mps.historySource(8L)).thenReturn(new MpsService.Source(8L, "ZD-TEST", 7L, List.of()));
        assertEquals("ZD-TEST", service.header(fabric, doc).mpsLabel());
        assertEquals(ZERO, service.load(fabric, doc, false).rows().get("7/11/10").remaining());
        // 历史标签和展示不需要尚可领用的制单。
        verify(mps, never()).source(anyLong(), anyBoolean());
    }

    /** 查询权允许看历史来源 -> 严格区分面辅入口、转单权限及来源白名单。 */
    @Test void ordinaryQueryDoesNotGrantTransferOrCrossArchiveAccess() {
        // 仅有面料查询、生产单查询、计划查询三项授权。
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of("notice:fabric:query", "order:materialplan:query", "order:productionorder:query"));
        RequestUtil.setPermissionSource(() -> grants);
        doc.mpsId = null;
        // 在已有业务范围内可读主单标签。
        assertEquals("MO-TEST", service.header(fabric, doc).label());
        // 只读来源不可转用，不能用面料授权查询辅料。
        assertThrows(BusinessException.class, () -> service.options(fabric,
                new OptionQuery("sourceId", "plan", null, null, null, null, null, null)));
        assertThrows(BusinessException.class, () -> service.header(NoticeKind.accessory, doc));
        // 外协非根单也不能成为来源。
        assertThrows(BusinessException.class, () -> service.requireSource(fabric, "processin", 7L));
        verifyNoInteractions(usage, cooperation);
    }

    /** 等待来源锁期间发生撤审 -> 锁后必须重读原范围，禁止使用之前的选项。 */
    @Test void revokedDuringLockIsRejectedBeforeAllocating() {
        // 读取候选时仍有权，获得锁后已不可见。
        var before = new Page<TradeOrderEntity>().setRecords(List.of(new TradeOrderEntity()));
        when(orders.selectPage(any(), any())).thenReturn(before).thenReturn(new Page<TradeOrderEntity>());
        // 不能进一步加载制单、物料或占用。
        assertThrows(BusinessException.class, () -> service.load(fabric, doc, true));
        verify(usage).lockPlan(7L);
        verifyNoInteractions(plans, mps, materials);
    }

    /** 部分来源不可见时允许用其他授权单号查询，制单必须另有生产订单权限。 */
    @Test void sourceHeaderRequiresAnAuthorizedOrigin() {
        when(fields.canView("materialPlan", "orderNo")).thenReturn(false);
        service.requireHeaderAccess(fabric, false);
        assertThrows(BusinessException.class, () -> service.requireHeaderAccess(fabric, true));
        when(fields.canView("cooperationProcess", "number")).thenReturn(false);
        when(fields.canView("cooperationMaterial", "number")).thenReturn(false);
        // 原三类来源均不可见时，仍能按获授权的库存或款号来源筛选。
        service.requireHeaderAccess(fabric, false);
        when(fields.canView("productItem", "materials")).thenReturn(false);
        service.requireHeaderAccess(fabric, false);
        // 库存和款号领用都必须能查看原仓及其他出库，最后一类撤权后也不能查询表头。
        when(fields.canView("stockOtherout", "status")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.requireHeaderAccess(fabric, false));
        when(fields.canView("stockOtherout", "status")).thenReturn(true);
        when(fields.canView("basicWarehouse", "code")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.requireHeaderAccess(fabric, false));
        when(fields.canView("basicWarehouse", "code")).thenReturn(true);
        service.requireHeaderAccess(fabric, false);
        assertThrows(BusinessException.class, () -> service.requireHeaderAccess(fabric, true));
    }

    /** 批量单据有同一生产来源 -> 严格排除撤权、串单和其他档案记录。 */
    @Test void headerBatchKeepsOnlyVisiblePairs() {
        doc.kind = "fabric";
        // 普通通知保留单号，只有绑定制单的通知需要跨模块授权。
        var plain = new NoticeDocument();
        plain.kind = "fabric";
        plain.sourceType = "plan";
        plain.sourceId = 7L;
        plain.id = 3L;
        // 不可见生产单不查询对应制单。
        var hidden = new NoticeDocument();
        hidden.kind = "fabric";
        hidden.sourceType = "plan";
        hidden.sourceId = 100L;
        hidden.mpsId = 101L;
        hidden.id = 4L;
        // 同表跨入口混入的记录不参与返回。
        var other = new NoticeDocument();
        other.kind = "accessory";
        other.sourceType = "plan";
        other.sourceId = 7L;
        other.id = 5L;
        var documents = List.of(doc, plain, hidden, other);
        // 一批只查一次生产范围和制单范围。
        when(mps.historySources(Set.of(8L))).thenReturn(Map.of(8L, new MpsService.Source(8L, "ZD", 7L, List.of())));
        assertEquals(Set.of(2L, 3L), service.headers(fabric, documents).keySet());
        verify(orders, times(1)).selectPage(any(), any());
        verify(mps, times(1)).historySources(Set.of(8L));
        // 串单或者字段撤权时，只有未绑定制单的通知仍显示来源。
        when(mps.historySources(Set.of(8L))).thenReturn(Map.of(8L, new MpsService.Source(8L, "ZD", 9L, List.of())));
        assertEquals(Set.of(3L), service.headers(fabric, documents).keySet());
        when(fields.canView("noticeFabric", "mpsId")).thenReturn(false);
        assertEquals(Set.of(3L), service.headers(fabric, documents).keySet());
        verify(mps, times(2)).historySources(anySet());
    }

    /** 外协共享领退量包含当前编辑通知 -> 仅加回同源旧值后再判断可领。 */
    @Test void ownCooperationNoticeAddedBackOnce() {
        doc.sourceType = "process";
        doc.mpsId = null;
        // 当前人能查看并操作的外协单。
        var parent = new CooperationDocument();
        parent.id = 7L;
        parent.number = "WX-TEST";
        when(cooperation.selectPage(any(), any())).thenReturn(new Page<CooperationDocument>().setRecords(List.of(parent)));
        when(cooperation.lock(7L)).thenReturn(7L);
        // 外协总用料十，含本单在内已占五。
        var material = new CooperationLine();
        material.id = 18L;
        material.seq = 2;
        material.materialId = 9L;
        material.quantity = TEN;
        when(lines.selectList(any())).thenReturn(List.of(material));
        var claim = new CooperationLine();
        claim.id = 18L;
        claim.quantity = new BigDecimal("5");
        when(allocations.reserved(7L, null)).thenReturn(List.of(claim));
        // 本通知原值二，加回后可领七。
        var original = booked("2");
        original.sourceLineId = 18L;
        when(usage.original(7L, 2L)).thenReturn(List.of(original));
        assertEquals(new BigDecimal("7"), service.load(fabric, doc, true).rows().get("18").remaining());
        // 物料档案撤权后标识、用量均不展示。
        when(materials.selectList(any())).thenReturn(List.of());
        assertTrue(service.load(fabric, doc, true).rows().isEmpty());
    }
}
