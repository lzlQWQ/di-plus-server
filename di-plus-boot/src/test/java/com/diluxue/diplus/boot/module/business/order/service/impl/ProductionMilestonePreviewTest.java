package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.period.dao.ApsPeriodDao;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.period.service.ApsPeriodService;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.order.controller.admin.FabricPurchaseController;
import com.diluxue.diplus.boot.module.business.order.controller.admin.ProductionOrderController;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMeasurementDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionRatioPlanDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemColorVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockSkuCatalog;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMilestonePreviewDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMilestoneUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.TradeOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionMilestoneEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestonePreviewVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.ProductionMilestoneVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderExcelVO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 生产订单按交期试算预览、锁内重算复验、三步防撞落库与来源周期可见性隔离单元测试。
 *
 * @author lzl
 * @since 2026/12/28
 */
class ProductionMilestonePreviewTest {

    private final DemandLedger demand = mock(DemandLedger.class);
    private final TradeOrderDao orders = mock(TradeOrderDao.class);
    private final OrderLineDao lines = mock(OrderLineDao.class);
    private final PurchaseSettlement settlement = mock(PurchaseSettlement.class);
    private final ProductionSourceBinding bindings = mock(ProductionSourceBinding.class);
    private final ProductionAdjustmentHistory adjustments = mock(ProductionAdjustmentHistory.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final BizNoUtil numbers = mock(BizNoUtil.class);
    private final OrderReferences refs = mock(OrderReferences.class);
    /** 复用真实订单保存流程，隔离主款策略本身的数据库读取。 */
    private final ProductItemPolicyService itemPolicy = mock(ProductItemPolicyService.class);
    private final UserService users = mock(UserService.class);
    private final UserDao userDao = mock(UserDao.class);
    private final PageDesignService pageFields = mock(PageDesignService.class);

    private final ProductionBomDao bomDao = mock(ProductionBomDao.class);
    private final ProductionMeasurementDao measurementDao = mock(ProductionMeasurementDao.class);
    private final ProductionRatioPlanDao ratioPlanDao = mock(ProductionRatioPlanDao.class);
    private final ProductionMilestoneDao milestoneDao = mock(ProductionMilestoneDao.class);

    private final ApsPeriodService apsPeriodService = mock(ApsPeriodService.class);
    private final ApsPeriodDao apsPeriodDao = mock(ApsPeriodDao.class);
    private final ApsWorkflowDao apsWorkflowDao = mock(ApsWorkflowDao.class);
    private final ApsNodeDao apsNodeDao = mock(ApsNodeDao.class);
    private final ApsNodeService apsNodeService = mock(ApsNodeService.class);

    private ProductionSnapshots snapshots;
    private TradeOrderServiceImpl service;

    @BeforeAll
    static void initMybatisLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(assistant, OrderLineEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductionMilestoneEntity.class);
        TableInfoHelper.initTableInfo(assistant, ApsPeriodEntity.class);
        TableInfoHelper.initTableInfo(assistant, ApsWorkflowEntity.class);
        TableInfoHelper.initTableInfo(assistant, ApsNodeEntity.class);
    }

    @BeforeEach
    void setup() throws Exception {
        bindProductionController();
        setUserPermissions(false, List.of(
                ApsPeriodEntity.PERM_ORDER_APS_SELECT,
                ApsPeriodEntity.PERM_ORDER_MILESTONE_PREVIEW,
                ApsPeriodEntity.PERM_QUERY,
                ApsWorkflowEntity.PERM_QUERY,
                ApsNodeEntity.PERM_QUERY));

        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.submitted(any(), anyString())).thenAnswer(inv -> {
            Set<String> props = RequestUtil.getSubmittedProperties(inv.getArgument(0));
            return props != null && props.contains(inv.getArgument(1));
        });
        when(fields.merge(any(), any())).thenAnswer(inv -> mergeBySubmittedProperties(inv.getArgument(0), inv.getArgument(1)));

        when(scopes.read(any(LambdaQueryWrapper.class), any(), any())).thenAnswer(inv -> inv.getArgument(0));
        when(scopes.query(any(LambdaQueryWrapper.class), any(), any())).thenAnswer(inv -> inv.getArgument(0));
        when(scopes.update(any(LambdaUpdateWrapper.class), any(), any())).thenAnswer(inv -> inv.getArgument(0));
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(resolver.read(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(numbers.generateOrderNo(any())).thenReturn("PO202612280001");
        // 排期用例使用普通生产订单，没有样品来源；模拟查询须返回空值而非默认的 0。
        when(orders.sampleOrigin(anyLong())).thenReturn(null);

        OrderLineEntity styleRef = new OrderLineEntity();
        styleRef.setItemId(100L);
        styleRef.setItemCode("ST-001");
        styleRef.setItemName("衬衫款");
        when(refs.items(anySet(), anyBoolean())).thenReturn(Map.of(100L, styleRef));
        when(refs.accessFor(anyList())).thenReturn(null);
        when(lines.update(any(OrderLineEntity.class), any())).thenReturn(1);

        snapshots = new ProductionSnapshots(fields, refs, null, null, scopes,
                bomDao, measurementDao, ratioPlanDao, milestoneDao);
        snapshots.bindApsDependencies(apsNodeService, apsNodeDao, apsWorkflowDao);

        service = new TradeOrderServiceImpl(demand, orders, lines, settlement, snapshots, bindings, adjustments,
                scopes, resolver, fields, numbers, refs, users, null, userDao, null, null);
        service.bindApsDependencies(apsPeriodService, apsPeriodDao, apsWorkflowDao, apsNodeDao, pageFields);
        // 模拟正式入口注入的款号许可检查，用于核对锁定、校验、保存的先后次序。
        org.springframework.test.util.ReflectionTestUtils.setField(service, "itemPolicy", itemPolicy);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "mpsService",
                mock(com.diluxue.diplus.boot.module.business.mps.service.MpsService.class));
        org.springframework.test.util.ReflectionTestUtils.setField(service, "pricingMatch",
                mock(com.diluxue.diplus.boot.module.business.material.pricing.service.PricingMatch.class));
        when(pageFields.schema(anyString())).thenReturn(new PageDesignService.Schema(1, List.of(), List.of(),
                new PageDesignService.Appearance(List.of(), List.of(), List.of(), List.of(), List.of(), List.of())));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        RequestUtil.remove();
    }

    /** 算例 1 与算例 2：验证 3 普通节点（9/13/16 日）、“下线”归普通节点且仅精确“出厂”“交货”专用（11/16/18/20 日）。 */
    @Test
    void calculatesStandardAndOfflineNormalNodeExamplesAccurately() {
        ApsPeriodVO threeNormal = buildPeriod(10L, 1, 20L, 2, List.of(
                periodRow(501L, 101L, "裁剪", 1, 1),
                periodRow(502L, 102L, "车缝", 1, 2),
                periodRow(503L, 103L, "整烫", 1, 3)));
        when(apsPeriodService.queryForOrder(10L, false)).thenReturn(threeNormal);

        ProductionMilestonePreviewDTO req1 = new ProductionMilestonePreviewDTO();
        req1.setPeriodId(10L);
        req1.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        req1.setExFactoryDate(LocalDate.of(2026, 12, 18));
        req1.setDeliveryDate(LocalDate.of(2026, 12, 20));
        req1.setCycleDays(10);

        ProductionMilestonePreviewVO preview1 = service.previewMilestones(req1);
        assertEquals(LocalDate.of(2026, 12, 6), preview1.getStartDate());
        assertEquals(LocalDate.of(2026, 12, 16), preview1.getEndDate());
        assertEquals(List.of(
                        LocalDate.of(2026, 12, 9),
                        LocalDate.of(2026, 12, 13),
                        LocalDate.of(2026, 12, 16)),
                preview1.getAdded().stream().map(ProductionMilestonePreviewVO.Row::getPlannedDate).toList());
        assertEquals(Map.of("101", 1, "102", 1, "103", 1), preview1.getNodeVersions());

        // 算例 2：6 日起（orderDate=6 日、cycleDays=0）、16 日下线、18 日出厂、20 日交货；节点为下线、整烫、出厂、交货
        ApsPeriodVO offlineAndSpecial = buildPeriod(11L, 2, 21L, 3, List.of(
                periodRow(601L, 201L, "下线", 1, 1),
                periodRow(602L, 202L, "整烫", 2, 2),
                periodRow(603L, 203L, " 出厂 ", 1, 3),
                periodRow(604L, 204L, " 交货 ", 3, 4)));
        when(apsPeriodService.queryForOrder(11L, false)).thenReturn(offlineAndSpecial);

        ProductionMilestonePreviewDTO req2 = new ProductionMilestonePreviewDTO();
        req2.setPeriodId(11L);
        req2.setOrderDate(LocalDate.of(2026, 12, 6));
        req2.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        req2.setExFactoryDate(LocalDate.of(2026, 12, 18));
        req2.setDeliveryDate(LocalDate.of(2026, 12, 20));
        req2.setCycleDays(0);

        ProductionMilestonePreviewVO preview2 = service.previewMilestones(req2);
        assertEquals(LocalDate.of(2026, 12, 6), preview2.getStartDate());
        assertEquals(LocalDate.of(2026, 12, 16), preview2.getEndDate());
        assertEquals(List.of(
                        LocalDate.of(2026, 12, 11),
                        LocalDate.of(2026, 12, 16),
                        LocalDate.of(2026, 12, 18),
                        LocalDate.of(2026, 12, 20)),
                preview2.getAdded().stream().map(ProductionMilestonePreviewVO.Row::getPlannedDate).toList());
    }

