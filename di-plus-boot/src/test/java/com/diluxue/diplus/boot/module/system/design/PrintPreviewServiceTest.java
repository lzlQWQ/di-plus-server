package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionVO;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.service.TradeFeeService;
import com.diluxue.diplus.boot.module.system.design.WebhookPayload.Source;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 隔离单据查询与权限，实际执行显示值投影，不接入打印、网络或数据库。
 * @author Codex
 * @since 2026/12/29
 */
class PrintPreviewServiceTest {
    private final ObjectMapper json = new ObjectMapper();
    private final FieldAccess access = mock(FieldAccess.class);
    private final WebhookPayload renderer = spy(new WebhookPayload(json, access, null, null, null, null, null, null, null, null, null, null));
    private final PageRecords records = mock(PageRecords.class);
    private final WebhookService sources = mock(WebhookService.class);
    /** 财务预览独立走原单批量输出入口。 */
    private final TradeFeeService invoices = mock(TradeFeeService.class);
    /** 隔离原单事务和数据库，保留工作台的所有真实权限与版式转换逻辑。 */
    @SuppressWarnings("unchecked")
    private final ObjectProvider<TradeFeeService> tradeFees = mock(ObjectProvider.class);
    private final PrintPreviewService service = new PrintPreviewService(records, sources, renderer, json, tradeFees);
    private final PageDesignService.Schema schema = new PageDesignService.Schema(1, List.of(), List.of(), null);

    @BeforeEach
    void identity() {
        when(tradeFees.getObject()).thenReturn(invoices);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
    }

    @AfterEach
    void resetIdentity() {
        RequestUtil.remove();
    }

    @Test
    void onlyOptedInModulesHaveBoundSources() throws Exception {
        var route = PageRecordController.class.getMethod("queryPrintPreview", PageModule.class, List.class);
        assertTrue(PageRecordController.bindsResource(route));
        for (var module : PrintPreviewService.MODULES) {
            assertFalse(module.projection(), module.name());
            assertNotNull(WebhookSources.model(module), module.name());
        }
        for (var module : List.of(PageModule.basicWarehouse, PageModule.productBarcode, PageModule.stockCount, PageModule.finishedInspection)) {
            assertThrows(BusinessException.class, () -> service.preview(module, List.of(1L)));
        }
        verifyNoInteractions(records, sources);
    }

    @Test
    void rejectsUnprivilegedUsersAndInvalidBatchesBeforeAnyRead() {
        assertThrows(BusinessException.class, () -> service.preview(PageModule.productItem, List.of()));
        assertThrows(BusinessException.class, () -> service.preview(PageModule.productItem, List.of(1L, 1L)));
        assertThrows(BusinessException.class, () -> service.preview(PageModule.productItem, List.of(-1L)));
        assertThrows(BusinessException.class, () -> service.preview(PageModule.productItem, LongStream.range(1, 22).boxed().toList()));
        RequestUtil.remove();
        RequestUtil.setRequestUser(mock(RequestUser.class));
        assertThrows(BusinessException.class, () -> service.preview(PageModule.productItem, List.of(1L)));
        verifyNoInteractions(records, sources);
    }

    /** 只授予指定的只读业务字段，实际执行目录投影。 */
    private void view(String resource, String key, String label) {
        when(access.canView(resource, key)).thenReturn(true);
        when(access.definition(resource, key)).thenReturn(new FieldAccess.Definition(resource, resource, key, label, false));
    }

    /** 工作台只给查询、导出或只给打印 -> 拒绝进入业务层 -> 验证通知目录保持关闭。 */
    @Test
    void tradeFeePrintRequiresIndependentActionAndQuery() {
        // 预览使用独立入口，没有工作台或导出的隐式授权。
        var module = PageModule.financeTradeFee;
        RequestUtil.remove();
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var rights = mock(UserPermission.class);
        RequestUtil.setPermissionSource(() -> rights);
        // 两种不完整授权都不允许查询字段、来源和单据。
        when(rights.getPermissionList()).thenReturn(List.of("finance:tradefee:query","finance:tradefee:export"));
        assertThrows(BusinessException.class,() -> service.preview(module,List.of(7L)));
        when(rights.getPermissionList()).thenReturn(List.of("finance:tradefee:print"));
        assertThrows(BusinessException.class,() -> service.preview(module,List.of(7L)));
        verifyNoInteractions(invoices,records,sources);
        // 本地版式不会允许财务资料经公司按钮通知或通用读取外发。
        assertTrue(renderer.catalog(module.name(),schema).isEmpty());
        assertEquals(TradeFeeVO.class,WebhookSources.model(module));
    }

