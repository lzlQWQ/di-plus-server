package com.diluxue.diplus.boot.module.system.design;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.audit.web.AuditResponseBodyAdvice;
import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Cell;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Choice;
import com.diluxue.diplus.boot.module.system.design.PageRecords.ReferenceColumn;
import com.diluxue.diplus.boot.module.system.design.PageRecords.ReferenceRow;
import com.diluxue.diplus.boot.module.system.design.PageRecords.ReferenceView;
import com.diluxue.diplus.boot.module.system.design.PageRecords.References;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** 原档授权、批量读取和引用响应契约，使用真实设计服务和实际 XML，不访问数据库。 */
class PageReferencesTest {
    private final PageDesignDao layouts = mock(PageDesignDao.class);
    private final PageRecordDao dao = mock(PageRecordDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final SupplyService supply = mock(SupplyService.class);
    private final PageDesignService design = new PageDesignService(layouts, access,
            mock(SnowflakeIdGenerator.class), mock(PageNotifications.class));
    private final PageRecords records = new PageRecords(design, layouts, dao, access,
            resolver, supply, null, null, null, null, null, null, null, null, null, null, null, null, null);
    /** 使用超过 JavaScript 安全整数范围的来源主键，确保始终输出字符串。 */
    private static final Long SOURCE = 9012345678912345678L;
    /** 本人范围与员工范围分别由原数据权限解析器取得。 */
    private final ResolvedDataScope self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of());

    /** 设置非管理员查询身份 -> 注册可见、未授权、停用、明细及不同位置的测试字段。 */
    @BeforeEach
    void setup() {
        RequestUser user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(false);
        when(user.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(user);
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of("product:sizeGroup:query", "system:user:query"));
        RequestUtil.setPermissionSource(() -> permission);
        ReflectionTestUtils.setField(design, "staffResolver", resolver);
        when(resolver.read(DataScopeTypeEnum.PRODUCT_SIZE)).thenReturn(self);
        when(resolver.employeeNameScope()).thenReturn(self);
        when(access.canView("systemUser", "realName")).thenReturn(true);
        when(access.canView(eq("productSize"), anyString())).thenAnswer(call -> !"ext_009".equals(call.getArgument(1)));
        when(layouts.pages()).thenReturn(List.of(new PageDesignDao.Page("productSize", 2, """
                {"fields":[
                  {"code":"ext_001","name":"说明","kind":"TEXT","anchor":"record","active":true,"inList":true},
                  {"code":"ext_002","name":"倍率","kind":"NUMBER","anchor":"record","active":true,"inList":true},
                  {"code":"ext_003","name":"分类","kind":"MULTI","dictionary":"groups","anchor":"record","active":true,"inList":true},
                  {"code":"ext_004","name":"关联人","kind":"USERS","anchor":"record","active":true,"inList":true},
                  {"code":"ext_005","name":"详情","kind":"TEXT","anchor":"record","active":true,"inList":false},
                  {"code":"ext_006","name":"表头隐藏","kind":"TEXT","anchor":"record","active":true,"inList":true},
                  {"code":"ext_007","name":"停用","kind":"TEXT","anchor":"record","active":false,"inList":true},
                  {"code":"ext_008","name":"明细","kind":"TEXT","anchor":"rows.lines","active":true,"inList":true},
                  {"code":"ext_009","name":"未授权","kind":"TEXT","anchor":"record","active":true,"inList":true}
                ],"actions":[],"appearance":{"order":[],"hidden":["ext_006"],"formHidden":["ext_001"],"buttons":[]}}
                """)));
        when(layouts.referenceStaff(eq(self), any())).thenReturn(List.of(new Choice("30001", "测试员工", null)));
        when(layouts.referenceChoices(any())).thenReturn(List.of(new Choice("101", "男装", "groups"),
                new Choice("102", "女装", "groups"), new Choice("999", "其他字典", "other")));
    }

    /** 测试结束释放当前请求身份。 */
    @AfterEach
    void clearIdentity() {
        RequestUtil.remove();
    }

    /** 仅构造模拟授权查询返回的主键，不填入工作簿的其他敏感属性。 */
    private PageRecords.Entry row(Long id) {
        PageRecords.Entry row = new PageRecords.Entry();
        row.setId(id);
        return row;
    }

    /** 先取空页列定义 -> 校验列表与卡片布局不同 -> 无键、无列均不得读取来源业务行。 */
    @Test
    void metadataNeverScansRows() {
        References list = records.references(PageModule.productSize, null, ReferenceView.list);
        assertEquals(List.of("ext_001", "ext_002", "ext_003", "ext_004"), list.columns().stream().map(ReferenceColumn::code).toList());
        assertTrue(list.rows().isEmpty());
        References detail = records.references(PageModule.productSize, List.of(), ReferenceView.detail);
        assertEquals(List.of("ext_002", "ext_003", "ext_004", "ext_005", "ext_006"),
                detail.columns().stream().map(ReferenceColumn::code).toList());
        when(access.canView(eq("productSize"), anyString())).thenReturn(false);
        assertEquals(new References(List.of(), List.of()), records.references(PageModule.productSize, List.of(SOURCE), ReferenceView.detail));
        verifyNoInteractions(dao);
        verify(layouts, never()).cells(any(), any(), any());
        verify(layouts, never()).referenceStaff(any(), any());
        verify(layouts, never()).referenceChoices(any());
    }

