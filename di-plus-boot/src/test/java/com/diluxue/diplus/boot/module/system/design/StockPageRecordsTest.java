package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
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
    private final StockService stock = mock(StockService.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final PageRecordDao dao = mock(PageRecordDao.class);
    private final PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    private final TransactionStatus status = mock(TransactionStatus.class);
    private PageRecords records;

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
        var fields = mock(FieldAccess.class);
        when(fields.canView("stockTransfer","status")).thenReturn(true);
        var scopes = mock(DataScopeResolver.class);
        when(scopes.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,77L,List.of()));
        when(tx.getTransaction(any())).thenReturn(status);
        @SuppressWarnings("unchecked")
        ObjectProvider<StockService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(stock);
        records = new PageRecords(design,layouts,dao,fields,scopes,null,provider,tx);
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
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
        when(dao.touch("stock_document",false,1L,2,77L)).thenReturn(1);
        var values = Map.of("ext_100",List.of("a"));
        when(design.save("stockTransfer",1L,values,false)).thenReturn(true);
        assertEquals(1,records.update(stockTransfer,List.of(new PageRecords.Patch(1L,2,7,values))));
        var order = inOrder(stock,dao,tx);
        order.verify(stock).lockExtensionUpdates(transfer,Set.of(1L));
        order.verify(dao).rows(argThat(PageRecords.Query::lock));
        order.verify(dao).touch("stock_document",false,1L,2,77L);
        order.verify(stock).recordExtensionChange(transfer,1L,3);
        order.verify(tx).commit(status);
    }
}