    /** 模拟完整授权的合票和统一价票 -> 实际版式渲染 -> 排除不可见列、附件、内部行键和未上表扩展。 */
    @Test
    void tradeFeePrintRendersAllSelectedRowsWithoutRawFields() throws Exception {
        // 明细共用授权字段，订单内保留两行，单头事由和逐行说明有独立可见性验证。
        var module = PageModule.financeTradeFee;
        var itemized = new TradeFeeVO();
        itemized.id = 123456L;
        itemized.number = "EX-09";
        itemized.kind = "出口发票";
        itemized.status = "已审核";
        itemized.remark = "SECRET_HEAD";
        itemized.invoiceItems = List.of(
                new TradeFeeVO.Source("987654","456789",3,"OUT-A#1","款一",BigDecimal.ONE,BigDecimal.ONE,"件",
                        "654321","客户甲","CNY",BigDecimal.TEN,BigDecimal.TEN,"SECRET_ROW",765432L,"2026-12-31"),
                new TradeFeeVO.Source("987655","456790",3,"OUT-B#2","款二",BigDecimal.TEN,BigDecimal.TEN,"件",
                        "654321","客户甲","CNY",BigDecimal.ONE,BigDecimal.TEN,"SECRET_ROW",765433L,"2026-12-31"));
        itemized.extensions = Map.of("ext_1",List.of("申报区域甲"),"ext_2",List.of("SECRET_EXT"));
        // 第二张为统一价票，没有逐行申报价。
        var uniform = new TradeFeeVO();
        uniform.number = "EX-03";
        uniform.kind = "出口发票";
        uniform.status = "草稿";
        uniform.invoiceLines = List.of(
                new TradeFeeVO.Source("987656","456791",3,"OUT-C#1","款三",BigDecimal.ONE,BigDecimal.ONE,"件"),
                new TradeFeeVO.Source("987656","456792",3,"OUT-C#2","款四",BigDecimal.ONE,BigDecimal.ONE,"件"));
        // 只允许已上表的动态字段和授权财务列，未授权说明不得从行原值回流。
        var visible = new PageDesignService.Field("ext_1","申报区域",PageDesignService.Kind.TEXT,null,"name",false,true,true,false,true);
        var hidden = new PageDesignService.Field("ext_2","未上表",PageDesignService.Kind.TEXT,null,"name",false,false,true,false,true);
        when(records.schema(module)).thenReturn(new PageDesignService.Schema(1,List.of(
                new PageDesignService.Visible(visible,false,false,List.of()),
                new PageDesignService.Visible(hidden,false,false,List.of())),List.of(),null));
        var headers = new LinkedHashMap<>(Map.of("number","单号","kind","业务类型","status","状态",
                "sourceNumber","来源单号","goods","货品或批次","quantity","来源数量","price","出库价",
                "declarePrice","申报价","amount","开票金额","invoiceItems","分行计价明细"));
        var ids = List.of(9L,3L);
        when(invoices.print(ids)).thenReturn(new TradeFeeService.PrintBatch(List.of(itemized,uniform),headers));
        // 真实投影保留选单顺序、每张票内行序和各自专属列。
        var result = service.preview(module,ids);
        assertEquals(2,result.documents().size());
        var first = result.documents().getFirst();
        assertTrue(first.fields().contains(new PrintPreviewService.Cell("单号","EX-09")));
        var items = first.sections().getFirst();
        assertEquals("分行计价明细",items.title());
        assertEquals(List.of("OUT-A#1","OUT-B#2"),items.rows().stream().map(List::getFirst).toList());
        assertTrue(items.columns().containsAll(List.of("客户","币种","开票金额")));
        assertFalse(items.columns().contains("差异说明"));
        var lines = result.documents().getLast().sections().getFirst();
        assertEquals("统一单价明细",lines.title());
        assertEquals(List.of("OUT-C#1","OUT-C#2"),lines.rows().stream().map(List::getFirst).toList());
        assertFalse(lines.columns().contains("币种"));
        // 授权动态列显示，技术主键、来源快照和其他隐藏内容均不在输出内。
        assertTrue(result.toString().contains("申报区域甲"));
        for (var privateValue : List.of("SECRET","123456","987654","456789","654321","765432","2026-12-31")) {
            assertFalse(result.toString().contains(privateValue));
        }
        verify(records,never()).printSchema(any(),anyList());
        verifyNoInteractions(sources);
        // 重点字段被后置路由收窄时禁止仅用单头渲染合票。
        headers.remove("amount");
        assertThrows(BusinessException.class,() -> service.preview(module,ids));
    }

