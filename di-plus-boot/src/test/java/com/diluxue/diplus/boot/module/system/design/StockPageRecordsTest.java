package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseRuleService;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.task.service.OrderTaskService;
import com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService;
import com.diluxue.diplus.boot.module.business.material.pricing.service.MaterialPricingService;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.transfer;
import static com.diluxue.diplus.boot.module.system.design.PageModule.stockTransfer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 复核通用动态字段入口，防止绕过原单的权限、来源行可见范围和加锁顺序。 */
class StockPageRecordsTest {
    /** 模拟财务原单锁定及来源复核。 */
    private final FinanceService finance=mock(FinanceService.class);
    /** 模拟检验单来源授权和锁定复查。 */
    private final SupplyService supply=mock(SupplyService.class);
    /** 支持独立切换款号来源与目标页字段的读取授权。 */
    private final FieldAccess fields=mock(FieldAccess.class);
    private final StockService stock = mock(StockService.class);
    private final CooperationService cooperation = mock(CooperationService.class);
    private final BasicWarehouseRuleService rules = mock(BasicWarehouseRuleService.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final PageRecordDao dao = mock(PageRecordDao.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TransactionStatus status = mock(TransactionStatus.class);
    private final SalesService sales=mock(SalesService.class);
    /** 制单批改需重新复核生产单。 */
    private final MpsService mps=mock(MpsService.class);
    private final OrderTaskService tasks=mock(OrderTaskService.class);
    private final FinishedInspectionService inspections=mock(FinishedInspectionService.class);
    private final MaterialPricingService pricing=mock(MaterialPricingService.class);
    private final QualityPlanService plans=mock(QualityPlanService.class);

    /** 通知按类别分别校验仓库和来源。 */
    private final NoticeService notices=mock(NoticeService.class);
    /** 日历以已生成日期版本为准。 */
    private final WorkdayService workdays=mock(WorkdayService.class);
    /** 将本人关联查看范围与原始范围分别模拟。 */
    private final DataScopeResolver scopes=mock(DataScopeResolver.class);
    private PageRecords records;

    /** 配置已登录用户 -> 准备各业务服务、页面和事务 -> 保持其他模块默认无权。 */
    @BeforeEach
    void initialize() {
        // 登录用户拥有单据自身的操作权，仓库及批次需单独复核。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(77L);
        RequestUtil.setRequestUser(user);
        var permission = new UserPermission();
        permission.setPermissionList(List.of("stock:transfer:query", "stock:transfer:export", "stock:transfer:update"));
        RequestUtil.setPermissionSource(() -> permission);
        var layouts = mock(PageDesignDao.class);
        when(layouts.current("stockTransfer")).thenReturn(new PageDesignDao.Page("stockTransfer", 7, "{}"));
        when(layouts.current("cooperationRefund")).thenReturn(new PageDesignDao.Page("cooperationRefund", 7, "{}"));
        when(layouts.current("basicWarehouseRule")).thenReturn(new PageDesignDao.Page("basicWarehouseRule", 7, "{}"));
        when(fields.canView("stockTransfer","status")).thenReturn(true);
        when(fields.canView("stockSelfin","status")).thenReturn(true);
        // 新单据授予状态查看权，避免对来源权限的断言被其他权限提前拦截。
        for (var module:List.of(PageModule.financeAdvance, PageModule.supplyFabricQuality, PageModule.salesOrder,
                PageModule.supplyFabricDelivery, PageModule.financePayout, PageModule.financePrepayment,
                PageModule.orderTask, PageModule.finishedInspection, PageModule.materialPricing, PageModule.qualityPlan,
                PageModule.mpsOrder, PageModule.noticeFabric, PageModule.noticeAccessory,
                PageModule.supplySchedule, PageModule.supplyProgress, PageModule.supplyOutsource, PageModule.supplyAccept,
                PageModule.supplyIssue, PageModule.supplyExtra, PageModule.supplyRefund,
                PageModule.supplyReceipt, PageModule.supplyQuality, PageModule.supplyInbound,
                PageModule.supplyReject, PageModule.supplyReturn, PageModule.supplyHold, PageModule.supplyTransit,
                PageModule.supplySubstitute, PageModule.supplySettlement, PageModule.supplyPayment,
                PageModule.stockFactoryreject, PageModule.stockSalereturn)) {
            // 统一页面版本便于覆盖批量写入和来源撤权。
            when(layouts.current(module.name())).thenReturn(new PageDesignDao.Page(module.name(),7,"{}"));
            when(fields.canView(module.name(),"status")).thenReturn(true);
        }
        when(fields.canView("cooperationRefund","status")).thenReturn(true);
        when(fields.canView("basicWarehouse","code")).thenReturn(true);
        when(fields.canView("basicWarehouse","name")).thenReturn(true);
        when(scopes.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,77L,List.of()));
        when(tx.getTransaction(any())).thenReturn(status);
        @SuppressWarnings("unchecked")
        ObjectProvider<StockService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(stock);
        @SuppressWarnings("unchecked")
        ObjectProvider<CooperationService> coopProvider = mock(ObjectProvider.class);
        when(coopProvider.getObject()).thenReturn(cooperation);
        @SuppressWarnings("unchecked")
        ObjectProvider<BasicWarehouseRuleService> ruleProvider = mock(ObjectProvider.class);
        when(ruleProvider.getObject()).thenReturn(rules);
        // 运行时按需解析原单服务。
        @SuppressWarnings("unchecked")
        ObjectProvider<FinanceService> financeProvider=mock(ObjectProvider.class);
        // 所有财务入口共用业务服务，具体类别由请求路径的枚举决定。
        when(financeProvider.getObject()).thenReturn(finance);
        @SuppressWarnings("unchecked")
        ObjectProvider<SalesService> salesProvider=mock(ObjectProvider.class);
        when(salesProvider.getObject()).thenReturn(sales);
        // 工作日历与业务单据用同一布局版本，但无审核状态。
        when(layouts.current("workday")).thenReturn(new PageDesignDao.Page("workday",7,"{}"));
        // 三个服务均在相应模块实际访问时才加载。
        @SuppressWarnings("unchecked")
        ObjectProvider<MpsService> mpsProvider=mock(ObjectProvider.class);
        when(mpsProvider.getObject()).thenReturn(mps);
        @SuppressWarnings("unchecked")
        ObjectProvider<NoticeService> noticeProvider=mock(ObjectProvider.class);
        when(noticeProvider.getObject()).thenReturn(notices);
        @SuppressWarnings("unchecked")
        ObjectProvider<WorkdayService> calendarProvider=mock(ObjectProvider.class);
        when(calendarProvider.getObject()).thenReturn(workdays);
        @SuppressWarnings("unchecked")
        ObjectProvider<OrderTaskService> tasksProvider=mock(ObjectProvider.class);
        when(tasksProvider.getObject()).thenReturn(tasks);
        @SuppressWarnings("unchecked")
        ObjectProvider<FinishedInspectionService> inspectionsProvider=mock(ObjectProvider.class);
        when(inspectionsProvider.getObject()).thenReturn(inspections);
        @SuppressWarnings("unchecked")
        ObjectProvider<MaterialPricingService> pricingProvider=mock(ObjectProvider.class);
        when(pricingProvider.getObject()).thenReturn(pricing);
        @SuppressWarnings("unchecked")
        ObjectProvider<QualityPlanService> plansProvider=mock(ObjectProvider.class);
        when(plansProvider.getObject()).thenReturn(plans);
        records = new PageRecords(design,layouts,dao,fields,scopes,supply,provider,coopProvider,ruleProvider,financeProvider,
                salesProvider,tasksProvider,inspectionsProvider,pricingProvider,plansProvider,mpsProvider,noticeProvider,calendarProvider,tx);
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 入库触发领料 -> 工作区选中范围和导出模板均先核对有权的实际触发单，再统计或读值。 */
    @Test void processingIssuesNarrowRowsBeforeExtensionCountsAndExports() {
        for (var module : List.of(PageModule.cooperationMaterial, PageModule.cooperationFabricissue, PageModule.cooperationAccessoryissue)) {
            var grants = new UserPermission();
            grants.setPermissionList(List.of(module.queryPermission(), module.prefix + "export"));
            RequestUtil.setPermissionSource(() -> grants);
            var selected = List.of(10L, 11L);
            when(cooperation.extensionIssueIds(module.cooperation(), selected, true)).thenReturn(List.of(11L));
            when(cooperation.extensionIssueIds(module.cooperation(), null, true)).thenReturn(List.of());
            records.list(module, null, null, 1, 20, selected);
            records.exportRows(module, null, null);
            verify(dao).count(argThat(q -> q.module().equals(module.name()) && List.of(11L).equals(q.ids())));
            verify(dao).count(argThat(q -> q.module().equals(module.name()) && List.of().equals(q.ids())));
            verify(cooperation).extensionIssueIds(module.cooperation(), null, true);
        }
    }

    /** 检查规格投影 -> 缺任一来源授权时拒绝 -> 允许后仅返回主表可见列，禁用编辑及原档通知。 */
    @Test void skuProjectionCannotEscalateToSourceActionsOrBypassTargetFields() {
        // 先授予目标页全部操作权，但不含款号查询。
        var grants=new UserPermission();
        // 不得绕过款号操作权及规格整组授权。
        grants.setPermissionList(List.of("product:price:query","product:price:update"));
        RequestUtil.setPermissionSource(() -> grants);
        assertThrows(BusinessException.class,() -> records.schema(PageModule.productPrice));
        grants.setPermissionList(List.of("product:price:query","product:price:update","product:item:query"));
        assertThrows(BusinessException.class,() -> records.schema(PageModule.productPrice));
        // 此时尚未授权任一款类，即使已具备规格查看权也不能取得目录。
        when(fields.canView("productItem","skus")).thenReturn(true);
        assertThrows(BusinessException.class,() -> records.schema(PageModule.productPrice));
        grants.setPermissionList(List.of("product:price:query","product:price:update","product:item:query","product:item:queryFormalItem"));
        // 款号允许查看编码和名称，但目标页面仅授权名称。
        when(fields.canView("productItem","code")).thenReturn(true);
        when(fields.canView("productItem","name")).thenReturn(true);
        when(fields.canView("productPrice","itemName")).thenReturn(true);
        // 仅能查看款名时保留基本列，不加载来源动态目录和选项。
        assertTrue(records.schema(PageModule.productPrice).fields().isEmpty());
        records.list(PageModule.productPrice,null,null,1,20,null);
        verify(dao).count(argThat(q -> !q.showCode() && q.showName() && !q.writable()));
        verify(design, never()).schema("productItem");
        when(fields.canView("productPrice","itemId")).thenReturn(true);
        // 用可编辑的款号字段模拟原档，断言投影会取消写权限。
        var field=new PageDesignService.Field("ext_1","主档字段",PageDesignService.Kind.TEXT,null,"name",true,true,true,false,true);
        // 款号的明细字段不进入规格投影。
        var detail=new PageDesignService.Field("ext_2","明细字段",PageDesignService.Kind.TEXT,null,"rows.colors",true,true,true,false,true);
        // 构造已获授权的款号原档与可独立调用的按钮。
        when(design.schema("productItem")).thenReturn(new PageDesignService.Schema(3,List.of(
                new PageDesignService.Visible(field,true,true,List.of()),
                new PageDesignService.Visible(detail,true,true,List.of())),List.of("通知"),new PageDesignService.Appearance(
                List.of(), List.of(), List.of("ext_1", "ext_2", "name"), List.of(), List.of(), List.of())));
        // 规格页仅保留一项只读列。
        var projection=records.schema(PageModule.productPrice);
        // 原按钮和写入能力均不传播。
        assertTrue(projection.buttons().isEmpty());
        assertEquals(List.of("ext_1"), projection.appearance().formHidden());
        assertEquals(List.of(new PageDesignService.Visible(field,false,false,List.of())),projection.fields());
        // 获得双侧的编码权限后，可以显示款号，投影仍然不能写入。
        records.list(PageModule.productPrice,null,null,1,20,null);
        verify(dao).count(argThat(q -> q.showCode() && q.showName() && !q.writable()));
    }

    @Test
    void webhookPassesTheMappedPathsToTheSourcePermissionCheck() {
        var beans = mock(org.springframework.beans.factory.BeanFactory.class);
        when(beans.getBean(StockService.class)).thenReturn(stock);
        var source = new WebhookSources(beans,new com.fasterxml.jackson.databind.ObjectMapper(),mock(FieldAccess.class));
        var paths = Set.of("lines","lines.color","lines.binName");
        when(stock.webhook(transfer,1L,paths)).thenThrow(BusinessException.class);
        assertThrows(BusinessException.class, () -> source.load("stockTransfer",1L,paths));
        verify(stock).webhook(transfer,1L,paths);
    }

    @Test
    void warehouseRuleExtensionWritesRecheckOriginalWarehouse() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("basic:warehouseRule:query","basic:warehouseRule:update","basic:warehouse:query"));
        RequestUtil.setPermissionSource(() -> grants);
        doThrow(BusinessException.class).when(rules).verifyExtensionUpdate(1L,2);
        var patch = new PageRecords.Patch(1L,2,7,Map.of());
        assertThrows(BusinessException.class, () -> records.update(PageModule.basicWarehouseRule,List.of(patch)));
        verify(rules).verifyExtensionUpdate(1L,2);
        verify(tx).rollback(status);
        verifyNoInteractions(dao);
    }

