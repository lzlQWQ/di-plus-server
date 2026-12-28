package com.diluxue.diplus.boot.module.system.design;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 动态值变更及按原单授权读取的审计边界，模拟事务完成而不访问真实数据库。
 * @author Codex
 * @since 2026/12/28
 */
class PageExtensionAuditTest {
    private static final String RESOURCE = "productItem";
    private final List<DataChangeAuditEventCommand> published = new ArrayList<>();
    private final PageExtensionAudit audit = new PageExtensionAudit(event -> published.add((DataChangeAuditEventCommand)event));
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignDao dao = mock(PageDesignDao.class);
    private final PageDesignService design = new PageDesignService(dao, access, mock(SnowflakeIdGenerator.class),
            mock(PageNotifications.class));

    @BeforeEach
    void prepare() {
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(7L);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        ReflectionTestUtils.setField(design,"extensionAudit",audit);
        var layout = new PageDesignDao.Page(RESOURCE,1,"""
                {"fields":[
                  {"code":"ext_1","name":"档案","kind":"TEXT","anchor":"name","active":true},
                  {"code":"ext_2","name":"批次","kind":"TEXT","anchor":"rows.skus","active":true}
                ],"actions":[]}
                """);
        when(dao.current(RESOURCE)).thenReturn(layout);
        when(dao.pages()).thenReturn(List.of(layout));
        when(access.canView(eq(RESOURCE),anyString())).thenReturn(true);
        when(access.canEdit(eq(RESOURCE),anyString())).thenReturn(true);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
    }

    @AfterEach
    void clear() {
        TransactionSynchronizationManager.clear();
        RequestUtil.remove();
    }

    @Test
    void headerAndSkuWithSameValueCountAreRecordedOnlyAfterCommit() {
        when(dao.cells(eq(RESOURCE),any(),any())).thenReturn(List.of(new PageDesignDao.Cell(1L,"ext_1","原档案值")));
        when(dao.detailCells(eq(RESOURCE),eq(1L),any())).thenReturn(List.of(
                new PageDesignDao.DetailCell(25L,"ext_2",0,"旧批次"),
                new PageDesignDao.DetailCell(26L,"ext_2",0,"未修改")));
        var row = mock(DetailColumn.class);
        when(row.getRowExtensions()).thenReturn(Map.of("ext_2",List.of("新批次")));
        assertTrue(design.save(RESOURCE,1L,Map.of("ext_1",List.of("新档案值")),false));
        assertTrue(design.saveRowChanges(RESOURCE,1L,"skus",List.of(row),List.of(25L),List.of(25L),Set.of()));
        assertTrue(published.isEmpty());
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertEquals(2,published.size());
        var head = published.getFirst().fields().getFirst();
        assertEquals("0",head.getLabel());
        assertEquals("ext_1",head.getField());
        var detail = published.getLast();
        assertEquals(DataChangeLogBusinessTypeEnum.PAGE_EXTENSION_VALUE,detail.businessType());
        assertEquals(1L,detail.targetDataId());
        assertEquals(RESOURCE,detail.targetDataName());
        assertEquals(1,detail.fields().size());
        var field = detail.fields().getFirst();
        assertEquals("25",field.getLabel());
        assertEquals("ext_2",field.getField());
        assertEquals("1",field.getBefore());
        assertEquals("1",field.getAfter());
        assertTrue(field.isMasked());
        assertNull(detail.beforeData());
        assertNull(detail.afterData());
        assertFalse(published.toString().contains("批次"));
        assertFalse(published.toString().contains("档案值"));
    }

    @Test
    void rollbackAndRekeyingNeverCreateSuccessEvents() {
        var old = Map.of(3L,Map.of("ext_2",List.of("未变")));
        var after = PageExtensionAudit.align(old,List.of(3L),List.of(4L));
        audit.rows(RESOURCE,1L,"修改",after,Map.of(4L,old.get(3L)));
        assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());
        audit.rows(RESOURCE,1L,"修改",old,Map.of());
        assertEquals(1,TransactionSynchronizationManager.getSynchronizations().size());
        TransactionSynchronizationManager.getSynchronizations().forEach(
                callback -> callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        assertTrue(published.isEmpty());
    }