    @Test
    void criterionUsesOriginalDetailAndKeepsWebhookClosed() throws Exception {
        var module = PageModule.qualityCriterion;
        var key = module.name();
        view(key, "kind", "类型");
        view(key, "name", "名称");
        view(key, "disabledFlag", "停用");
        view(key, "physicalType", "物测类别");
        view(key, "parentId", "所属上级");
        view(key, "extraParentIds", "其他上级");
        var detail = new QualityCriterionVO();
        detail.setId(8L);
        detail.setKind("ITEM");
        detail.setDisabledFlag(false);
        detail.setName("色牢度");
        detail.setPhysicalType("FABRIC");
        detail.setParentId(123456L);
        detail.setParentName("物测");
        detail.setExtraParentIds(List.of(987654L, 987655L));
        detail.setExtraParentNames(List.of("复检", "抽检"));
        detail.setRemark("SECRET");
        var beans = mock(BeanFactory.class);
        var original = mock(QualityCriterionService.class);
        when(beans.getBean(QualityCriterionService.class)).thenReturn(original);
        when(original.detail(8L)).thenReturn(detail);
        var business = new WebhookSources(beans, json, access);
        when(records.schema(module)).thenReturn(schema);
        when(sources.loaded(eq(key), eq(8L), anySet())).thenAnswer(call -> business.load(key, 8L, call.getArgument(2)));
        assertTrue(renderer.catalog(key, schema).isEmpty());
        var result = service.preview(module, List.of(8L));
        assertTrue(result.documents().getFirst().fields().contains(new PrintPreviewService.Cell("状态", "启用")));
        var values = result.documents().getFirst().fields().stream().map(PrintPreviewService.Cell::value).toList();
        assertTrue(values.containsAll(List.of("检验项目", "色牢度", "物测", "面料", "复检、抽检")), values.toString());
        assertFalse(result.toString().contains("SECRET"));
        assertFalse(result.toString().contains("123456"));
        assertFalse(result.toString().contains("987654"));
        verify(original).detail(8L);
        verify(records, never()).printSchema(any(), anyList());
    }

    @Test
    void standardPackUsesOnlyVisibleChildLabelsAndRejectsMissingLinks() throws Exception {
        var ids = List.of(2L);
        view("productItem", "parts", "套装组成明细");
        view("productItem", "name", "款名");
        view("productItemTechStandard", "name", "包装名称");
        view("productItemTechStandard", "packPartId", "适用子款");
        var catalog = renderer.catalog("productItem", schema);
        assertFalse(catalog.containsKey("techStandard.packPartId"));
        assertFalse(catalog.containsKey("parts.childCode"));
        // 通过真实技术资料聚合校验长整型主键、行序与隐藏的组成字段。
        var main = new ProductItemTechVO.Row();
        main.setName("纸盒");
        var child = new ProductItemTechVO.Row();
        child.setName("袋");
        child.setPackPartId(9007199254740993L);
        var pack = new ProductItemTechVO();
        pack.setRows(List.of(main, child));
        var part = new ProductSetPartVO();
        part.setId(child.getPackPartId());
        part.setChildItemId(456L);
        part.setChildName("上衣");
        part.setChildCode("SECRET");
        var item = new ProductItemVO();
        item.setId(2L);
        item.setParts(List.of(part));
        var beans = mock(BeanFactory.class);
        var tech = mock(ProductItemTechService.class);
        when(beans.getBean(ProductItemTechService.class)).thenReturn(tech);
        when(tech.queryWebhook(2L, "standard", java.util.Set.of("name"))).thenReturn(pack);
        var business = new WebhookSources(beans, json, access);
        when(records.printSchema(PageModule.productItem, ids)).thenReturn(schema);
        when(sources.loaded(eq("productItem"), eq(2L), anySet()))
                .thenAnswer(call -> business.withTechnicalRows(item, 2L, call.getArgument(2)));
        var result = service.preview(PageModule.productItem, ids);
        var section = result.documents().getFirst().sections().stream().filter(s -> s.title().equals("款号标准包装")).findFirst().orElseThrow();
        assertEquals("适用子款", section.columns().getFirst());
        assertEquals(List.of(List.of("主包装", "纸盒"), List.of("上衣", "袋")), section.rows());
        assertFalse(result.toString().contains("SECRET"));
        assertFalse(result.toString().contains("9007199254740993"));
        part.setOwnerSetId(7L);
        assertThrows(BusinessException.class, () -> service.preview(PageModule.productItem, ids));
        item.setParts(List.of());
        assertThrows(BusinessException.class, () -> service.preview(PageModule.productItem, ids));
        // 普通款只含主包装时仍可预览，且不出现子款列。
        pack.setRows(List.of(main));
        var ordinary = service.preview(PageModule.productItem, ids).documents().getFirst().sections().getFirst();
        assertEquals(List.of(List.of("纸盒")), ordinary.rows());
    }