    /** 日期边界与非法冲突：缺下线日取交货日、提前出厂取 min、无普通节点跳过均分、冲突日期拒绝。 */
    @Test
    void handlesDateBoundariesAndRejectsInvalidSchedules() {
        ApsPeriodVO mixed = buildPeriod(12L, 1, 22L, 1, List.of(
                periodRow(701L, 301L, "裁剪", 1, 1),
                periodRow(702L, 302L, "出厂", 1, 2),
                periodRow(703L, 303L, "交货", 1, 3)));
        when(apsPeriodService.queryForOrder(12L, false)).thenReturn(mixed);

        // 下线日未填取交货日 20 日，出厂日提前为 14 日 -> 普通节点止点取 min(20, 14) = 14 日
        ProductionMilestonePreviewDTO earlyExFactory = new ProductionMilestonePreviewDTO();
        earlyExFactory.setPeriodId(12L);
        earlyExFactory.setOrderDate(LocalDate.of(2026, 12, 4));
        earlyExFactory.setExFactoryDate(LocalDate.of(2026, 12, 14));
        earlyExFactory.setDeliveryDate(LocalDate.of(2026, 12, 20));
        earlyExFactory.setCycleDays(null);
        ProductionMilestonePreviewVO earlyPreview = service.previewMilestones(earlyExFactory);
        assertEquals(LocalDate.of(2026, 12, 4), earlyPreview.getStartDate());
        assertEquals(LocalDate.of(2026, 12, 14), earlyPreview.getEndDate());
        assertEquals(List.of(
                        LocalDate.of(2026, 12, 14),
                        LocalDate.of(2026, 12, 14),
                        LocalDate.of(2026, 12, 20)),
                earlyPreview.getAdded().stream().map(ProductionMilestonePreviewVO.Row::getPlannedDate).toList());

        // 仅专用节点（无普通节点）跳过均分不除零
        ApsPeriodVO specialOnly = buildPeriod(13L, 1, 23L, 1, List.of(
                periodRow(711L, 311L, "出厂", 1, 1),
                periodRow(712L, 312L, "交货", 1, 2)));
        when(apsPeriodService.queryForOrder(13L, false)).thenReturn(specialOnly);
        ProductionMilestonePreviewDTO onlySpecialReq = new ProductionMilestonePreviewDTO();
        onlySpecialReq.setPeriodId(13L);
        onlySpecialReq.setOrderDate(LocalDate.of(2026, 12, 6));
        onlySpecialReq.setExFactoryDate(LocalDate.of(2026, 12, 18));
        onlySpecialReq.setDeliveryDate(LocalDate.of(2026, 12, 20));
        ProductionMilestonePreviewVO onlySpecialPreview = service.previewMilestones(onlySpecialReq);
        assertEquals(List.of(LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 20)),
                onlySpecialPreview.getAdded().stream().map(ProductionMilestonePreviewVO.Row::getPlannedDate).toList());

        // 明确填写的下线日晚于出厂日 -> 拒绝
        ProductionMilestonePreviewDTO offlineAfterExFactory = new ProductionMilestonePreviewDTO();
        offlineAfterExFactory.setPeriodId(12L);
        offlineAfterExFactory.setPlannedOfflineDate(LocalDate.of(2026, 12, 19));
        offlineAfterExFactory.setExFactoryDate(LocalDate.of(2026, 12, 18));
        offlineAfterExFactory.setDeliveryDate(LocalDate.of(2026, 12, 20));
        offlineAfterExFactory.setCycleDays(10);
        assertThrows(BusinessException.class, () -> service.previewMilestones(offlineAfterExFactory));

        // cycleDays = 0 但缺开单日 -> 拒绝
        ProductionMilestonePreviewDTO zeroCycleNoOrderDate = new ProductionMilestonePreviewDTO();
        zeroCycleNoOrderDate.setPeriodId(12L);
        zeroCycleNoOrderDate.setDeliveryDate(LocalDate.of(2026, 12, 20));
        zeroCycleNoOrderDate.setCycleDays(0);
        assertThrows(BusinessException.class, () -> service.previewMilestones(zeroCycleNoOrderDate));

