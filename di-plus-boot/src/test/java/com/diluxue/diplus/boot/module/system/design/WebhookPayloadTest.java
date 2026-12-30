package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.period.service.ApsPeriodService;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowCalculationVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowRowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.service.ApsWorkflowService;
import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceService;
import com.diluxue.diplus.boot.module.business.finished.service.FinishedInspectionService;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeKind;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.sales.service.SalesService;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.*;
import java.net.InetAddress;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.diluxue.diplus.boot.module.system.design.WebhookPayload.*;
import static com.diluxue.diplus.boot.module.system.design.WebhookService.*;

class WebhookPayloadTest {
    private final ObjectMapper json=new ObjectMapper();
    private final WebhookPayload mapper=new WebhookPayload(json,null,null,null,null,null,null,null,null,null,null,null);
    private final PageDesignService.Schema schema=new PageDesignService.Schema(1,List.of(),List.of(),null);

    @Test void customerLinksUseAuthorizedSnapshotLabelsWithoutReplacingRawIds() throws Exception {
        var nodes = List.of(new Node("raw","RAW","customerIds",null,null),
                new Node("display","DISPLAY","customerIds",null,null));
        var record=Map.of("customerIds",List.of("9007199254740993","2"),"customerNames",List.of("甲","乙"));
        var output=json.readTree(mapper.render(nodes,List.of(record),schema,null,"req","manual"));
        assertEquals("9007199254740993",output.path("raw").get(0).asText());
        assertEquals("甲、乙",output.path("display").asText());
        var partial=Map.of("customerIds",List.of("1","2"),"customerNames",List.of("甲"));
        assertThrows(BusinessException.class,() -> mapper.render(nodes,List.of(partial),schema,null,"req","manual"));
    }