    @Test
    void hiddenFieldsAndInternalKeysNeverLeaveTheService() throws Exception {
        var ids = List.of(2L, 1L);
        var catalog = new LinkedHashMap<String, Source>();
        catalog.put("id", new Source("id", "主键", "Long"));
        catalog.put("number", new Source("number", "单号", "String"));
        catalog.put("images", new Source("images", "附件", "IMAGES"));
        catalog.put("extensions.ext_1", new Source("extensions.ext_1", "动态备注", "TEXT"));
        catalog.put("lines", new Source("lines", "明细", "ARRAY"));
        catalog.put("lines.id", new Source("lines.id", "明细 / 行键", "Long"));
        catalog.put("lines.quantity", new Source("lines.quantity", "明细 / 数量", "String"));
        catalog.put("lines.empty", new Source("lines.empty", "明细 / 空值", "String"));
        when(records.printSchema(PageModule.stockTransfer, ids)).thenReturn(schema);
        doReturn(catalog).when(renderer).catalog("stockTransfer", schema);
        when(sources.loaded(eq("stockTransfer"), anyLong(), anySet())).thenAnswer(invocation -> Map.of(
                "number", "TEST-" + invocation.getArgument(1), "id", "SECRET", "images", "SECRET",
                "extensions", Map.of("ext_1", List.of("公开"), "ext_2", List.of("SECRET")),
                "lines", List.of(Map.of("id", "SECRET", "quantity", "0", "amount", "SECRET"))));
        var result = service.preview(PageModule.stockTransfer, ids);
        assertEquals(List.of("TEST-2", "TEST-1"), result.documents().stream().map(item -> item.fields().getFirst().value()).toList());
        var first = result.documents().getFirst();
        assertEquals("公开", first.fields().getLast().value());
        assertEquals(List.of("数量"), first.sections().getFirst().columns());
        assertEquals(List.of(List.of("0")), first.sections().getFirst().rows());
        assertFalse(json.writeValueAsString(result).contains("SECRET"));
        verify(sources, times(2)).loaded(eq("stockTransfer"), anyLong(), anySet());
        verifyNoMoreInteractions(sources);
    }

    @Test
    void warehouseRevocationAbortsWholeBatchBeforeRendering() throws Exception {
        var ids = List.of(3L, 4L);
        when(records.printSchema(PageModule.stockTransfer, ids)).thenReturn(schema);
        doReturn(Map.of("number", new Source("number", "单号", "String"))).when(renderer).catalog("stockTransfer", schema);
        when(sources.loaded(eq("stockTransfer"), eq(3L), anySet())).thenReturn(Map.of("number", "TEST"));
        when(sources.loaded(eq("stockTransfer"), eq(4L), anySet())).thenThrow(BusinessException.class);
        assertThrows(BusinessException.class, () -> service.preview(PageModule.stockTransfer, ids));
        verify(renderer, never()).render(anyList(), anyList(), any(), any(), any(), any());
    }

