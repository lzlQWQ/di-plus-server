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
                PageModule.supplyFabricDelivery, PageModule.financePayout,
                PageModule.stockFactoryreject, PageModule.stockSalereturn)) {
            // 统一页面版本便于覆盖批量写入和来源撤权。
            when(layouts.current(module.name())).thenReturn(new PageDesignDao.Page(module.name(),7,"{}"));
            when(fields.canView(module.name(),"status")).thenReturn(true);
        }
        when(fields.canView("cooperationRefund","status")).thenReturn(true);
        when(fields.canView("basicWarehouse","code")).thenReturn(true);
        when(fields.canView("basicWarehouse","name")).thenReturn(true);
        var scopes = mock(DataScopeResolver.class);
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
        records = new PageRecords(design,layouts,dao,fields,scopes,supply,provider,coopProvider,ruleProvider,financeProvider,salesProvider,tx);
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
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
        // 款号允许查看编码和名称，但目标页面仅授权名称。
        when(fields.canView("productItem","skus")).thenReturn(true);
        when(fields.canView("productItem","code")).thenReturn(true);
        when(fields.canView("productItem","name")).thenReturn(true);
        when(fields.canView("productPrice","itemName")).thenReturn(true);
        // 用可编辑的款号字段模拟原档，断言投影会取消写权限。
        var field=new PageDesignService.Field("ext_1","主档字段",PageDesignService.Kind.TEXT,null,"name",true,true,true,false,true);
        // 款号的明细字段不进入规格投影。
        var detail=new PageDesignService.Field("ext_2","明细字段",PageDesignService.Kind.TEXT,null,"rows.colors",true,true,true,false,true);
        // 构造已获授权的款号原档与可独立调用的按钮。
        when(design.schema("productItem")).thenReturn(new PageDesignService.Schema(3,List.of(
                new PageDesignService.Visible(field,true,true,List.of()),
                new PageDesignService.Visible(detail,true,true,List.of())),List.of("通知"),PageDesignService.Appearance.safe(null)));
        // 规格页仅保留一项只读列。
        var projection=records.schema(PageModule.productPrice);
        // 原按钮和写入能力均不传播。
        assertTrue(projection.buttons().isEmpty());
        assertEquals(List.of(new PageDesignService.Visible(field,false,false,List.of())),projection.fields());
        // 计数参数也遵循两侧的编码权限，不允许通过检索返回受限列。
        records.list(PageModule.productPrice,null,null,1,20,null);
        verify(dao).count(argThat(q -> !q.showCode() && q.showName() && !q.writable()));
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
        for (var module:List.of(PageModule.supplyFabricDelivery,PageModule.financePayout)) {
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