        // 出厂日晚于交货日 -> 拒绝
        ProductionMilestonePreviewDTO exAfterDelivery = new ProductionMilestonePreviewDTO();
        exAfterDelivery.setPeriodId(12L);
        exAfterDelivery.setOrderDate(LocalDate.of(2026, 12, 6));
        exAfterDelivery.setExFactoryDate(LocalDate.of(2026, 12, 22));
        exAfterDelivery.setDeliveryDate(LocalDate.of(2026, 12, 20));
        assertThrows(BusinessException.class, () -> service.previewMilestones(exAfterDelivery));
    }

    /** 完工保护（无 actualDate 查看权脱敏）、手调保护、历史同名重合核对、同轮删改冲突与明确删除优先。 */
    @Test
    void protectsCompletedMaskedManualOverlapAndHonorsExplicitRemoval() {
        TradeOrderEntity existingOrder = draftProductionOrder(88L, 3, 10L, "大货标准");
        when(orders.selectOne(any())).thenReturn(existingOrder);

        ApsPeriodVO period = buildPeriod(10L, 1, 20L, 2, List.of(
                periodRow(501L, 101L, "裁剪", 1, 1),
                periodRow(502L, 102L, "车缝", 1, 2),
                periodRow(503L, 103L, "整烫", 1, 3),
                periodRow(504L, 104L, "出厂", 1, 4),
                periodRow(505L, 105L, "交货", 1, 5)));
        when(apsPeriodService.queryForOrder(10L, false)).thenReturn(period);

        // 1) 501 自动行已完工（即使无 actualDate 查看权也须按库中真实完工日期保护并脱敏原因）
        ProductionMilestoneEntity completedAuto = milestoneRow(1001L, 88L, 1, 101L, "裁剪", 501L,
                LocalDate.of(2026, 12, 8), 0, LocalDate.of(2026, 12, 8));
        // 2) 502 自动行未完工未手调 -> 应更新计划日并回传 previousPlannedDate
        ProductionMilestoneEntity updatableAuto = milestoneRow(1002L, 88L, 2, 102L, "车缝", 502L,
                LocalDate.of(2026, 12, 10), 0, null);
        // 3) 503 自动行已手调 -> 保留不覆盖
        ProductionMilestoneEntity manualAdjustedAuto = milestoneRow(1003L, 88L, 3, 103L, "整烫", 503L,
                LocalDate.of(2026, 12, 15), 1, null);
        // 4) 历史纯文本同名“出厂”（无 nodeId、无 workflowRowId） -> 保留并提示人工核对，不追加重复“出厂”
        ProductionMilestoneEntity legacySameName = milestoneRow(1004L, 88L, 4, null, "出厂", null,
                LocalDate.of(2026, 12, 17), 0, null);
        // 5) 505 自动行在同轮被明确删除 -> 不得补回
        ProductionMilestoneEntity removedAuto = milestoneRow(1005L, 88L, 5, 105L, "交货", 505L,
                LocalDate.of(2026, 12, 20), 0, null);

        when(milestoneDao.selectList(any())).thenReturn(List.of(
                completedAuto, updatableAuto, manualAdjustedAuto, legacySameName, removedAuto));
        // 剥夺 actualDate 查看权，验证保护与脱敏
        when(fields.canView("productionOrderMilestone", "actualDate")).thenReturn(false);

        ProductionMilestonePreviewDTO req = new ProductionMilestonePreviewDTO();
        req.setOrderId(88L);
        req.setVersion(3);
        req.setPeriodId(10L);
        req.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        req.setExFactoryDate(LocalDate.of(2026, 12, 18));
        req.setDeliveryDate(LocalDate.of(2026, 12, 20));
        req.setCycleDays(10);
        req.setRemovedMilestoneIds(List.of(1005L));

        ProductionMilestonePreviewVO preview = service.previewMilestones(req);
        assertTrue(preview.getAdded().isEmpty(), "明确删除的 505 不应补回，同名历史行 1004 不应追加重复行");
        assertEquals(1, preview.getUpdated().size());
        ProductionMilestonePreviewVO.Row updatedRow = preview.getUpdated().getFirst();
        assertEquals(1002L, updatedRow.getId());
        assertEquals(LocalDate.of(2026, 12, 10), updatedRow.getPreviousPlannedDate());
        assertEquals(LocalDate.of(2026, 12, 13), updatedRow.getPlannedDate());

        // 验证 kept 包含 1001（脱敏原因不含完工字样）、1003（手调）、1004（疑似重合核对）
        assertEquals(3, preview.getKept().size());
        ProductionMilestonePreviewVO.Row keptCompleted = preview.getKept().stream()
                .filter(r -> Long.valueOf(1001L).equals(r.getId())).findFirst().orElseThrow();
        assertEquals(LocalDate.of(2026, 12, 8), keptCompleted.getPlannedDate());
        assertFalse(keptCompleted.getReason().contains("完工"), "无 actualDate 查看权时说明不得泄露完工状态");
        // 验证预览返回结构不存在 actualDate 属性
        assertThrows(NoSuchFieldException.class, () -> ProductionMilestonePreviewVO.Row.class.getDeclaredField("actualDate"));

        // 删改冲突：同一行 1005 既在 removedMilestoneIds 又在 milestoneChanges -> 拒绝
        ProductionMilestoneUpdateDTO conflictChange = new ProductionMilestoneUpdateDTO();
        conflictChange.setId(1005L);
        conflictChange.setPlannedDate(LocalDate.of(2026, 12, 21));
        req.setMilestoneChanges(List.of(conflictChange));
        assertThrows(BusinessException.class, () -> service.previewMilestones(req));
    }

    /** 权限、状态与订单类型拦截：非生产单拒绝、缺预览/选方案/单头查看权拒绝、非 DRAFT 状态拒绝。 */
    @Test
    void enforcesOrderKindStatusAndPermissionsOnPreviewAndSave() throws Exception {
        // 非生产订单（面料采购单）调用预览拒绝
        bindFabricPurchaseController();
        ProductionMilestonePreviewDTO req = new ProductionMilestonePreviewDTO();
        req.setPeriodId(10L);
        req.setOrderDate(LocalDate.of(2026, 12, 6));
        req.setDeliveryDate(LocalDate.of(2026, 12, 20));
        assertThrows(BusinessException.class, () -> service.previewMilestones(req));

        // 切回生产订单：非 DRAFT 状态拒绝
        bindProductionController();
        TradeOrderEntity approvedOrder = draftProductionOrder(90L, 1, 10L, "大货标准");
        approvedOrder.setStatus("APPROVED");
        when(orders.selectOne(any())).thenReturn(approvedOrder);
        req.setOrderId(90L);
        req.setVersion(1);
        assertThrows(BusinessException.class, () -> service.previewMilestones(req));

        // 缺少按交期排节点操作权 -> 抛出 NO_PERMISSION
        approvedOrder.setStatus("DRAFT");
        setUserPermissions(false, List.of(ApsPeriodEntity.PERM_ORDER_APS_SELECT));
        BusinessException noPreviewPerm = assertThrows(BusinessException.class, () -> service.previewMilestones(req));
        assertEquals(UserErrorCode.NO_PERMISSION, noPreviewPerm.getErrorCode());

        // 编辑已有订单但切换新方案时缺少 apsSelect 操作权 -> 抛出 NO_PERMISSION
        setUserPermissions(false, List.of(ApsPeriodEntity.PERM_ORDER_MILESTONE_PREVIEW));
        req.setPeriodId(99L);
        BusinessException noSelectPerm = assertThrows(BusinessException.class, () -> service.previewMilestones(req));
        assertEquals(UserErrorCode.NO_PERMISSION, noSelectPerm.getErrorCode());

        // 缺少单头 6 项之一（如 exFactoryDate）查看权 -> 抛出 NO_PERMISSION
        req.setPeriodId(10L);
        when(fields.canView("fabricPurchase", "exFactoryDate")).thenReturn(false);
        BusinessException noHeaderView = assertThrows(BusinessException.class, () -> service.previewMilestones(req));
        assertEquals(UserErrorCode.NO_PERMISSION, noHeaderView.getErrorCode());
    }

    /** 预览后周期禁用、流程改版本、节点改版本或篡改重排日期 -> 整单保存拒绝，不写库也不调用 saveRows。 */
    @Test
    void rejectsSaveWhenPeriodDisabledOrVersionsOrCalculatedDatesDrift() {
        ApsPeriodVO previewPeriod = buildPeriod(10L, 1, 20L, 2, List.of(
                periodRow(501L, 101L, "裁剪", 1, 1),
                periodRow(502L, 102L, "车缝", 1, 2),
                periodRow(503L, 103L, "整烫", 1, 3)));
        when(apsPeriodService.queryForOrder(10L, false)).thenReturn(previewPeriod);

        ProductionMilestonePreviewDTO previewReq = new ProductionMilestonePreviewDTO();
        previewReq.setPeriodId(10L);
        previewReq.setOrderDate(LocalDate.of(2026, 12, 6));
        previewReq.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        previewReq.setExFactoryDate(LocalDate.of(2026, 12, 18));
        previewReq.setDeliveryDate(LocalDate.of(2026, 12, 20));
        previewReq.setCycleDays(10);
        ProductionMilestonePreviewVO preview = service.previewMilestones(previewReq);

        // 场景 1：保存前周期被禁用或越界 -> queryForOrder(10L, true) 拒绝
        doThrow(new BusinessException(UserErrorCode.PARAM_ERROR, "生产周期已禁用"))
                .when(apsPeriodService).queryForOrder(10L, true);
        TradeOrderAddDTO addDto = buildCreateOrderWithReschedule(preview, 10);
        assertThrows(BusinessException.class, () -> service.create(addDto));
        verify(orders, never()).insert(any(TradeOrderEntity.class));
        verify(pageFields, never()).saveRows(anyString(), any(), anyString(), anyList(), anyList(), anyList(), anyBoolean());

        // 场景 2：锁内流程版本发生变更（改序） -> 拒绝
        ApsPeriodVO driftedWorkflow = buildPeriod(10L, 1, 20L, 3, previewPeriod.getRows());
        doReturn(driftedWorkflow).when(apsPeriodService).queryForOrder(10L, true);
        assertThrows(BusinessException.class, () -> service.create(addDto));

        // 场景 3：锁内某一节点版本变更 -> 拒绝
        ApsPeriodVO driftedNode = buildPeriod(10L, 1, 20L, 2, List.of(
                periodRow(501L, 101L, "裁剪", 2, 1),
                periodRow(502L, 102L, "车缝", 1, 2),
                periodRow(503L, 103L, "整烫", 1, 3)));
        doReturn(driftedNode).when(apsPeriodService).queryForOrder(10L, true);
        assertThrows(BusinessException.class, () -> service.create(addDto));

        // 场景 4：版本全一致但客户端篡改了建议计划日 -> 拒绝
        doReturn(previewPeriod).when(apsPeriodService).queryForOrder(10L, true);
        addDto.getMilestoneReschedule().getAdded().getFirst().setPlannedDate(LocalDate.of(2026, 12, 8));
        assertThrows(BusinessException.class, () -> service.create(addDto));
        verify(orders, never()).insert(any(TradeOrderEntity.class));
        verify(pageFields, never()).saveRows(anyString(), any(), anyString(), anyList(), anyList(), anyList(), anyBoolean());
    }

    /** 正常新建（含 cycleDays = 0 保留为 0）与确认重排保存，新行取真实雪花主键后完整对齐交给 saveRows。 */
    @Test
    void createsOrderWithZeroCycleDaysAndConfirmedRescheduleAlignedToSaveRows() {
        ApsPeriodVO period = buildPeriod(11L, 2, 21L, 3, List.of(
                periodRow(601L, 201L, "下线", 1, 1),
                periodRow(602L, 202L, "整烫", 2, 2),
                periodRow(603L, 203L, "出厂", 1, 3),
                periodRow(604L, 204L, "交货", 3, 4)));
        when(apsPeriodService.queryForOrder(11L, false)).thenReturn(period);
        when(apsPeriodService.queryForOrder(11L, true)).thenReturn(period);

        ProductionMilestonePreviewDTO previewReq = new ProductionMilestonePreviewDTO();
        previewReq.setPeriodId(11L);
        previewReq.setOrderDate(LocalDate.of(2026, 12, 6));
        previewReq.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        previewReq.setExFactoryDate(LocalDate.of(2026, 12, 18));
        previewReq.setDeliveryDate(LocalDate.of(2026, 12, 20));
        previewReq.setCycleDays(0);
        ProductionMilestonePreviewVO preview = service.previewMilestones(previewReq);

        AtomicLong orderSeq = new AtomicLong(9000L);
        AtomicLong lineSeq = new AtomicLong(9100L);
        AtomicLong milestoneSeq = new AtomicLong(9200L);
        when(orders.insert(any(TradeOrderEntity.class))).thenAnswer(inv -> {
            inv.<TradeOrderEntity>getArgument(0).setId(orderSeq.incrementAndGet());
            return 1;
        });
        when(lines.insert(any(OrderLineEntity.class))).thenAnswer(inv -> {
            inv.<OrderLineEntity>getArgument(0).setId(lineSeq.incrementAndGet());
            return 1;
        });
        when(milestoneDao.insert(any(ProductionMilestoneEntity.class))).thenAnswer(inv -> {
            inv.<ProductionMilestoneEntity>getArgument(0).setId(milestoneSeq.incrementAndGet());
            return 1;
        });

        TradeOrderAddDTO addDto = buildCreateOrderWithReschedule(preview, 0);
        String createdId = service.create(addDto);
        assertEquals("9001", createdId);
        // 新建生产订单必须先锁定款号，再按生产目标复核许可，最后才写单头。
        var saving = inOrder(refs, itemPolicy, orders);
        saving.verify(refs).items(Set.of(100L), true);
        saving.verify(itemPolicy).requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, Set.of(100L));
        saving.verify(orders).insert(any(TradeOrderEntity.class));

        ArgumentCaptor<TradeOrderEntity> orderCaptor = ArgumentCaptor.forClass(TradeOrderEntity.class);
        verify(orders).insert(orderCaptor.capture());
        assertEquals(0, orderCaptor.getValue().getCycleDays(), "cycleDays=0 必须原样保留保存为 0");
        assertEquals(11L, orderCaptor.getValue().getPeriodId());
        assertEquals("大货周期11", orderCaptor.getValue().getPeriodName());

        verify(apsPeriodService).queryForOrder(11L, true);
        ArgumentCaptor<List<DetailColumn>> colsCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<Long>> oldKeysCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<Long>> newKeysCaptor = ArgumentCaptor.forClass(List.class);
        verify(pageFields).saveRows(eq("productionOrder"), eq(9001L), eq("milestones"),
                colsCaptor.capture(), oldKeysCaptor.capture(), newKeysCaptor.capture(), eq(true));
        assertEquals(4, colsCaptor.getValue().size());
        assertEquals(List.of(9201L, 9202L, 9203L, 9204L), newKeysCaptor.getValue());
        assertTrue(oldKeysCaptor.getValue().stream().allMatch(java.util.Objects::isNull));
    }

    /** 三步防撞 uk_auto_row 落库顺序：1) 先删除 -> 2) 再显式置 NULL 解绑旧自动行 -> 3) 最后更新其余并插入新行，保留完整组动态列键。 */
    @Test
    void savesMilestonesInStrictDeleteReleaseInsertOrderToAvoidUniqueKeyCollision() throws Exception {
        TradeOrderEntity existingOrder = draftProductionOrder(66L, 2, 10L, "大货标准");
        existingOrder.setOrderDate(LocalDate.of(2026, 12, 6));
        existingOrder.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        existingOrder.setExFactoryDate(LocalDate.of(2026, 12, 18));
        existingOrder.setDeliveryDate(LocalDate.of(2026, 12, 20));
        existingOrder.setCycleDays(10);
        when(orders.selectOne(any())).thenReturn(existingOrder);
        when(orders.update(any(TradeOrderEntity.class), any())).thenReturn(1);

        OrderLineEntity existingLine = existingOrderLine(701L, 66L);
        when(lines.selectList(any())).thenReturn(List.of(existingLine));

        // 库中原 3 行：201(501 裁剪，将明确删除)、202(502 车缝，将改为手工“外发车缝”释放 502)、203(503 整烫，未改保留更新计划日)
        ProductionMilestoneEntity m201 = milestoneRow(201L, 66L, 1, 101L, "裁剪", 501L, LocalDate.of(2026, 12, 9), 0, null);
        ProductionMilestoneEntity m202 = milestoneRow(202L, 66L, 2, 102L, "车缝", 502L, LocalDate.of(2026, 12, 13), 0, null);
        ProductionMilestoneEntity m203 = milestoneRow(203L, 66L, 3, 103L, "整烫", 503L, LocalDate.of(2026, 12, 15), 0, null);
        when(milestoneDao.selectList(any())).thenReturn(List.of(m201, m202, m203));

        ApsPeriodVO period = buildPeriod(10L, 1, 20L, 2, List.of(
                periodRow(501L, 101L, "裁剪", 1, 1),
                periodRow(502L, 102L, "车缝", 1, 2),
                periodRow(503L, 103L, "整烫", 1, 3)));
        when(apsPeriodService.queryForOrder(10L, false)).thenReturn(period);
        when(apsPeriodService.queryForOrder(10L, true)).thenReturn(period);

        // 先预览：删除 201(501)，将 202(502) 改为手工“外发车缝”释放 502
        ProductionMilestoneUpdateDTO convertToManual = new ProductionMilestoneUpdateDTO();
        convertToManual.setId(202L);
        convertToManual.setNodeId(null);
        convertToManual.setNodeName("外发车缝");
        convertToManual.setPlannedDate(LocalDate.of(2026, 12, 12));
        RequestUtil.recordSubmittedProperties(convertToManual, Set.of("id", "nodeId", "nodeName", "plannedDate"));

        ProductionMilestonePreviewDTO previewReq = new ProductionMilestonePreviewDTO();
        previewReq.setOrderId(66L);
        previewReq.setVersion(2);
        previewReq.setPeriodId(10L);
        previewReq.setOrderDate(LocalDate.of(2026, 12, 6));
        previewReq.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        previewReq.setExFactoryDate(LocalDate.of(2026, 12, 18));
        previewReq.setDeliveryDate(LocalDate.of(2026, 12, 20));
        previewReq.setCycleDays(10);
        previewReq.setRemovedMilestoneIds(List.of(201L));
        previewReq.setMilestoneChanges(List.of(convertToManual));

        ProductionMilestonePreviewVO preview = service.previewMilestones(previewReq);
        // 501 明确删除不补回；502 被 202 释放后应补入 added；503(203) 应更新到 12-16
        assertEquals(1, preview.getAdded().size());
        assertEquals(502L, preview.getAdded().getFirst().getWorkflowRowId());
        assertEquals(1, preview.getUpdated().size());
        assertEquals(203L, preview.getUpdated().getFirst().getId());
        assertEquals(LocalDate.of(2026, 12, 16), preview.getUpdated().getFirst().getPlannedDate());

        // 配置 DAO 返回值，验证严格顺序：1) delete(201) -> 2) update(null, set workflow_row_id=null) 释放 202 -> 3) 带实体 update(202、203) -> 4) insert(502)
        when(milestoneDao.delete(any())).thenReturn(1);
        List<LambdaUpdateWrapper<ProductionMilestoneEntity>> releaseWrappers = new ArrayList<>();
        when(milestoneDao.update(isNull(), any(LambdaUpdateWrapper.class))).thenAnswer(inv -> {
            releaseWrappers.add(inv.getArgument(1));
            return 1;
        });
        when(milestoneDao.update(any(ProductionMilestoneEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        AtomicLong insertedId = new AtomicLong(300L);
        when(milestoneDao.insert(any(ProductionMilestoneEntity.class))).thenAnswer(inv -> {
            inv.<ProductionMilestoneEntity>getArgument(0).setId(insertedId.incrementAndGet());
            return 1;
        });

        TradeOrderUpdateDTO updateDto = new TradeOrderUpdateDTO();
        updateDto.setId(66L);
        updateDto.setVersion(2);
        updateDto.setMilestones(List.of(convertToManual));
        updateDto.setRemovedMilestoneIds(List.of(201L));
        updateDto.setMilestoneReschedule(toReschedule(preview));
        RequestUtil.recordSubmittedProperties(updateDto, Set.of("id", "version", "milestones", "removedMilestoneIds", "milestoneReschedule"));

        service.update(updateDto);

        InOrder inOrder = inOrder(milestoneDao);
        // 第一步：先逻辑删除 201
        inOrder.verify(milestoneDao).delete(any());
        // 第二步：先显式置 workflow_row_id = NULL 释放 202 唯一槽位
        inOrder.verify(milestoneDao).update(isNull(), any(LambdaUpdateWrapper.class));
        // 第三步：再带实体更新 202 与 203（触发 @Version 与自动填充），最后插入补回的 502 新行
        inOrder.verify(milestoneDao, times(2)).update(any(ProductionMilestoneEntity.class), any(LambdaUpdateWrapper.class));
        inOrder.verify(milestoneDao).insert((ProductionMilestoneEntity) argThat(row ->
                row instanceof ProductionMilestoneEntity m
                        && Long.valueOf(502L).equals(m.getWorkflowRowId())
                        && Integer.valueOf(3).equals(m.getPositionNo())));

        assertEquals(1, releaseWrappers.size());
        LambdaUpdateWrapper<ProductionMilestoneEntity> releaseWrapper = releaseWrappers.getFirst();
        assertTrue(releaseWrapper.getSqlSet() != null && releaseWrapper.getSqlSet().contains("workflow_row_id="),
                "解绑旧自动行必须显式通过 LambdaUpdateWrapper 设置 workflow_row_id");
        assertTrue(releaseWrapper.getParamNameValuePairs().containsValue(null),
                "解绑旧自动行写入的 workflow_row_id 参数值必须显式为 SQL NULL");

        // 验证完整组动态列键对齐（原保留行 202、203 + 新增行 301，未改行 203 不丢动态列）
        ArgumentCaptor<List<Long>> oldKeysCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<Long>> newKeysCaptor = ArgumentCaptor.forClass(List.class);
        verify(pageFields).saveRows(eq("productionOrder"), eq(66L), eq("milestones"),
                anyList(), oldKeysCaptor.capture(), newKeysCaptor.capture(), eq(false));
        assertEquals(java.util.Arrays.asList(202L, 203L, null), oldKeysCaptor.getValue());
        assertEquals(List.of(202L, 203L, 301L), newKeysCaptor.getValue());

        // 模拟落库最后一步 insert 失败 -> 抛出异常触发事务整单回滚
        when(milestoneDao.insert(any(ProductionMilestoneEntity.class))).thenReturn(0);
        assertThrows(BusinessException.class, () -> service.update(updateDto));
    }

    /** 手工新增和复制不得凭展示名建单，也不能提交混款明细或无效款号。 */
    @Test
    void manualProductionRequiresOneRealStyleBeforeAllocatingNumber() {
        var form = new TradeOrderAddDTO();
        var first = new OrderLineAddDTO();
        form.setLines(List.of(first));
        assertThrows(BusinessException.class, () -> service.createManualProduction(form));
        first.setItemId(0L);
        assertThrows(BusinessException.class, () -> service.createManualProduction(form));
        first.setItemId(100L);
        var second = new OrderLineAddDTO();
        second.setItemId(101L);
        form.setLines(List.of(first, second));
        // 直接通过手工控制器验证生产入口不会落到内部转单通道。
        var controller = new ProductionOrderController(service, null, null);
        assertThrows(BusinessException.class, () -> controller.create(form));
        verify(numbers, never()).generateOrderNo(any());
        verify(orders, never()).insert(any(TradeOrderEntity.class));
    }

    /** 同一真实款的不同 PO 和交期允许重复配码，后端汇总件数。 */
    @Test
    void manualProductionChecksLockedVersionBeforeSavingRepeatedVariants() {
        var form = new TradeOrderAddDTO();
        form.setPartyId(50L);
        form.setOrderDate(LocalDate.of(2026, 12, 6));
        form.setDeliveryDate(LocalDate.of(2026, 12, 20));
        form.setItemVersion(3);
        var rows = new ArrayList<OrderLineAddDTO>();
        for (int day : List.of(12, 16)) {
            var line = new OrderLineAddDTO();
            line.setItemId(100L);
            line.setColor("藏青");
            line.setSizeName("M");
            line.setPo("PO-" + day);
            line.setDueDate(LocalDate.of(2026, 12, day));
            line.setQuantity(BigDecimal.TEN);
            rows.add(line);
        }
        form.setLines(rows);
        when(orders.insert(any(TradeOrderEntity.class))).thenAnswer(inv -> {
            TradeOrderEntity row = inv.getArgument(0);
            assertEquals(0, BigDecimal.valueOf(20).compareTo(row.getTotalQty()));
            assertEquals("DRAFT", row.getStatus());
            row.setId(9001L);
            return 1;
        });
        var ids = new AtomicLong(9100L);
        when(lines.insert(any(OrderLineEntity.class))).thenAnswer(inv -> {
            inv.<OrderLineEntity>getArgument(0).setId(ids.incrementAndGet());
            return 1;
        });
        assertEquals("9001", service.createManualProduction(form));
        var saving = inOrder(refs, itemPolicy, orders);
        saving.verify(refs).items(Set.of(100L), true);
        saving.verify(itemPolicy).requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, Set.of(100L));
        saving.verify(refs).checkProductionSelection(eq(100L), eq(3), argThat(group -> group.size() == 2));
        saving.verify(orders).insert(any(TradeOrderEntity.class));
        verify(lines, times(2)).insert(any(OrderLineEntity.class));
        // 数量校验仍走统一生产单规则，不能把零格或小数格作为有效明细入库。
        for (var invalid : List.of(BigDecimal.ZERO, new BigDecimal("1.5"))) {
            rows.getFirst().setQuantity(invalid);
            assertThrows(BusinessException.class, () -> service.createManualProduction(form));
        }
        verify(orders).insert(any(TradeOrderEntity.class));
    }

    /** 同款换色码时也要复核许可和选款版本，过期即终止，不能只凭原行主键改写。 */
    @Test
    void changedVariantOfExistingStyleCannotSkipPermissionAndVersionChecks() {
        when(orders.selectOne(any())).thenReturn(draftProductionOrder(77L, 5, null, null));
        when(lines.selectList(any())).thenReturn(List.of(existingOrderLine(771L, 77L)));
        var row = new OrderLineUpdateDTO();
        row.setId(771L);
        row.setSizeName("L");
        RequestUtil.recordSubmittedProperties(row, Set.of("id", "sizeName"));
        var form = new TradeOrderUpdateDTO();
        form.setId(77L);
        form.setVersion(5);
        form.setItemVersion(4);
        form.setLines(List.of(row));
        RequestUtil.recordSubmittedProperties(form, Set.of("id", "version", "itemVersion", "lines"));
        var stale = new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT);
        doThrow(stale).when(refs).checkProductionSelection(eq(100L), eq(4), anyList());
        assertSame(stale, assertThrows(BusinessException.class, () -> service.update(form)));
        verify(itemPolicy).requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, Set.of(100L));
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
        verify(lines, never()).update(any(OrderLineEntity.class), any());
    }

    /** 从真实档案核对设计款、过期版本、隐藏权限、停用项和已生成的规格关系。 */
    @Test
    void styleSelectionUsesAuthorizedActiveVariantsAndHonoursLegacyMissingVersion() {
        setUserPermissions(false, List.of("product:item:query"));
        var products = mock(ProductItemService.class);
        var source = mock(OrderReferences.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(source, "fields", fields);
        ReflectionTestUtils.setField(source, "productItem", products);
        // 设计款与正式款同样受来源可见性和启用限制。
        var style = new ProductItemVO();
        style.setId(100L);
        style.setCode("ST-001");
        style.setName("衬衫款");
        style.setVersion(3);
        style.setDesignFlag(true);
        style.setDisabledFlag(false);
        var color = new ProductItemColorVO();
        color.setItemId(100L);
        color.setId(20L);
        color.setCode("NV");
        color.setName("藏青");
        color.setDisabledFlag(false);
        style.setColors(List.of(color));
        var size = new ProductItemSizeVO();
        size.setItemId(100L);
        size.setId(30L);
        size.setName("中码");
        size.setCode("M");
        size.setDisabledFlag(false);
        style.setSizes(List.of(size));
        style.setSkus(List.of());
        when(products.queryDetail(100L, null)).thenReturn(style);
        var line = new OrderLineEntity();
        line.setItemId(100L);
        line.setColor("藏青");
        line.setColorCode("NV");
        line.setSizeName("M");
        var selected = List.of(line);
        // 没有 SKU 的款号也能按真实款色和尺码下单，旧调用可以不带版本。
        source.checkProductionSelection(100L, null, selected);
        assertEquals("ST-001", line.getItemCode());
        assertEquals("衬衫款", line.getItemName());
        var stale = assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 2, selected));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, stale.getErrorCode());
        style.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        style.setDisabledFlag(false);
        line.setColorCode("其他色号");
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        line.setColorCode("NV");
        size.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        size.setDisabledFlag(false);
        // 已经发过规格后，不能从任意两条独立档案拼出不存在的组合。
        var sku = new ProductSkuVO();
        sku.setItemId(100L);
        sku.setItemColorId(20L);
        sku.setItemSizeId(31L);
        sku.setDisabledFlag(false);
        style.setSkus(List.of(sku));
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        sku.setItemSizeId(30L);
        sku.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        sku.setDisabledFlag(false);
        source.checkProductionSelection(100L, 3, selected);
        when(fields.canView("productItem", "skus")).thenReturn(false);
        var denied = assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        assertEquals(UserErrorCode.NO_PERMISSION, denied.getErrorCode());
    }

    /** 历史多款订单的原行换码、换色号和同款增行须归入各自的档案，任一款不通过则全单不写。 */
    @Test
    void legacyMultiStyleChecksOnlyChangedAndAddedVariantsByStyle() {
        when(orders.selectOne(any())).thenReturn(draftProductionOrder(77L, 5, null, null));
        var first = existingOrderLine(771L, 77L);
        first.setColor("藏青");
        first.setSizeName("M");
        var second = existingOrderLine(772L, 77L);
        second.setItemId(101L);
        second.setColor("黑");
        second.setColorCode("BK1");
        second.setSizeName("S");
        var unchanged = existingOrderLine(773L, 77L);
        unchanged.setItemId(102L);
        when(lines.selectList(any())).thenReturn(List.of(first, second, unchanged));

        var resized = new OrderLineUpdateDTO();
        resized.setId(771L);
        resized.setSizeName("L");
        RequestUtil.recordSubmittedProperties(resized, Set.of("id", "sizeName"));
        var recolored = new OrderLineUpdateDTO();
        recolored.setId(772L);
        recolored.setColorCode("BK2");
        RequestUtil.recordSubmittedProperties(recolored, Set.of("id", "colorCode"));
        var kept = new OrderLineUpdateDTO();
        kept.setId(773L);
        RequestUtil.recordSubmittedProperties(kept, Set.of("id"));
        var added = new OrderLineUpdateDTO();
        added.setItemId(100L);
        added.setColor("藏青");
        added.setSizeName("L");
        added.setPo("PO-2");
        added.setQuantity(BigDecimal.ONE);
        RequestUtil.recordSubmittedProperties(added, Set.of("itemId", "color", "sizeName", "po", "quantity"));
        var form = new TradeOrderUpdateDTO();
        form.setId(77L);
        form.setVersion(5);
        form.setLines(List.of(resized, recolored, kept, added));
        RequestUtil.recordSubmittedProperties(form, Set.of("id", "version", "lines"));

        // 第一款的两行合并校验。第二款即使只改了色号也要按真实配码重验。
        var denied = new BusinessException("该色码已停用");
        doThrow(denied).when(refs).checkProductionSelection(eq(101L), isNull(), anyList());
        assertSame(denied, assertThrows(BusinessException.class, () -> service.update(form)));
        var saving = inOrder(refs, itemPolicy);
        saving.verify(refs).items(Set.of(100L, 101L), true);
        saving.verify(itemPolicy).requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, Set.of(100L, 101L));
        saving.verify(refs).checkProductionSelection(eq(100L), isNull(), argThat(group -> group.size() == 2
                && group.stream().allMatch(line -> Long.valueOf(100L).equals(line.getItemId()) && "L".equals(line.getSizeName()))));
        saving.verify(refs).checkProductionSelection(eq(101L), isNull(), argThat(group -> group.size() == 1
                && "BK2".equals(group.getFirst().getColorCode())));
        verify(refs, never()).checkProductionSelection(eq(102L), any(), anyList());
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
        verify(lines, never()).insert(any(OrderLineEntity.class));
        verify(lines, never()).update(any(OrderLineEntity.class), any());
    }

    /** 同一款色码可以对应多个品牌或子码。只有明确指定且仍可用的规格才能写入条码。 */
    @Test
    void selectedSkuUsesLockedIdentityVersionColorSizeAndBrand() {
        setUserPermissions(false, List.of("product:item:query", "product:barcode:query"));
        var products = mock(ProductItemService.class);
        var source = mock(OrderReferences.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(source, "fields", fields);
        ReflectionTestUtils.setField(source, "productItem", products);
        // 设计款与正式款同样受来源可见性和启用限制。
        var style = new ProductItemVO();
        style.setId(100L);
        style.setCode("ST-001");
        style.setName("衬衫款");
        style.setVersion(3);
        style.setDesignFlag(true);
        style.setDisabledFlag(false);
        var color = new ProductItemColorVO();
        color.setItemId(100L);
        color.setId(20L);
        color.setCode("NV");
        color.setName("藏青");
        color.setDisabledFlag(false);
        style.setColors(List.of(color));
        var size = new ProductItemSizeVO();
        size.setItemId(100L);
        size.setId(30L);
        size.setName("中码");
        size.setCode("M");
        size.setDisabledFlag(false);
        style.setSizes(List.of(size));
        style.setSkus(List.of());
        when(products.queryDetail(100L, null)).thenReturn(style);
        var line = new OrderLineEntity();
        line.setItemId(100L);
        line.setColor("藏青");
        line.setColorCode("NV");
        line.setSizeName("M");
        var selected = List.of(line);
        var catalog = mock(StockSkuCatalog.class);
        ReflectionTestUtils.setField(source, "skuCatalog", catalog);
        var first = activeSku(501L, "0001");
        String barcode = "0".repeat(149) + "2";
        var second = activeSku(502L, barcode);
        style.setSkus(List.of(first, second));
        source.checkProductionSelection(100L, 3, selected);
        assertNull(line.getSkuId());
        assertNull(line.getSkuBarcode());
        verifyNoInteractions(catalog);
        line.setSkuId(502L);
        line.setSkuVersion(4);
        when(catalog.allowed()).thenReturn(true);
        var entry = new StockSkuCatalog.Entry(502L, 100L, null, null, null, "藏青", "中码");
        when(catalog.lock(Set.of(502L), true)).thenReturn(Map.of(502L, entry));
        source.checkProductionSelection(100L, 3, selected);
        assertEquals(barcode, line.getSkuBarcode());
        assertEquals(Boolean.TRUE, OrderReferences.skuRecorded(line, Map.of(502L, 100L)));
        assertNull(OrderReferences.skuRecorded(line, Map.of(502L, 101L)));
        assertNull(OrderReferences.skuRecorded(line, Map.of()));
        // 另一个同色同码选项仍可用时，原选项的版本失效、改色或停用均不能偷偷替换。
        second.setVersion(5);
        var stale = assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, stale.getErrorCode());
        second.setVersion(4);
        second.setItemColorId(21L);
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        second.setItemColorId(20L);
        second.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected));
        second.setDisabledFlag(false);
        second.setItemBrandId(900L);
        var link = new ProductItemBrandVO();
        link.setId(900L);
        link.setBrandId(710L);
        link.setBrandName("演示品牌");
        style.setBrands(List.of(link));
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected, 711L));
        source.checkProductionSelection(100L, 3, selected, 710L);
        when(fields.canView("productionOrder", "brandId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected, 710L));
        when(fields.canView("productionOrder", "brandId")).thenReturn(true);
        when(catalog.lock(Set.of(502L), true)).thenReturn(Map.of());
        assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected, 710L));
        when(fields.canView("productBarcode", "barcode")).thenReturn(false);
        var denied = assertThrows(BusinessException.class, () -> source.checkProductionSelection(100L, 3, selected, 710L));
        assertEquals(UserErrorCode.NO_PERMISSION, denied.getErrorCode());
    }

    /** 相同款色和款码的两个规格，用主键和条码区别。 */
    private ProductSkuVO activeSku(Long id, String barcode) {
        var sku = new ProductSkuVO();
        sku.setId(id);
        sku.setItemId(100L);
        sku.setItemColorId(20L);
        sku.setItemSizeId(30L);
        sku.setDisabledFlag(false);
        sku.setVersion(4);
        sku.setBarcode(barcode);
        return sku;
    }

    /** 历史无记录与范围不可见分别处理，转产和只改版本的请求不能改写实际选择。 */
    @Test
    void skuSelectionRequiresPairAndNeverSynthesizesHistory() {
        var old = existingOrderLine(771L, 77L);
        var row = existingOrderLine(771L, 77L);
        assertFalse(TradeOrderServiceImpl.changedSku(old, row, false, true));
        assertEquals(Boolean.FALSE, OrderReferences.skuRecorded(old, Map.of()));
        row.setSkuId(501L);
        assertThrows(BusinessException.class, () -> TradeOrderServiceImpl.changedSku(null, row, false, true));
        row.setSkuVersion(4);
        assertThrows(BusinessException.class, () -> TradeOrderServiceImpl.changedSku(old, row, false, false));
        assertTrue(TradeOrderServiceImpl.changedSku(old, row, false, true));
        assertTrue(TradeOrderServiceImpl.changedSku(null, row, false, true));
        old.setSkuId(501L);
        old.setSkuVersion(4);
        old.setSkuBarcode("0001");
        row.setSkuBarcode("0001");
        assertFalse(TradeOrderServiceImpl.changedSku(old, row, false, true));
        assertTrue(TradeOrderServiceImpl.changedSku(old, row, true, true));
        row.setSkuVersion(5);
        assertThrows(BusinessException.class, () -> TradeOrderServiceImpl.changedSku(old, row, false, true));
        row.setSkuId(null);
        assertThrows(BusinessException.class, () -> TradeOrderServiceImpl.changedSku(old, row, false, true));
        row.setSkuVersion(null);
        assertTrue(TradeOrderServiceImpl.changedSku(old, row, false, true));
        assertNull(row.getSkuBarcode());
    }

    /** 删除有绑定的整行也要核对原规格范围，避免用行缺失绕过字段保护。 */
    @Test
    void removedSkuRowMustStillBeVisibleBeforeUpdatingOrder() {
        when(orders.selectOne(any())).thenReturn(draftProductionOrder(77L, 5, null, null));
        var kept = existingOrderLine(771L, 77L);
        var removed = existingOrderLine(772L, 77L);
        removed.setPositionNo(2);
        removed.setSkuId(501L);
        removed.setSkuVersion(4);
        removed.setSkuBarcode("0001");
        when(lines.selectList(any())).thenReturn(List.of(kept, removed));
        var line = new OrderLineUpdateDTO();
        line.setId(kept.getId());
        RequestUtil.recordSubmittedProperties(line, Set.of("id"));
        var form = new TradeOrderUpdateDTO();
        form.setId(77L);
        form.setVersion(5);
        form.setLines(List.of(line));
        RequestUtil.recordSubmittedProperties(form, Set.of("id", "version", "lines"));
        assertThrows(BusinessException.class, () -> service.update(form));
        verify(fields).requireEdit("productionOrderLine", "skuId");
        verify(refs).visibleOrderSkus(argThat(rows -> rows.size() == 1 && rows.contains(removed)));
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
    }

    /** 只改数量、备注时保留历史配码，即使旧款不再允许下单，也不需要当前档案的额外权限。 */
    @Test
    void legacyMultiStyleKeepsSnapshotsForQuantityAndRemarkOnly() {
        when(orders.selectOne(any())).thenReturn(draftProductionOrder(77L, 5, null, null));
        when(orders.update(any(TradeOrderEntity.class), any())).thenReturn(1);
        var first = existingOrderLine(771L, 77L);
        var second = existingOrderLine(772L, 77L);
        second.setItemId(101L);
        second.setPositionNo(2);
        when(lines.selectList(any())).thenReturn(List.of(first, second));
        var quantity = new OrderLineUpdateDTO();
        quantity.setId(771L);
        quantity.setQuantity(BigDecimal.ONE);
        RequestUtil.recordSubmittedProperties(quantity, Set.of("id", "quantity"));
        var kept = new OrderLineUpdateDTO();
        kept.setId(772L);
        RequestUtil.recordSubmittedProperties(kept, Set.of("id"));
        var form = new TradeOrderUpdateDTO();
        form.setId(77L);
        form.setVersion(5);
        form.setRemark("仅第一行减量");
        form.setLines(List.of(quantity, kept));
        RequestUtil.recordSubmittedProperties(form, Set.of("id", "version", "remark", "lines"));

        service.update(form);

        verifyNoInteractions(itemPolicy);
        verify(refs, never()).checkProductionSelection(anyLong(), any(), anyList());
        var saved = ArgumentCaptor.forClass(TradeOrderEntity.class);
        verify(orders).update(saved.capture(), any());
        assertEquals("仅第一行减量", saved.getValue().getRemark());
        assertEquals(0, BigDecimal.valueOf(11).compareTo(saved.getValue().getTotalQty()));
    }

    /** 执行流程：准备已有配码的历史生产单 -> 原行换款并追加另一行 -> 许可拒绝时不得落库。 */
    @Test
    void productionRejectsReplacedAndAddedStylesBeforeAnyWrite() {
        // 旧款 100 已经在单上出现，新增同款行仍须校验。
        when(orders.selectOne(any())).thenReturn(draftProductionOrder(77L, 5, null, null));
        when(lines.selectList(any())).thenReturn(List.of(existingOrderLine(771L, 77L)));
        // 两款均在现有范围内且已取得来源锁，避免以来源缺失冒充许可失败。
        var nextStyle = new OrderLineEntity();
        nextStyle.setItemId(101L);
        nextStyle.setItemCode("ST-002");
        nextStyle.setItemName("新款");
        when(refs.items(Set.of(100L, 101L), true)).thenReturn(Map.of(100L, existingOrderLine(771L, 77L), 101L, nextStyle));
        // 以原行主键换至另一主款。
        var replacement = new OrderLineUpdateDTO();
        replacement.setId(771L);
        replacement.setItemId(101L);
        RequestUtil.recordSubmittedProperties(replacement, Set.of("id", "itemId"));
        // 新行没有历史身份，不能借原单中的旧款跳过检查。
        var added = new OrderLineUpdateDTO();
        added.setItemId(100L);
        added.setQuantity(BigDecimal.ONE);
        RequestUtil.recordSubmittedProperties(added, Set.of("itemId", "quantity"));
        // 按真实更新入口合并字段并校验两种新引用。
        var input = new TradeOrderUpdateDTO();
        input.setId(77L);
        input.setVersion(5);
        input.setLines(List.of(replacement, added));
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "lines"));
        // 许可失败应直接抛出，原单和明细均未更新。
        var denied = new BusinessException("款号未允许下单");
        doThrow(denied).when(itemPolicy).requireOrderable(BizOrderTypeEnum.PRODUCTION_ORDER, Set.of(100L, 101L));
        assertSame(denied, assertThrows(BusinessException.class, () -> service.update(input)));
        verify(refs).items(Set.of(100L, 101L), true);
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
        verify(lines, never()).insert(any(OrderLineEntity.class));
    }

    /** 历史与绑定保护：绑定未变不因禁用周期阻断无关改备注、解绑同步清空方案名、禁止纯文本替代绑定、无变化不更新。 */
    @Test
    void preservesUnchangedBoundSnapshotClearsOnUnbindAndRejectsPlainTextBinding() {
        TradeOrderEntity boundOrder = draftProductionOrder(77L, 5, 10L, "老方案快照");
        when(orders.selectOne(any())).thenReturn(boundOrder);
        when(orders.update(any(TradeOrderEntity.class), any())).thenReturn(1);
        OrderLineEntity existingLine = existingOrderLine(771L, 77L);
        when(lines.selectList(any())).thenReturn(List.of(existingLine));

        // 场景 1：绑定周期未变（即使周期已禁用），只改备注 -> 不调用 queryForOrder，不刷新 periodName，顺利保存
        TradeOrderUpdateDTO remarkOnly = new TradeOrderUpdateDTO();
        remarkOnly.setId(77L);
        remarkOnly.setVersion(5);
        remarkOnly.setRemark("仅修改备注");
        RequestUtil.recordSubmittedProperties(remarkOnly, Set.of("id", "version", "remark"));
        service.update(remarkOnly);
        // 已保留的同款旧行不因许可被收回而阻断备注维护。
        verifyNoInteractions(itemPolicy);
        verify(apsPeriodService, never()).queryForOrder(anyLong(), anyBoolean());
        ArgumentCaptor<TradeOrderEntity> savedCaptor = ArgumentCaptor.forClass(TradeOrderEntity.class);
        verify(orders).update(savedCaptor.capture(), any());
        assertEquals(10L, savedCaptor.getValue().getPeriodId());
        assertEquals("老方案快照", savedCaptor.getValue().getPeriodName());

        // 场景 2：显式清空 periodId 解绑 -> 同步清空 periodName
        TradeOrderUpdateDTO unbind = new TradeOrderUpdateDTO();
        unbind.setId(77L);
        unbind.setVersion(5);
        unbind.setPeriodId(null);
        RequestUtil.recordSubmittedProperties(unbind, Set.of("id", "version", "periodId"));
        service.update(unbind);
        verify(orders, times(2)).update(savedCaptor.capture(), any());
        assertNull(savedCaptor.getValue().getPeriodId());
        assertNull(savedCaptor.getValue().getPeriodName());

        // 场景 3：历史纯文本订单禁止不选 periodId 直接填新纯文本，未改或清空允许
        TradeOrderEntity legacyTextOrder = draftProductionOrder(78L, 1, null, "历史纯文本方案");
        when(orders.selectOne(any())).thenReturn(legacyTextOrder);
        TradeOrderUpdateDTO badText = new TradeOrderUpdateDTO();
        badText.setId(78L);
        badText.setVersion(1);
        badText.setPeriodName("伪造新文本方案");
        RequestUtil.recordSubmittedProperties(badText, Set.of("id", "version", "periodName"));
        assertThrows(BusinessException.class, () -> service.update(badText));

        // 场景 4：无实际变更时不触发 orders.update（不推进版本）
        clearInvocations(orders);
        TradeOrderUpdateDTO noOp = new TradeOrderUpdateDTO();
        noOp.setId(78L);
        noOp.setVersion(1);
        noOp.setRemark(legacyTextOrder.getRemark());
        RequestUtil.recordSubmittedProperties(noOp, Set.of("id", "version", "remark"));
        service.update(noOp);
        verify(orders, never()).update(any(TradeOrderEntity.class), any());
    }

    /** 来源可见性防探测：查询/筛选/排序共用可见表达式且过数据权限校验，列表/详情/导出裁剪不可见绑定方案而保留订单与历史纯文本。 */
    @Test
    void isolatesInvisibleBoundPeriodAcrossQuerySortPageDetailAndExport() {
        DataScopeResolver realResolver = mock(DataScopeResolver.class);
        when(realResolver.read(DataScopeTypeEnum.PRODUCTION_ORDER))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        DataScopeOperations realScopes = new DataScopeOperations(realResolver);
        // 激活真实 FieldAccess（配合真实 productionOrder 字段查看授权），同时验证 PageUtil.validateHeaders 与 DataScopeOperations
        FieldAccess realFields = MvcConfig.fieldAccess();
        UserPermission viewPerms = new UserPermission();
        viewPerms.setPermissionList(List.of(ApsPeriodEntity.PERM_QUERY));
        viewPerms.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("productionOrder", "orderNo", true, false),
                new UserPermission.FieldGrant("productionOrder", "periodName", true, false)));
        RequestUtil.setPermissionSource(() -> viewPerms);

        try (FieldAccess.Scope ignored = realFields.activate()) {
            // 1) 无权读周期时：关键词、表头筛选和表头排序均仅放行 period_id IS NULL，保留其他可见字段命中
            TradeOrderQueryDTO noAccessQuery = new TradeOrderQueryDTO();
            noAccessQuery.setKeyword("私密周期");
            PageParam.HeaderFilter pf = new PageParam.HeaderFilter();
            pf.setField("periodName");
            pf.setValue("私密");
            noAccessQuery.setHeaderFilters(List.of(pf));
            PageParam.HeaderSort ps = new PageParam.HeaderSort();
            ps.setField("periodName");
            ps.setAsc(true);
            noAccessQuery.setHeaderSort(ps);

            LambdaQueryWrapper<TradeOrderEntity> noAccessWrapper = noAccessQuery.toWrapper(
                    List.of(), null, new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()), false);
            realScopes.read(noAccessWrapper, DataScopeTypeEnum.PRODUCTION_ORDER, TradeOrderEntity::getDepartmentId);
            String noAccessSql = noAccessWrapper.getCustomSqlSegment();
            assertTrue(noAccessSql.contains("CASE WHEN trade_order.period_id IS NULL THEN trade_order.period_name ELSE NULL END"),
                    "无权读周期时仅允许未绑定历史文本进入匹配与排序");
            assertTrue(noAccessSql.contains("order_no LIKE"), "关键词不可因方案不可见阻断订单号等其他可见列命中");
            assertFalse(noAccessSql.contains("aps_period"), "无权或 NONE 范围不应拼接 aps_period EXISTS");

            // 2) 本人+部门范围时：EXISTS 参数化绑定，排序参数写入 paramNameValuePairs 且通过 DataScopeOperations 校验
            ResolvedDataScope partialScope = new ResolvedDataScope(
                    ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 99L, List.of(10L, 20L));
            LambdaQueryWrapper<TradeOrderEntity> partialWrapper = noAccessQuery.toWrapper(
                    List.of(), null, partialScope, true);
            realScopes.read(partialWrapper, DataScopeTypeEnum.PRODUCTION_ORDER, TradeOrderEntity::getDepartmentId);
            String partialSql = partialWrapper.getCustomSqlSegment();
            assertTrue(partialSql.contains("SELECT 1 FROM aps_period ap WHERE ap.id = trade_order.period_id AND ap.deleted = 0"));
            assertTrue(partialSql.contains("ap.create_by ="));
            assertTrue(partialSql.contains("ap.department_id IN"));
            assertTrue(partialWrapper.getParamNameValuePairs().containsValue(99L));
            assertTrue(partialWrapper.getParamNameValuePairs().containsValue(10L));
            assertTrue(partialWrapper.getParamNameValuePairs().containsValue(20L));
        }

        // 3) 列表与导出裁剪：可见周期(10)保留、不可见周期(20)清空 periodId/periodName 但不隐藏订单、未绑定历史纯文本保留
        TradeOrderEntity visibleBound = draftProductionOrder(1L, 0, 10L, "可见大货方案");
        TradeOrderEntity hiddenBound = draftProductionOrder(2L, 0, 20L, "跨部门私密方案");
        TradeOrderEntity legacyUnbound = draftProductionOrder(3L, 0, null, "历史手填方案");

        Page<TradeOrderEntity> mockPage = new Page<>(1, 10);
        mockPage.setRecords(List.of(visibleBound, hiddenBound, legacyUnbound));
        mockPage.setTotal(3);
        when(orders.selectPage(any(), any())).thenReturn(mockPage);
        when(lines.selectList(any())).thenReturn(List.of());

        ApsPeriodEntity visiblePeriodRow = new ApsPeriodEntity();
        visiblePeriodRow.setId(10L);
        when(apsPeriodDao.selectList(any())).thenReturn(List.of(visiblePeriodRow));

        try (FieldAccess.Scope ignored = realFields.activate()) {
            TradeOrderQueryDTO pageQuery = new TradeOrderQueryDTO();
            pageQuery.setPageNum(1L);
            pageQuery.setPageSize(10L);
            List<TradeOrderVO> pageRecords = service.queryPage(pageQuery).getList();
            assertEquals(3, pageRecords.size(), "绝不能因关联周期不可见过滤整张订单");
            assertEquals("可见大货方案", pageRecords.get(0).getPeriodName());
            assertEquals(10L, pageRecords.get(0).getPeriodId());
            assertNull(pageRecords.get(1).getPeriodId());
            assertNull(pageRecords.get(1).getPeriodName());
            assertEquals("历史手填方案", pageRecords.get(2).getPeriodName());

            List<TradeOrderExcelVO> exported = service.exportRows(pageQuery).rows();
            assertEquals(3, exported.size());
            assertEquals("可见大货方案", exported.get(0).getPeriodName());
            assertNull(exported.get(1).getPeriodName());
            assertEquals("历史手填方案", exported.get(2).getPeriodName());
        }
    }

    /** 验证新增预览 DTO/VO 及其嵌套 Row 可与订单、Variant 及周期节点 VO 一同注册进 FieldAccess 且零冲突。 */
    @Test
    void previewModelsRegisterCleanlyWithFieldAccess() {
        FieldAccess registry = new FieldAccess(
                List.of(new FieldAccess.Variant("fabricPurchase", "productionOrder", "生产订单",
                        () -> OrderKind.current() == OrderKind.PRODUCTION_ORDER)),
                TradeOrderVO.class,
                ProductionMilestoneVO.class,
                ProductionMilestonePreviewDTO.class,
                ProductionMilestonePreviewVO.class,
                ProductionMilestonePreviewVO.Row.class);
        assertNotNull(registry.definition("productionOrder", "periodName"));
        assertNotNull(registry.definition("productionOrder", "milestones"));
        assertNotNull(registry.definition("productionOrderMilestone", "nodeName"));
        assertNotNull(registry.definition("productionOrderMilestone", "plannedDate"));
    }

    private void bindProductionController() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, new HandlerMethod(
                new ProductionOrderController(service, null, null),
                ProductionOrderController.class.getMethod("previewMilestones", ProductionMilestonePreviewDTO.class)));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private void bindFabricPurchaseController() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, new HandlerMethod(
                new FabricPurchaseController(service, null, null),
                FabricPurchaseController.class.getMethod("create", TradeOrderAddDTO.class)));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private void setUserPermissions(boolean admin, List<String> permissionList) {
        RequestUser user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(1L);
        when(user.getDepartmentId()).thenReturn(100L);
        when(user.getAdministratorFlag()).thenReturn(admin);
        RequestUtil.setRequestUser(user);
        UserPermission perm = new UserPermission();
        perm.setPermissionList(permissionList);
        RequestUtil.setPermissionSource(() -> perm);
    }

    private static ApsPeriodVO buildPeriod(Long id, int version, Long workflowId, int workflowVersion,
                                           List<ApsPeriodRowVO> rows) {
        ApsPeriodVO vo = new ApsPeriodVO();
        vo.setId(id);
        vo.setName("大货周期" + id);
        vo.setVersion(version);
        vo.setDisabledFlag(0);
        vo.setWorkflowId(workflowId);
        vo.setWorkflowVersion(workflowVersion);
        vo.setOrderType(0);
        vo.setRows(rows);
        return vo;
    }

    private static ApsPeriodRowVO periodRow(Long workflowRowId, Long nodeId, String nodeName,
                                            int nodeVersion, int sortOrder) {
        ApsPeriodRowVO row = new ApsPeriodRowVO();
        row.setWorkflowRowId(workflowRowId);
        row.setNodeId(nodeId);
        row.setNodeName(nodeName);
        row.setNodeVersion(nodeVersion);
        row.setScheduleType(sortOrder == 1 ? 1 : 2);
        row.setSortOrder(sortOrder);
        return row;
    }

    private static TradeOrderEntity draftProductionOrder(Long id, int version, Long periodId, String periodName) {
        TradeOrderEntity order = new TradeOrderEntity();
        order.setId(id);
        order.setVersion(version);
        order.setKind(OrderKind.PRODUCTION_ORDER.name());
        order.setStatus("DRAFT");
        order.setPartyId(50L);
        order.setOrderDate(LocalDate.of(2026, 12, 1));
        order.setDeliveryDate(LocalDate.of(2026, 12, 20));
        order.setPeriodId(periodId);
        order.setPeriodName(periodName);
        order.setExchangeRate(BigDecimal.ONE);
        order.setTotalQty(BigDecimal.TEN);
        order.setTotalAmount(new BigDecimal("10.00000000"));
        order.setLocalAmount(new BigDecimal("10.00000000"));
        return order;
    }

    private static OrderLineEntity existingOrderLine(Long id, Long orderId) {
        OrderLineEntity line = new OrderLineEntity();
        line.setId(id);
        line.setOrderId(orderId);
        line.setPositionNo(1);
        line.setItemId(100L);
        line.setItemCode("ST-001");
        line.setItemName("衬衫款");
        line.setQuantity(BigDecimal.TEN);
        line.setPrice(BigDecimal.ONE);
        line.setAmount(new BigDecimal("10.00000000"));
        return line;
    }

    private static ProductionMilestoneEntity milestoneRow(Long id, Long orderId, int positionNo,
                                                          Long nodeId, String nodeName, Long workflowRowId,
                                                          LocalDate plannedDate, int manualAdjustedFlag,
                                                          LocalDate actualDate) {
        ProductionMilestoneEntity row = new ProductionMilestoneEntity();
        row.setId(id);
        row.setOrderId(orderId);
        row.setPositionNo(positionNo);
        row.setNodeId(nodeId);
        row.setNodeName(nodeName);
        row.setWorkflowRowId(workflowRowId);
        row.setPlannedDate(plannedDate);
        row.setManualAdjustedFlag(manualAdjustedFlag);
        row.setActualDate(actualDate);
        row.setVersion(0);
        return row;
    }

    private static TradeOrderAddDTO buildCreateOrderWithReschedule(ProductionMilestonePreviewVO preview, Integer cycleDays) {
        TradeOrderAddDTO dto = new TradeOrderAddDTO();
        dto.setPartyId(50L);
        dto.setOrderDate(LocalDate.of(2026, 12, 6));
        dto.setPlannedOfflineDate(LocalDate.of(2026, 12, 16));
        dto.setExFactoryDate(LocalDate.of(2026, 12, 18));
        dto.setDeliveryDate(LocalDate.of(2026, 12, 20));
        dto.setCycleDays(cycleDays);
        dto.setPeriodId(preview.getPeriodId());
        OrderLineAddDTO line = new OrderLineAddDTO();
        line.setItemId(100L);
        line.setQuantity(BigDecimal.TEN);
        line.setPrice(BigDecimal.ONE);
        dto.setLines(List.of(line));
        dto.setMilestoneReschedule(toReschedule(preview));
        return dto;
    }

    private static ProductionMilestonePreviewDTO.Reschedule toReschedule(ProductionMilestonePreviewVO preview) {
        ProductionMilestonePreviewDTO.Reschedule reschedule = new ProductionMilestonePreviewDTO.Reschedule();
        reschedule.setPeriodId(preview.getPeriodId());
        reschedule.setPeriodVersion(preview.getPeriodVersion());
        reschedule.setWorkflowId(preview.getWorkflowId());
        reschedule.setWorkflowVersion(preview.getWorkflowVersion());
        reschedule.setNodeVersions(new LinkedHashMap<>(preview.getNodeVersions()));
        reschedule.setAdded(preview.getAdded().stream().map(r -> {
            ProductionMilestonePreviewDTO.RescheduleRow row = new ProductionMilestonePreviewDTO.RescheduleRow();
            row.setWorkflowRowId(r.getWorkflowRowId());
            row.setNodeId(r.getNodeId());
            row.setPlannedDate(r.getPlannedDate());
            return row;
        }).toList());
        reschedule.setUpdated(preview.getUpdated().stream().map(r -> {
            ProductionMilestonePreviewDTO.RescheduleRow row = new ProductionMilestonePreviewDTO.RescheduleRow();
            row.setId(r.getId());
            row.setWorkflowRowId(r.getWorkflowRowId());
            row.setNodeId(r.getNodeId());
            row.setPlannedDate(r.getPlannedDate());
            return row;
        }).toList());
        return reschedule;
    }

    /** 仅将 patch 中显式登记为已提交的属性覆盖到 original 副本，用于单测模拟 FieldAccess.merge 语义。 */
    private static Object mergeBySubmittedProperties(Object original, Object patch) {
        Set<String> submitted = RequestUtil.getSubmittedProperties(patch);
        if (submitted == null || submitted.isEmpty()) {
            return original;
        }
        var target = new org.springframework.beans.BeanWrapperImpl(original);
        var source = new org.springframework.beans.BeanWrapperImpl(patch);
        for (String name : submitted) {
            if (target.isWritableProperty(name) && source.isReadableProperty(name)) {
                target.setPropertyValue(name, source.getPropertyValue(name));
            }
        }
        return original;
    }
}