    /** 范围裁剪及去重 -> 一次批读 -> 混合越权人员与缺失字典整格隐藏，其他值保留显示精度。 */
    @Test
    void scopedBatchProjectsLabelsWithoutLeakingRawKeys() {
        when(dao.referenceIds(any())).thenReturn(List.of(row(23L), row(SOURCE)));
        when(layouts.cells(eq("productSize"), eq(List.of(SOURCE, 23L)), any())).thenReturn(List.of(
                new Cell(SOURCE, "ext_001", "#原文"), new Cell(SOURCE, "ext_002", "0"),
                new Cell(SOURCE, "ext_003", "102"), new Cell(SOURCE, "ext_003", "101"),
                new Cell(SOURCE, "ext_004", "30001"), new Cell(SOURCE, "ext_005", "详情资料"),
                new Cell(23L, "ext_001", "第二项"), new Cell(23L, "ext_003", "101"),
                new Cell(23L, "ext_003", "999"), new Cell(23L, "ext_004", "30001"), new Cell(23L, "ext_004", "30002")));
        References result = records.references(PageModule.productSize, List.of(SOURCE, 23L, 24L, SOURCE), ReferenceView.list);
        assertEquals(List.of(new ReferenceRow(SOURCE.toString(), Map.of("ext_001", "#原文", "ext_002", "0",
                "ext_003", "女装、男装", "ext_004", "测试员工")), new ReferenceRow("23", Map.of("ext_001", "第二项"))), result.rows());
        ArgumentCaptor<PageRecords.Query> query = ArgumentCaptor.forClass(PageRecords.Query.class);
        verify(dao).referenceIds(query.capture());
        assertEquals(List.of(SOURCE, 23L, 24L), query.getValue().ids());
        assertSame(self, query.getValue().scope());
        assertFalse(query.getValue().lock());
        verify(layouts).cells(any(), any(), any());
        verify(layouts).referenceStaff(eq(self), eq(List.of("30001", "30002")));
        verify(layouts).referenceChoices(any());
        verify(layouts, never()).staff(any());
        verify(layouts, never()).choices(any(), anyBoolean());
        verifyNoMoreInteractions(dao);
    }

    /** 已登记来源尚无布局时不查询原始行或选项。 */
    @Test
    void missingSourceLayoutFailsClosed() {
        when(layouts.pages()).thenReturn(List.of());
        assertThrows(BusinessException.class,
                () -> records.references(PageModule.productSize, List.of(SOURCE), ReferenceView.detail));
        verifyNoInteractions(dao);
        verify(layouts, never()).cells(any(), any(), any());
    }

    /** 原查询权、模块来源和请求上限均须独立成立，非法参数不进入业务查询。 */
    @Test
    void rejectsForeignSourcesAndInvalidIds() {
        for (PageModule module : List.of(PageModule.productItem, PageModule.productPrice,
                PageModule.materialPlan, PageModule.srmReview, PageModule.stockReportNote)) {
            assertThrows(BusinessException.class, () -> records.references(module, List.of(1L), ReferenceView.list));
        }
        for (List<Long> ids : List.of(List.of(0L), List.of(-1L), Arrays.asList(1L, null), Collections.nCopies(101, 1L))) {
            assertThrows(BusinessException.class, () -> records.references(PageModule.productSize, ids, ReferenceView.list));
        }
        verifyNoInteractions(dao);
    }

    /** 绑定真实 HTTP 路径、默认视图和逗号分隔主键 -> 核验响应没有原始 DTO 和工作簿信息。 */
    @Test
    void controllerUsesRegisteredSourceAndReadOnlyContract() throws Exception {
        PageRecordController controller = new PageRecordController(records, null, null, null, null);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        String path = "/admin/pageFields/productSize/references";
        when(dao.referenceIds(any())).thenReturn(List.of(row(SOURCE)));
        when(layouts.cells(any(), any(), any())).thenReturn(List.of(new Cell(SOURCE, "ext_001", "只读"),
                new Cell(SOURCE, "ext_005", "详情资料")));
        var response = mvc.perform(get(path).param("ids", SOURCE + ",25")).andReturn().getResponse();
        assertEquals(200, response.getStatus());
        String json = response.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(json.contains("\"id\":\"" + SOURCE + "\"") && json.contains("只读"), json);
        assertFalse(json.contains("详情资料") || json.contains("editable") || json.contains("version")
                || json.contains("options") || json.contains("extensions"), json);
        var detail = mvc.perform(get(path).param("ids", SOURCE.toString()).param("view", "detail")).andReturn().getResponse();
        assertTrue(detail.getContentAsString(StandardCharsets.UTF_8).contains("详情资料"));
        assertEquals(400, mvc.perform(get(path).param("view", "history")).andReturn().getResponse().getStatus());
        assertEquals(400, mvc.perform(get(path).param("ids", "abc")).andReturn().getResponse().getStatus());
        assertTrue(PageRecordController.bindsResource(PageRecordController.class
                .getMethod("queryReferences", PageModule.class, List.class, ReferenceView.class)));
    }

