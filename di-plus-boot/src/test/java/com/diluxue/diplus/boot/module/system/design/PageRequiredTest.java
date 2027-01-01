package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.business.personnel.grade.domain.entity.PersonnelGradeEntity;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.entity.ProcessIncomingEntity;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingEntity;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.technique.domain.entity.MaterialTechniqueEntity;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.entity.MaterialGalleryEntity;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.entity.MaterialGalleryCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsSampleEntity;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.workday.domain.entity.WorkdayEntity;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanWrapperImpl;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 只验证附加规则，不依赖实际数据库或登录态。 */
class PageRequiredTest {
    private static final String ORDER = "productionOrder";
    private static final String KEY = "ext_1";
    private final PageDesignDao dao = mock(PageDesignDao.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignService service = new PageDesignService(dao,access,null,null);

    private void layout(String json) {
        when(dao.current(ORDER)).thenReturn(new PageDesignDao.Page(ORDER,1,json));
    }

    @Test void requiredCreateChecksOmissionButNotInvisibleOrReadOnlyFields() {
        layout("""
                {"fields":[{"code":"ext_1","name":"跟进组","kind":"TEXT","active":true,"required":true}],"actions":[]}
                """);
        assertFalse(service.save(ORDER,1L,null,true));
        when(access.canView(ORDER,KEY)).thenReturn(true);
        when(access.canEdit(ORDER,KEY)).thenReturn(true);
        assertFalse(service.save(ORDER,1L,null,true));
        when(access.canEdit(ORDER,KEY+"_new")).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.save(ORDER,1L,null,true));
        assertThrows(BusinessException.class,() -> service.save(ORDER,1L,Map.of(),true));
        assertThrows(BusinessException.class,() -> service.save(ORDER,1L,Map.of(KEY,List.of()),true));
        assertThrows(BusinessException.class,() -> service.save(ORDER,1L,Map.of(KEY,List.of("   ")),true));
        verify(dao,never()).clear(any(),any(),any());
    }

    @Test void emptyLegacyValueSurvivesButExplicitClearOfFilledValueIsRejected() {
        layout("""
                {"fields":[{"code":"ext_1","name":"件数","kind":"NUMBER","active":true,"required":true}],"actions":[]}
                """);
        when(access.canView(ORDER,KEY)).thenReturn(true);
        when(access.canEdit(ORDER,KEY)).thenReturn(true);
        Map<String,List<String>> clear = Map.of(KEY,List.of());
        assertFalse(service.save(ORDER,1L,clear,false));
        when(dao.cells(eq(ORDER),any(),any())).thenReturn(List.of(new PageDesignDao.Cell(1L,KEY,"0")));
        assertFalse(service.save(ORDER,1L,null,false));
        assertThrows(BusinessException.class,() -> service.save(ORDER,1L,clear,false));
        verify(dao,never()).clear(any(),any(),any());
        layout("""
                {"fields":[{"code":"ext_1","name":"件数","kind":"NUMBER","active":true,
                "required":true,"serverValidate":false}],"actions":[]}
                """);
        assertTrue(service.save(ORDER,1L,clear,false));
        assertThrows(BusinessException.class,() -> service.save(ORDER,1L,Map.of(KEY,List.of("非数字")),false));
    }