    @Test
    void referencesUseAuthorizedLabelsOnly() throws Exception {
        var ids = List.of(1L);
        when(records.printSchema(PageModule.supplyInbound, ids)).thenReturn(schema);
        doReturn(Map.of("warehouseId", new Source("warehouseId", "仓库", "String"),
                "sourceId", new Source("sourceId", "来源", "String"))).when(renderer).catalog("supplyInbound", schema);
        when(sources.loaded(eq("supplyInbound"), eq(1L), anySet())).thenReturn(Map.of(
                "warehouseId", "100", "warehouseIdLabel", "样例仓库", "sourceId", "200"));
        var output = service.preview(PageModule.supplyInbound, ids);
        assertEquals(List.of(new PrintPreviewService.Cell("仓库", "样例仓库")), output.documents().getFirst().fields());
    }

    /** 不连接数据库，编译正式映射 -> 逐一核对计数、读取和锁后更新均使用双仓及调拨类别。 */
    @Test
    void transferQueriesProtectBothWarehousesAndRejectMixedCategories() throws Exception {
        var configuration = new MybatisConfiguration();
        var path = "mapper/system/design/PageRecordDao.xml";
        try (var input = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(input, configuration, path, configuration.getSqlFragments()).parse();
        }
        var user = mock(RequestUser.class);
        var permissions = new UserPermission();
        var own = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 11L, List.of());
        var warehouses = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 11L, List.of(), null, List.of(4L));
        RequestUtil.remove();
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permissions);
        for (var module : List.of(PageModule.stockTransfer, PageModule.stockTooltransfer, PageModule.stockConsumetransfer, PageModule.stockCount)) {
            var query = new PageRecords.Query(module.name(), module.source, module.table, module.kind, false, false, true,
                    false, true, own, List.of(warehouses), null, null, List.of(), 0, 1, 1L, false, false, warehouses);
            for (var operation : List.of("count", "rows", "touch")) {
                var statement = configuration.getMappedStatement(PageRecordDao.class.getName() + "." + operation);
                Object parameters = operation.equals("touch") ? Map.of("q", query, "version", 1, "user", 11L) : query;
                permissions.setPermissionList(List.of("stock:transfer:fabric"));
                var sql = statement.getBoundSql(parameters).getSql().replaceAll("\\s+", "");
                if (module == PageModule.stockCount) {
                    // 调拨权限不能借给盘点。按面料、辅料、成品分别校验查看与扩展写入。
                    assertTrue(sql.contains("mi.accessory_flag=1") && sql.contains("mi.accessory_flag=0")
                            && sql.contains("sl.style_idISNOTNULL"), sql);
                    permissions.setPermissionList(List.of("stock:count:fabric", "stock:count:finished"));
                    var partial = statement.getBoundSql(parameters).getSql().replaceAll("\\s+", "");
                    assertTrue(partial.contains("mi.accessory_flag=1") && !partial.contains("mi.accessory_flag=0")
                            && !partial.contains("sl.style_idISNOTNULL"), partial);
                    permissions.setPermissionList(List.of("stock:count:fabric", "stock:count:accessory", "stock:count:finished"));
                    assertFalse(statement.getBoundSql(parameters).getSql().contains("mi.accessory_flag"));
                    continue;
                }
                assertTrue(sql.contains("t.warehouse_idIN") && sql.contains("t.target_warehouse_idIN"), sql);
                assertEquals(module == PageModule.stockTransfer, sql.contains("mi.accessory_flag=1"), sql);
                assertFalse(sql.contains("mi.accessory_flag=0"), sql);
                permissions.setPermissionList(List.of("stock:transfer:accessory"));
                var other = statement.getBoundSql(parameters).getSql().replaceAll("\\s+", "");
                assertEquals(module == PageModule.stockTransfer, other.contains("mi.accessory_flag=0"), other);
                assertFalse(other.contains("mi.accessory_flag=1"), other);
                permissions.setPermissionList(List.of("stock:transfer:fabric", "stock:transfer:accessory"));
                assertFalse(statement.getBoundSql(parameters).getSql().contains("mi.accessory_flag"));
            }
        }
    }
}