    @Test
    void adjustmentApplicationAndPublicationAreDistinctAndNeverStoreValues() {
        when(dao.detailCells(eq(RESOURCE),eq(1L),any())).thenReturn(List.of(
                new PageDesignDao.DetailCell(9L,"ext_2",0,"旧")));
        when(dao.detailCells(eq(RESOURCE),eq(2L),any())).thenReturn(List.of());
        var row = mock(DetailColumn.class);
        when(row.getRowExtensions()).thenReturn(Map.of("ext_2",List.of()));
        var changes = design.saveRowSnapshot(RESOURCE,1L,2L,"skus",List.of(row),List.of(9L),List.of(9L));
        assertEquals(Set.of("ext_2"),changes);
        design.publishRowSnapshot(RESOURCE,1L,2L,changes);
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertEquals(List.of("申请调整明细动态字段","明细动态字段调整生效"),
                published.stream().map(DataChangeAuditEventCommand::operation).toList());
        assertTrue(published.stream().allMatch(event -> event.targetDataId() == 1L
                && event.fields().getFirst().getAfter().equals("0")));
    }

    @Test
    void noAccessFromGenericLogsOpenApiOrProjection() {
        assertTrue(DataChangeLogQueryDTO.excludedBasicTypes().contains(DataChangeLogBusinessTypeEnum.PAGE_EXTENSION_VALUE));
        var records = mock(PageRecords.class);
        var logs = mock(DataChangeLogDao.class);
        var history = new PageExtensionHistory(records,design,mock(WebhookSources.class),null,logs);
        assertThrows(BusinessException.class, () -> history.query(PageModule.productPrice,2L,null));
        RequestUtil.setOpenAccount(7L);
        assertThrows(BusinessException.class, () -> history.query(PageModule.productItem,2L,null));
        verifyNoInteractions(records,logs);
    }

    @Test
    @SuppressWarnings("unchecked")
    void linkedProductRowsAreFilteredBeforeCursorAndCounts() {
        var records = mock(PageRecords.class);
        var provider = mock(ObjectProvider.class);
        var product = mock(ProductItemService.class);
        var logs = mock(DataChangeLogDao.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),""),DataChangeLogEntity.class);
        var history = new PageExtensionHistory(records,design,mock(WebhookSources.class),provider,logs);
        var column = new PageDesignService.Field("ext_3","部件",PageDesignService.Kind.TEXT,
                null,"rows.parts",false,false,true,false,true);
        when(records.historyFields(PageModule.productItem,1L)).thenReturn(List.of(column));
        when(provider.getObject()).thenReturn(product);
        var link = new ProductSetPartVO();
        link.setId(15L);
        var item = new ProductItemVO();
        item.setId(1L);
        item.setParts(List.of(link));
        when(product.queryDetail(1L,null)).thenReturn(item);
        var batch = new ArrayList<DataChangeLogEntity>();
        for (long id = 23; id > 0; id--) {
            var event = new DataChangeLogEntity();
            event.setId(id);
            String row = id == 23 ? "16" : "15";
            event.setChangeDetail(new DataChangeLogDetail(List.of(
                    new DataChangeLogFieldChange("ext_3",row,"0","2",true),
                    new DataChangeLogFieldChange("ext_4","15","0","1",true),
                    new DataChangeLogFieldChange("ext_3","15","无效","1",true)),false));
            batch.add(event);
        }
        when(logs.selectList(any(Page.class),any())).thenReturn(batch);
        var page = history.query(PageModule.productItem,1L,null);
        assertEquals(20,page.items().size());
        assertEquals("22",page.items().getFirst().id());
        assertEquals("3",page.next());
        assertTrue(page.items().stream().allMatch(event -> event.changes().size()==1
                && event.changes().getFirst().rowId().equals("15") && event.changes().getFirst().afterCount()==2));
        item.setParts(List.of());
        assertTrue(history.query(PageModule.productItem,1L,null).items().isEmpty());
    }
}