    @Test void orderCreationAndEditingUseSeparateWriteGrantsAndZeroIsNotBlank() {
        layout("""
                {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],
                "requiredFields":["exchangeRate","remark"],"clientOnlyFields":["remark"]}}
                """);
        var current = new TradeOrderEntity();
        var old = new TradeOrderEntity();
        when(access.canView(eq(ORDER),anyString())).thenReturn(true);
        when(access.canEdit(eq(ORDER),anyString())).thenReturn(true);
        when(access.definition(ORDER,"exchangeRate")).thenReturn(new FieldAccess.Definition(ORDER,"生产订单","exchangeRate","汇率",true));
        service.validateRequired(ORDER,current,null);
        when(access.canEdit(eq(ORDER+"Create"),anyString())).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.validateRequired(ORDER,current,null));
        service.validateRequired(ORDER,current,old);
        old.setExchangeRate(BigDecimal.ONE);
        assertThrows(BusinessException.class,() -> service.validateRequired(ORDER,current,old));
        current.setExchangeRate(BigDecimal.ZERO);
        service.validateRequired(ORDER,current,null);
        service.validateRequired(ORDER,current,old);
    }

    /** 公司开启工序必填 -> 对有填写权的新根单生效 -> 保留无权字段与历史空值，禁止清空已填关联。 */
    @Test
    void incomingProcessesRespectGrantsAndKeepLegacyTransfersOpen() {
        // 使用实际页面配置入口，根单与下游的可填性分别验证。
        String resource = "stockIncoming";
        String key = "incomingProcessIds";
        var json = """
                {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],
                "requiredFields":["incomingProcessIds"],"clientOnlyFields":[]}}
                """;
        when(dao.current(resource)).thenReturn(new PageDesignDao.Page(resource, 1, json));
        when(access.definition(resource, key)).thenReturn(new FieldAccess.Definition(resource, "客供来料加工", key, "来料加工工序", true));
        // 不可见、可见但没有填写权时均沿用全局必填边界。
        var current = new IncomingEntity();
        current.setIncomingProcessIds(List.of());
        service.validateRequired(resource, current, null);
        when(access.canView(resource, key)).thenReturn(true);
        service.validateRequired(resource, current, null);
        when(access.canEdit(resource + "Create", key)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.validateRequired(resource, current, null));
        // 历史转单没有原工序时不得擅自写入新键，也不能卡住收发和冲销。
        current.setSourceId(201L);
        service.validateRequired(resource, current, null);
        current.setSourceId(null);
        // 历史根单原来为空可保持为空，填过之后不得显式清空。
        var prior = new IncomingEntity();
        when(access.canEdit(resource, key)).thenReturn(true);
        service.validateRequired(resource, current, prior);
        prior.setIncomingProcessIds(List.of(301L));
        assertThrows(BusinessException.class, () -> service.validateRequired(resource, current, prior));
        current.setIncomingProcessIds(List.of(302L, 301L));
        service.validateRequired(resource, current, null);
        service.validateRequired(resource, current, prior);
    }

    /** 责任人新增和编辑独立，已发布必填不追填历史空岗或其他未编辑岗位。 */
    @Test void cuttingCrewRequiredDoesNotBackfillHistoricalPlan() {
        var resource = PageModule.cuttingPlan.name();
        var key = "cutEmployeeIds";
        when(dao.current(resource)).thenReturn(new PageDesignDao.Page(resource, 1, """
                {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],
                "requiredFields":["cutEmployeeIds"]}}
                """));
        when(access.definition(resource, key)).thenReturn(new FieldAccess.Definition(resource, "裁剪计划", key, "裁剪责任人", true));
        when(access.canView(resource, key)).thenReturn(true);
        when(access.canEdit(resource, key)).thenReturn(true);
        var current = new com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity();
        var previous = new com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity();
        service.validateRequired(resource, current, null);
        service.validateRequired(resource, current, previous);
        when(access.canEdit(resource + "Create", key)).thenReturn(true);
        when(access.definition(resource + "Create", key)).thenReturn(new FieldAccess.Definition(resource + "Create", "裁剪新增", key, "裁剪责任人", true));
        assertThrows(BusinessException.class, () -> service.validateRequired(resource, current, null));
        previous.setCutEmployeeIds(List.of("3"));
        current.setCutEmployeeIds(List.of());
        assertThrows(BusinessException.class, () -> service.validateRequired(resource, current, previous));
        current.setCutEmployeeIds(List.of("8", "7"));
        service.validateRequired(resource, current, previous);
        service.validateRequired(resource, current, null);
    }

    @Test void requiredCannotBeHiddenAndClientOnlyMustBelongToAdditionalRules() {
        List<String> none = List.of();
        List<String> remark = List.of("remark");
        assertThrows(BusinessException.class,() -> Appearance.safe(new Appearance(none,none,remark,none,remark,none)));
        assertThrows(BusinessException.class,() -> Appearance.safe(new Appearance(none,none,none,none,none,remark)));
        assertEquals(none,Appearance.safe(new Appearance(none,none,none,none,null,null)).requiredFields());
    }

    @Test void scheduleValidatesOptionalLineAndRemarkWithoutBackfillingOldOrders() {
        String resource=PageModule.supplySchedule.name();
        when(dao.current(resource)).thenReturn(new PageDesignDao.Page(resource,1,"""
                {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],
                "requiredFields":["mpsLineId"],"valueRules":{"remark":{"kind":"TEXT","pattern":"[A-Z]{2}"}}}}
                """));
        for (String key:List.of("mpsLineId","remark")) {
            when(access.canView(resource,key)).thenReturn(true);
            when(access.definition(resource,key)).thenReturn(new FieldAccess.Definition(resource,"生产排产",key,key,true));
            when(access.canEdit(resource,key)).thenReturn(true);
        }
        var current=new SupplyRecord();
        var old=new SupplyRecord();
        // 仅授修改权，新增时免填。历史空值不强制补录。
        service.validateRequired(resource,current,null);
        service.validateRequired(resource,current,old);
        when(access.canEdit(resource+"Create","mpsLineId")).thenReturn(true);
        assertThrows(BusinessException.class,()->service.validateRequired(resource,current,null));
        old.setMpsLineId(17L);
        assertThrows(BusinessException.class,()->service.validateRequired(resource,current,old));
        current.setMpsLineId(17L);
        current.setRemark("A1");
        assertThrows(BusinessException.class,()->service.validateRequired(resource,current,old));
        current.setRemark("AB");
        service.validateRequired(resource,current,old);
        service.validateRequired(resource,current,null);
    }

    @Test void numericChecksDoNotTreatMeasurementsAsTextOrParseFileKeys() {
        for (var key:List.of("giftQuantity","minorQty","majorQty","markerLength","layers","ratio","bundleSize","actualQty")) {
            assertEquals(PageDesignService.Kind.NUMBER, FieldRule.mainKind(key), key);
        }
        for (var key:List.of("etd","eta","declarationDate")) assertEquals(PageDesignService.Kind.DATE, FieldRule.mainKind(key), key);
        assertNull(FieldRule.mainKind("deliveryImages"));
        assertNull(FieldRule.mainKind("inspectionStage"));
        assertFalse(configurable("supplyFabricDelivery").contains("demand"));
        assertFalse(configurable("supplyAccessoryDelivery").contains("demand"));
    }

    @Test void configurableFieldsBelongToActualEntitiesAndExcludeFixedRequirements() {
        for (var module : PageModule.values()) {
            var keys = configurable(module.name());
            assertTrue(Collections.disjoint(keys,protectedFields(module.name())));
            assertTrue(Collections.disjoint(keys,List.of("id","orderNo","version","createTime","status")));
            if (keys.isEmpty()) continue;
            Object row = switch (module) {
                case productItem -> new ProductItemEntity();
                case materialItem, materialAccessory -> new MaterialItemEntity();
                case productionOrder, fabricPurchase, accessoryPurchase, fabricRequisition, accessoryRequisition -> new TradeOrderEntity();
                case sampleQuote,sampleOrder,sampleSchedule,sampleReview,sampleLoan,sampleProgress,sampleCapacity,sampleWage ->
                        new com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument();
                case stockTransfer,stockCount,stockAdjust,stockOtherin,stockOtherout,stockSale,stockRoll,stockSafety,stockSelfin,
                        stockFactoryreject,stockAllocate,stockSalereturn,stockFrame,stockToolin,stockToolout,stockTooltransfer,
                        stockToolcount,stockConsumein,stockConsumeout,stockConsumetransfer,stockConsumecount -> new StockDocument();
                case annualPlan -> new com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualPlanEntity();
                case annualAllocation -> new com.diluxue.diplus.boot.module.business.annual.domain.entity.AnnualAllocationEntity();
                case supplyFabricQuality,supplyAccessoryQuality,supplyFabricDelivery,supplyAccessoryDelivery,supplySchedule,
                        supplyHold,supplyTransit -> new SupplyRecord();
                case costShare -> new com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity();
                case workstationPlan -> new com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity();
                case workstationEquipment -> new com.diluxue.diplus.boot.module.business.workstation.equipment.domain.entity.WorkstationEquipmentEntity();
                case cuttingPlan -> new com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity();
                case salesOrder -> new com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder();
                case orderTask -> new com.diluxue.diplus.boot.module.business.task.domain.entity.OrderTaskEntity();
                case finishedInspection -> new com.diluxue.diplus.boot.module.business.finished.domain.entity.FinishedInspection();
                case materialPricing -> new com.diluxue.diplus.boot.module.business.material.pricing.domain.entity.MaterialPricingEntity();
                case materialTechnique -> new MaterialTechniqueEntity();
                case mpsOrder -> new MpsOrder();
                case materialGallery -> new MaterialGalleryEntity();
                case materialGalleryCategory -> new MaterialGalleryCategoryEntity();
                case materialProcess -> new MaterialProcessEntity();
                case processIncoming -> new ProcessIncomingEntity();
                case workHours -> new WorkHoursEntity();
                case personnelGrade -> new PersonnelGradeEntity();
                case stockIncoming -> new IncomingEntity();
                case mpsSample -> new MpsSampleEntity();
                case financeImportBill -> new com.diluxue.diplus.boot.module.business.finance.importbill.domain.entity.ImportBillEntity();
                case noticeFabric,noticeAccessory -> new NoticeDocument();
                case workday -> new WorkdayEntity();
                case financeReceivablestatement,financePayablestatement,financeReceipt,financePayout,financePrepayment -> new FinanceDocument();
                case financePayableopening,financePayableadjust,financePayableexpense,
                        financeReceivableopening,financeAdvance,financeReceivableadjust,financeReceivableexpense -> new FinanceDocument();
                case apsNode -> new ApsNodeEntity();
                case apsWorkflow -> new ApsWorkflowEntity();
                case apsPeriod -> new ApsPeriodEntity();
                default -> module.cooperation()!=null
                        ? new com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument()
                        : fail("不支持主表配置的模块 " + module);
            };
            var bean = new BeanWrapperImpl(row);
            for (var key : keys) assertTrue(bean.isReadableProperty(key), module + "." + key);
        }
    }
}