    /** 子资源检查不能退化为主表查询，单独授权的客户地址和检验图片同样要按列过滤。 */
    @Test void filtersCrossModuleDetailsBeforeCreatingWebhookSources() {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var access=mock(FieldAccess.class);
            when(access.canView(anyString(),anyString())).thenReturn(true);
            when(access.canView("productItemTechFee","price")).thenReturn(false);
            when(access.canView("productItem","materials")).thenReturn(false);
            when(access.canView("customer","shippingAddress")).thenReturn(false);
            when(access.canView("supplyAccessoryQuality","defectImages")).thenReturn(false);
            var payload=new WebhookPayload(json,access,null,null,null,null,null,null,null,null,null,null);
            var product=payload.catalog("productItem",schema);
            assertFalse(product.containsKey("techConsumption"));
            assertFalse(product.containsKey("techFee.price"));
            assertTrue(product.containsKey("techFee.name"));
            assertFalse(product.containsKey("techPack.styleSize"));
            assertEquals("IMAGE",product.get("techPack.pictureFile").type());
            assertTrue(product.containsKey("techPackApprovedFlag"));
            assertFalse(product.containsKey("techPack.approvedFlag"));
            assertTrue(payload.selectable(product).stream().anyMatch(row->"techWash".equals(row.get("value"))));
            var customer=payload.catalog("customer",schema);
            assertTrue(customer.containsKey("addresses.preferred"));
            assertFalse(customer.containsKey("addresses.shippingAddress"));
            assertTrue(payload.catalog("supplyFabricQuality",schema).containsKey("defectFiles"));
            assertFalse(payload.catalog("supplyAccessoryQuality",schema).containsKey("defectFiles"));
        } finally {
            RequestUtil.remove();
        }
    }
    private final Map<String,Source> fields=Map.of("id",new Source("id","主键","String"),
            "disabledFlag",new Source("disabledFlag","状态","Boolean"),"records",new Source("records","主记录","ARRAY"),
            "sizes",new Source("sizes","款码","ARRAY"),"sizes.name",new Source("sizes.name","尺码","String"));
    private final List<Node> template=List.of(new Node("req","REQUEST_ID",null,null,null),
            new Node("data","ARRAY","records",null,List.of(new Node("id","RAW","id",null,null),
                    new Node("状态","DISPLAY","disabledFlag",null,null),
                    new Node("明细","ARRAY","sizes",null,List.of(new Node("码","RAW","sizes.name",null,null))))));
    private final Object row=Map.of("id","999999999999999991","disabledFlag",false,
            "sizes",List.of(Map.of("id","10","name","M"),Map.of("id","20","name","L")));
    /** 展开主记录和子行模板 -> 仅提取实际读取的数据路径，常量和请求标识不触发来源校验。 */
    @Test void mappedPathsIgnoreUnusedConfiguration() {
        assertEquals(Set.of("id", "disabledFlag", "sizes", "sizes.name"), mappedPaths(template));
        assertEquals(Set.of("sourceId"), mappedPaths(List.of(new Node("obj", "OBJECT", null, null, List.of(
                new Node("id", "RAW", "sourceId", null, null),
                new Node("fixed", "CONST", "amount", "ok", null))))));
    }

    /** 对照映射路径 -> 核对来源中文标签 -> 确认大主键与生产单号不会混用。 */
    @Test void noticeAndProductionDisplayValuesAreBoundToSavedLabels() throws Exception {
        // 主键和显示值必须分别读取，避免将已授权的中文名称误用作跨系统关联键。
        var heads=List.of(new Node("raw","RAW","sourceId",null,null),
                new Node("source","DISPLAY","sourceId",null,null),
                new Node("type","DISPLAY","sourceType",null,null),
                new Node("items","ARRAY","lines",null,List.of(new Node("item","DISPLAY","lines.materialId",null,null))));
        // 选中第二条通知行，第一条不能出现在输出。
        var document=Map.of("id","6","sourceId","9007199254740995","sourceIdLabel","MO-51","sourceType","plan",
                "lines",List.of(Map.of("id","4","materialId","14","materialIdLabel","旧批次"),
                Map.of("id","5","materialId","15","materialIdLabel","面料乙")));
        var selected=new Selection("lines",List.of("5"));
        // 输出采用业务服务已裁剪的显示文案，绝不再查询无权档案。
        var output=json.readTree(mapper.render(heads,List.of(document),schema,selected,"request","manual"));
        assertEquals("9007199254740995",output.path("raw").asText());
        assertEquals("MO-51",output.path("source").asText());
        assertEquals("生产订单",output.path("type").asText());
        assertEquals(1,output.path("items").size());
        assertEquals("面料乙",output.at("/items/0/item").asText());
        // 制单的显示文案使用来源生产单号。
        var production=List.of(new Node("order","DISPLAY","productionId",null,null));
        assertEquals("MO-52",json.readTree(mapper.render(production,List.of(Map.of("productionId","22","productionNo","MO-52")),
                schema,null,"request","manual")).path("order").asText());
    }

    @Test void nestedArrayAndSelection() throws Exception {
        mapper.validate(template,fields,"",0,new int[1]);
        var result=json.readTree(mapper.render(template,List.of(row),schema,new Selection("sizes",List.of("20")),"unique","manual"));
        assertEquals("unique",result.get("req").asText());
        var first=result.at("/data/0");
        assertEquals("999999999999999991",first.get("id").asText());
        assertEquals("启用",first.get("状态").asText());
        assertEquals(1,first.get("明细").size());
        assertEquals("L",first.at("/明细/0/码").asText());
        assertEquals(2,json.readTree(mapper.render(template,List.of(row,row),schema,null,"uuid","manual")).get("data").size());
    }
    /** 同名原单值与动态值各取本单字段路径，既不收取引用显示值，也不回退到历史布局。 */
    @Test void displayOnlyReferenceNeverOverridesSavedFieldsOrBecomesAMapping() throws Exception {
        var access=mock(FieldAccess.class);
        when(access.canView(anyString(),anyString())).thenReturn(true);
        when(access.canView("partnerSupplier","ext_12")).thenReturn(false);
        var payload=new WebhookPayload(json,access,null,null,null,null,null,null,null,null,null,null);
        var own=new PageDesignService.Field("ext_12","备注",PageDesignService.Kind.TEXT,null,"record",false,true,true,false,true);
        var visible=new PageDesignService.Visible(own,false,false,List.of());
        var current=new PageDesignService.Schema(2,List.of(visible),List.of(),null);
        var catalog=payload.catalog("materialAccessory",current);
        var paths=List.of(new Node("saved","RAW","remark",null,null),
                new Node("own","DISPLAY","extensions.ext_12",null,null));
        payload.validate(paths,catalog,"",0,new int[1]);
        var display="reference.supplier.partnerSupplier.ext_12";
        var input=Map.of("remark","单据备注","extensions",Map.of("ext_12",List.of("本单扩展")),
                display,"来源展示值","reference",Map.of("supplier",Map.of("partnerSupplier",Map.of("ext_12","来源展示值"))));
        var output=json.readTree(payload.render(paths,List.of(input),current,null,"req","manual"));
        assertEquals("单据备注",output.path("saved").asText());
        assertEquals("本单扩展",output.path("own").asText());
        assertEquals(2,output.size());
        assertFalse(output.toString().contains("来源展示值"));
        for (String mode:List.of("RAW","DISPLAY")) {
            var invalid=List.of(new Node("other",mode,display,null,null));
            assertThrows(BusinessException.class,()->payload.validate(invalid,catalog,"",0,new int[1]));
        }
        var revoked=payload.catalog("materialAccessory",schema);
        assertThrows(BusinessException.class,()->payload.validate(paths,revoked,"",0,new int[1]));
    }

    @Test void inheritedSpecAndUnitFields() {
        var access=mock(com.diluxue.diplus.base.common.permission.FieldAccess.class);
        when(access.canView(anyString(),anyString())).thenReturn(true);
        var sources=new WebhookPayload(json,access,null,null,null,null,null,null,null,null,null,null).catalog("materialAccessory",schema);
        assertTrue(sources.containsKey("specs.name"));
        assertTrue(sources.keySet().stream().anyMatch(k->k.startsWith("units.")));
        assertFalse(sources.keySet().stream().anyMatch(k->k.contains("submitted")));
    }
    @Test void noPartialBatch(){
        for(var ids:List.of(List.of("10","99"),List.of("20","20"),List.<String>of()))
            assertThrows(BusinessException.class,()->mapper.render(template,List.of(row),schema,new Selection("sizes",ids),"req","manual"));
        var limited=new HashMap<>(fields);
        limited.remove("sizes.name");
        assertThrows(BusinessException.class,()->mapper.validate(template,limited,"",0,new int[1]));
        assertThrows(BusinessException.class,()->mapper.validate(List.of(new Node("n","RAW","sizes.name",null,null)),fields,"",0,new int[1]));
    }
    /** 检查所有已登记详情的模型、明细与审计主键保护，避免新增模块静默沿用其他模型。 */
    @Test void registeredDetailsUseTheirOwnSources() throws Exception {
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var access=mock(FieldAccess.class);
            when(access.canView(anyString(),anyString())).thenReturn(true);
            var service=mock(SampleService.class);
            when(service.authorized(any(),anyString())).thenReturn(true);
            when(service.authorized(SampleKind.wage,"price")).thenReturn(false);
            when(service.authorized(SampleKind.wage,"lineAmount")).thenReturn(false);
            @SuppressWarnings("unchecked")
            ObjectProvider<SampleService> provider=mock(ObjectProvider.class);
            when(provider.getObject()).thenReturn(service);
            var cooperation=mock(CooperationService.class);
            when(cooperation.authorized(any(),anyString())).thenReturn(true);
            when(cooperation.authorized(CooperationKind.buyin,"price")).thenReturn(false);
            when(cooperation.authorized(CooperationKind.process,"factoryId")).thenReturn(false);
            @SuppressWarnings("unchecked")
            ObjectProvider<CooperationService> outsourcing=mock(ObjectProvider.class);
            when(outsourcing.getObject()).thenReturn(cooperation);
            var stock=mock(StockService.class);
            when(stock.authorized(any(),anyString())).thenReturn(true);
            when(stock.authorized(StockKind.sale,"customerId")).thenReturn(false);
            when(stock.authorized(StockKind.sale,"price")).thenReturn(false);
            when(stock.authorized(StockKind.transfer,"lines")).thenReturn(false);
            @SuppressWarnings("unchecked")
            ObjectProvider<StockService> inventory=mock(ObjectProvider.class);
            when(inventory.getObject()).thenReturn(stock);
            // 预收款只授权科目，撤销金额与收款账户的查看权。
            var finance=mock(FinanceService.class);
            // 仿照真实服务按不同财务类别授权，验证可见属性与选行整组分别生效。
            when(finance.authorized(any(),anyString())).thenReturn(true);
            when(finance.authorized(FinanceKind.advance,"amount")).thenReturn(false);
            when(finance.authorized(FinanceKind.advance,"accountId")).thenReturn(false);
            // 模拟运行时按需读取的财务原单服务。
            @SuppressWarnings("unchecked")
            ObjectProvider<FinanceService> accounts=mock(ObjectProvider.class);
            // 使用与生产环境相同的来源目录分派。
            when(accounts.getObject()).thenReturn(finance);
            // 验证不能从其他财务单据借用被撤销的权限。
            var sales=mock(SalesService.class);
            when(sales.authorized(anyString())).thenReturn(true);
            when(sales.authorized("price")).thenReturn(false);
            @SuppressWarnings("unchecked")
            ObjectProvider<SalesService> orders=mock(ObjectProvider.class);
            when(orders.getObject()).thenReturn(sales);
            // 制单仅撤销工价查看权，通知只撤销辅料明细整组权限。
            var mps=mock(MpsService.class);
            when(mps.authorized(anyString())).thenReturn(true);
            when(mps.authorized("price")).thenReturn(false);
            @SuppressWarnings("unchecked")
            ObjectProvider<MpsService> production=mock(ObjectProvider.class);
            when(production.getObject()).thenReturn(mps);
            var notices=mock(NoticeService.class);
            when(notices.authorized(any(),anyString())).thenReturn(true);
            when(notices.authorized(NoticeKind.accessory,"lines")).thenReturn(false);
            @SuppressWarnings("unchecked")
            ObjectProvider<NoticeService> picking=mock(ObjectProvider.class);
            when(picking.getObject()).thenReturn(notices);
            // 缺陷图片不可按内部文件键对外发送，明细列独立撤权。
            var serviceInspection=mock(FinishedInspectionService.class);
            when(serviceInspection.authorized(anyString())).thenReturn(true);
            when(serviceInspection.authorized("actual")).thenReturn(false);
            @SuppressWarnings("unchecked")
            ObjectProvider<FinishedInspectionService> inspections=mock(ObjectProvider.class);
            when(inspections.getObject()).thenReturn(serviceInspection);
            var payload=new WebhookPayload(json,access,null,null,provider,outsourcing,inventory,accounts,orders,production,picking,inspections);
            var inspected=payload.catalog("finishedInspection",schema);
            assertFalse(inspected.containsKey("defectImages"));
            assertTrue(Collections.disjoint(inspected.keySet(),List.of("prenatalImages","lines.craftImages","lines.resultImages","lines.criterionId")));
            for (var delivery:List.of("supplyFabricDelivery","supplyAccessoryDelivery")) {
                assertFalse(payload.catalog(delivery,schema).containsKey("deliveryImages"));
            }
            when(access.canView("basicWarehouse","name")).thenReturn(false);
            assertTrue(Collections.disjoint(payload.catalog("orderTask",schema).keySet(),List.of("warehouseId","warehouseName")));
            when(access.canView("basicWarehouse","name")).thenReturn(true);
            assertFalse(inspected.containsKey("availableQty"));
            assertTrue(inspected.containsKey("batchQty"));
            assertTrue(Collections.disjoint(payload.catalog("materialPricing",schema).keySet(),List.of("orderNo","orderDate","quantity")));
            assertTrue(Collections.disjoint(payload.catalog("cooperationProcess",schema).keySet(),List.of("craftPrice","installmentAmount","contractText")));
            assertFalse(payload.catalog("fabricPurchase",schema).containsKey("warningLinked"));
            assertTrue(payload.catalog("fabricPurchase",schema).containsKey("lines.processingLineId"));
            when(cooperation.authorized(CooperationKind.material,"number")).thenReturn(false);
            assertFalse(payload.catalog("accessoryPurchase",schema).containsKey("lines.processingNo"));
            when(cooperation.authorized(CooperationKind.material,"number")).thenReturn(true);
            var fabricInspection=payload.catalog("supplyFabricQuality",schema);
            assertTrue(Collections.disjoint(fabricInspection.keySet(),List.of("testName","testValue","dyeLot","deltaE")));
            assertTrue(fabricInspection.keySet().containsAll(List.of("tests","tests.id","tests.testName","tests.testResult")));
            when(access.canView("supplyFabricQuality","testValue")).thenReturn(false);
            assertFalse(payload.catalog("supplyFabricQuality",schema).containsKey("tests.testResult"));
            when(access.canView("supplyFabricQuality","tests")).thenReturn(false);
            assertFalse(payload.catalog("supplyFabricQuality",schema).containsKey("tests.testName"));
            when(access.canView("supplyFabricQuality","testValue")).thenReturn(true);
            when(access.canView("supplyFabricQuality","tests")).thenReturn(true);
            // 等级和卷匹字段只进入对应数组，撤回等级值后不再外发计算结果。
            assertTrue(fabricInspection.containsKey("rolls.supplierMeasured"));
            assertTrue(fabricInspection.containsKey("tests.levelActual"));
            assertFalse(fabricInspection.containsKey("supplierMeasured"));
            when(access.canView("supplyFabricQuality","levelActual")).thenReturn(false);
            assertFalse(payload.catalog("supplyFabricQuality",schema).containsKey("tests.testResult"));
            when(access.canView("supplyFabricQuality","levelActual")).thenReturn(true);
            assertTrue(fabricInspection.containsKey("qualityPlanName"));
            when(access.canView("qualityPlan","name")).thenReturn(false);
            assertFalse(payload.catalog("supplyFabricQuality",schema).containsKey("qualityPlanName"));
            when(access.canView("qualityPlan","name")).thenReturn(true);
            assertFalse(inspected.containsKey("lines.actual"));
            assertTrue(inspected.containsKey("lines.qualified"));
            assertTrue(inspected.containsKey("lines.washActual"));
            assertTrue(inspected.containsKey("lines.minorDefects"));
            assertFalse(inspected.containsKey("minorDefects"));
            assertFalse(inspected.containsKey("qualified"));
            assertTrue(payload.catalog("orderTask",schema).containsKey("title"));
            assertTrue(payload.catalog("materialPricing",schema).containsKey("price"));
            assertTrue(payload.catalog("qualityPlan",schema).containsKey("effectiveDate"));
            // 档案名称的查看权同步限制引用主键，不能只删掉显示名称。
            assertTrue(payload.catalog("qualityPlan",schema).containsKey("brandId"));
            assertTrue(payload.catalog("materialPricing",schema).containsKey("categoryName"));
            when(access.canView("productBrand","name")).thenReturn(false);
            when(access.canView("productCategory","name")).thenReturn(false);
            when(access.canView("materialCategory","parentId")).thenReturn(false);
            assertTrue(Collections.disjoint(payload.catalog("qualityPlan",schema).keySet(),
                    List.of("brandId","brandName","categoryId","categoryName")));
            assertTrue(Collections.disjoint(payload.catalog("materialPricing",schema).keySet(),List.of("categoryId","categoryName")));
            when(access.canView("productBrand","name")).thenReturn(true);
            when(access.canView("productCategory","name")).thenReturn(true);
            when(access.canView("materialCategory","parentId")).thenReturn(true);
            // 明细按原分组映射，不允许跨组发送被隐藏的价格和实时余额。
            var work=payload.catalog("mpsOrder",schema);
            // 已授权排产单公开制单行和锁排状态，产能维护的实时统计不在单据中。
            var schedule=payload.catalog("supplySchedule",schema);
            assertTrue(schedule.containsKey("mpsLineId"));
            assertEquals("Boolean",schedule.get("scheduleLocked").type());
            assertTrue(Collections.disjoint(schedule.keySet(),List.of("occupied","available")));
            // 撤销配码行权限不影响按单头关联的领退料。
            when(mps.authorized("productionLineId")).thenReturn(false);
            assertFalse(payload.catalog("supplyProgress",schema).containsKey("mpsLineId"));
            assertTrue(payload.catalog("supplyRefund",schema).containsKey("mpsId"));
            when(mps.authorized("productionLineId")).thenReturn(true);
            // 上游撤权后，不允许从报工单继续读取排产继承的制单。
            when(access.canView("supplySchedule","mpsLineId")).thenReturn(false);
            assertFalse(payload.catalog("supplyProgress",schema).containsKey("mpsLineId"));
            assertTrue(payload.catalog("supplyAccept",schema).containsKey("mpsLineId"));
            when(access.canView("supplySchedule","mpsLineId")).thenReturn(true);
            assertTrue(work.keySet().containsAll(List.of("lines.itemCode","steps.operationName","materials.requiredQty","productionNo")));
            assertTrue(Collections.disjoint(work.keySet(),List.of("price","steps.price","lines.available","lines.used")));
            var fabricNotice=payload.catalog("noticeFabric",schema);
            assertTrue(fabricNotice.keySet().containsAll(List.of("lines.quantity","lines.materialIdLabel","allocations.lotId")));
            assertFalse(fabricNotice.containsKey("lines.remaining"));
            assertFalse(payload.catalog("noticeAccessory",schema).keySet().stream()
                    .anyMatch(k->k.startsWith("lines") || k.startsWith("allocations")));
            // 恢复常规授权，继续逐个核对每个可选明细分组。
            when(notices.authorized(NoticeKind.accessory,"lines")).thenReturn(true);
            var salesFields=payload.catalog("salesOrder",schema);
            assertTrue(salesFields.containsKey("lines.skuLabel"));
            assertTrue(salesFields.containsKey("financeApproved"));
            assertTrue(salesFields.containsKey("lines.styleApproved"));
            assertTrue(salesFields.containsKey("lines.lineClosed"));
            assertFalse(salesFields.containsKey("lineClosed"));
            assertFalse(salesFields.containsKey("lines.price"));
            when(sales.authorized("lines")).thenReturn(false);
            assertFalse(payload.catalog("salesOrder",schema).containsKey("lines.skuId"));
            when(sales.authorized("lines")).thenReturn(true);
            var receipt=payload.catalog("financeReceipt",schema);
            assertTrue(receipt.containsKey("lines.sourceLabel") && receipt.containsKey("lines.sourceAmount"));
            assertFalse(receipt.containsKey("sourceRemaining") || receipt.containsKey("lines.sourceVersion"));
            var fabric=payload.catalog("supplyFabricQuality",schema);
            assertTrue(fabric.keySet().containsAll(List.of("rolls","rolls.id","rolls.rollNo","flaws","flaws.id","flaws.flawName")));
            assertTrue(Collections.disjoint(fabric.keySet(),List.of("rollNo","flawImages","flaws.flawImages")));
            assertFalse(payload.catalog("supplyAccessoryQuality",schema).containsKey("rolls"));
            when(access.canView("supplyFabricQuality","flaws")).thenReturn(false);
            assertFalse(payload.catalog("supplyFabricQuality",schema).containsKey("flaws.flawName"));
            when(access.canView("supplyFabricQuality","flaws")).thenReturn(true);
            // 明细列仅能从授权行内取值，实时余额不属于历史单据。
            var advance=payload.catalog("financeAdvance",schema);
            // 关联名称也必须跟随主键权限裁剪。
            assertTrue(advance.keySet().containsAll(List.of("lines.subjectId","lines.subjectName","receiptNo")));
            assertTrue(Collections.disjoint(advance.keySet(),List.of("amount","lines.amount","accountId","accountName","balance")));
            assertTrue(payload.catalog("financePayableadjust",schema).containsKey("lines.amount"));
            var expense=payload.catalog("financePayableexpense",schema);
            assertTrue(expense.keySet().containsAll(List.of("fabricPurchaseId","accessoryPurchaseName","processId","processInName")));
            assertTrue(expense.keySet().stream().noneMatch(path -> path.startsWith("imageFile")));
            assertThrows(BusinessException.class, () -> payload.validate(List.of(
                    new Node("proof","RAW","imageFileId1",null,null)),expense,"",0,new int[1]));
            // 检验员需要额外的员工资料授权，质检本身的字段权无法替代。
            assertTrue(payload.catalog("supplyFabricQuality",schema).containsKey("inspectorId"));
            when(access.canView("systemUser","realName")).thenReturn(false);
            assertFalse(payload.catalog("supplyAccessoryQuality",schema).containsKey("inspectorId"));
            when(access.canView("systemUser","realName")).thenReturn(true);
            var count=payload.catalog("stockCount",schema);
            assertTrue(count.keySet().containsAll(List.of("warehouseName","lines.lotName","lines.bookQuantity","lines.difference")));
            assertTrue(Collections.disjoint(count.keySet(),List.of("lines.balance","lines.available","lines.eventMark","difference")));
            var sale=payload.catalog("stockSale",schema);
            assertTrue(Collections.disjoint(sale.keySet(),List.of("customerId","customerName","lines.price","price")));
            var transfer=payload.catalog("stockTransfer",schema);
            assertTrue(transfer.containsKey("targetWarehouseName"));
            assertFalse(transfer.keySet().stream().anyMatch(key -> key.startsWith("lines")));
            // 恢复明细授权，后续逐项验证全部模块的多选和投递。
            when(stock.authorized(StockKind.transfer,"lines")).thenReturn(true);
            var inbound=payload.catalog("cooperationBuyin",schema);
            assertTrue(inbound.containsKey("lines.styleName") && inbound.containsKey("lines.amount"));
            assertFalse(inbound.containsKey("lines.price") || inbound.containsKey("amount") || inbound.containsKey("lines.available"));
            var process=payload.catalog("cooperationProcess",schema);
            var consume=payload.catalog("cooperationConsume",schema);
            assertTrue(consume.keySet().containsAll(List.of("lines.stockName","lines.stockId","lines.lossQuantity")));
            assertTrue(Collections.disjoint(consume.keySet(),List.of("stockId","lossQuantity","lines.available","lines.amount")));
            assertTrue(inbound.containsKey("lines.binName"));
            assertTrue(payload.catalog("stockSelfin",schema).containsKey("lines.progressName"));
            assertFalse(process.containsKey("factoryId") || process.containsKey("factoryName"));
            assertTrue(process.containsKey("lines.materialName") && process.containsKey("employeeName"));
            assertFalse(payload.catalog("sampleWage",schema).containsKey("lines.price"));
            assertTrue(payload.catalog("sampleReview",schema).keySet().stream()
                    .noneMatch(key -> key.contains("reviewImage")));
            assertFalse(payload.catalog("sampleWage",schema).containsKey("lines.lineAmount"));
            assertTrue(payload.catalog("sampleQuote",schema).containsKey("lines.price"));
            assertTrue(payload.catalog("sampleQuote",schema).containsKey("lines.materialName"));
            for (PageModule module:PageModule.values()) {
                if (module.projection()) continue;
                var catalog=payload.catalog(module.name(),schema);
                if (module.extensionOnly()) {
                    assertTrue(catalog.isEmpty(),module.name());
                    continue;
                }
                assertTrue(catalog.size()>2,module.name());
                assertFalse(catalog.containsKey("createBy"),module.name());
                assertFalse(catalog.containsKey("fileKey"),module.name());
                if (!module.original()) assertFalse(catalog.containsKey("specs.name"),module.name());
                var sections=payload.selectable(catalog).stream().map(s->s.get("value")).toList();
                // 对无演示行的分组也构造三条授权记录，验证首尾两项可独立选择。
                for (String section : sections) {
                    var key=switch(section) {
                        case "factories" -> "factoryId";
                        case "sizeValues" -> "sizeId";
                        case "otherContacts" -> "slot";
                        case "revision" -> "materialId";
                        default -> "id";
                    };
                    var data=Map.of("id","51",section,List.of(Map.of(key,"71"),Map.of(key,"72"),Map.of(key,"73")));
                    var options=payload.choices(section,data,catalog);
                    var pick=new Selection(section,List.of(options.getFirst().get("id"),options.getLast().get("id")));
                    var template=List.of(new Node("selected","ARRAY",section,null,
                            List.of(new Node("code","RAW",section+"."+key,null,null))));
                    payload.validate(template,catalog,"",0,new int[1]);
                    var output=json.readTree(payload.render(template,List.of(data),schema,pick,"req","manual")).path("selected");
                    assertEquals(2,output.size(),module.name()+"."+section);
                    assertEquals("73",output.get(1).path("code").asText());
                }
                for (String name:DetailColumn.sections(module.name()).keySet()) {
                    assertTrue(sections.contains(DetailColumn.group(name)),module+"."+name);
                }
            }
            assertTrue(payload.catalog("partnerFactory",schema).containsKey("lines.factoryPremises"));
            assertTrue(payload.catalog("partnerSupplier",schema).containsKey("payTypes.name"));
            assertTrue(payload.catalog("partnerSupplier",schema).containsKey("addresses.name"));
            assertTrue(payload.catalog("productSizeGroup",schema).containsKey("sizes.code"));
            assertFalse(payload.catalog("partnerSupplier",schema).containsKey("attachments.fileKey"));
            assertFalse(payload.catalog("productionOrder",schema).containsKey("expenses"));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 采购和生产明细不可借用另一个单据的字段授权。 */
    @Test void orderAndContactColumnsUseTheirOwnGrants() {
        var access=mock(FieldAccess.class);
        when(access.canView(anyString(),anyString())).thenReturn(true);
        when(access.canView("productionOrderLine","quantity")).thenReturn(false);
        when(access.canView("partnerSupplier","otherContactPhone")).thenReturn(false);
        var payload=new WebhookPayload(json,access,null,null,null,null,null,null,null,null,null,null);
        assertFalse(payload.catalog("productionOrder",schema).containsKey("lines.quantity"));
        assertTrue(payload.catalog("accessoryPurchase",schema).containsKey("lines.quantity"));
        assertFalse(payload.catalog("productSizePartCategory",schema).containsKey("sizeGroupName"));
        assertFalse(payload.catalog("supplyBom",schema).containsKey("revision"));
        var contacts=payload.catalog("partnerSupplier",schema);
        assertFalse(contacts.containsKey("otherContacts.phone"));
        assertTrue(contacts.containsKey("otherContacts.name"));
        assertFalse(contacts.containsKey("attachments.name"));
    }

    /** 只用授权的字段生成行摘要，禁止重名行键产生歧义。 */
    @Test void choicesAndRenderingShareBusinessRowKeys() throws Exception {
        var available=Map.of("factories",new Source("factories","加工厂","ARRAY"),
                "factories.factoryId",new Source("factories.factoryId","厂","Long"),
                "factories.factoryName",new Source("factories.factoryName","厂名","String"));
        var first=Map.of("factoryId","9223372036854775806","factoryName","A","name","secret");
        var source=Map.of("factories",List.of(first,Map.of("factoryId","20","factoryName","B")));
        var choices=mapper.choices("factories",source,available);
        assertFalse(choices.getFirst().get("label").contains("secret"));
        assertEquals("9223372036854775806",choices.getFirst().get("id"));
        var selected=new Selection("factories",List.of(choices.getLast().get("id")));
        var mapping=List.of(new Node("rows","ARRAY","factories",null,
                List.of(new Node("key","RAW","factories.factoryId",null,null))));
        var output=json.readTree(mapper.render(mapping,List.of(source),schema,selected,"req","manual"));
        assertEquals("20",output.at("/rows/0/key").asText());
        assertEquals(1,output.path("rows").size());
        assertThrows(BusinessException.class,()->mapper.choices("factories",Map.of("factories",List.of(first,first)),available));
        assertThrows(BusinessException.class,()->mapper.choices("other",source,available));
    }

    @Test void snapshotSelectionRejectsChangedOrForeignLegacyLinesAndSupportsRepeatedMaterial() throws Exception {
        for (String group:List.of("crafts","measurements","operations","revision")) {
            var key=group.equals("revision")?"materialId":"id";
            var columns=Map.of(group,new Source(group,"行","ARRAY"),group+"."+key,new Source(group+"."+key,"主键","Long"));
            var line=Map.of("materialId","33","name","同款");
            var input=Map.of("id","1",group,List.of(line,line));
            var choices=mapper.choices(group,input,columns);
            assertNotEquals(choices.getFirst().get("id"),choices.getLast().get("id"));
            var selection=new Selection(group,List.of(choices.getLast().get("id")));
            var template=List.of(new Node("rows","ARRAY",group,null,List.of(new Node("text","RAW",group+".name",null,null))));
            assertEquals(1,json.readTree(mapper.render(template,List.of(input),schema,selection,"req","manual")).path("rows").size());
            for (var changed : List.of(Map.of("id","1",group,List.of(line)), Map.of("id","2",group,List.of(line,line)))) {
                assertThrows(BusinessException.class,()->mapper.render(template,List.of(changed),schema,selection,"req","manual"));
            }
        }
    }

    /** 选行、发送、批量更新、引用与原单变更记录需绑定单据和面辅料权限变体。 */
    @Test void matchedWebhookPathBindsOnlyItsOwnResource() throws Exception {
        var request=new MockHttpServletRequest();
        var previous=RequestContextHolder.getRequestAttributes();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            var controller=mock(PageRecordController.class);
            for (var method:PageRecordController.class.getDeclaredMethods()) {
                var mapping=org.springframework.core.annotation.AnnotatedElementUtils.findMergedAnnotation(
                        method,org.springframework.web.bind.annotation.RequestMapping.class);
                if (mapping==null) continue;
                boolean scoped=java.util.Arrays.stream(mapping.path()).anyMatch(path ->
                        path.contains("/webhook-") || path.equals("/values") || path.equals("/{id}/history")
                                || path.equals("/print-preview") || path.equals("/references"));
                request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE,new HandlerMethod(controller,method));
                for (var kind:OrderKind.values()) {
                    request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,Map.of("kind",kind.resource));
                    assertEquals(scoped?kind:null,OrderKind.current());
                }
                request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,Map.of("kind","materialAccessory"));
                assertEquals(scoped,MaterialArchive.current().accessory());
            }
        } finally {
            RequestContextHolder.setRequestAttributes(previous);
        }
    }

    @Test void headerSafetyAndPrivacy(){
        Map<String,String> previous=Map.of("Authorization","example");
        assertEquals(previous,mergeHeaders(List.of(new Header("Authorization","")),previous));
        for(String key:List.of("Host","x-Request-ID","X-Forwarded-For","Connection","Cookie","Content-Length","bad key"))
            assertThrows(BusinessException.class,()->mergeHeaders(List.of(new Header(key,"no")),previous));
        assertThrows(BusinessException.class,()->mergeHeaders(List.of(new Header("x","a"),new Header("X","b")),previous));
        assertThrows(BusinessException.class,()->mergeHeaders(List.of(new Header("x","a\r\n")),previous));
    }
    @Test void publicHttpsOnly() throws Exception{
        for(String address:List.of("127.0.0.1","10.1.1.1","169.254.169.254","::1","fd00::1","100.64.0.2","192.168.0.1","2001:db8::1"))
            assertFalse(WebhookTransport.external(InetAddress.getByName(address)));
        for(String url:List.of("http://localhost","https://127.0.0.1","https://[::1]","https://a@localhost","abc def"))
            assertThrows(BusinessException.class,()->WebhookTransport.validate(url));
    }
    /**
     * 执行流程：区分业务保存、旧通知与按钮通知 -> 撤去开放目标权限拒绝入队 -> 恢复授权并确认密封版本。
     * @throws Exception 模拟载荷序列化失败时终止
     */
    @Test
    void automaticOpenEventsRequireTheirOwnRouteAndCaptureAppVersion() throws Exception {
        // 原档案与通用工作区有各自的路径，不能把两个通知通道视为同一个操作。
        assertEquals("POST /openapi/product/item/{id}/webhook", PageModule.productItem.webhookRoute(true));
        assertEquals("POST /openapi/material/item/webhook-events", PageModule.materialItem.webhookRoute(false));
        assertEquals("POST /openapi/material/accessory/webhook-events", PageModule.materialAccessory.webhookRoute(false));
        assertThrows(IllegalArgumentException.class, () -> PageModule.orderTask.webhookRoute(true));
        assertThrows(IllegalArgumentException.class, () -> PageModule.productPrice.webhookRoute(false));
        // 只使用模拟事件表和密封器，不连接真实地址。
        var dao = mock(WebhookDao.class);
        var transport = mock(WebhookTransport.class);
        var design = mock(PageDesignService.class);
        var payload = mock(WebhookPayload.class);
        var redis = mock(RedisService.class);
        var ids = mock(SnowflakeIdGenerator.class);
        var business = mock(WebhookSources.class);
        var service = new WebhookService(redis, dao, transport, payload, null, design, null, null, null, null, ids);
        ReflectionTestUtils.setField(service, "business", business);
        // 使用真实动作入口，模板只引用系统生成请求号，不读取其他业务资料。
        var layout = new PageDesignService.Appearance(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                Map.of(), Map.of("完成", new PageDesignService.Flow("webhook", "2", "complete")));
        var page = new PageDesignService.Publication(1, List.of(), List.of(), layout);
        when(ids.nextLongId()).thenReturn(7L, 8L);
        when(dao.get(2L)).thenReturn(new WebhookDao.Config(2L, "orderTask", "group", "name", "sealed", false, 1));
        when(dao.applicationVersion(5L)).thenReturn(17);
        when(transport.open("config:2", "sealed")).thenReturn(json.writeValueAsBytes(
                new Secret("https://example.org", Map.of(), List.of(new Node("req", "REQUEST_ID", null, null, null)))));
        when(transport.seal(eq("event:8"), any())).thenReturn("sealed-event");
        when(design.schema("orderTask")).thenReturn(schema);
        when(business.load("orderTask", 9L, Set.of())).thenReturn(Map.of("id", "9"));
        // 即使用户有全部业务权限，应用目标操作也须独立授权。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(user.getUserId()).thenReturn(3L);
        try {
            RequestUtil.setRequestUser(user);
            RequestUtil.setOpenAccount(5L);
            RequestUtil.setOpenRouteVerifier(key -> {
                assertEquals("POST /openapi/pageFields/orderTask/webhook-events", key);
                throw new BusinessException("未授予应用通知权限");
            });
            // 未授权时只允许留下拒绝摘要，不能读取来源或生成可派送的正文。
            service.afterSuccess("orderTask", page, "complete", List.of(9L));
            verify(dao).enqueue(argThat(event -> "REJECTED".equals(event.result()) && event.envelope() == null));
            verifyNoInteractions(business);
            // 授权后才能读取主键并在密封信封内保留本应用版本。
            RequestUtil.setOpenRouteVerifier(key -> assertEquals("POST /openapi/pageFields/orderTask/webhook-events", key));
            service.afterSuccess("orderTask", page, "complete", List.of(9L));
            verify(dao).enqueue(argThat(event -> "PENDING".equals(event.result()) && "sealed-event".equals(event.envelope())));
            // 只查看交给密封器的模拟内容，待发记录中只允许密文。
            var captured = ArgumentCaptor.forClass(byte[].class);
            verify(transport).seal(eq("event:8"), captured.capture());
            assertEquals(17, json.readTree(captured.getValue()).path("appVersion").asInt());
        } finally {
            // 清理开放身份与目标路由回调。
            RequestUtil.remove();
        }
    }

    /** 执行流程：逐条领取 -> 核对人员代次和应用版本 -> 只投递仍有效的开放请求及普通管理端请求。 */
    @Test void deliveryRechecksSessionBeforePosting() throws Exception {
        var dao=mock(WebhookDao.class);
        var transport=mock(WebhookTransport.class);
        var pages=mock(PageDesignDao.class);
        var redis=mock(com.diluxue.diplus.base.module.support.redis.RedisService.class);
        var service=new WebhookService(redis,dao,transport,mapper,pages,null,null,null,null,null,null);
        when(transport.keyId()).thenReturn("local");
        // 依次模拟正常、人员撤权、应用停用、授权变更、旧版开放待发和普通管理端事件。
        var events = List.of(1L, 3L, 4L, 5L, 6L, 7L);
        when(dao.pending("local")).thenReturn(events);
        when(dao.claim(anyLong())).thenReturn(1);
        for(long id:events){
            when(dao.event(id)).thenReturn(new WebhookDao.Event(id,"req"+id,2L,1,"productItem","btn",1,"SENDING","test","local",1,2L));
            // 老版本无应用版本，管理端原本就没有应用身份。
            var snapshot = new HashMap<String,Object>(Map.of("actorGeneration","original","body","e30="));
            if (id != 7L) snapshot.putAll(Map.of("account",5,"accountGeneration","app"));
            if (id < 6L) snapshot.put("appVersion",17);
            when(transport.open("event:"+id,"test")).thenReturn(json.writeValueAsBytes(snapshot));
        }
        when(dao.get(2L)).thenReturn(new WebhookDao.Config(2L,"productItem","group","name","sealed",false,1));
        when(pages.current("productItem")).thenReturn(new PageDesignDao.Page("productItem",1,"{\"fields\":[],\"actions\":[]}"));
        when(transport.open("config:2","sealed")).thenReturn(json.writeValueAsBytes(new Secret("https://example.org",Map.of(),template)));
        when(redis.getOrInitLoginGeneration(2L)).thenReturn("original","revoked","original");
        when(redis.getOrInitLoginGeneration(5L)).thenReturn("app");
        // 撤销应用端点或代办都会递增版本。被停用的应用返回空值。
        when(dao.applicationVersion(5L)).thenReturn(17, null, 18);
        when(transport.post(any(),any(),any(),any())).thenReturn("HTTP_204");
        service.dispatch();
        verify(dao).finish(1L,"HTTP_204");
        verify(dao).finish(3L,"CANCELLED");
        verify(dao).finish(4L,"CANCELLED");
        verify(dao).finish(5L,"CANCELLED");
        verify(dao).finish(6L,"CANCELLED");
        verify(dao).finish(7L,"HTTP_204");
        verify(transport,times(2)).post(any(),any(),any(),any());
    }
    @Test void cancelledOrClaimedRowsNeverSentTwice() throws Exception {
        var dao=mock(WebhookDao.class);
        var transport=mock(WebhookTransport.class);
        var pages=mock(PageDesignDao.class);
        var service=new WebhookService(null,dao,transport,mapper,pages,null,null,null,null,null,null);
        when(transport.keyId()).thenReturn("local");
        when(dao.pending("local")).thenReturn(List.of(1L));
        when(dao.claim(1L)).thenReturn(1,0);
        when(dao.event(1L)).thenReturn(new WebhookDao.Event(1L,"req",2L,1,"productItem","btn",1,"SENDING","test","local",1,2L));
        when(dao.get(2L)).thenReturn(new WebhookDao.Config(2L,"productItem","group","name","sealed",true,1));
        service.dispatch();
        service.dispatch();
        verify(dao).finish(1L,"CANCELLED");
        verify(transport,never()).post(any(),any(),any(),any());
    }

    /**
     * 验证排产三档（apsNode、apsWorkflow、apsPeriod）在 Webhook 字段目录裁剪与持久化数据读取时的严格边界：
     * 撤权字段移出目录，流程推算/子节点与周期已落库明细均经原服务按版本复核读取，版本漂移整批拒绝。
     */
    @Test void apsModulesEnforceFieldGrantsAndPersistedSources() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var access = mock(FieldAccess.class);
            when(access.canView(anyString(), anyString())).thenReturn(true);
            var payload = new WebhookPayload(json, access, null, null, null, null, null, null, null, null, null, null);

            // 1. 全授权时三档字段与明细分组完整可用；撤销任一父组或字段查看权后立即从目录移除。
            var nodeCatalog = payload.catalog(ApsNodeEntity.RESOURCE, schema);
            assertTrue(nodeCatalog.containsKey("name"));
            assertTrue(nodeCatalog.containsKey("reachRate"));
            when(access.canView(ApsNodeEntity.RESOURCE, "name")).thenReturn(false);
            assertFalse(payload.catalog(ApsNodeEntity.RESOURCE, schema).containsKey("name"));
            when(access.canView(ApsNodeEntity.RESOURCE, "name")).thenReturn(true);

            var wfCatalog = payload.catalog(ApsWorkflowEntity.RESOURCE, schema);
            assertEquals(Set.of("rows", "calculations", "terms", "children"),
                    payload.selectable(wfCatalog).stream().map(s -> s.get("value")).collect(java.util.stream.Collectors.toSet()));
            when(access.canView(ApsWorkflowEntity.RESOURCE, "children")).thenReturn(false);
            assertFalse(payload.catalog(ApsWorkflowEntity.RESOURCE, schema).containsKey("children"));
            when(access.canView(ApsWorkflowEntity.RESOURCE, "children")).thenReturn(true);

            var periodCatalog = payload.catalog(ApsPeriodEntity.RESOURCE, schema);
            assertEquals(Set.of("rows", "children"),
                    payload.selectable(periodCatalog).stream().map(s -> s.get("value")).collect(java.util.stream.Collectors.toSet()));
            when(access.canView(ApsPeriodEntity.RESOURCE, "children")).thenReturn(false);
            assertFalse(payload.catalog(ApsPeriodEntity.RESOURCE, schema).containsKey("children"));
            when(access.canView(ApsPeriodEntity.RESOURCE, "children")).thenReturn(true);

            // 2. WebhookSources.load 按原业务服务读取持久化数据，流程/周期在映射明细时核对同版本工作簿，漂移即拒。
            BeanFactory beans = mock(BeanFactory.class);
            ApsNodeService nodeService = mock(ApsNodeService.class);
            ApsWorkflowService workflowService = mock(ApsWorkflowService.class);
            ApsPeriodService periodService = mock(ApsPeriodService.class);
            when(beans.getBean(ApsNodeService.class)).thenReturn(nodeService);
            when(beans.getBean(ApsWorkflowService.class)).thenReturn(workflowService);
            when(beans.getBean(ApsPeriodService.class)).thenReturn(periodService);

            ApsNodeVO node = new ApsNodeVO();
            node.setId(101L);
            node.setVersion(1);
            node.setName("裁剪");
            node.setExtensions(Map.of());
            when(nodeService.queryDetail(101L)).thenReturn(node);

            ApsWorkflowVO wfDetail = new ApsWorkflowVO();
            wfDetail.setId(201L);
            wfDetail.setVersion(2);
            wfDetail.setName("大货流程");
            wfDetail.setExtensions(Map.of());
            ApsWorkflowVO wfWorkbook = new ApsWorkflowVO();
            wfWorkbook.setId(201L);
            wfWorkbook.setVersion(2);
            ApsWorkflowRowVO wfRow = new ApsWorkflowRowVO();
            wfRow.setId(211L);
            ApsWorkflowRowVO.Child wfChild = new ApsWorkflowRowVO.Child();
            wfChild.setId(221L);
            ApsWorkflowCalculationVO calc = new ApsWorkflowCalculationVO();
            calc.setId(231L);
            ApsWorkflowCalculationVO.Term term = new ApsWorkflowCalculationVO.Term();
            term.setId(241L);
            wfWorkbook.setRows(List.of(wfRow));
            wfWorkbook.setChildren(List.of(wfChild));
            wfWorkbook.setCalculations(List.of(calc));
            wfWorkbook.setTerms(List.of(term));
            when(workflowService.queryDetail(201L)).thenReturn(wfDetail);
            when(workflowService.queryWorkbookDetail(201L)).thenReturn(wfWorkbook);

            ApsPeriodVO periodDetail = new ApsPeriodVO();
            periodDetail.setId(301L);
            periodDetail.setVersion(4);
            periodDetail.setName("大货周期");
            periodDetail.setExtensions(Map.of());
            ApsPeriodRowVO pendingRow = new ApsPeriodRowVO();
            pendingRow.setId(null);
            pendingRow.setPendingFlag(true);
            periodDetail.setRows(List.of(pendingRow));
            ApsPeriodVO periodWorkbook = new ApsPeriodVO();
            periodWorkbook.setId(301L);
            periodWorkbook.setVersion(4);
            periodWorkbook.setWorkflowVersion(2);
            ApsPeriodRowVO savedRow = new ApsPeriodRowVO();
            savedRow.setId(311L);
            savedRow.setPendingFlag(false);
            ApsPeriodRowVO.Child savedChild = new ApsPeriodRowVO.Child();
            savedChild.setId(321L);
            periodWorkbook.setRows(List.of(savedRow));
            periodWorkbook.setChildren(List.of(savedChild));
            when(periodService.queryDetail(301L)).thenReturn(periodDetail);
            when(periodService.queryWorkbookDetail(301L)).thenReturn(periodWorkbook);

            WebhookSources sources = new WebhookSources(beans, json, access);
            var loadedNode = json.valueToTree(sources.load(ApsNodeEntity.RESOURCE, 101L, Set.of("name")));
            assertEquals("101", loadedNode.path("id").asText());
            assertEquals("裁剪", loadedNode.path("name").asText());

            var loadedWf = json.valueToTree(sources.load(ApsWorkflowEntity.RESOURCE, 201L, Set.of("calculations.id", "children.id")));
            assertEquals("231", loadedWf.at("/calculations/0/id").asText());
            assertEquals("221", loadedWf.at("/children/0/id").asText());
            assertEquals("241", loadedWf.at("/terms/0/id").asText());

            // 周期映射明细时仅保留已落库行 311 与子项 321，过滤待填行。
            var loadedPeriod = json.valueToTree(sources.load(ApsPeriodEntity.RESOURCE, 301L, Set.of("rows.id", "children.id")));
            assertEquals(1, loadedPeriod.path("rows").size());
            assertEquals("311", loadedPeriod.at("/rows/0/id").asText());
            assertEquals("321", loadedPeriod.at("/children/0/id").asText());

            // 版本漂移时必须拒绝，避免混合不同版本快照。
            wfWorkbook.setVersion(99);
            assertThrows(BusinessException.class,
                    () -> sources.load(ApsWorkflowEntity.RESOURCE, 201L, Set.of("calculations.id")));
            periodWorkbook.setVersion(99);
            assertThrows(BusinessException.class,
                    () -> sources.load(ApsPeriodEntity.RESOURCE, 301L, Set.of("rows.id")));
        } finally {
            RequestUtil.remove();
        }
    }

    /**
     * 覆盖排产三档（apsNode、apsWorkflow、apsPeriod）完整按钮触发与拒绝安全边界：
     * 改名保留原键可触发、隐藏按钮不触发、取消不发、保存后触发、跨父行/无调用权/字段撤权整批拒发、失败无载荷且配置脱敏。
     */
    @Test void apsWebhookEnforcesHiddenSaveTriggerPermissionsCrossParentAndRedaction() throws Exception {
        var resources = List.of(ApsNodeEntity.RESOURCE, ApsWorkflowEntity.RESOURCE, ApsPeriodEntity.RESOURCE);
        for (String resource : resources) {
            PageModule module = PageModule.valueOf(resource);
            var dao = mock(WebhookDao.class);
            var transport = mock(WebhookTransport.class);
            var pages = mock(PageDesignDao.class);
            var design = mock(PageDesignService.class);
            var redis = mock(com.diluxue.diplus.base.module.support.redis.RedisService.class);
            var access = mock(FieldAccess.class);
            var idGen = mock(SnowflakeIdGenerator.class);
            var sources = mock(WebhookSources.class);
            var payload = new WebhookPayload(json, access, null, dao, null, null, null, null, null, null, null, null);
            var service = new WebhookService(redis, dao, transport, payload, pages, design, null, null, null, access, idGen);
            ReflectionTestUtils.setField(service, "business", sources);

            long hookId = 500L;
            List<Node> mapping = List.of(new Node("name", "RAW", "name", null, null));
            List<Node> rowMapping = List.of(new Node("items", "ARRAY", "rows", null,
                    List.of(new Node("id", "RAW", "rows.id", null, null))));
            var secret = new Secret("https://hooks.example.org/secret-path?token=top-secret",
                    Map.of("X-Api-Secret", "plain-secret-value"), mapping);

            when(transport.keyId()).thenReturn("k1");
            when(transport.seal(anyString(), any())).thenReturn("sealed-envelope");
            when(transport.open(eq("config:" + hookId), eq("sealed-cfg"))).thenReturn(json.writeValueAsBytes(secret));
            when(dao.get(hookId)).thenReturn(new WebhookDao.Config(hookId, resource, "排产", "通知", "sealed-cfg", false, 1));
            when(idGen.nextLongId()).thenReturn(9001L, 9002L, 9003L, 9004L);
            when(redis.getOrInitLoginGeneration(anyLong())).thenReturn("gen-1");
            when(design.schema(resource)).thenReturn(schema);
            when(access.canView(anyString(), anyString())).thenReturn(true);
            when(sources.load(eq(resource), anyLong(), anySet()))
                    .thenAnswer(inv -> Map.of("id", inv.getArgument(1).toString(), "name", "测试档案",
                            "rows", List.of(Map.of("id", "11"), Map.of("id", "12"))));

            var actor = mock(RequestUser.class);
            when(actor.getUserId()).thenReturn(77L);
            when(actor.getAdministratorFlag()).thenReturn(false);
            RequestUtil.setRequestUser(actor);
            try {
                // 授予完整查询、模块独立调用权与系统发送权。
                var fullGrants = new UserPermission();
                fullGrants.setPermissionList(List.of(
                        module.queryPermission(),
                        module.webhookPermission(),
                        "system:webhook:query",
                        "system:webhook:send"
                ));
                RequestUtil.setPermissionSource(() -> fullGrants);

                // 1. 详情脱敏：仅返回主机 origin 与请求头键名，绝不暴露路径、查询串或请求头明文。
                var view = service.detail(hookId);
                assertEquals("https://hooks.example.org", view.origin());
                assertEquals(List.of("X-Api-Secret"), view.headers());
                assertFalse(json.writeValueAsString(view).contains("top-secret"));
                assertFalse(json.writeValueAsString(view).contains("plain-secret-value"));

                // 2. 隐藏按钮不触发（无论 run 还是 afterSuccess），取消保存未调用 afterSuccess 则零入队。
                String hiddenLayout = """
                        {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],
                        "buttons":["列表·独立发送","新建"],
                        "flows":{"列表·独立发送":{"kind":"WEBHOOK","hook":"500","trigger":"manual"},
                                 "新建":{"kind":"WEBHOOK","hook":"500","trigger":"create"}}}}
                        """;
                when(pages.current(resource)).thenReturn(new PageDesignDao.Page(resource, 1, hiddenLayout));
                assertThrows(BusinessException.class,
                        () -> service.run(resource, new Run("列表·独立发送", 1, List.of(10L), null)));
                service.afterSuccess(resource, PageDesignService.decode(pages.current(resource)), "create", List.of(10L));
                verify(dao, never()).enqueue(any());

                // 3. 按钮仅改名（aliases 保留原键“详情·保存”）且未隐藏时，保存成功后触发入队 PENDING。
                String activeLayout = """
                        {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],
                        "buttons":[],
                        "aliases":{"详情·保存":"保存并推送"},
                        "flows":{"详情·保存":{"kind":"WEBHOOK","hook":"500","trigger":"save"},
                                 "明细·rows":{"kind":"WEBHOOK","hook":"500","trigger":"manual"}}}}
                        """;
                var activePage = new PageDesignDao.Page(resource, 1, activeLayout);
                when(pages.current(resource)).thenReturn(activePage);
                service.afterSuccess(resource, PageDesignService.decode(activePage), "update", List.of(10L));
                var eventCaptor = ArgumentCaptor.forClass(WebhookDao.Event.class);
                verify(dao, times(1)).enqueue(eventCaptor.capture());
                assertEquals("PENDING", eventCaptor.getValue().result());
                assertNotNull(eventCaptor.getValue().envelope());

                // 4. 缺少模块独立调用权（design:aps*:webhook）拒绝执行，且不入队发送载荷。
                var noWebhookGrant = new UserPermission();
                noWebhookGrant.setPermissionList(List.of(module.queryPermission(), "system:webhook:send"));
                RequestUtil.setPermissionSource(() -> noWebhookGrant);
                assertThrows(BusinessException.class,
                        () -> service.run(resource, new Run("列表·独立发送", 1, List.of(10L), null)));
                RequestUtil.setPermissionSource(() -> fullGrants);

                // 5. 字段撤权时整批拒发，记录 REJECTED 且 envelope 为 null（无载荷）。
                when(access.canView(resource, "name")).thenReturn(false);
                service.afterSuccess(resource, PageDesignService.decode(activePage), "update", List.of(10L, 11L));
                verify(dao, times(2)).enqueue(eventCaptor.capture());
                assertEquals("REJECTED", eventCaptor.getValue().result());
                assertNull(eventCaptor.getValue().envelope());
                assertEquals(2, eventCaptor.getValue().count());
                when(access.canView(resource, "name")).thenReturn(true);

                // 6. 含明细的流程与周期：跨父行选行（2 条父记录携带 selection）整批拒发且失败无载荷。
                if (!DetailColumn.sections(resource).isEmpty()) {
                    var rowSecret = new Secret("https://hooks.example.org/rows", Map.of(), rowMapping);
                    when(transport.open(eq("config:" + hookId), eq("sealed-cfg"))).thenReturn(json.writeValueAsBytes(rowSecret));
                    assertThrows(BusinessException.class, () -> service.run(resource,
                            new Run("明细·rows", 1, List.of(10L, 11L), new Selection("rows", List.of("11")))));
                    verify(dao, times(3)).enqueue(eventCaptor.capture());
                    assertEquals("REJECTED", eventCaptor.getValue().result());
                    assertNull(eventCaptor.getValue().envelope());
                }
            } finally {
                RequestUtil.remove();
            }
        }
    }
}