    @Test
    void warehouseCatalogPermissionDoesNotGrantWarehouseRuleChangeLogs() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("basic:warehouse:query", "basic:warehouserule:query"));
        RequestUtil.setPermissionSource(() -> grants);
        int ruleType = DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE;
        assertTrue(DataChangeLogQueryDTO.excludedBasicTypes().contains(ruleType));
        grants.setPermissionList(List.of("basic:warehouseRule:query"));
        assertFalse(DataChangeLogQueryDTO.excludedBasicTypes().contains(ruleType));
    }

    /** 对强制关联来源的库存和检验单撤销转单权 -> 模板写入拒绝 -> 恢复后允许通过入口检查。 */
    @Test
    void forcedSourcesNeedTransferPermissionEvenForExtensionWorkbooks() {
        // 仅修改和导入都不能替代转单权。
        var grants = new UserPermission();
        // 复用同一模拟身份，确认没有缓存转单权限。
        RequestUtil.setPermissionSource(() -> grants);
        // 每个入口使用自身的权限前缀。
        for (var module:List.of(PageModule.stockSelfin, PageModule.stockFactoryreject,
                PageModule.stockSalereturn, PageModule.supplyFabricQuality)) {
            // 不借用其他模块同名操作。
            String prefix=module.prefix;
            // 不具备转单权时拒绝写入。
            grants.setPermissionList(List.of(prefix+"query",prefix+"import",prefix+"update"));
            assertThrows(BusinessException.class, () -> records.excel(module,true));
            // 具备全部权限时允许进一步读取页面。
            grants.setPermissionList(List.of(prefix+"query",prefix+"import",prefix+"update",prefix+"transfer"));
            assertDoesNotThrow(() -> records.excel(module,true));
        }
    }

    /** 送货查询按采购来源收窄且不套仓库，批改与财务对账都不能省略来源权限。 */
    @Test void deliveryAndAccountWorkbookRequireSourcePermission() {
        var grants=new UserPermission();
        RequestUtil.setPermissionSource(() -> grants);
        for (var module:List.of(PageModule.supplyFabricDelivery,PageModule.financePayout,PageModule.financePrepayment)) {
            var prefix=module.prefix;
            grants.setPermissionList(List.of(prefix+"query",prefix+"import",prefix+"update"));
            assertThrows(BusinessException.class,()->records.excel(module,true));
            String action=module.finance()!=null ? "source" : "transfer";
            grants.setPermissionList(List.of(prefix+"query",prefix+"import",prefix+"update",prefix+action));
            assertDoesNotThrow(()->records.excel(module,true));
            if (module.supply()!=null) {
                when(supply.deliveryIds(module.supply(),List.of(1L,2L))).thenReturn(List.of(1L));
                records.list(module,null,null,1,20,List.of(1L,2L));
                verify(dao).count(argThat(q->q.ids().equals(List.of(1L)) && q.warehouses().isEmpty()));
            }
        }
    }

    /** 各自声明可见来源 -> 查阅计数前必须取交集 -> 业务服务拒绝修改时不允许写入任何扩展值。 */
    @Test void productionExtensionsFollowOriginalSourceAndWarehouse() {
        // 申请两个主键，来源权限只允许一个。
        var ids=List.of(7L,8L);
        when(mps.extensionWritable()).thenReturn(true);
        when(mps.extensionIds(ids)).thenReturn(List.of(8L));
        when(notices.extensionIds(NoticeKind.fabric,ids)).thenReturn(List.of(7L));
        when(notices.extensionIds(NoticeKind.accessory,ids)).thenReturn(List.of());
        // 写入时模拟原单权限或状态变动。
        doThrow(BusinessException.class).when(mps).verifyExtensionUpdate(8L);
        doThrow(BusinessException.class).when(notices).verifyExtensionUpdate(any(),eq(8L));
        for (var module:List.of(PageModule.mpsOrder,PageModule.noticeFabric,PageModule.noticeAccessory)) {
            // 各入口只有当前业务权限，禁止跨单借用。
            var grants=new UserPermission();
            grants.setPermissionList(List.of(module.queryPermission(),module.updatePermission(),module.prefix+"import"));
            RequestUtil.setPermissionSource(() -> grants);
            // 仅通知受发料仓限制，空来源必须保留为空集。
            records.list(module,null,null,1,20,ids);
            verify(dao).count(argThat(q->q.module().equals(module.name()) &&
                    q.ids().equals(module==PageModule.mpsOrder ? List.of(8L)
                            : module==PageModule.noticeFabric ? List.of(7L) : List.of())
                    && q.warehouses().size()==(module==PageModule.mpsOrder ? 0 : 1)));
            assertThrows(BusinessException.class,()->records.update(module,List.of(new PageRecords.Patch(8L,1,7,Map.of()))));
        }
        // 任一来源复核失败不得继续锁定或写入。
        verify(tx,times(3)).rollback(status);
        verify(dao,never()).rows(any());
    }

    /** 来源筛选须先于计数，进入写事务后再次检查来源。已发布的方案即使有修改权也不可覆盖。 */
    @Test void taskInspectionPriceAndPlanRecheckSourcesBeforeWorkbookWrites() {
        var ids=List.of(7L,8L);
        when(tasks.extensionIds(ids)).thenReturn(List.of(8L));
        when(inspections.extensionWritable()).thenReturn(true);
        when(inspections.extensionIds(ids,false)).thenReturn(List.of(8L));
        when(pricing.extensionIds(ids)).thenReturn(List.of(8L));
        when(plans.extensionIds(ids)).thenReturn(List.of(8L));
        doThrow(BusinessException.class).when(tasks).verifyExtensionUpdate(8L);
        doThrow(BusinessException.class).when(inspections).verifyExtensionUpdate(8L);
        doThrow(BusinessException.class).when(pricing).verifyExtensionUpdate(8L);
        doThrow(BusinessException.class).when(plans).updateExtensions(8L,1,Map.of());
        for (var module:List.of(PageModule.orderTask,PageModule.finishedInspection,PageModule.materialPricing,PageModule.qualityPlan)) {
            var grants=new UserPermission();
            grants.setPermissionList(List.of(module.queryPermission(),module.updatePermission(),module.prefix+"import"));
            RequestUtil.setPermissionSource(() -> grants);
            var state=module==PageModule.qualityPlan ? "published" : "status";
            when(fields.canView(module.name(),state)).thenReturn(false);
            assertThrows(BusinessException.class,()->records.excel(module,true));
            when(fields.canView(module.name(),state)).thenReturn(true);
            records.list(module,null,null,1,20,ids);
            verify(dao).count(argThat(q->q.module().equals(module.name()) && q.ids().equals(List.of(8L))));
            assertThrows(BusinessException.class,()->records.update(module,List.of(new PageRecords.Patch(8L,1,7,Map.of()))));
        }
        verify(tx,times(4)).rollback(status);
        verify(dao,never()).rows(any());
    }

    /** 关联用户可读 -> 导出单独复核操作 -> 只按原始范围生成工作簿，查询仍保留原有关联条件。 */
    @Test void linkedViewerCannotExportProductionOrFinancialEntries() {
        // 用不同范围对象区分查看、导出两个入口，防止普通查看权被复用。
        var linked=new ResolvedDataScope(ResolvedDataScope.Kind.ALL,77L,List.of());
        var original=new ResolvedDataScope(ResolvedDataScope.Kind.SELF,77L,List.of());
        for (var module:List.of(PageModule.mpsOrder,PageModule.noticeFabric,PageModule.noticeAccessory,PageModule.financePrepayment,
                PageModule.orderTask,PageModule.finishedInspection)) {
            // 同一用户在各模块可通过人员关联看到其他单据，但只允许导出自己创建的单据。
            when(scopes.read(module.scope())).thenReturn(linked);
            when(scopes.resolve(module.scope())).thenReturn(original);
            var grants=new UserPermission();
            grants.setPermissionList(List.of(module.queryPermission()));
            RequestUtil.setPermissionSource(() -> grants);
            // 缺本模块导出权时直接拒绝，授予后查询与导出仍按各自范围。
            assertThrows(BusinessException.class,()->records.exportRows(module,null,null));
            grants.setPermissionList(List.of(module.queryPermission(),module.prefix+"export"));
            records.list(module,null,null,1,20,null);
            records.exportRows(module,null,null);
            verify(dao).count(argThat(q -> q.module().equals(module.name()) && q.scope()==linked));
            verify(dao).count(argThat(q -> q.module().equals(module.name()) && q.scope()==original));
        }
    }

    /** 技术资料部分可见时，工作簿明细条件与通知都要逐项复核。 */
    @Test void inspectionLineFiltersRequireFullSourceVisibility() {
        var grants=new UserPermission();
        grants.setPermissionList(List.of("quality:finished:query","quality:finished:export"));
        RequestUtil.setPermissionSource(() -> grants);
        String module="finishedInspection";
        var column=new PageDesignService.Field("ext_8","备注",PageDesignService.Kind.TEXT,null,"rows.lines",true,false,true,false,true);
        when(design.schema(module)).thenReturn(new PageDesignService.Schema(2,
                List.of(new PageDesignService.Visible(column,false,false,List.of())),List.of(),null));
        when(design.filters(module,"line")).thenReturn(List.of(new PageDesignService.Filter("ext_8",List.of("a"),true)));
        when(inspections.extensionIds(null,true)).thenReturn(List.of());
        records.exportRows(PageModule.finishedInspection,null,"line");
        verify(inspections).extensionIds(null,true);
        verify(dao).count(argThat(q -> q.ids()!=null && q.ids().isEmpty()));
        var beans=mock(org.springframework.beans.factory.BeanFactory.class);
        when(beans.getBean(FinishedInspectionService.class)).thenReturn(inspections);
        var source=new WebhookSources(beans,new com.fasterxml.jackson.databind.ObjectMapper(),fields);
        var paths=Set.of("lines","lines.actual");
        when(inspections.webhook(1L,paths)).thenThrow(BusinessException.class);
        assertThrows(BusinessException.class,()->source.load(module,1L,paths));
        verify(inspections).webhook(1L,paths);
    }

    /** 授权查询了任务，但已无权读取责任人，映射责任人时必须拒发。 */
    @Test void taskNotificationRechecksStaffVisibility() {
        var grants=new UserPermission();
        grants.setPermissionList(List.of("order:task:query"));
        RequestUtil.setPermissionSource(() -> grants);
        var beans=mock(org.springframework.beans.factory.BeanFactory.class);
        when(beans.getBean(OrderTaskService.class)).thenReturn(tasks);
        var source=new WebhookSources(beans,new com.fasterxml.jackson.databind.ObjectMapper(),fields);
        when(tasks.extensionIds(List.of(1L))).thenReturn(List.of(1L));
        var task=new com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO();
        task.setId(1L);
        when(tasks.detail(1L)).thenReturn(task);
        assertThrows(BusinessException.class,()->source.load("orderTask",1L,Set.of("assigneeName")));
        verify(tasks).detail(1L);
    }

    /** 日期撤权 -> 导出和批改拒绝 -> 重新授权仍需校验已生成日期及版本。 */
    @Test void calendarExtensionsRequireViewablePersistedDay() {
        // 只有动态值维护操作权，没有日期查看权。
        var grants=new UserPermission();
        grants.setPermissionList(List.of("basic:workday:query","basic:workday:update","basic:workday:import","basic:workday:export"));
        RequestUtil.setPermissionSource(() -> grants);
        assertThrows(BusinessException.class,()->records.excel(PageModule.workday,false));
        assertThrows(BusinessException.class,()->records.excel(PageModule.workday,true));
        // 日期可见后仍不能修改未生成或版本过期的行。
        when(fields.canView("workday","day")).thenReturn(true);
        doThrow(BusinessException.class).when(workdays).updateExtensions(7L,2,Map.of());
        assertThrows(BusinessException.class,()->records.update(PageModule.workday,List.of(new PageRecords.Patch(7L,2,7,Map.of()))));
        verify(workdays).updateExtensions(7L,2,Map.of());
        verify(tx).rollback(status);
        verifyNoInteractions(dao);
    }

    /** 日期批改委派原服务逐日审计 -> 仅统计实际变化 -> 不调用通用版本更新。 */
    @Test void calendarBatchUsesAuditedWriter() {
        // 同一批两条有效日期，第一条保持原值。
        var grants=new UserPermission();
        grants.setPermissionList(List.of("basic:workday:query","basic:workday:update"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView("workday","day")).thenReturn(true);
        when(workdays.updateExtensions(8L,2,Map.of())).thenReturn(true);
        // 原服务返回布尔值，通用入口按实际变动计数。
        assertEquals(1,records.update(PageModule.workday,List.of(
                new PageRecords.Patch(7L,1,7,Map.of()),new PageRecords.Patch(8L,2,7,Map.of()))));
        verify(workdays).updateExtensions(7L,1,Map.of());
        verify(workdays).updateExtensions(8L,2,Map.of());
        verifyNoInteractions(dao);
    }

    /** 撤销销售规格权限，必须在读取动态值之前按主键顺序复核并回滚。 */
    @Test void revokedSalesSkuStopsWholeBatch() {
        var grants=new UserPermission();
        grants.setPermissionList(List.of("sales:order:query","sales:order:update"));
        RequestUtil.setPermissionSource(() -> grants);
        doThrow(BusinessException.class).when(sales).lockExtensionUpdates(any());
        assertThrows(BusinessException.class,()->records.update(PageModule.salesOrder,List.of(
                new PageRecords.Patch(8L,1,7,Map.of()),new PageRecords.Patch(2L,1,7,Map.of()))));
        verify(sales).lockExtensionUpdates(argThat(keys->List.copyOf(keys).equals(List.of(2L,8L))));
        verify(tx).rollback(status);
        verifyNoInteractions(dao);
    }

    /** 分别授予各执行模块操作权 -> 模拟原服务拒绝制单来源或锁排 -> 拒绝更改扩展且回滚事务。 */
    @Test void executionExtensionsRecheckProductionSourcesBeforeAnyWrite() {
        for (var kind:List.of(SupplyKind.Schedule,SupplyKind.Progress,SupplyKind.Outsource,SupplyKind.Accept,
                SupplyKind.Issue,SupplyKind.Extra,SupplyKind.Refund)) {
            // 各单据不能借用排产单的操作权。
            var grants = new UserPermission();
            grants.setPermissionList(List.of(kind.permission+"query",kind.permission+"update",kind.permission+"transfer"));
            RequestUtil.setPermissionSource(() -> grants);
            // 原业务判定为锁排或来源失效，工作簿不得改写动态值。
            doThrow(BusinessException.class).when(supply).verifyExtensionUpdate(kind,2L);
            assertThrows(BusinessException.class, () -> records.update(PageModule.valueOf(kind.resource),
                    List.of(new PageRecords.Patch(2L,1,7,Map.of()))));
            verify(supply).verifyExtensionUpdate(kind,2L);
        }
        // 每一批均应在进入通用更新前终止。
        verify(tx,times(7)).rollback(status);
        verifyNoInteractions(dao);
    }

    /** 普通转单的来源权限被撤回时，工作簿也应先复核原单，并在动态值写入前回滚。 */
    @Test void linkedSupplyExtensionsCannotSkipOriginalChecks() {
        var kinds = List.of(SupplyKind.Receipt, SupplyKind.Quality, SupplyKind.Inbound, SupplyKind.Reject, SupplyKind.Return,
                SupplyKind.Hold, SupplyKind.Transit, SupplyKind.Substitute, SupplyKind.Settlement, SupplyKind.Payment);
        for (var kind : kinds) {
            var grants = new UserPermission();
            grants.setPermissionList(List.of(kind.permission + "query", kind.permission + "update", kind.permission + "transfer",
                    "product:item:queryFormalItem"));
            RequestUtil.setPermissionSource(() -> grants);
            doThrow(BusinessException.class).when(supply).verifyExtensionUpdate(kind, 2L);
            assertThrows(BusinessException.class, () -> records.update(PageModule.valueOf(kind.resource),
                    List.of(new PageRecords.Patch(2L, 1, 7, Map.of()))));
            verify(supply).verifyExtensionUpdate(kind, 2L);
        }
        verify(tx, times(kinds.size())).rollback(status);
        verifyNoInteractions(dao);
    }

    /** 来源撤权 -> 检验单列表只能返回来源交集 -> 写入时原服务拒绝并回滚。 */
    @Test void inspectionScopeNarrowsPagesAndBlocksStaleWrites() {
        // 用户有本单操作权限，但没有第二条记录的来源范围。
        var grants = new UserPermission();
        // 通过通用工作区重查可见范围，查询不要求转单。
        grants.setPermissionList(List.of("supply:fabricquality:query","supply:fabricquality:update","supply:fabricquality:transfer"));
        RequestUtil.setPermissionSource(() -> grants);
        // 只允许第一条进入计数。
        when(supply.inspectionIds(SupplyKind.FabricQuality,List.of(1L,2L))).thenReturn(List.of(1L));
        records.list(PageModule.supplyFabricQuality,null,null,1,20,List.of(1L,2L));
        verify(dao).count(argThat(query -> query.ids().equals(List.of(1L))));
        // 第二条必须在业务服务层被拒绝，不能触及动态值。
        doThrow(BusinessException.class).when(supply).verifyExtensionUpdate(SupplyKind.FabricQuality,2L);
        assertThrows(BusinessException.class, () -> records.update(PageModule.supplyFabricQuality,
                List.of(new PageRecords.Patch(2L,1,7,Map.of()))));
        verify(supply).verifyExtensionUpdate(SupplyKind.FabricQuality,2L);
        verify(tx).rollback(status);
        verify(dao,never()).rows(any());
    }

    /** 有原单编辑权 -> 财务来源复核失败 -> 整批回滚，不进入后续动态写入。 */
    @Test void financeSourceRevocationRollsBack() {
        // 用户拥有原预收款单修改权限。
        var grants = new UserPermission();
        // 模拟已撤权的收款账户。
        grants.setPermissionList(List.of("finance:advance:query","finance:advance:update"));
        RequestUtil.setPermissionSource(() -> grants);
        doThrow(BusinessException.class).when(finance).verifyExtensionUpdate(FinanceKind.advance,1L);
        // 先校验真实来源，再读取工作区原单版本。
        assertThrows(BusinessException.class, () -> records.update(PageModule.financeAdvance,
                List.of(new PageRecords.Patch(1L,1,7,Map.of()))));
        verify(finance).verifyExtensionUpdate(FinanceKind.advance,1L);
        verify(tx).rollback(status);
        verifyNoInteractions(dao);
    }

    @Test
    void refundSourceRevocationStopsExtensionWriteBeforeReadingTheRow() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of("cooperation:refund:query","cooperation:refund:update","cooperation:refund:transfer"));
        RequestUtil.setPermissionSource(() -> grants);
        doThrow(BusinessException.class).when(cooperation).verifyExtensionUpdate(CooperationKind.refund,1L);
        var patch = new PageRecords.Patch(1L,1,7,Map.of());
        assertThrows(BusinessException.class, () -> records.update(PageModule.cooperationRefund,List.of(patch)));
        verify(cooperation).verifyExtensionUpdate(CooperationKind.refund,1L);
        verify(tx).getTransaction(argThat(def -> def.getIsolationLevel()==TransactionDefinition.ISOLATION_READ_COMMITTED));
        verify(tx).rollback(status);
        verifyNoInteractions(dao);
    }

    @Test
    void revokedWarehouseAccessBlocksGenericListAndExport() {
        doThrow(BusinessException.class).when(stock).requirePageQuery(transfer);
        assertThrows(BusinessException.class, () -> records.list(stockTransfer,null,null,1,20,null));
        assertThrows(BusinessException.class, () -> records.excel(stockTransfer,false));
        verifyNoInteractions(dao);
    }

    @Test
    void detailFilterCanOnlyNarrowTheSelectedRecords() {
        when(design.filters("stockTransfer","filter")).thenReturn(List.of(new PageDesignService.Filter("ext_100",List.of("a"),true)));
        when(stock.filterDocuments(transfer,"filter")).thenReturn(List.of(2L,3L));
        records.list(stockTransfer,null,"filter",1,20,List.of(1L,2L));
        verify(dao).count(argThat(query -> query.ids().equals(List.of(2L))));
    }

    @Test
    void stockLockFailureRollsBackTheWholeBatchBeforeTouchingAnyExtension() {
        doThrow(BusinessException.class).when(stock).lockExtensionUpdates(transfer,Set.of(1L,2L));
        var patches = List.of(new PageRecords.Patch(2L,1,7,Map.of()),new PageRecords.Patch(1L,1,7,Map.of()));
        assertThrows(BusinessException.class, () -> records.update(stockTransfer,patches));
        verify(tx).getTransaction(argThat(def -> def.getIsolationLevel()==TransactionDefinition.ISOLATION_READ_COMMITTED));
        verify(tx).rollback(status);
        verifyNoInteractions(dao);
    }

    @Test
    void stockEditsLockBeforeReadingAndAuditOnlyAfterTheVersionIsAdvanced() {
        var row = new PageRecords.Entry();
        row.setEditable(true);
        row.setVersion(2);
        when(dao.rows(any())).thenReturn(List.of(row));
        // 只有锁定的调拨记录允许递增版本。
        when(dao.touch(argThat(q -> q.lock() && q.id()==1L && q.kind().equals("transfer")),eq(2),eq(77L))).thenReturn(1);
        var values = Map.of("ext_100",List.of("a"));
        when(design.save("stockTransfer",1L,values,false)).thenReturn(true);
        assertEquals(1,records.update(stockTransfer,List.of(new PageRecords.Patch(1L,2,7,values))));
        var order = inOrder(stock,dao,tx);
        order.verify(stock).lockExtensionUpdates(transfer,Set.of(1L));
        order.verify(dao).rows(argThat(PageRecords.Query::lock));
        // 保持仓库锁、原单锁、版本推进和审计的顺序。
        order.verify(dao).touch(argThat(q -> q.lock() && q.id()==1L && q.kind().equals("transfer")),eq(2),eq(77L));
        order.verify(stock).recordExtensionChange(transfer,1L,3);
        order.verify(tx).commit(status);
    }
}