    /** 仅给本次测试资源授予查询与动态列查看，保持源档权限独立。 */
    private void grantSource(PageModule module) {
        UserPermission permission = new UserPermission();
        var grants = new java.util.ArrayList<>(List.of(module.queryPermission(), PageModule.valueOf(module.source).queryPermission()));
        if (module.scope() == DataScopeTypeEnum.PRODUCT_ITEM) grants.add("product:item:queryFormalItem");
        permission.setPermissionList(grants);
        RequestUtil.setPermissionSource(() -> permission);
        when(access.canView(module.source, "ext_001")).thenReturn(true);
        when(layouts.pages()).thenReturn(List.of(new PageDesignDao.Page(module.source, 1, """
                {"fields":[{"code":"ext_001","name":"说明","kind":"TEXT","anchor":"record","active":true,"inList":true}],"actions":[]}
                """)));
    }

    /** 地址所属供应商名称、地址归属与供应商操作权缺一不可，编码为可选标签。 */
    @Test
    void supplierAddressRequiresOwnerActionAndBothVisibleFields() {
        var module = PageModule.partnerSupplierAddress;
        grantSource(module);
        when(access.canView("partnerSupplier", "name")).thenReturn(true);
        when(access.canView("partnerSupplierAddress", "supplierId")).thenReturn(true);
        assertThrows(BusinessException.class, () -> records.references(module, null, ReferenceView.list));
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of(module.queryPermission(), module.prefix + "export", "partner:supplier:query"));
        RequestUtil.setPermissionSource(() -> permissions);
        for (var missing : List.of("name", "supplierId")) {
            when(access.canView("partnerSupplier", "name")).thenReturn(!missing.equals("name"));
            when(access.canView("partnerSupplierAddress", "supplierId")).thenReturn(!missing.equals("supplierId"));
            assertThrows(BusinessException.class, () -> records.references(module, null, ReferenceView.list));
            assertThrows(BusinessException.class, () -> records.references(module, List.of(SOURCE), ReferenceView.detail));
            assertThrows(BusinessException.class, () -> records.list(module, null, null, 1, 10, List.of(SOURCE)));
            assertThrows(BusinessException.class, () -> records.exportRows(module, null, null));
            assertThrows(BusinessException.class, () -> records.historyFields(module, SOURCE));
        }
        verifyNoInteractions(dao);
        verify(layouts, never()).cells(any(), any(), any());
        when(access.canView("partnerSupplier", "name")).thenReturn(true);
        when(access.canView("partnerSupplierAddress", "supplierId")).thenReturn(true);
        when(access.canView("partnerSupplier", "code")).thenReturn(false);
        when(dao.referenceIds(any())).thenReturn(List.of(row(SOURCE)));
        when(layouts.cells(eq(module.source), eq(List.of(SOURCE)), any()))
                .thenReturn(List.of(new Cell(SOURCE, "ext_001", "合成地址说明")));
        var result = records.references(module, List.of(SOURCE, 88L), ReferenceView.list);
        assertEquals(List.of(new ReferenceRow(SOURCE.toString(), Map.of("ext_001", "合成地址说明"))), result.rows());
        verify(dao).referenceIds(argThat(q -> q.ids().equals(List.of(SOURCE, 88L))));
    }

    /** 已分配仓库范围仍要有仓库查询动作，货位自身字段不依赖仓库编码、名称。 */
    @Test
    void locationRequiresWarehouseOperationAndPreservesResolvedWarehouseRange() {
        var module = PageModule.basicLocation;
        grantSource(module);
        var range = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 17L, List.of(), null, List.of(46L));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(range);
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of(module.queryPermission(), module.prefix + "export"));
        RequestUtil.setPermissionSource(() -> permissions);
        assertThrows(BusinessException.class, () -> records.references(module, null, ReferenceView.list));
        assertThrows(BusinessException.class, () -> records.references(module, List.of(SOURCE), ReferenceView.detail));
        assertThrows(BusinessException.class, () -> records.list(module, null, null, 1, 10, List.of(SOURCE)));
        assertThrows(BusinessException.class, () -> records.exportRows(module, null, null));
        assertThrows(BusinessException.class, () -> records.historyFields(module, SOURCE));
        verifyNoInteractions(dao);
        verify(layouts, never()).cells(any(), any(), any());
        permissions.setPermissionList(List.of(module.queryPermission(), "basic:warehouse:query"));
        when(dao.referenceIds(any())).thenReturn(List.of(row(SOURCE)));
        when(layouts.cells(eq(module.source), eq(List.of(SOURCE)), any()))
                .thenReturn(List.of(new Cell(SOURCE, "ext_001", "合成货位说明")));
        var result = records.references(module, List.of(SOURCE, 88L), ReferenceView.detail);
        assertEquals(List.of(new ReferenceRow(SOURCE.toString(), Map.of("ext_001", "合成货位说明"))), result.rows());
        verify(dao).referenceIds(argThat(q -> q.ids().equals(List.of(SOURCE, 88L)) && q.warehouses().equals(List.of(range))));
    }

    /** 真实 SQL 校对主档、同身份扩展与冲突身份，地址历史不采用仅新选时有效的启用条件。 */
    @Test
    void partnerReadSqlRequiresOneLiveExtensionOfTheExpectedType() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/system/design/PageRecordDao.xml";
        try (var in = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
        }
        for (var module : List.of(PageModule.partnerSupplier, PageModule.partnerFactory, PageModule.partnerSupplierAddress)) {
            var query = new PageRecords.Query(module.name(), module.source, module.table, module.kind,
                    false, false, false, false, false, null, List.of(), List.of(SOURCE), null, List.of(), 0, 1,
                    null, false, false, null);
            boolean factory = module == PageModule.partnerFactory;
            var own = factory ? "partner_factory" : "partner_supplier";
            var other = factory ? "partner_supplier" : "partner_factory";
            for (String operation : List.of("count", "rows", "referenceIds")) {
                var statement = configuration.getMappedStatement(PageRecordDao.class.getName() + "." + operation);
                var sql = statement.getBoundSql(query).getSql().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT);
                var predicate = sql.substring(sql.indexOf(" where ")).replace(" ", "");
                assertTrue(predicate.contains("archive_type=" + (factory ? "2" : "1")), sql);
                assertTrue(predicate.contains("from" + own) || predicate.contains("join" + own), sql);
                assertTrue(predicate.contains("notexists(select1from" + other), sql);
                assertTrue(predicate.split("deleted=0", -1).length >= 4, sql);
                if (module == PageModule.partnerSupplierAddress) {
                    assertTrue(predicate.contains("t.supplier_id"), sql);
                    assertFalse(predicate.contains(".status=1") || predicate.contains(".external_mode"), sql);
                }
            }
        }
    }

    /** SKU 缺少款号规格权时拒绝，获权后按真实归属取一次值，按两个规格键返回。 */
    @Test
    void skuUsesTrustedOwnerAndPreservesSelectionKey() {
        for (PageModule module : List.of(PageModule.productBarcode, PageModule.productPrice)) {
            grantSource(module);
            when(access.canView("productItem", "skus")).thenReturn(false);
            assertThrows(BusinessException.class, () -> records.references(module, List.of(11L), ReferenceView.detail));
            when(access.canView("productItem", "skus")).thenReturn(true);
            when(access.canView(module.name(), "itemId")).thenReturn(false);
            assertThrows(BusinessException.class, () -> records.references(module, null, ReferenceView.detail));
            when(access.canView(module.name(), "itemId")).thenReturn(true);
            when(access.canView("productItem", "code")).thenReturn(false);
            assertThrows(BusinessException.class, () -> records.references(module, List.of(11L), ReferenceView.list));
            when(access.canView("productItem", "code")).thenReturn(true);
            // 与条码及价格详情相同，授权查看可使用本人关联，不能全量放开。
            when(resolver.read(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(self);
            var first = row(11L);
            var second = row(12L);
            first.setItemId(SOURCE);
            second.setItemId(SOURCE);
            when(dao.referenceIds(any())).thenReturn(List.of(first, second));
            when(layouts.cells(eq("productItem"), eq(List.of(SOURCE)), any())).thenReturn(List.of(new Cell(SOURCE, "ext_001", "同一款")));
            var result = records.references(module, List.of(12L, 11L), ReferenceView.detail);
            assertEquals(List.of(new ReferenceRow("12", Map.of("ext_001", "同一款")),
                    new ReferenceRow("11", Map.of("ext_001", "同一款"))), result.rows());
        }
    }

    /** 只撤销一侧款号字段时，普通列仍按权可查，动态筛选、工作簿及原档值全部关闭。 */
    @ParameterizedTest
    @CsvSource({"productBarcode,itemId", "productBarcode,code", "productPrice,itemId", "productPrice,code"})
    void skuWorkbookRequiresBothSidesOfOwnerLink(PageModule module, String denied) {
        grantSource(module);
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of(module.queryPermission(), module.prefix + "export",
                "product:item:query", "product:item:export", "product:item:queryFormalItem"));
        RequestUtil.setPermissionSource(() -> permission);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        var resource = denied.equals("itemId") ? module.name() : module.source;
        when(access.canView(resource, denied)).thenReturn(false);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(self);
        var sku = row(11L);
        sku.setItemId(SOURCE);
        sku.setExtensions(Map.of("ext_001", List.of("旧值")));
        when(dao.count(any())).thenReturn(1L);
        when(dao.rows(any())).thenReturn(List.of(sku));

        assertTrue(records.schema(module).fields().isEmpty());
        assertThrows(BusinessException.class, () -> records.list(module, null, "{\"ext_001\":[\"值\"]}", 1, 20, null));
        assertThrows(BusinessException.class, () -> records.exportRows(module, null, null));
        verifyNoInteractions(dao);
        var listing = records.list(module, null, null, 1, 20, null);
        assertEquals(1L, listing.total());
        assertTrue(listing.rows().getFirst().getExtensions().isEmpty());
        verify(dao).rows(argThat(q -> q.showName() && !q.showCode() && self.equals(q.scope())));
        verify(layouts, never()).cells(any(), any(), any());

        // 恢复关联后只允许使用真实款号主键，缺失时不能用规格主键回退。
        when(access.canView(resource, denied)).thenReturn(true);
        when(layouts.cells(eq(module.source), eq(List.of(SOURCE)), any()))
                .thenReturn(List.of(new Cell(SOURCE, "ext_001", "本款")));
        var exported = records.exportRows(module, null, null);
        assertEquals(Map.of("ext_001", List.of("本款")), exported.rows().getFirst().getExtensions());
        sku.setItemId(null);
        assertThrows(BusinessException.class, () -> records.exportRows(module, null, null));
        verify(layouts).cells(eq(module.source), eq(List.of(SOURCE)), any());
    }

    /** 投影仅公开可读主表字段；来源明细仍可在原业务筛选，不能影响投影列表或总数。 */
    @ParameterizedTest
    @EnumSource(value = PageModule.class, names = {"materialPlan", "supplyInventory"})
    void planAndInventoryOnlyUseReadOnlyHeaderFields(PageModule module) {
        grantSource(module);
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.canEdit(anyString(), anyString())).thenReturn(true);
        when(layouts.pages()).thenReturn(List.of(new PageDesignDao.Page(module.source, 3, """
                {"fields":[
                  {"code":"ext_001","name":"主表","kind":"TEXT","anchor":"record","active":true,"inList":true,"searchable":true},
                  {"code":"ext_002","name":"明细","kind":"TEXT","anchor":"rows.lines","active":true,"inList":true,"searchable":true}
                ],"actions":[],"appearance":{"order":["native","ext_001","ext_002"],"hidden":[],"formHidden":[],
                    "buttons":[],"requiredFields":["ext_001"]}}
                """)));
        assertTrue(design.schema(module.source).fields().getFirst().edit());
        var schema = records.schema(module);
        assertEquals(List.of("ext_001"), schema.fields().stream().map(v -> v.field().code()).toList());
        assertFalse(schema.fields().getFirst().create());
        assertFalse(schema.fields().getFirst().edit());
        assertEquals(List.of("ext_001"), schema.appearance().order());
        assertTrue(schema.appearance().requiredFields().isEmpty());
        assertTrue(schema.buttons().isEmpty());

        String detail = "{\"ext_002\":[\"行值\"]}";
        assertEquals(1, design.filters(module.source, detail).size());
        assertThrows(BusinessException.class, () -> design.restrictProjection(new LambdaQueryWrapper<>(), module, detail));
        String header = "{\"ext_001\":[\"主表值\"]}";
        var wrapper = new LambdaQueryWrapper<>();
        design.restrictProjection(wrapper, module, header);
        assertTrue(wrapper.getSqlSegment().contains("support_page_value"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(module.source));
        when(access.canView(module.source, "ext_001")).thenReturn(false);
        assertThrows(BusinessException.class, () -> design.restrictProjection(new LambdaQueryWrapper<>(), module, header));
    }

    /** 工作区列表、指定键和导出使用相同入库原单约束，不能通过旧入口读取停用物料。 */
    @Test
    void inventoryWorkbookIntersectsTheSameInboundOwnersBeforeCounting() {
        grantSource(PageModule.supplyInventory);
        var permission = new UserPermission();
        permission.setPermissionList(List.of("supply:inbound:inventory", "supply:inbound:query",
                "supply:inventory:export", "supply:inbound:export"));
        RequestUtil.setPermissionSource(() -> permission);
        when(resolver.resolve(DataScopeTypeEnum.SUPPLY_INBOUND)).thenReturn(self);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 17L, List.of(), null, List.of(7L)));
        var selected = List.of(SOURCE, 2L);
        when(supply.inventoryReferenceIds(selected)).thenReturn(List.of(SOURCE));
        records.list(PageModule.supplyInventory, null, null, 1, 20, selected);
        verify(supply, never()).inventory(any(), any(), any(), any(), anyInt(), anyInt());
        when(supply.inventory(SupplyKind.Inbound, null, null, null, 1, 500))
                .thenReturn(Map.of("list", List.of(Map.of("id", SOURCE.toString()), Map.of("id", "2"))));
        records.exportRows(PageModule.supplyInventory, null, null);
        verify(supply, times(2)).inventoryReferenceIds(selected);
        verify(dao, times(2)).count(argThat(query -> query.ids().equals(List.of(SOURCE))
                && self.equals(query.scope()) && !query.writable()));
    }

    /** 库存投影只核对指定批次，不经过旧台账分页或全库遍历。 */
    @Test
    void inventoryUsesBoundedBatch() {
        grantSource(PageModule.supplyInventory);
        when(supply.inventoryReferenceIds(List.of())).thenReturn(List.of());
        when(supply.inventoryReferenceIds(List.of(SOURCE, 2L))).thenReturn(List.of(SOURCE));
        when(layouts.cells(eq("supplyInbound"), eq(List.of(SOURCE)), any())).thenReturn(List.of(new Cell(SOURCE, "ext_001", "原批次")));
        var empty = records.references(PageModule.supplyInventory, null, ReferenceView.list);
        assertEquals(1, empty.columns().size());
        var result = records.references(PageModule.supplyInventory, List.of(SOURCE, 2L), ReferenceView.list);
        assertEquals(List.of(new ReferenceRow(SOURCE.toString(), Map.of("ext_001", "原批次"))), result.rows());
        verify(supply).inventoryReferenceIds(List.of());
        verify(supply).inventoryReferenceIds(List.of(SOURCE, 2L));
        verifyNoMoreInteractions(supply);
        verifyNoInteractions(dao);
    }

    /** 组合备注仅由原报表按业务键读写，系统管理员也不能将行键交给工作簿或引用接口。 */
    @Test
    void reportNotesCannotBeReadOrWrittenUsingASelectedRowId() {
        var admin = mock(RequestUser.class);
        when(admin.getAdministratorFlag()).thenReturn(true);
        when(admin.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(admin);
        var modules = List.of(PageModule.cooperationOutsideNote, PageModule.financeLedgerNote, PageModule.financeMonthCost,
                PageModule.mpsCostNote, PageModule.orderTrackNote, PageModule.purchaseProgressNote, PageModule.stockFinishedNote,
                PageModule.stockMaterialMonthNote, PageModule.stockMonthNote, PageModule.stockReportNote,
                PageModule.stockSummaryNote, PageModule.stockWarningNote);
        var keys = List.of(SOURCE);
        var patch = new PageRecords.Patch(SOURCE, 1, 1, Map.of("ext_001", List.of("合成备注")));
        for (var module : modules) {
            assertFalse(module.references(), module.name());
            assertFalse(PageDesignService.allowed(module.name(), "webhook"), module.name());
            assertFalse(PrintPreviewService.MODULES.contains(module), module.name());
            assertThrows(BusinessException.class, () -> records.references(module, null, ReferenceView.list));
            assertThrows(BusinessException.class, () -> records.references(module, keys, ReferenceView.detail));
            assertThrows(BusinessException.class, () -> records.list(module, null, null, 1, 10, keys));
            assertThrows(BusinessException.class, () -> records.historyFields(module, SOURCE));
            assertThrows(BusinessException.class, () -> records.printSchema(module, keys));
            assertThrows(BusinessException.class, () -> records.exportRows(module, null, null));
            assertThrows(BusinessException.class, () -> records.update(module, List.of(patch)));
        }
        verifyNoInteractions(dao);
        verify(layouts, never()).cells(any(), any(), any());
    }

    /** 管理端和开放应用均仅记录正常状态。只读显示值不进入响应采集器，浏览器原响应仍保真。 */
    @Test
    void referenceDisplayTextIsNotCollectedInAuditSummary() throws Exception {
        var sanitizer = mock(AuditContentSanitizer.class);
        var advice = new AuditResponseBodyAdvice(sanitizer);
        var method = PageRecordController.class.getMethod("queryReferences", PageModule.class, List.class, ReferenceView.class);
        var returnType = new MethodParameter(method, -1);
        assertTrue(advice.supports(returnType, MappingJackson2HttpMessageConverter.class));
        var result = new References(List.of(new ReferenceColumn("ext_001", "说明")),
                List.of(new ReferenceRow(SOURCE.toString(), Map.of("ext_001", "合成只读值"))));
        var response = ResponseDTO.ok(result);
        for (boolean external : List.of(false, true)) {
            var request = new MockHttpServletRequest("GET", (external ? "/openapi" : "/admin") + "/pageFields/productSize/references");
            if (external) request.addHeader("X-App-Id", "DEMO");
            var state = new AuditRequestState("DEMO", null, null, false, null, null, null, "DEMO");
            request.setAttribute(AuditRequestState.ATTRIBUTE, state);
            assertSame(response, advice.beforeBodyWrite(response, returnType, MediaType.APPLICATION_JSON,
                    MappingJackson2HttpMessageConverter.class, new ServletServerHttpRequest(request),
                    new ServletServerHttpResponse(new MockHttpServletResponse())));
            assertSame(result, response.getData());
            var summary = state.getResponseSummary();
            assertNotNull(summary);
            assertEquals(Boolean.TRUE, summary.ok());
            assertNull(summary.dataSummary());
            assertFalse(summary.truncated());
        }
        verifyNoInteractions(sanitizer);
    }

    /** 真实业务来源必须唯一登记，注册者不能扩大主键范围，空集合也检查额外授权。 */
    @Test
    @SuppressWarnings("unchecked")
    void independentSourcesMustBeUniqueAndCannotExpandTheRequest() {
        PageModule module = PageModule.basicPallet;
        grantSource(module);
        ObjectProvider<PageRecords.ReferenceSource> provider = mock(ObjectProvider.class);
        ReflectionTestUtils.setField(records, "referenceSources", provider);
        PageRecords.ReferenceSource adapter = mock(PageRecords.ReferenceSource.class);
        when(adapter.referenceModules()).thenReturn(Set.of(module));
        when(provider.stream()).thenReturn(Stream.empty(), Stream.of(adapter, adapter))
                .thenAnswer(call -> Stream.of(adapter));
        assertThrows(BusinessException.class, () -> records.references(module, null, ReferenceView.list));
        assertThrows(BusinessException.class, () -> records.references(module, null, ReferenceView.list));
        when(adapter.referenceIds(module, List.of())).thenReturn(List.of());
        assertTrue(records.references(module, null, ReferenceView.list).rows().isEmpty());
        verify(adapter).referenceIds(module, List.of());
        when(adapter.referenceIds(module, List.of(SOURCE))).thenReturn(List.of(3L), List.of(SOURCE));
        assertThrows(BusinessException.class, () -> records.references(module, List.of(SOURCE), ReferenceView.list));
        when(layouts.cells(eq(module.source), eq(List.of(SOURCE)), any())).thenReturn(List.of(new Cell(SOURCE, "ext_001", "托盘")));
        assertEquals(List.of(new ReferenceRow(SOURCE.toString(), Map.of("ext_001", "托盘"))),
                records.references(module, List.of(SOURCE, SOURCE), ReferenceView.list).rows());
        verifyNoInteractions(dao);
    }

    /** 嵌套的开放路由替换请求权限源时，列头和值必须按最终交集重新审查。 */
    @Test
    @SuppressWarnings("unchecked")
    void narrowerRouteCannotLeakPreviouslyVisibleColumns() {
        PageModule module = PageModule.basicPallet;
        grantSource(module);
        var original = RequestUtil.getUserPermission();
        when(access.canView(module.source, "ext_001")).thenAnswer(call -> RequestUtil.getUserPermission() == original);
        ObjectProvider<PageRecords.ReferenceSource> provider = mock(ObjectProvider.class);
        ReflectionTestUtils.setField(records, "referenceSources", provider);
        var adapter = mock(PageRecords.ReferenceSource.class);
        when(provider.stream()).thenAnswer(call -> Stream.of(adapter));
        when(adapter.referenceModules()).thenReturn(Set.of(module));
        when(adapter.referenceIds(module, List.of(SOURCE))).thenAnswer(call -> {
            UserPermission narrowed = new UserPermission();
            narrowed.setPermissionList(List.of(module.queryPermission()));
            RequestUtil.setPermissionSource(() -> narrowed);
            return List.of(SOURCE);
        });
        assertEquals(new References(List.of(), List.of()), records.references(module, List.of(SOURCE), ReferenceView.list));
        verify(layouts, never()).cells(any(), any(), any());
    }

    /** 核对人员和字典批量 SQL 限定实际值、员工范围和启用状态，避免拉取全量选项。 */
    @Test
    void labelQueriesAreBoundedAndScoped() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/system/design/PageDesignDao.xml";
        try (var in = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
        }
        var input = Map.of("scope", self, "ids", List.of("101", "102"));
        var staff = configuration.getMappedStatement(PageDesignDao.class.getName() + ".referenceStaff")
                .getBoundSql(input).getSql().replaceAll("\\s+", "");
        assertTrue(staff.contains("disabled_flag=0") && staff.contains("ANDid=?") && staff.contains("ANDidIN(?,?)"), staff);
        var choices = configuration.getMappedStatement(PageDesignDao.class.getName() + ".referenceChoices")
                .getBoundSql(input).getSql().replaceAll("\\s+", "");
        assertTrue(choices.contains("d.disabled_flag=0") && choices.contains("v.disabled_flag=0")
                && choices.contains("v.idIN(?,?)"), choices);
    }

    /** 已撤掉最后一类授权时，即使仍保留通用款号查看权和字段授权也不能获取动态列。 */
    @Test
    void revokedStagesDenyEvenAnEmptyReferenceBeforeReadingLayout() {
        var permission = new UserPermission();
        permission.setPermissionList(List.of("product:item:query"));
        RequestUtil.setPermissionSource(() -> permission);
        when(access.canView("productItem", "ext_001")).thenReturn(true);
        assertThrows(BusinessException.class, () -> records.references(PageModule.productItem, List.of(), ReferenceView.list));
        assertThrows(BusinessException.class, () -> records.historyFields(PageModule.productItem, SOURCE));
        verifyNoInteractions(dao);
        verify(layouts, never()).pages();
    }

    /** 用真实 Mapper 验证主款、子款与工艺路线、BOM 别名。本人及部门扩展不能绕过款类。 */
    @Test
    void stagesBoundEveryProductSourceButNotStandardArchives() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/system/design/PageRecordDao.xml";
        try (var in = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
        }
        for (var m : List.of(PageModule.productItem, PageModule.productPrice, PageModule.productBarcode,
                PageModule.productItemRoute, PageModule.supplyBom, PageModule.supplySubstitute, PageModule.productSize)) {
            boolean route = m == PageModule.productItemRoute;
            boolean style = m == PageModule.supplyBom || m == PageModule.supplySubstitute;
            var alias = route || style ? "pi" : "t";
            for (var stage : ResolvedDataScope.ProductStage.values()) {
                var filter = new PageDesignService.Filter("ext_001", List.of("test"), false, List.of(), "parts", null);
                var query = new PageRecords.Query(m.name(), m.source, m.table, m.kind, route, style, true, true, false,
                        self.withProductStage(stage), List.of(), List.of(SOURCE), null,
                        m == PageModule.productItem ? List.of(filter) : List.of(), 0, 1, null, false, false, null);
                String restriction = switch (stage) {
                    case FORMAL -> ".design_flag=0";
                    case DESIGN -> ".design_flag=1";
                    case BOTH -> ".design_flagIN(0,1)";
                    default -> null;
                };
                for (var action : List.of("referenceIds", "count", "rows")) {
                    var sql = configuration.getMappedStatement(PageRecordDao.class.getName() + "." + action)
                            .getBoundSql(query).getSql().replaceAll("\\s+", "");
                    assertTrue(sql.contains(alias + ".create_by=?"), sql);
                    if (m == PageModule.productSize) {
                        assertFalse(sql.contains("design_flag") || sql.contains("AND1=0"), sql);
                    } else if (restriction == null) {
                        assertTrue(sql.contains("AND1=0"), sql);
                    } else {
                        assertTrue(sql.contains(alias + restriction), sql);
                        if (m == PageModule.productItem) assertTrue(sql.contains("child" + restriction), sql);
                        if (route || style) assertFalse(sql.contains("t.design_flag"), sql);
                    }
                }
            }
        }
    }

    /** 在同一次锁定和版本回写中，正式款都要有专属编辑权，不影响原本可改的设计款。 */
    @Test
    void bothLockAndTouchEnforceFormalEditor() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/system/design/PageRecordDao.xml";
        try (var in = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
        }
        var query = new PageRecords.Query("productItem", "productItem", "product_item", "", false, false, true, true, true,
                self.withProductStage(ResolvedDataScope.ProductStage.BOTH), List.of(), null, null,
                List.of(), 0, 1, SOURCE, true, false, null);
        for (boolean edit : List.of(false, true)) {
            var permission = new UserPermission();
            permission.setPermissionList(edit ? List.of("product:item:update", "product:item:editFormalItem")
                    : List.of("product:item:update"));
            RequestUtil.setPermissionSource(() -> permission);
            for (String action : List.of("rows", "touch")) {
                Object args = action.equals("rows") ? query : Map.of("q", query, "version", 3, "user", 17L);
                String sql = configuration.getMappedStatement(PageRecordDao.class.getName() + "." + action)
                        .getBoundSql(args).getSql().replaceAll("\\s+", "");
                assertTrue(sql.contains("t.order_allowed_flag=0") && sql.contains("t.design_flagIN(0,1)"), sql);
                assertEquals(!edit, sql.contains("t.design_flag=1"), sql);
            }
        }
    }

    /** 实际解析 Mapper -> 核对共表类别、套装子款边界、原档范围与空集合拒查条件。 */
    @Test
    void mapperUsesNativeScopeAndArchiveIdentity() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/system/design/PageRecordDao.xml";
        try (var in = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
        }
        var statement = configuration.getMappedStatement(PageRecordDao.class.getName() + ".referenceIds");
        for (PageModule module : List.of(PageModule.productSize, PageModule.productItem, PageModule.materialItem,
                PageModule.materialAccessory, PageModule.partnerFactory, PageModule.partnerSupplier)) {
            PageRecords.Query query = new PageRecords.Query(module.name(), module.source, module.table, module.kind,
                    false, false, false, false, false, module.scope() == null ? null : self,
                    List.of(), List.of(SOURCE), null, List.of(), 0, 1, null, false, false, null);
            String sql = statement.getBoundSql(query).getSql().replaceAll("\\s+", "");
            assertTrue(sql.contains("t.deleted=0") && sql.contains("t.idIN(?)"), sql);
            if (module.scope() != null) assertTrue(sql.contains("t.create_by=?"), sql);
            if (module == PageModule.productItem) assertTrue(sql.contains("t.owner_set_idISNULL"), sql);
            if (module == PageModule.materialItem) assertTrue(sql.contains("t.accessory_flag=0"), sql);
            if (module == PageModule.materialAccessory) assertTrue(sql.contains("t.accessory_flag=1"), sql);
            if (module == PageModule.partnerFactory) assertTrue(sql.contains("t.archive_type=2"), sql);
            if (module == PageModule.partnerSupplier) assertTrue(sql.contains("t.archive_type=1"), sql);
        }
        var empty = new PageRecords.Query("productSize", "productSize", "product_size", "", false, false,
                false, false, false, self, List.of(), null, null, List.of(), 0, 0, null, false, false, null);
        assertTrue(statement.getBoundSql(empty).getSql().replaceAll("\\s+", "").contains("AND1=0"));
    }
}
