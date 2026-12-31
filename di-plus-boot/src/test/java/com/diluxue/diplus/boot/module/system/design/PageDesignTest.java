package com.diluxue.diplus.boot.module.system.design;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.design.controller.admin.PageRecordController;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.openapi.OpenRoutes;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PageDesignTest {
    private final PageDesignDao dao = mock(PageDesignDao.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignService service = new PageDesignService(dao,access,
            mock(SnowflakeIdGenerator.class),mock(PageNotifications.class));
    private static final String RESOURCE = "productItem";
    private static final String KEY = "ext_123";
    private static final String FILTER = """
            {"ext_123":["1"]}
            """;
    @BeforeEach void fixture() {
        var page = new PageDesignDao.Page(RESOURCE,1,"""
            {"fields":[{"code":"ext_123","name":"IP","kind":"MULTI","dictionary":"ip","anchor":"name",
            "searchable":true,"inList":true,"active":true}],"actions":[]}
            """);
        when(dao.pages()).thenReturn(List.of(page));
        when(dao.current(RESOURCE)).thenReturn(page);
        when(dao.choices(eq("ip"),anyBoolean())).thenReturn(List.of(new PageDesignDao.Choice("1","角色一","a")));
    }

    /**
     * 授权目录回读旧单头、明细与历史快照，缩小目录整格隐藏，恢复后重现，不改原存储。
     *
     * 执行流程：步骤一 -> 构造含主表与明细两个 USERS 字段的已发布页及同名不同人目录 -> 步骤二 -> 依次模拟完整目录、仅本人、
     * 完整范围但另一人停用、恢复完整四个独立请求并验证裁剪与每请求单次目录查询 -> 步骤三 -> 在同一已缓存请求中撤回姓名权或查询权，
     * 验证缓存不能绕过权限复核 -> 步骤四 -> 恢复线程原请求上下文并清理会话。
     *
     * @throws AssertionError 任一阶段出现部分姓名泄露、原值被删改、目录重复查询或撤权后仍回显时失败
     */
    @Test void authorizedPeopleSurviveScopeChangesOnRecordsDetailsAndSnapshots() {
        // 已发布页面布局，包含主表多人字段 ext_123 与明细组 colors 的多人字段 ext_234
        var page = new PageDesignDao.Page(RESOURCE,1,"""
                {"fields":[
                  {"code":"ext_123","name":"跟单","kind":"USERS","anchor":"name","active":true,"searchable":true},
                  {"code":"ext_234","name":"参与人","kind":"USERS","anchor":"rows.colors","active":true,"searchable":true}],
                 "actions":[]}
                """);
        when(dao.pages()).thenReturn(List.of(page));
        when(dao.current(RESOURCE)).thenReturn(page);
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        when(access.canView(RESOURCE,"ext_234")).thenReturn(true);
        when(access.canView(RESOURCE,"colors")).thenReturn(true);
        when(access.canView("systemUser","realName")).thenReturn(true);
        // 员工范围解析器替身，用于在各独立请求间切换员工姓名范围
        var resolver = mock(DataScopeResolver.class);
        ReflectionTestUtils.setField(service,"staffResolver",resolver);
        // 全员可见的员工姓名范围
        var full = new ResolvedDataScope(ResolvedDataScope.Kind.ALL,17L,List.of());
        // 仅本人可见的员工姓名范围
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF,17L,List.of());
        // 第一个同名员工目录项（主键 17）
        var first = new PageDesignDao.Choice("17","同名","同名");
        // 第二个同名员工目录项（主键 18），姓名相同但身份独立，不能因同名合并或互相顶替
        var second = new PageDesignDao.Choice("18","同名","同名");
        when(dao.cells(eq(RESOURCE),any(),any())).thenReturn(List.of(
                new PageDesignDao.Cell(3L,KEY,"18"),new PageDesignDao.Cell(3L,KEY,"17")));
        when(dao.detailCells(RESOURCE,3L,List.of("ext_234"))).thenReturn(List.of(
                new PageDesignDao.DetailCell(22L,"ext_234",0,"18"),new PageDesignDao.DetailCell(22L,"ext_234",1,"17")));
        when(dao.snapshotCells(RESOURCE,Set.of(4L),List.of("ext_234"))).thenReturn(List.of(
                new PageDesignDao.SnapshotCell(4L,22L,"ext_234",0,"18"),new PageDesignDao.SnapshotCell(4L,22L,"ext_234",1,"17")));
        // 测试前线程原有的请求属性，用例结束后原样归还，避免污染同线程其他测试
        var previous = RequestContextHolder.getRequestAttributes();
        try {
            grant("product:item:query","system:user:query");
            // 请求之间分别模拟完整、仅本人、完整范围但另一人停用、恢复完整授权。
            for (int phase=0;phase<4;phase++) {
                // 每个阶段使用全新模拟请求，确保请求级缓存跨阶段隔离
                var request = new MockHttpServletRequest();
                RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
                // 当前阶段是否持有包含两名员工的完整目录（第 0 与第 3 阶段完整）
                boolean complete = phase==0 || phase==3;
                // 当前阶段的员工姓名范围：第 1 阶段缩小为仅本人，其余阶段为全量
                var scope = phase==1 ? self : full;
                // 当前阶段 dao.staff 返回的可见员工目录，阶段 1 与阶段 2 只含主键 17
                var directory = complete ? List.of(first,second) : List.of(first);
                when(resolver.employeeNameScope()).thenReturn(scope);
                when(dao.staff(scope)).thenReturn(directory);
                clearInvocations(dao);
                // 读取字段 schema 验证人员列选项与当前目录完全一致
                var columns = service.schema(RESOURCE).fields();
                assertEquals(2,columns.size());
                assertTrue(columns.stream().allMatch(column -> column.options().equals(directory)));
                // 主表回填目标行，原记录主键固定为 3L
                var row = mock(Row.class);
                when(row.getId()).thenReturn(3L);
                // 明细行回填目标对象
                var detail = mock(DetailColumn.class);
                // 历史快照明细回填目标对象
                var snapshot = mock(DetailColumn.class);
                service.fill(RESOURCE,List.of(row));
                service.fillRows(RESOURCE,3L,"colors",List.of(detail),d -> 22L);
                service.fillSnapshots(RESOURCE,"colors",Map.of(4L,List.of(snapshot)),d -> 22L);
                // 存储层原顺序多人值，授权完整时必须按原序回显且不被改写
                var stored = List.of("18","17");
                verify(row).setExtensions(complete ? Map.of(KEY,stored) : Map.of());
                verify(detail).setRowExtensions(complete ? Map.of("ext_234",stored) : Map.of());
                verify(snapshot).setRowExtensions(complete ? Map.of("ext_234",stored) : Map.of());
                assertEquals(complete ? "历史姓名" : null,service.auditOperator(18L,"历史姓名"));
                verify(dao,times(1)).staff(scope);
                verify(dao,never()).clear(any(),any(),any());
                verify(dao,never()).clearDetails(any(),any(),any());
            }
            // 即使同一请求内已经加载员工，失去姓名权或查询权也必须先拒绝。
            when(access.canView("systemUser","realName")).thenReturn(false);
            assertTrue(service.schema(RESOURCE).fields().isEmpty());
            assertNull(service.auditOperator(17L,"历史姓名"));
            when(access.canView("systemUser","realName")).thenReturn(true);
            // 撤销员工查询操作点授权，验证仅有姓名查看权仍不能读取人员列与历史姓名
            grant("product:item:query");
            assertTrue(service.schema(RESOURCE).fields().isEmpty());
            assertNull(service.auditOperator(17L,"历史姓名"));
        } finally {
            // 归还测试前请求上下文并清理请求登录态，保证不泄漏到后续用例
            RequestContextHolder.setRequestAttributes(previous);
            RequestUtil.remove();
        }
    }

    @Test void newerModulesInSharedDatabaseCannotBreakOrExpandLocalPermissions() {
        var local = dao.current(RESOURCE);
        when(dao.pages()).thenReturn(List.of(local,
                new PageDesignDao.Page("futureModule", 1, "{\"fields\":[{\"kind\":\"FUTURE\"}]}")));
        List<FieldAccess.Definition> definitions =
                org.springframework.test.util.ReflectionTestUtils.invokeMethod(service, "definitions");
        assertNotNull(definitions);
        assertTrue(definitions.stream().anyMatch(d -> RESOURCE.equals(d.resourceCode()) && KEY.equals(d.fieldCode())));
        assertFalse(definitions.stream().anyMatch(d -> d.resourceCode().startsWith("futureModule")));
    }

    @Test void companyValueRulesCoverMainFieldsExtensionsAndRowsWithoutBlockingLegacyData() {
        var page=new PageDesignDao.Page(RESOURCE,3,"""
            {"fields":[{"code":"ext_123","name":"批号","kind":"TEXT","anchor":"name","active":true,
              "rule":{"kind":"TEXT","pattern":"[A-Z]{2}","message":"请输入两位大写字母"}},
              {"code":"ext_234","name":"批次","kind":"NUMBER","anchor":"rows.colors","active":true,
              "rule":{"kind":"NUMBER","min":"1","max":"99","scale":0}}],
              "actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],
                "valueRules":{"remark":{"kind":"TEXT","max":"5"}}}}
            """);
        when(dao.current(RESOURCE)).thenReturn(page);
        when(dao.pages()).thenReturn(List.of(page));
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        when(dao.cells(eq(RESOURCE),any(),any())).thenReturn(List.of(new PageDesignDao.Cell(3L,KEY,"old")));
        assertFalse(service.save(RESOURCE,3L,Map.of(KEY,List.of("old")),false));
        var error=assertThrows(BusinessException.class,()->service.save(RESOURCE,3L,Map.of(KEY,List.of("AB1")),false));
        assertTrue(error.getMessage().contains("请输入两位大写字母"));
        verify(dao,never()).clear(any(),any(),any());
        assertTrue(service.save(RESOURCE,3L,Map.of(KEY,List.of("AB")),false));
        var row=mock(DetailColumn.class);
        when(access.canView(RESOURCE,"colors")).thenReturn(true);
        when(access.canEdit(RESOURCE,"colors")).thenReturn(true);
        when(access.canView(RESOURCE,"ext_234")).thenReturn(true);
        when(access.canEdit(RESOURCE,"ext_234_new")).thenReturn(true);
        when(row.getRowExtensions()).thenReturn(Map.of("ext_234",List.of("1.1")));
        var added=java.util.Collections.singletonList((Long)null);
        assertTrue(assertThrows(BusinessException.class,()->service.saveRows(RESOURCE,3L,"colors",
                List.of(row),added,List.of(22L),true)).getMessage().contains("第 1 行"));
        record Info(String remark) { public String getRemark() { return remark; } }
        var legacy=new Info("123456");
        service.validateRequired(RESOURCE,legacy,null);
        when(access.canView(RESOURCE,"remark")).thenReturn(true);
        when(access.canEdit(RESOURCE,"remark")).thenReturn(true);
        var definition=mock(FieldAccess.Definition.class);
        when(definition.fieldName()).thenReturn("备注");
        when(access.definition(RESOURCE,"remark")).thenReturn(definition);
        service.validateRequired(RESOURCE,legacy,legacy);
        service.validateRequired(RESOURCE,new Info("12345"),legacy);
        assertThrows(BusinessException.class,()->service.validateRequired(RESOURCE,legacy,null));
        var limited=new PageDesignRights(true,true,false,true,true,true,true);
        assertThrows(BusinessException.class,()->limited.verifyRemoval(new Field(KEY,"批号",Kind.TEXT,null,
                "name",false,false,true,false,true,new FieldRule(Kind.TEXT,"2",null,null,null,null,true))));
    }

    @Test void valueRulesValidateConfigurationAndUseExactInclusiveBounds() {
        var amount=new FieldRule(Kind.NUMBER,"-3","99999999999999999999.01",2,null,null,null);
        amount.verify(Kind.NUMBER,"金额");
        amount.validate(List.of("99999999999999999999.0100"),"金额");
        amount.validate(List.of("-3"),"金额");
        amount.validate(List.of(),"金额");
        assertThrows(BusinessException.class,()->amount.validate(List.of("99999999999999999999.02"),"金额"));
        assertThrows(BusinessException.class,()->amount.validate(List.of("0.001"),"金额"));
        assertThrows(BusinessException.class,()->amount.verify(Kind.TEXT,"金额"));
        var date=new FieldRule(Kind.DATE,"2024-02-29",null,null,null,null,true);
        date.verify(Kind.DATE,"日期");
        assertThrows(BusinessException.class,()->date.validate(List.of("2024-02-28"),"日期"));
        var multi=new FieldRule(Kind.MULTI,"2","3",null,null,null,true);
        multi.verify(Kind.MULTI,"标签");
        assertThrows(BusinessException.class,()->multi.validate(List.of("a"),"标签"));
        new FieldRule(Kind.TEXT,null,"1",null,null,null,true).validate(List.of("🧵"),"文本");
        new FieldRule(Kind.TEXT,null,"1",null,null,null,false).validate(List.of("abcd"),"文本");
        for (var bad:List.of(new FieldRule(Kind.TEXT,null,null,null,"(?=x)",null,false),
                new FieldRule(Kind.DATE,"2025-02-29",null,null,null,null,true),
                new FieldRule(Kind.NUMBER,"0","-1",null,null,null,true),
                new FieldRule(Kind.NUMBER,"1.01","1.09",0,null,null,true),
                new FieldRule(Kind.MULTI,null,"0",null,null,null,true),
                new FieldRule(Kind.MULTI,null,null,2,null,null,true))) {
            assertThrows(BusinessException.class,()->bad.verify(bad.kind(),"字段"));
        }
    }

    @Test void publishRulesChecksPermissionsAndRoundTripsWithoutGrantingReadAccess() {
        var user=mock(RequestUser.class);
        when(user.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(user);
        try {
            when(dao.dictionaries()).thenReturn(List.of(new PageDesignDao.Choice("202","IP","ip")));
            var definition=mock(FieldAccess.Definition.class);
            when(definition.resourceCode()).thenReturn(RESOURCE);
            when(definition.fieldName()).thenReturn("备注");
            when(definition.fieldCode()).thenReturn("remark");
            when(definition.editable()).thenReturn(true);
            when(access.catalog()).thenReturn(List.of(definition));
            var rule=new FieldRule(Kind.TEXT,null,null,null,"[A-Z]{2}-[0-9]{4}",null,true);
            var appearance=new Appearance(List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),
                    Map.of(),Map.of(),Map.of("remark",rule));
            var field=new Field(KEY,"IP",Kind.MULTI,"ip","name",true,true,true,false,true,
                    new FieldRule(Kind.MULTI,"2",null,null,null,null,null));
            var update=new Publication(1,List.of(field),List.of(),appearance);
            grant("product:item:query","design:productItem:edit","design:productItem:publish","design:productItem:fields");
            assertThrows(BusinessException.class,()->service.publish(RESOURCE,update));
            grant("product:item:query","design:productItem:edit","design:productItem:publish","design:productItem:required");
            var layout=org.mockito.ArgumentCaptor.forClass(String.class);
            when(dao.publish(eq(RESOURCE),eq(1),layout.capture(),eq(17L))).thenReturn(1);
            service.publish(RESOURCE,update);
            var page=new PageDesignDao.Page(RESOURCE,2,layout.getValue());
            when(dao.pages()).thenReturn(List.of(page));
            when(dao.current(RESOURCE)).thenReturn(page);
            grant("product:item:query");
            assertTrue(service.schema(RESOURCE).appearance().valueRules().isEmpty());
            when(access.canView(RESOURCE,"remark")).thenReturn(true);
            when(access.canView(RESOURCE,KEY)).thenReturn(true);
            when(access.canEdit(RESOURCE,KEY+"_new")).thenReturn(true);
            assertEquals(rule,service.schema(RESOURCE).appearance().valueRules().get("remark"));
            assertEquals(field.rule(),service.schema(RESOURCE).fields().getFirst().field().rule());
            assertThrows(BusinessException.class,()->service.save(RESOURCE,2L,Map.of(KEY,List.of("1")),true));
        } finally {
            RequestUtil.setPermissionSource(null);
            RequestUtil.setRequestUser(null);
        }
    }

    @Test void standaloneItemSchemaChecksStageBeforeLoadingOptionsAndSupportsAddOnly() {
        var user = mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        try {
            grant("product:item:query");
            assertThrows(BusinessException.class, service::productItemSchema);
            grant("product:item:add");
            assertThrows(BusinessException.class, service::productItemSchema);
            verify(dao, never()).pages();
            grant("product:item:queryDesignItem");
            assertThrows(BusinessException.class, service::productItemSchema);
            grant("product:item:add", "product:item:queryDesignItem");
            assertNotNull(service.productItemSchema());
            grant("product:item:query", "product:item:queryFormalItem");
            assertNotNull(service.productItemSchema());
            grant("product:item:query");
            assertThrows(BusinessException.class, service::productItemSchema);
        } finally {
            RequestUtil.setPermissionSource(null);
            RequestUtil.setRequestUser(null);
        }
    }

    private void grant(String... points) {
        var permission = new UserPermission();
        permission.setPermissionList(List.of(points));
        RequestUtil.setPermissionSource(() -> permission);
    }

    /** 设置必填数值 -> 申请人分别尝试越权和合法填报 -> 差异已规范化，但主档没有任何写入。 */
    @Test void pendingSupplierProfileChecksTheApplicantBeforeAnApproverCanApplyChanges() {
        // 新档无主键，已有档案使用可信锁定的主键。
        var resource = PageModule.srmProfile.name();
        var page = new PageDesignDao.Page(resource, 1, """
                {"fields":[{"code":"ext_123","name":"补充数量","kind":"NUMBER","anchor":"record",
                "active":true,"required":true}],"actions":[]}
                """);
        // 数值零合法，当前只有查看权。
        var input = Map.of(KEY, List.of("0.00"));
        when(dao.current(resource)).thenReturn(page);
        when(access.canView(resource, KEY)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.validatePatch(resource, null, input, true));
        // 单独授予新增不能用来修改现有记录，未填必填列也不允许送审。
        when(access.canEdit(resource, KEY + "_new")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.validatePatch(resource, null, null, true));
        assertEquals(Map.of(KEY, List.of("0")), service.validatePatch(resource, null, input, true));
        assertThrows(BusinessException.class, () -> service.validatePatch(resource, 6L, input, false));
        // 同值不同精度不产生变更，禁止清空已有必填列。
        when(access.canEdit(resource, KEY)).thenReturn(true);
        when(dao.cells(resource, List.of(6L), input.keySet())).thenReturn(List.of(new PageDesignDao.Cell(6L, KEY, "0")));
        assertEquals(Map.of(), service.validatePatch(resource, 6L, input, false));
        assertThrows(BusinessException.class, () -> service.validatePatch(resource, 6L, Map.of(KEY, List.of()), false));
        assertEquals(Map.of(KEY, List.of("2")), service.validatePatch(resource, 6L, Map.of(KEY, List.of("2.0")), false));
        // 预检不执行原档更新或通知动作。
        verify(dao, never()).clear(anyString(), any(), anyString());
        verify(dao, never()).store(anyLong(), anyString(), any(), anyString(), anyInt(), anyString(), any());
    }

    /** 注册系统生成记录 -> 核验无新建授权项 -> 尝试强制必填，不能阻断自动首评和准入。 */
    @Test void generatedRelationsAndReviewsOnlyAllowOptionalNotes() {
        // 管理员也不能令自动生成的记录要求人工录入。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            for (var module : List.of(PageModule.srmRelation, PageModule.srmReview)) {
                // 当前只有一列可选说明。
                var resource = module.name();
                var page = new PageDesignDao.Page(resource, 1, """
                        {"fields":[{"code":"ext_123","name":"说明","kind":"TEXT","anchor":"record","active":true}],"actions":[]}
                        """);
                when(dao.pages()).thenReturn(List.of(page));
                // 未配置无效的新增写权限。
                List<FieldAccess.Definition> definitions = ReflectionTestUtils.invokeMethod(service, "definitions");
                assertNotNull(definitions);
                assertTrue(definitions.stream().anyMatch(d -> d.resourceCode().equals(resource) && d.fieldCode().equals(KEY)));
                assertFalse(definitions.stream().anyMatch(d -> d.resourceCode().equals(resource) && d.fieldCode().equals(KEY + "_new")));
                // 提交伪造的必填发布请求，服务端应在持久化前拦截。
                var column = new Field(KEY, "说明", Kind.TEXT, null, "record", false, false, true, true, true);
                var publication = new Publication(1, List.of(column), List.of(), null);
                assertThrows(BusinessException.class, () -> service.publish(resource, publication));
            }
        } finally {
            // 清理当前线程管理员身份。
            RequestUtil.remove();
        }
    }

    /** 建立已发布的人员列 -> 模拟错误授予本人关联 -> 核实申请范围不因扩展说明中的人员而扩大。 */
    @Test void supplierApplicationsNeverUseDynamicPeopleToAuthorizeRecords() {
        // 独立分派和审批范围由业务服务判断，即使历史授权仍在也不能借人名列访问申请。
        for (var module : List.of(PageModule.srmProfileChange, PageModule.srmRelationChange, PageModule.srmScore,
                PageModule.srmBid, PageModule.srmMigration)) {
            // 验证具有真实数据范围的资源，避免缺失范围导致误通过。
            assertNotNull(module.scope());
            assertTrue(module.extensionOnly());
            // 同一列由设计服务读取并按业务范围显示。
            var page = new PageDesignDao.Page(module.name(), 1, """
                    {"fields":[{"code":"ext_123","name":"参与人","kind":"USER","anchor":"record","active":true}],"actions":[]}
                    """);
            // 模拟误配置的关联查看权和完整查询操作。
            when(dao.pages()).thenReturn(List.of(page));
            var grants = new UserPermission();
            grants.setPermissionList(List.of(module.queryPermission()));
            grants.setFieldPermissions(List.of(new UserPermission.FieldGrant(module.name() + "Related", KEY, true, false)));
            RequestUtil.setPermissionSource(() -> grants);
            try {
                // 不在范围解析中追加人员条件。
                assertNull(service.readLinks(module.scope()));
            } finally {
                // 清理本用例会话。
                RequestUtil.setPermissionSource(null);
            }
        }
    }

    /** 比对业务入口和字段目录，修订须另开版本的记录只能授权新增填写。 */
    @Test void supplierVersionedFormsOfferCreateButNeverEdit() {
        for (var module : List.of(PageModule.srmProfileChange, PageModule.srmRelationChange, PageModule.srmRules,
                PageModule.srmScore, PageModule.srmBid, PageModule.srmMigration)) {
            // 验证真正暴露给角色与个人授权的定义。
            var resource = module.name();
            var page = new PageDesignDao.Page(resource, 1, """
                    {"fields":[{"code":"ext_123","name":"说明","kind":"TEXT","anchor":"record","active":true}],"actions":[]}
                    """);
            when(dao.pages()).thenReturn(List.of(page));
            List<FieldAccess.Definition> definitions = ReflectionTestUtils.invokeMethod(service, "definitions");
            assertNotNull(definitions);
            assertTrue(definitions.stream().anyMatch(d -> d.resourceCode().equals(resource)
                    && d.fieldCode().equals(KEY) && !d.editable()));
            assertTrue(definitions.stream().anyMatch(d -> d.resourceCode().equals(resource)
                    && d.fieldCode().equals(KEY + "_new") && d.editable()));
        }
    }

    /** 发布报价明细说明 -> 代录人仅追加新行，探测和改写旧值被拒 -> 另授比价后允许筛选。 */
    @Test void supplierQuoteExtensionsAreAppendOnlyAndNeverRevealOtherBidsByFilter() {
        // 复用同一个查询字段和父单，旧行属于其他供方。
        var resource = PageModule.srmBid.name();
        var page = new PageDesignDao.Page(resource, 1, """
                {"fields":[{"code":"ext_123","name":"报价依据","kind":"TEXT","anchor":"rows.quotes",
                "active":true,"searchable":true,"required":true}],"actions":[]}
                """);
        // 已发布字段和之前保存的报价行。
        when(dao.pages()).thenReturn(List.of(page));
        when(dao.current(resource)).thenReturn(page);
        when(dao.detailCells(resource, 5L, List.of(KEY))).thenReturn(List.of(new PageDesignDao.DetailCell(11L, KEY, 0, "旧版")));
        // 代录者有组查看、新增和动态列新增权，不能修改历史。
        when(access.canView(resource, "lines")).thenReturn(true);
        when(access.canView(resource, "quotes")).thenReturn(true);
        when(access.canView(resource, KEY)).thenReturn(true);
        when(access.canEdit("srmBidCreate", "quotes")).thenReturn(true);
        when(access.canEdit(resource, KEY + "_new")).thenReturn(true);
        // 业务层生成全新行键，未提供旧键。
        var row = mock(DetailColumn.class);
        var added = Collections.<Long>singletonList(null);
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(7L);
        RequestUtil.setRequestUser(user);
        grant("srm:bid:query", "srm:bid:quote");
        try {
            // 具备报价录入权不能按全单报价字段筛选。
            var visible = service.schema(resource).fields().getFirst();
            assertTrue(visible.create());
            assertFalse(visible.edit());
            assertFalse(visible.field().searchable());
            assertThrows(BusinessException.class, () -> service.filters(resource, FILTER));
            // 必填缺失、以新增冒充原行、显式修改和删除历史行均被拒绝。
            assertThrows(BusinessException.class, () -> service.saveRowChanges(resource, 5L, "quotes",
                    List.of(row), added, List.of(12L), Set.of()));
            when(row.getRowExtensions()).thenReturn(Map.of(KEY, List.of("新版")));
            assertThrows(BusinessException.class, () -> service.saveRowChanges(resource, 5L, "quotes",
                    List.of(row), added, List.of(11L), Set.of()));
            assertThrows(BusinessException.class, () -> service.saveRowChanges(resource, 5L, "quotes",
                    List.of(row), List.of(11L), List.of(11L), Set.of()));
            assertThrows(BusinessException.class, () -> service.saveRowChanges(resource, 5L, "quotes",
                    List.of(), List.of(), List.of(), Set.of(11L)));
            // 只插入本次新增的稳定行键，其他报价原值不重写。
            assertTrue(service.saveRowChanges(resource, 5L, "quotes", List.of(row), added, List.of(12L), Set.of()));
            verify(dao, never()).clearDetails(anyString(), anyLong(), anyList());
            verify(dao).insertDetails(eq(resource), eq(5L), argThat(batch -> batch.size() == 1
                    && batch.getFirst().rowId() == 12L && "新版".equals(batch.getFirst().storedValue())), eq(7L));
            // 只有比价权但缺少来源和金额字段时，不能用筛选结果推断其他供方的报价。
            grant("srm:bid:query", "srm:bid:compare");
            assertFalse(service.schema(resource).fields().getFirst().field().searchable());
            assertThrows(BusinessException.class, () -> service.filters(resource, FILTER));
            // 切换为有完整比价权但无代录权的角色后，筛选可用而新增不可用。
            when(access.canView(anyString(), anyString())).thenReturn(true);
            grant("srm:bid:query", "srm:bid:compare", "basic:currency:query", "partner:factory:query", "partner:supplier:query");
            assertTrue(service.schema(resource).fields().getFirst().field().searchable());
            assertFalse(service.schema(resource).fields().getFirst().create());
            assertEquals(1, service.filters(resource, FILTER).size());
            assertThrows(BusinessException.class, () -> service.saveRowChanges(resource, 5L, "quotes",
                    List.of(row), added, List.of(13L), Set.of()));
        } finally {
            // 不跨用例保留操作者和授权。
            RequestUtil.setPermissionSource(null);
            RequestUtil.remove();
        }
    }

    @Test void financeConditionalSourcesAreRetiredWithoutChangingCompanyLayout() {
        var page = new PageDesignDao.Page("financePayableexpense",7,"""
                {"fields":[],"actions":[],"appearance":{"order":["fabricPurchaseId"],"hidden":["processInId"],
                 "formHidden":[],"buttons":[],"requiredFields":["processId","imageFileId1","fabricPurchaseId","imageFileId2"],
                 "clientOnlyFields":["processId","imageFileId1"],"valueRules":{"processId":{"kind":"TEXT","max":"10"}}}}
                """);
        var appearance = decode(page).appearance();
        assertEquals(List.of("imageFileId1","imageFileId2"),appearance.requiredFields());
        assertEquals(List.of("imageFileId1"),appearance.clientOnlyFields());
        assertTrue(appearance.valueRules().isEmpty());
        assertEquals(List.of("fabricPurchaseId"),appearance.order());
        assertEquals(List.of("processInId"),appearance.hidden());
    }

    /** 导出后只改主档不会污染包装明细，独立分组一旦被并发修改或审核则禁止回填。 */
    @Test void technicalWorkbookUsesGroupVersionAndApproval() throws Exception {
        var records=mock(PageRecords.class);
        var field=new Field(KEY,"包装批号",Kind.TEXT,null,"rows.techPack",true,false,true,false,true);
        var schema=new Schema(2,List.of(new Visible(field,true,true,List.of())),List.of(),null);
        when(records.excel(eq(PageModule.productItem),anyBoolean())).thenReturn(schema);
        var sheet=new PageWorkbook(records,access);
        var technical=mock(ProductItemTechService.class);
        ReflectionTestUtils.setField(sheet,"technical",technical);
        var item=new ProductItemVO();
        item.setId(18L);
        var detail=new ProductItemTechVO();
        detail.setVersion(3);
        detail.setApprovedFlag(false);
        var row=new ProductItemTechVO.Row();
        row.setId(9007199254740993L);
        row.setRowExtensions(Map.of(KEY,List.of("批次一")));
        detail.setRows(List.of(row));
        when(technical.queryDetail(18L,"pack")).thenReturn(detail);
        var response=new MockHttpServletResponse();
        sheet.exportRows(PageModule.productItem,"techPack",item,19,response);
        var file=new MockMultipartFile("file",response.getContentAsByteArray());
        assertEquals(row.getRowExtensions(),sheet.previewRows(PageModule.productItem,"techPack",item,20,file)
                .get(row.getId().toString()));
        detail.setVersion(4);
        assertThrows(BusinessException.class,()->sheet.previewRows(PageModule.productItem,"techPack",item,19,file));
        detail.setVersion(3);
        detail.setApprovedFlag(true);
        assertThrows(BusinessException.class,()->sheet.previewRows(PageModule.productItem,"techPack",item,19,file));
        detail.setApprovedFlag(null);
        assertThrows(BusinessException.class,()->sheet.previewRows(PageModule.productItem,"techPack",item,19,file));
    }

    @Test void materialLinkRulesUseCreationGrantForNewRecordsOnly() {
        String resource="materialItem", key="customerIds";
        when(dao.current(resource)).thenReturn(new PageDesignDao.Page(resource,1,"""
            {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],"requiredFields":["customerIds"]}}
            """));
        var def=mock(FieldAccess.Definition.class);
        when(def.fieldName()).thenReturn("关联客户");
        when(access.definition(resource,key)).thenReturn(def);
        when(access.definition(resource+"Create",key)).thenReturn(def);
        when(access.canView(resource,key)).thenReturn(true);
        when(access.canEdit(resource,key)).thenReturn(true);
        var empty=new com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity();
        assertDoesNotThrow(() -> service.validateRequired(resource,empty,null));
        when(access.canEdit(resource+"Create",key)).thenReturn(true);
        when(access.canEdit(resource,key)).thenReturn(false);
        assertThrows(BusinessException.class,() -> service.validateRequired(resource,empty,null));
        var old=new com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity();
        old.setCustomerIds(List.of("123"));
        assertDoesNotThrow(() -> service.validateRequired(resource,empty,old));
    }

    /** 有动态列权限也不能越过独立技术资料查询、原组可见字段、保存或主档修改权限。 */
    @Test void technicalColumnsFollowGroupAndSeparateOperations() {
        var page = new PageDesignDao.Page(RESOURCE,1,"""
            {"fields":[{"code":"ext_123","name":"包装批号","kind":"TEXT","anchor":"rows.techPack",
            "searchable":true,"active":true}],"actions":[]}
            """);
        when(dao.pages()).thenReturn(List.of(page));
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        var user=mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        String query="product:item:query", read="product:item:techQuery", save="product:item:techSave";
        try {
            grant(query,read);
            assertTrue(service.schema(RESOURCE).fields().isEmpty());
            when(access.canView("productItemTechPack","name")).thenReturn(true);
            grant(query);
            assertTrue(service.schema(RESOURCE).fields().isEmpty());
            assertThrows(BusinessException.class,() -> service.filters(RESOURCE,FILTER));
            grant(query,read,save);
            assertFalse(service.schema(RESOURCE).fields().getFirst().edit());
            grant(query,read,save,"product:item:update");
            assertFalse(service.schema(RESOURCE).fields().getFirst().edit());
            when(access.canView("productItemTechPack","approvedFlag")).thenReturn(true);
            var column=service.schema(RESOURCE).fields().getFirst();
            assertTrue(column.edit());
            assertFalse(column.create());
            assertEquals("包装 · 包装批号",column.field().title(RESOURCE));
        } finally {
            RequestUtil.remove();
        }
    }

    @Test void roleDesignerCanPublishOnlyAuthorizedChangesWithoutBusinessFieldAccess() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(false);
        when(user.getUserId()).thenReturn(2L);
        RequestUtil.setRequestUser(user);
        String query = "product:item:query", edit = "design:productItem:edit", publish = "design:productItem:publish";
        try {
            grant(edit);
            assertThrows(BusinessException.class, () -> service.design(RESOURCE));
            grant(query, edit);
            var page = service.design(RESOURCE);
            assertTrue(page.targets().isEmpty() && page.events().isEmpty() && page.page().actions().isEmpty());
            assertTrue(page.dictionaries().isEmpty());
            assertThrows(BusinessException.class, () -> service.publish(RESOURCE, page.page()));
            grant("product:color:query", "design:productColor:edit");
            assertThrows(BusinessException.class, () -> PageDesignRights.current("productColorCategory"));
            assertDoesNotThrow(() -> PageDesignRights.current("productColor"));
            grant(query, edit, publish, "design:productItem:layout");
            when(dao.dictionaries()).thenReturn(List.of(new PageDesignDao.Choice("1","IP","ip")));
            when(dao.publish(eq(RESOURCE),eq(1),anyString(),eq(2L))).thenReturn(1);
            var columns = new Appearance(List.of(KEY),List.of(),List.of(),List.of(),List.of(),List.of());
            service.publish(RESOURCE,new Publication(1,page.page().fields(),List.of(),columns));
            assertTrue(service.schema(RESOURCE).fields().isEmpty());
            var omitted = new Publication(1,List.of(),List.of(),columns);
            assertThrows(BusinessException.class, () -> service.publish(RESOURCE,omitted));
            var deletion = new Publication(1,List.of(),List.of(),columns,java.util.Set.of(KEY));
            assertThrows(BusinessException.class, () -> service.publish(RESOURCE,deletion));
            grant(query,edit,publish,"design:productItem:fields","design:productItem:remove");
            service.publish(RESOURCE,new Publication(1,List.of(),List.of(),page.page().appearance(),java.util.Set.of(KEY)));
            verify(dao).retireDirectFields(RESOURCE,java.util.Set.of(KEY,KEY+"_new"),2L);
            grant(query);
            assertThrows(BusinessException.class, () -> service.design(RESOURCE));
        } finally {
            RequestUtil.setPermissionSource(null);
            RequestUtil.setRequestUser(null);
        }
    }

    /** 发布字典绑定后，普通用户共用位置和版本，但仍逐字段授予查看、填写和修改。 */
    @Test void sharedDictionaryLayoutKeepsIndependentDataGrants() {
        var designer = mock(RequestUser.class);
        when(designer.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(designer);
        try {
            // 发布后用实际序列化结果模拟下一次读取。
            grant("product:item:query", "design:productItem:edit", "design:productItem:fields",
                    "design:productItem:layout", "design:productItem:publish");
            when(dao.dictionaries()).thenReturn(List.of(new PageDesignDao.Choice("202", "IP", "ip")));
            var existing = service.design(RESOURCE).page();
            var field = new Field(null,"选定 IP",Kind.SINGLE,"ip","categoryId",true,true,true,false,true);
            var layout = org.mockito.ArgumentCaptor.forClass(String.class);
            when(dao.publish(eq(RESOURCE),eq(1),layout.capture(),eq(17L))).thenReturn(1);
            service.publish(RESOURCE,new Publication(1,List.of(existing.fields().getFirst(),field),List.of(),existing.appearance()));
            var page = new PageDesignDao.Page(RESOURCE, 2, layout.getValue());
            when(dao.pages()).thenReturn(List.of(page));
            when(dao.current(RESOURCE)).thenReturn(page);
            var code = service.design(RESOURCE).page().fields().getLast().code();
            assertTrue(code.startsWith("ext_"));
            // 更换账号后，公司发布不附带任何字段读写权。
            RequestUtil.remove();
            RequestUtil.setRequestUser(mock(RequestUser.class));
            grant("product:item:query");
            assertTrue(service.schema(RESOURCE).fields().isEmpty());
            when(access.canView(RESOURCE,code)).thenReturn(true);
            when(access.canEdit(RESOURCE,code+"_new")).thenReturn(true);
            var schema = service.schema(RESOURCE);
            assertEquals(2,schema.revision());
            assertEquals(1,schema.fields().size());
            var visible = schema.fields().getFirst();
            assertEquals("categoryId",visible.field().anchor());
            assertEquals("角色一",visible.options().getFirst().label());
            assertTrue(visible.create());
            assertFalse(visible.edit());
            // 拒绝外字典值、单选多值和没有修改权的写入。
            assertThrows(BusinessException.class, () -> service.save(RESOURCE,3L,Map.of(code,List.of("2")),true));
            assertThrows(BusinessException.class, () -> service.save(RESOURCE,3L,Map.of(code,List.of("1","1")),true));
            assertThrows(BusinessException.class, () -> service.save(RESOURCE,3L,Map.of(code,List.of("1")),false));
            assertTrue(service.save(RESOURCE,3L,Map.of(code,List.of("1")),true));
            assertEquals(code,service.filters(RESOURCE,FILTER.replace(KEY,code)).getFirst().code());
            when(access.canView(RESOURCE,code)).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.filters(RESOURCE,FILTER.replace(KEY,code)));
        } finally {
            RequestUtil.remove();
        }
    }

    @Test void verifyPublicationByActualChanges() {
        var rights = new PageDesignRights(true,false,false,false,false,false,true);
        var page = new Publication(1,List.of(),List.of(), Appearance.safe(null));
        var added = new Field(KEY,"标题",Kind.TEXT,null,"name",true,false,true,false,true);
        var row = new Field(KEY,"批色",Kind.TEXT,null,"rows.colors",true,true,true,false,true);
        var required = new Field(KEY,"标题",Kind.TEXT,null,"name",true,true,true,true,true);
        var changed = new Appearance(List.of(),List.of(KEY),List.of(),List.of(),List.of(),List.of());
        var buttons = new Appearance(List.of(),List.of(),List.of(),List.of("导入"),List.of(),List.of());
        assertDoesNotThrow(() -> rights.verify(page,List.of(added),List.of(),page.appearance()));
        assertThrows(BusinessException.class, () -> rights.verify(page,List.of(row),List.of(),page.appearance()));
        assertThrows(BusinessException.class, () -> rights.verify(page,List.of(required),List.of(),page.appearance()));
        assertThrows(BusinessException.class, () -> rights.verify(page,List.of(),List.of(),changed));
        assertThrows(BusinessException.class, () -> rights.verify(page,List.of(),List.of(),buttons));
        assertThrows(BusinessException.class, () -> rights.verify(page,List.of(),List.of(new Action("manual","动作","目标")),page.appearance()));
        var old = new Publication(1,List.of(required),List.of(),page.appearance());
        assertThrows(BusinessException.class, () -> rights.verify(old,List.of(added),List.of(),page.appearance()));
        var layout = new PageDesignRights(false,true,false,false,false,false,true);
        assertDoesNotThrow(() -> layout.verify(page,List.of(),List.of(),changed));
        assertThrows(BusinessException.class, () -> layout.verify(page,List.of(added),List.of(),changed));
        var rows = new PageDesignRights(false,false,false,false,true,false,true);
        assertDoesNotThrow(() -> rows.verify(page,List.of(row),List.of(),page.appearance()));
        assertThrows(BusinessException.class, () -> rows.verify(page,List.of(added),List.of(),page.appearance()));
    }

    @Test void removingAnUnusedFieldAlsoRetiresOnlyItsGrants() {
        var unused = new Field(KEY,"标题",Kind.TEXT,null,"name",true,false,true,false,true);
        var fields = Map.of(KEY,unused);
        when(dao.firstUsed(eq(RESOURCE),any())).thenReturn(KEY,null);
        assertThrows(BusinessException.class, () -> service.retireUnused(RESOURCE,fields,1L));
        verify(dao,never()).retireRoleFields(any(),any(),any());
        verify(dao,never()).retireDirectFields(any(),any(),any());
        service.retireUnused(RESOURCE,fields,1L);
        verify(dao).retireRoleFields(RESOURCE,java.util.Set.of(KEY,KEY+"_new"),1L);
        verify(dao).retireDirectFields(RESOURCE,java.util.Set.of(KEY,KEY+"_new"),1L);
    }

    @Test void hiddenCannotReadProbeOrWrite() {
        var row = mock(Row.class);
        service.fill(RESOURCE,List.of(row));
        verifyNoInteractions(row);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.filters(RESOURCE,FILTER));
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,Map.of(KEY,List.of("1")),false));
        verify(dao,never()).clear(any(),any(),any());
    }

    @Test void creationAndUpdateDoNotGrantEachOther() {
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        var patch = Map.of(KEY,List.of("1","1"));
        when(access.canEdit(RESOURCE,KEY+"_new")).thenReturn(true);
        assertTrue(service.save(RESOURCE,3L,patch,true));
        verify(dao,times(1)).store(anyLong(),eq(RESOURCE),eq(3L),eq(KEY),eq(0),eq("1"),any());
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,patch,false));
        when(access.canEdit(RESOURCE,KEY+"_new")).thenReturn(false);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,patch,true));
        assertTrue(service.save(RESOURCE,3L,patch,false));
    }

    @Test void omissionPreservesAndEmptyExplicitlyClears() {
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        when(dao.cells(eq(RESOURCE),any(),any())).thenReturn(List.of(new PageDesignDao.Cell(3L,KEY,"1")));
        assertFalse(service.save(RESOURCE,3L,null,false));
        assertFalse(service.save(RESOURCE,3L,Map.of(KEY,List.of("1")),false));
        verify(dao,never()).clear(any(),any(),any());
        assertTrue(service.save(RESOURCE,3L,Map.of(KEY,List.of()),false));
        verify(dao).clear(RESOURCE,3L,KEY);
    }

    @Test void readOnlyAllowsFiltersButNotForeignValuesOrUpdates() {
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        assertEquals(List.of(new Filter(KEY,List.of("1"),false)),service.filters(RESOURCE,FILTER));
        assertThrows(BusinessException.class,() -> service.filters(RESOURCE,FILTER.replace("[","[\"234\",")));
        assertThrows(BusinessException.class,() -> service.save(RESOURCE,3L,Map.of(KEY,List.of()),false));
        assertThrows(BusinessException.class,() -> service.design(RESOURCE));
        assertThrows(BusinessException.class,() -> service.manual(RESOURCE,3L,1));
    }

    @Test void relatedFieldsAreExplicitAndActiveAndNeverRecognizeTextOrDictionary() {
        var grants=new UserPermission();
        grants.setPermissionList(List.of("product:item:query"));
        grants.setFieldPermissions(List.of("technologistId","ext_11","ext_12","ext_13","ext_14",KEY).stream()
                .map(k->new UserPermission.FieldGrant(RESOURCE+"Related",k,true,false)).toList());
        RequestUtil.setPermissionSource(()->grants);
        try {
            var page = new PageDesignDao.Page(RESOURCE,1,"""
            {"fields":[{"code":"ext_11","kind":"USER","anchor":"name","active":true},
              {"code":"ext_12","kind":"USERS","anchor":"rows.colors","active":true},
              {"code":"ext_13","kind":"USERS","anchor":"name","active":false},
              {"code":"ext_14","kind":"TEXT","anchor":"name","active":true},
              {"code":"ext_123","kind":"SINGLE","anchor":"name","active":true}],"actions":[]}
            """);
            when(dao.pages()).thenReturn(List.of(page));
            var type=PageModule.productItem.scope();
            var links=service.readLinks(type);
            assertEquals(List.of("technologistId"),links.fields());
            assertEquals(List.of("ext_11","ext_12"),links.dynamic());
            assertNull(service.readLinks(PageModule.productionOrder.scope()));
            grants.setPermissionList(List.of());
            assertNull(service.readLinks(type));
        } finally { RequestUtil.setPermissionSource(null); }
    }

    @Test void staffFiltersCheckFieldAndDirectoryAndKeepInvisiblePeopleOutOfResponses() {
        var user=mock(RequestUser.class);
        when(user.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(user);
        try {
            grant("product:item:query","system:user:query");
            var resolver=mock(com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver.class);
            org.springframework.test.util.ReflectionTestUtils.setField(service,"staffResolver",resolver);
            when(dao.staff(any())).thenReturn(List.of(new PageDesignDao.Choice("17","测试","测试")));
            var page = new PageDesignDao.Page(RESOURCE,1,"""
            {"fields":[{"code":"ext_123","name":"跟单","kind":"USERS","anchor":"name","active":true,"searchable":true}],"actions":[]}
            """);
            when(dao.pages()).thenReturn(List.of(page));
            when(dao.current(RESOURCE)).thenReturn(page);
            when(access.canView(RESOURCE,KEY)).thenReturn(true);
            String mine=FILTER.replace("1\"","@me\"");
            assertThrows(BusinessException.class,()->service.filters(RESOURCE,mine));
            when(access.canView("systemUser","realName")).thenReturn(true);
            // 当前操作者仅本人可见的员工姓名范围，供多人筛选条件绑定 peopleScope
            var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF,17L,List.of());
            when(resolver.employeeNameScope()).thenReturn(scope);
            // @me 多人筛选解析后的条件，应把 @me 解析为本人主键并携带同一员工姓名范围
            var personal = service.filters(RESOURCE,mine).getFirst();
            assertEquals(List.of("17"),personal.values());
            assertEquals(scope,personal.peopleScope());
            assertThrows(BusinessException.class,()->service.filters(RESOURCE,FILTER));
            var fixed=mine.replace(KEY,"person_technologistId");
            assertThrows(BusinessException.class,()->service.filters(RESOURCE,fixed));
            when(access.canView(RESOURCE,"technologistId")).thenReturn(true);
            // 固定人员单选筛选解析后的条件，不属于 USERS，peopleScope 必须保持为空
            var regular = service.filters(RESOURCE,fixed).getFirst();
            assertEquals(List.of("17"),regular.values());
            assertNull(regular.peopleScope());
            var row=mock(Row.class);
            when(row.getId()).thenReturn(8L);
            when(dao.cells(any(),any(),any())).thenReturn(List.of(new PageDesignDao.Cell(8L,KEY,"17"),new PageDesignDao.Cell(8L,KEY,"2")));
            service.fill(RESOURCE,List.of(row));
            verify(row).setExtensions(Map.of());
            // 外发不能把页面隐藏的越权人员当成空白提交。只核查已映射的列和选中的明细分组。
            var staffColumn=new Field("ext_234","跟单人",Kind.USER,null,"rows.lines",true,false,true,false,true);
            var headerColumn=new Field(KEY,"负责人",Kind.USERS,null,"record",true,false,true,false,true);
            var schema=new Schema(1,List.of(new Visible(headerColumn,true,true,List.of()),
                    new Visible(staffColumn,true,true,List.of())),List.of(),null);
            var selection=new WebhookPayload.Selection("lines",List.of("89"));
            var paths=java.util.Set.of("extensions."+KEY,"lines.rowExtensions.ext_234");
            when(dao.mappedPeople(RESOURCE,List.of(8L),List.of(KEY,"ext_234"),List.of("ext_234"),List.of("89")))
                    .thenReturn(List.of("17","2"),List.of("17"));
            assertThrows(BusinessException.class,()->service.requireMappedPeople(RESOURCE,schema,paths,List.of(8L),selection));
            assertDoesNotThrow(()->service.requireMappedPeople(RESOURCE,schema,paths,List.of(8L),selection));
            when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
            assertThrows(BusinessException.class,()->service.save(RESOURCE,8L,Map.of(KEY,List.of("17")),false));
        } finally { RequestUtil.setPermissionSource(null); RequestUtil.setRequestUser(null); }
    }

    /**
     * 验证普通明细删行与人员字段直接清空遵循相同的授权。
     * 执行流程：模拟多选中一人不可见 -> 拒绝整组和增量删除 -> 恢复完整范围后允许删除。
     */
    @Test
    void removingRowsRequiresAccessToAllStoredPeople() {
        // 现有款色行包含两名跟单人。当前账号已有整组修改和动态列修改权。
        when(dao.current(RESOURCE)).thenReturn(new PageDesignDao.Page(RESOURCE, 1, """
                {"fields":[{"code":"ext_123","name":"跟单","kind":"USERS","anchor":"rows.colors","active":true}],"actions":[]}
                """));
        when(dao.detailCells(RESOURCE, 3L, List.of(KEY))).thenReturn(List.of(
                new PageDesignDao.DetailCell(22L, KEY, 0, "17"), new PageDesignDao.DetailCell(22L, KEY, 1, "18")));
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.canEdit(eq(RESOURCE), anyString())).thenReturn(true);
        // 使用生产路径解析人员范围，测试只替换可见人员列表。
        ReflectionTestUtils.setField(service, "staffResolver", mock(DataScopeResolver.class));
        when(dao.staff(any())).thenReturn(List.of(new PageDesignDao.Choice("17", "甲", "甲")));
        try {
            // 可查询人员目录，但未获第二名跟单人的查看范围。
            grant("product:item:query", "system:user:query");
            assertThrows(BusinessException.class, () -> service.saveRows(RESOURCE, 3L, "colors",
                    List.of(), List.of(), List.of(), false));
            assertThrows(BusinessException.class, () -> service.saveRowChanges(RESOURCE, 3L, "colors",
                    List.of(), List.of(), List.of(), Set.of(22L)));
            // 拒绝必须先于实际写入。
            verify(dao, never()).clearDetails(any(), any(), any());
            // 恢复两个人的范围后，允许删除同一行。
            when(dao.staff(any())).thenReturn(List.of(new PageDesignDao.Choice("17", "甲", "甲"),
                    new PageDesignDao.Choice("18", "乙", "乙")));
            assertTrue(service.saveRowChanges(RESOURCE, 3L, "colors", List.of(), List.of(), List.of(), Set.of(22L)));
            verify(dao).clearDetails(RESOURCE, 3L, List.of(KEY));
        } finally {
            // 释放本测试设置的线程授权，避免影响其他业务。
            RequestUtil.setPermissionSource(null);
        }
    }

    /** 送检按实际来源校验配码，抵扣按库存或在途分别锁定来源。 */
    @Test void inspectionAndReservationRequiredFieldsFollowTheirSource() {
        // 送检必填不要求同时选择两类来源。
        assertEquals(java.util.Set.of("number","date","batchQty","inspectionQty","badQty","lines"),
                protectedFields("finishedInspection"));
        assertEquals(java.util.Set.of("inspectionStage","minorQty","majorQty","remark"),configurable("finishedInspection"));
        // 抵扣仅允许对备注配置公司规则。
        for (String resource:List.of("supplyHold","supplyTransit")) {
            String source=resource.equals("supplyHold") ? "sourceId" : "purchaseId";
            assertEquals(java.util.Set.of("remark"),configurable(resource));
            assertEquals(java.util.Set.of("number","bizDate",source,"demand","quantity"),protectedFields(resource));
        }
    }

    /** 查询结构之外的通用读写必须先拒绝，避免仅凭表名访问须复核原单的记录。 */
    @Test void independentExtensionsRejectGenericDataAccess() {
        // 模拟管理员，证明通用端点不能因为管理权限而跳过业务范围。
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            var records=mock(PageRecords.class,org.mockito.Mockito.CALLS_REAL_METHODS);
            // 独立理化单与报表备注均必须隔离，新增同类模块自动覆盖。
            assertTrue(PageModule.stockFinishedNote.extensionOnly());
            assertTrue(PageModule.qualityPhysical.extensionOnly());
            for (var module:PageModule.values()) {
                if (!module.extensionOnly()) continue;
                assertFalse(allowed(module.name(),"webhook"));
                assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,()->records.printSchema(module,List.of(1L)));
                assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,()->records.historyFields(module,1L));
                assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,()->records.list(module,null,null,1,10,List.of(1L)));
                assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,()->records.excel(module,true));
                assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,()->records.exportRows(module,null,null));
                assertThrows(com.diluxue.diplus.base.common.exception.BusinessException.class,()->records.update(module,List.of()));
            }
        } finally {
            RequestUtil.remove();
        }
    }

    @Test void scheduleDefaultsRespectDateLockAndStatusPermissions() {
        String resource="supplySchedule";
        assertEquals(java.util.Set.of("mpsLineId","remark"),configurable(resource));
        assertEquals(java.util.Set.of("number","bizDate","productionId","factoryId","lineId","capacity","quantity"),protectedFields(resource));
        var page=new PageDesignDao.Page(resource,1,"{\"fields\":[],\"actions\":[]}");
        when(dao.current(resource)).thenReturn(page);
        when(dao.pages()).thenReturn(List.of(page));
        var user=mock(RequestUser.class);
        when(user.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(user);
        try {
            grant("supply:schedule:query","design:supplySchedule:edit","design:supplySchedule:publish","design:supplySchedule:layout");
            var before=service.design(resource).page();
            java.util.function.Function<Map<String,String>,Publication> submission=base->
                    new Publication(1,before.fields(),List.of(),before.appearance().withPreset(new FilterPreset(List.of(),Map.of(),base)));
            var base=Map.of("scheduleLocked","false","startDate","2027-01-01","endDate","2027-01-31","status","DRAFT");
            assertThrows(BusinessException.class,()->service.publish(resource,submission.apply(base)));
            for(String key:List.of("scheduleLocked","bizDate","status")) when(access.canView(resource,key)).thenReturn(true);
            for(var invalid:List.of(Map.of("scheduleLocked","Y"),Map.of("status","POSTED"),Map.of("startDate","2027-01-01"),
                    Map.of("startDate","2027-01-31","endDate","2027-01-01")))
                assertThrows(BusinessException.class,()->service.publish(resource,submission.apply(invalid)));
            var captured=org.mockito.ArgumentCaptor.forClass(String.class);
            when(dao.publish(eq(resource),eq(1),captured.capture(),eq(17L))).thenReturn(1);
            service.publish(resource,submission.apply(base));
            when(dao.pages()).thenReturn(List.of(new PageDesignDao.Page(resource,2,captured.getValue())));
            assertEquals(base,service.schema(resource).appearance().preset().base());
            when(access.canView(resource,"scheduleLocked")).thenReturn(false);
            when(access.canView(resource,"bizDate")).thenReturn(false);
            assertEquals(Map.of("status","DRAFT"),service.schema(resource).appearance().preset().base());
        } finally { RequestUtil.setPermissionSource(null); RequestUtil.setRequestUser(null); }
    }

    @Test void companyDefaultsRequireLayoutPermissionAndAreFilteredForEachReader() {
        var user=mock(RequestUser.class);
        when(user.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(user);
        try {
            String query="product:item:query",edit="design:productItem:edit",publish="design:productItem:publish";
            grant(query,edit,publish);
            when(dao.dictionaries()).thenReturn(List.of(new PageDesignDao.Choice("202","IP","ip")));
            when(access.canView(RESOURCE,KEY)).thenReturn(true);
            var before=service.design(RESOURCE).page();
            var preset=new FilterPreset(List.of(KEY),Map.of(KEY,List.of("1")),Map.of());
            var publication=new Publication(1,before.fields(),List.of(),before.appearance().withPreset(preset));
            assertThrows(BusinessException.class,()->service.publish(RESOURCE,publication));
            grant(query,edit,publish,"design:productItem:layout");
            var captured=org.mockito.ArgumentCaptor.forClass(String.class);
            when(dao.publish(eq(RESOURCE),eq(1),captured.capture(),eq(17L))).thenReturn(1);
            service.publish(RESOURCE,publication);
            when(dao.pages()).thenReturn(List.of(new PageDesignDao.Page(RESOURCE,2,captured.getValue())));
            assertEquals(preset,service.schema(RESOURCE).appearance().preset());
            when(access.canView(RESOURCE,KEY)).thenReturn(false);
            var hidden=service.schema(RESOURCE).appearance().preset();
            assertTrue(hidden.pins().isEmpty());
            assertTrue(hidden.values().isEmpty());
            assertNull(service.design(RESOURCE).page().appearance().preset());
        } finally { RequestUtil.setPermissionSource(null); RequestUtil.setRequestUser(null); }
    }

    /**
     * 步骤一 -> 准备同时使用本人默认值的主表、明细、内置人员及普通文本列 ->
     * 步骤二 -> 绑定可维护布局的执行身份和字段权，返回可由用例切换范围的员工目录解析器。
     * @return 由各阶段分别设置员工姓名范围的解析器
     */
    private DataScopeResolver prepareSelfDefaults() {
        // 普通文本中的 @me 是原文，不能按人员过滤或替换。
        var page = new PageDesignDao.Page(RESOURCE, 1, """
                {"fields":[
                  {"code":"ext_123","name":"跟单","kind":"USERS","anchor":"name","active":true,"searchable":true},
                  {"code":"ext_234","name":"确认人","kind":"USER","anchor":"rows.colors","active":true,"searchable":true},
                  {"code":"ext_345","name":"关键词","kind":"TEXT","anchor":"code","active":true,"searchable":true}],
                 "actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],
                 "preset":{"pins":["ext_123","ext_234","person_technologistId","ext_345"],
                  "values":{"ext_123":["@me"],"ext_234":["@me"],"person_technologistId":["@me"],"ext_345":["@me"]}}}}
                """);
        // 设计、运行时和保存预检必须使用同一份原件。
        when(dao.pages()).thenReturn(List.of(page));
        when(dao.current(RESOURCE)).thenReturn(page);
        // 两名同名员工按主键 17 与 18 区分，本次执行人为 17。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(user);
        // 除用户姓名目录与测试涉及的业务列外不授予额外权限。
        grant("product:item:query", "system:user:query", "design:productItem:edit",
                "design:productItem:layout", "design:productItem:publish");
        for (var code : List.of(KEY, "ext_234", "ext_345", "technologistId", "colors")) {
            when(access.canView(RESOURCE, code)).thenReturn(true);
        }
        when(access.canEdit(RESOURCE, KEY + "_new")).thenReturn(true);
        when(access.canView("systemUser", "realName")).thenReturn(true);
        // 逐请求独立模拟真实数据范围，仍由服务执行筛选、授权及序列化。
        var resolver = mock(DataScopeResolver.class);
        ReflectionTestUtils.setField(service, "staffResolver", resolver);
        return resolver;
    }

    /**
     * 步骤一 -> 按全部、其他部门、本人无有效姓名、恢复本人和部门四个请求读取同一公司方案 ->
     * 步骤二 -> 有权时校验本人替换、合法混选和去重，失权时仅裁剪对应条件并拒绝越权查询 ->
     * 步骤三 -> 核对员工权撤回、恢复及无登录身份，确保运行时从未改写原方案。
     * @throws AssertionError 本人权限、可见候选、固定栏、原值或查询结果与预期不符时失败
     */
    @Test
    void selfDefaultsFollowTheVisibleDirectoryAndRecoverWithoutRewritingTheCompanyTemplate() {
        // 隔离请求级缓存，每个独立身份阶段仅允许查询一次员工目录。
        var previous = RequestContextHolder.getRequestAttributes();
        try {
            // 从数据库布局独立解码原件，防止拿已裁剪后的对象与自身比较。
            var resolver = prepareSelfDefaults();
            var original = decode(dao.current(RESOURCE)).appearance().preset();
            // 同名不同主键不能相互代替，空白姓名也不能形成可选的本人。
            var me = new PageDesignDao.Choice("17", "同名", "同名");
            var other = new PageDesignDao.Choice("18", "同名", "同名");
            var blank = new PageDesignDao.Choice("17", "　\t", "未提供姓名");
            // 固定人员、动态人员和明细人员分别核验，不把其他类型中的同名文本当占位符。
            var personKeys = List.of(KEY, "ext_234", "person_technologistId");
            for (var kind : List.of(ResolvedDataScope.Kind.ALL, ResolvedDataScope.Kind.DEPARTMENTS,
                    ResolvedDataScope.Kind.SELF, ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS)) {
                // 仅指定其他部门时账号不在目录中，仅本人阶段模拟历史姓名为空白。
                var scope = new ResolvedDataScope(kind, 17L, kind == ResolvedDataScope.Kind.DEPARTMENTS
                        || kind == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS ? List.of(9L) : List.of());
                var available = kind == ResolvedDataScope.Kind.ALL || kind == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS;
                var directory = available ? List.of(other, me) : kind == ResolvedDataScope.Kind.SELF ? List.of(blank) : List.of(other);
                // 新请求应按最新范围回读，不继承上一个阶段的姓名或默认值。
                RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
                when(resolver.employeeNameScope()).thenReturn(scope);
                when(dao.staff(scope)).thenReturn(directory);
                // 固定栏只依赖字段可查，其他部门的合法员工和普通文本条件必须保留。
                var schema = service.schema(RESOURCE);
                var current = schema.appearance().preset();
                assertEquals(original.pins(), current.pins());
                assertEquals(available ? original.values() : Map.of("ext_345", List.of("@me")), current.values());
                assertEquals(kind == ResolvedDataScope.Kind.SELF ? List.of() : directory, schema.staffFilters().getFirst().options());
                assertEquals(List.of("@me"), service.filters(RESOURCE, "{\"ext_345\":[\"@me\"]}").getFirst().values());
                // 直接查询不能依赖前端裁剪，即使与有权员工混选也不能丢弃失权项继续执行。
                for (var code : personKeys) {
                    var mine = "{\"" + code + "\":[\"@me\"]}";
                    var mixed = "{\"" + code + "\":[\"@me\",\"18\",\"17\"]}";
                    if (available) {
                        // 本人与显式主键去重，保持原顺序。
                        assertEquals(List.of("17"), service.filters(RESOURCE, mine).getFirst().values());
                        assertEquals(List.of("17", "18"), service.filters(RESOURCE, mixed).getFirst().values());
                    } else {
                        // 没有可选本人的账号仍可使用目录内其他人的真实主键。
                        assertThrows(BusinessException.class, () -> service.filters(RESOURCE, mine));
                        assertThrows(BusinessException.class, () -> service.filters(RESOURCE, mixed));
                        if (kind == ResolvedDataScope.Kind.DEPARTMENTS) {
                            assertEquals(List.of("18"), service.filters(RESOURCE, mine.replace("@me", "18")).getFirst().values());
                        }
                    }
                }
                // 针对真实主键的写入不可使用查询占位符。
                assertThrows(BusinessException.class, () -> service.validatePatch(RESOURCE, null, Map.of(KEY, List.of("@me")), true));
                verify(dao, times(1)).staff(scope);
            }
            // 同一请求内已有完整目录时，撤掉姓名权也要立即移除对应固定栏，复权后从原模板恢复。
            when(access.canView("systemUser", "realName")).thenReturn(false);
            assertEquals(List.of("ext_345"), service.schema(RESOURCE).appearance().preset().pins());
            when(access.canView("systemUser", "realName")).thenReturn(true);
            assertEquals(original, service.schema(RESOURCE).appearance().preset());
            // 丢失执行身份时拒绝直接查询，不能抛出空指针异常或返回原始主键。
            RequestUtil.setRequestUser(null);
            assertThrows(BusinessException.class, () -> service.filters(RESOURCE, "{\"ext_123\":[\"@me\"]}"));
            verify(dao, never()).publish(any(), anyInt(), any(), any());
        } finally {
            // 归还请求上下文，清除测试登录态。
            RequestContextHolder.setRequestAttributes(previous);
            RequestUtil.remove();
        }
    }

    /**
     * 步骤一 -> 以受限发布人拒绝伪造本人、他人和多项公司默认请求 ->
     * 步骤二 -> 修改普通文本并验证未下发的人员默认和固定栏仍完整 ->
     * 步骤三 -> 恢复本人可见性后允许明确清除并重新设置，最后清理请求。
     * @throws AssertionError 未授权输入被接受、隐藏旧值丢失或有权修改被阻断时失败
     */
    @Test
    void limitedPublisherCanChangeOtherDefaultsWithoutErasingHiddenSelfFilters() {
        // 模拟先缩小后恢复的多个请求，隔离授权目录和版本缓存。
        var previous = RequestContextHolder.getRequestAttributes();
        try {
            var resolver = prepareSelfDefaults();
            // 受限发布人只看到另一部门的同名员工，并失去明细组查看权。
            var departments = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 17L, List.of(9L));
            when(resolver.employeeNameScope()).thenReturn(departments);
            when(dao.staff(departments)).thenReturn(List.of(new PageDesignDao.Choice("18", "同名", "同名")));
            when(access.canView(RESOURCE, "colors")).thenReturn(false);
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
            // 设计入口从不下发公司默认，筛选设置页依据运行时可见方案进行整份提交。
            var before = service.design(RESOURCE).page();
            var current = service.schema(RESOURCE).appearance().preset();
            assertNull(before.appearance().preset());
            assertEquals(List.of(KEY, "person_technologistId", "ext_345"), current.pins());
            assertEquals(Map.of("ext_345", List.of("@me")), current.values());
            // 禁止在缺少本人条件时写入不合法的占位符、明文身份或混合名单。
            for (var invalid : List.of(List.of("@me"), List.of("18"), List.of("@me", "18"), List.of("@ME"))) {
                var preset = new FilterPreset(current.pins(), Map.of(KEY, invalid), Map.of());
                assertThrows(BusinessException.class, () -> service.publish(RESOURCE, new Publication(1,
                        before.fields(), List.of(), before.appearance().withPreset(preset))));
            }
            // 前述拒绝不能改变数据库，合法修改保留隐藏人员条件和原始固定位置。
            verify(dao, never()).publish(any(), anyInt(), any(), any());
            var saved = ArgumentCaptor.forClass(String.class);
            when(dao.publish(eq(RESOURCE), anyInt(), saved.capture(), eq(17L))).thenReturn(1);
            var changed = new FilterPreset(current.pins(), Map.of("ext_345", List.of("新条件")), Map.of());
            service.publish(RESOURCE, new Publication(1, before.fields(), List.of(), before.appearance().withPreset(changed)));
            // 使用实际序列化的发布内容作为后续请求基线，检查复权后可恢复完整条件。
            var updated = new PageDesignDao.Page(RESOURCE, 2, saved.getValue());
            when(dao.pages()).thenReturn(List.of(updated));
            var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of());
            when(resolver.employeeNameScope()).thenReturn(self);
            when(dao.staff(self)).thenReturn(List.of(new PageDesignDao.Choice("17", "同名", "同名")));
            when(access.canView(RESOURCE, "colors")).thenReturn(true);
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
            var restored = service.schema(RESOURCE).appearance().preset();
            assertEquals(List.of(KEY, "ext_234", "person_technologistId", "ext_345"), restored.pins());
            assertEquals(Map.of(KEY, List.of("@me"), "ext_234", List.of("@me"),
                    "person_technologistId", List.of("@me"), "ext_345", List.of("新条件")), restored.values());
            // 复权后明确移除本人条件须能生效，随后可以合法重新发布相同模板。
            service.publish(RESOURCE, new Publication(2, before.fields(), List.of(), before.appearance().withPreset(changed)));
            var cleared = new PageDesignDao.Page(RESOURCE, 3, saved.getValue());
            assertEquals(changed, decode(cleared).appearance().preset());
            when(dao.pages()).thenReturn(List.of(cleared));
            service.publish(RESOURCE, new Publication(3, before.fields(), List.of(), before.appearance().withPreset(restored)));
            assertEquals(restored, decode(new PageDesignDao.Page(RESOURCE, 4, saved.getValue())).appearance().preset());
        } finally {
            // 不将动态目录或执行身份留给下一用例。
            RequestContextHolder.setRequestAttributes(previous);
            RequestUtil.remove();
        }
    }

    /** 列表、锁定读和版本更新使用相同的来源、审核及身份限制。 */
    @Test void archiveWorkspaceUsesNativeSourceGuardsOnlyForOpenRequests() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/system/design/PageRecordDao.xml";
        try (var in = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
        }
        try {
            for (var module : List.of(PageModule.partnerSupplier, PageModule.partnerSupplierCategory,
                    PageModule.partnerFactoryCategory, PageModule.customer, PageModule.partnerFactory,
                    PageModule.partnerSupplierAddress, PageModule.materialItem, PageModule.materialAccessory)) {
                // 本地、绑定应用和缺失应用身份的开放请求，均不能改变原业务的审核状态约束。
                RequestUtil.remove();
                assertArchiveSql(configuration, module, false);
                RequestUtil.setOpenAccount(71L);
                assertArchiveSql(configuration, module, true);
                RequestUtil.remove();
                RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
                assertArchiveSql(configuration, module, true);
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 按真实映射生成 SQL；独立地址不继承供应商来源锁，面辅料还须复核待审、合并和操作范围。 */
    private void assertArchiveSql(MybatisConfiguration configuration, PageModule module, boolean open) {
        var scope = module.scope() == null ? null : new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of());
        var rows = configuration.getMappedStatement(PageRecordDao.class.getName() + ".rows");
        var touch = configuration.getMappedStatement(PageRecordDao.class.getName() + ".touch");
        boolean guarded = open && Set.of(PageModule.partnerSupplier, PageModule.partnerSupplierCategory,
                PageModule.partnerFactoryCategory, PageModule.customer).contains(module);
        for (boolean lock : List.of(false, true)) {
            var query = new PageRecords.Query(module.name(), module.source, module.table, module.kind,
                    false, false, true, true, true, scope, List.of(), null, null, List.of(),
                    0, 20, lock ? 9L : null, lock, false, null);
            String select = rows.getBoundSql(query).getSql().replaceAll("\\s+", " ");
            assertEquals(lock, select.contains("FOR UPDATE"), select);
            // 来源约束只影响可写标志，不从查询结果中移除外部档案。
            assertFalse(select.substring(select.indexOf(" editable")).contains("t.source_tenant_id"), select);
            var statements = lock ? List.of(select, touch.getBoundSql(Map.of("q", query, "version", 3, "user", 17L))
                    .getSql().replaceAll("\\s+", " ")) : List.of(select);
            for (String sql : statements) {
                assertEquals(guarded, sql.contains("TRIM(COALESCE(t.source_tenant_id,''))=''"), sql);
                assertEquals(guarded, sql.contains("TRIM(COALESCE(t.source_id,''))=''"), sql);
                assertEquals(open && module == PageModule.partnerSupplier, sql.contains("t.external_mode IS NULL"), sql);
                switch (module) {
                    case partnerSupplier -> assertTrue(sql.contains("ps.check_state=0") && sql.contains("t.archive_type=1"), sql);
                    case partnerFactory -> assertTrue(sql.contains("t.archive_type=2"), sql);
                    case partnerSupplierCategory -> assertTrue(sql.contains("t.category_type=1"), sql);
                    case partnerFactoryCategory -> assertTrue(sql.contains("t.category_type=2"), sql);
                    case customer -> assertTrue(sql.contains("t.check_state=0"), sql);
                    case materialItem, materialAccessory -> {
                        assertTrue(sql.contains("t.merged_into_id IS NULL") && sql.contains("t.change_state IS NULL")
                                && sql.contains("t.change_state!='PENDING'"), sql);
                        assertTrue(sql.contains("t.accessory_flag=" + (module == PageModule.materialItem ? 0 : 1)), sql);
                        assertTrue(sql.replace(" ", "").contains("t.create_by=?"), sql);
                    }
                    case partnerSupplierAddress -> assertTrue(sql.contains("t.supplier_id") && sql.contains("partner_archive"), sql);
                    default -> fail("未核对工作簿当前身份 " + module);
                }
                if (Set.of(PageModule.partnerSupplier, PageModule.partnerFactory, PageModule.partnerSupplierAddress).contains(module)) {
                    // 读、锁定、版本推进的身份约束一致。独立地址不套用供应商主档的外部写入限制。
                    String other = module == PageModule.partnerFactory ? "partner_supplier" : "partner_factory";
                    var normalized = sql.replace(" ", "").toLowerCase(java.util.Locale.ROOT);
                    assertTrue(normalized.contains("notexists(select1from" + other), sql);
                    assertTrue(normalized.split("deleted=0", -1).length >= 4, sql);
                }
            }
        }
    }

    /**
     * 分页、总数及通用业务列表必须排除同格含失权人员的命中，保留同一行的其他字段独立判断。
     *
     * 执行流程：步骤一 -> 构造带 SELF 主条件与 SELF_OR_DEPARTMENTS 同行多人条件的 Filter 并核对 Java 相关子查询占位符与参数顺序
     * -> 步骤二 -> 解析真实 PageRecordDao.xml 并分别渲染 count 与 rows 的 BoundSql -> 步骤三 -> 核对 count/list 都包含按 ev 和 rv 关联的
     * 人员整格反连接、员工有效性与逻辑删除条件，且人员范围参数均走参数映射。
     *
     * @throws Exception XML 流读取或 MyBatis 解析异常时向上抛出
     */
    @Test void usersSearchRequiresEveryPersonInTheMatchingCell() throws Exception {
        // 主条件的仅本人员工姓名范围
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF,17L,List.of());
        // 同行追加多人条件的本人与指定部门员工姓名范围
        var team = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS,17L,List.of(31L,37L));
        // 同一明细行上的第二个 USERS 筛选条件，独立携带自己的 team 范围
        var other = new Filter("ext_345", List.of("17","19"), false, List.of(), null, team);
        // 外层 USERS 筛选条件，携带 self 范围并关联 other 同行条件
        var first = new Filter(KEY, List.of("17"), false, List.of(other), null, self);
        // Java 子查询绑定参数列表，初始 3 个元素对应资源、字段编码与首个筛选值
        var args = new ArrayList<Object>(List.of("productionOrder",KEY,"17"));
        // 生成 Java 端 relatedConditions SQL 片段，验证 pv 与 rv 别名分别关联自身人员格
        var fragment = first.correlatedConditions(args);
        assertTrue(fragment.contains("peer.row_id=pv.row_id") && fragment.contains("peer.row_id=rv.row_id"),fragment);
        assertTrue(fragment.contains("peer.field_code=pv.field_code") && fragment.contains("peer.field_code=rv.field_code"),fragment);
        assertTrue(fragment.contains("staff.id={3}") && fragment.contains("rv.stored_value IN ({5},{6})")
                && fragment.contains("staff.id={7} OR staff.department_id IN ({8},{9})"),fragment);
        assertEquals(List.of("productionOrder",KEY,"17",17L,"ext_345","17","19",17L,31L,37L),args);
        assertEquals("",new Filter(KEY,List.of("17"),false).correlatedConditions(new ArrayList<>()));
        // 独立 MyBatis-Plus 配置，仅加载真实 XML 映射解析 BoundSql，不创建数据库连接
        var cfg = new MybatisConfiguration();
        // 工作台动态记录 Mapper XML 类路径
        String path = "mapper/system/design/PageRecordDao.xml";
        // 读取并解析生产 PageRecordDao.xml，确保 XML 语法、sql 片段引用与占位符定义合法
        try (var in=Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in,cfg,path,cfg.getSqlFragments()).parse();
        }
        // 携带单条多人筛选条件的工作台查询参数对象，供 count 与 rows 共用渲染
        var query = new PageRecords.Query("productionOrder","productionOrder","trade_order","PRODUCTION_ORDER",
                false,false,true,false,true,self,List.of(),null,null,List.of(first),0,20,null,false,false,null);
        // 分别核对总数与分页明细语句，确保两条语句过滤口径一致
        for (var id : List.of("count","rows")) {
            // 当前语句渲染出的 BoundSql，包含 SQL 文本与参数映射列表
            var bound = cfg.getMappedStatement(PageRecordDao.class.getName()+"."+id).getBoundSql(query);
            // 折叠连续空白后的 SQL 文本，便于稳定断言固定片段
            var sql = bound.getSql().replaceAll("\\s+"," ");
            assertTrue(sql.contains("peer.row_id=ev.row_id") && sql.contains("peer.row_id=rv.row_id"),sql);
            assertTrue(sql.contains("staff.disabled_flag=0") && sql.contains("staff.user_uid NOT LIKE 'open:%'")
                    && sql.contains("TRIM(staff.real_name)!=''") && sql.contains("staff.id IS NULL"),sql);
            assertTrue(sql.contains("staff.id=? OR staff.department_id IN") && !sql.contains("ext_345"),sql);
            assertEquals(2L,bound.getParameterMappings().stream()
                    .filter(p -> p.getProperty().endsWith(".peopleScope.userId")).count());
        }
    }

    /**
     * 步骤一 -> 解析工作簿共用的生产映射 -> 步骤二 -> 分别生成锁定查询和带版本的更新语句
     * -> 步骤三 -> 核对两者都限制款号状态、外层款身份和本人范围，无范围时禁止推进版本。
     * @throws Exception 生产映射读取失败时中止测试
     */
    @Test
    void itemWorkspaceChecksApprovalAndSubmissionOnLockAndVersionUpdate() throws Exception {
        // 直接展开实际使用的 SQL 片段，防止只改页面上的可编辑标记。
        var configuration = new MybatisConfiguration();
        // 使用和工作区相同的生产映射资源。
        String path = "mapper/system/design/PageRecordDao.xml";
        // 载入主档锁定查询及更新共同使用的语句。
        try (var in = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
        }
        // 使用仅本人的范围核实锁定和更新都保留创建人限制。
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 19L, List.of());
        // 款号主档通过服务端固定资源定位，不使用关联或投影表。
        var item = PageModule.productItem;
        // 同一主键分别验证有范围和无范围两条路径。
        for (boolean scoped : List.of(true, false)) {
            // 锁定的是有编辑操作权的独立款号，范围缺失时仍不能写入。
            var query = new PageRecords.Query(item.name(), item.source, item.table, item.kind, false, false, true,
                    true, true, scoped ? self : null, List.of(), null, null, List.of(), 0, 1, 23L, true, false, null);
            // 更新使用原行版本和本次执行人，范围和状态来自锁定查询。
            var touch = configuration.getMappedStatement(PageRecordDao.class.getName() + ".touch")
                    .getBoundSql(Map.of("q", query, "version", 2, "user", 19L)).getSql().replaceAll("\\s+", "");
            // 无范围的更新必须为空集。有效范围的锁定和更新都校验款号业务约束。
            if (!scoped) {
                assertTrue(touch.contains("AND1=0"), touch);
                continue;
            }
            // 核对页面列表及保存都不能通过通用入口改动已审核、送审或内建款。
            var rows = configuration.getMappedStatement(PageRecordDao.class.getName() + ".rows")
                    .getBoundSql(query).getSql().replaceAll("\\s+", "");
            // 防止遗漏版本条件或只在读取时核对其中一项限制。
            assertTrue(touch.contains("ANDversion=?"), touch);
            for (String sql : List.of(rows, touch)) {
                // 未审核、未许可且未送审的独立款号才允许普通编辑。
                assertTrue(sql.contains("t.approved_flag=0") && sql.contains("t.order_allowed_flag=0")
                        && sql.contains("t.quote_customer_idISNULL")
                        && sql.contains("t.owner_set_idISNULL") && sql.contains("t.create_by=?"), sql);
            }
        }
    }

    @Test void workspaceSqlSeparatesLinkedReadFromEditAndBindsStaffPredicates() throws Exception {
        var configuration=new com.baomidou.mybatisplus.core.MybatisConfiguration();
        String path="mapper/system/design/PageRecordDao.xml";
        try(var in=org.apache.ibatis.io.Resources.getResourceAsStream(path)){
            new com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder(in,configuration,path,configuration.getSqlFragments()).parse();
        }
        var links=new com.diluxue.diplus.base.common.domain.ResolvedDataScope.ReadLinks(
                "productionOrder",List.of("ownerId","salesmanId"),List.of("ext_123"));
        var scope=new com.diluxue.diplus.base.common.domain.ResolvedDataScope(
                com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind.SELF,17L,List.of(),null,List.of(),links);
        var query=new PageRecords.Query("productionOrder","productionOrder","trade_order","PRODUCTION_ORDER",
                false,false,true,false,true,scope,List.of(),null,null,
                List.of(new Filter("person_merchandiserId",List.of("17","25"),false)),0,20,null,false,false,null);
        var sql=configuration.getMappedStatement(PageRecordDao.class.getName()+".rows")
                .getBoundSql(query).getSql().replaceAll("\\s+"," ");
        assertTrue(sql.contains("t.owner_id") && sql.contains("t.salesman_id") && sql.contains("t.merchandiser_id")
                && sql.contains("support_page_value") && !sql.contains("ext_123"),sql);
        assertTrue(sql.substring(0,sql.indexOf(" editable")).contains(".create_by") && sql.indexOf("t.owner_id")>sql.indexOf(" editable"),sql);
    }

    @Test void cooperationWorkspaceKeepsKindWarehouseAndTransferRestrictions() throws Exception {
        var configuration=new com.baomidou.mybatisplus.core.MybatisConfiguration();
        String path="mapper/system/design/PageRecordDao.xml";
        try(var in=org.apache.ibatis.io.Resources.getResourceAsStream(path)){
            new com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder(in,configuration,path,configuration.getSqlFragments()).parse();
        }
        var rows=configuration.getMappedStatement(PageRecordDao.class.getName()+".rows");
        var self=new ResolvedDataScope(ResolvedDataScope.Kind.SELF,17L,List.of());
        var warehouses=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,17L,List.of(),null,List.of(3L,5L));
        var none=new ResolvedDataScope(ResolvedDataScope.Kind.NONE,17L,List.of());
        var query=new PageRecords.Query("cooperationBuyin","cooperationBuyin","cooperation_document","buyin",
                false,false,true,false,true,self,List.of(warehouses),null,null,List.of(),0,20,null,false,true,none);
        var sql=rows.getBoundSql(query).getSql().replaceAll("\\s+"," ");
        assertTrue(sql.contains("t.number") && sql.contains("t.status='DRAFT'") && sql.contains("AND 1=0"),sql);
        assertTrue(sql.contains("FROM cooperation_document") && sql.contains("t.kind=?")
                && sql.contains("t.warehouse_id IN") && sql.replace(" ","").contains("t.create_by=?"),sql);
        var lock=new PageRecords.Query("cooperationProcess","cooperationProcess","cooperation_document","process",
                false,false,true,false,true,self,List.of(),null,null,List.of(),0,1,6L,true,false,null);
        sql=rows.getBoundSql(lock).getSql().replaceAll("\\s+"," ");
        assertTrue(sql.contains("t.production_id IS NULL") && sql.contains("FOR UPDATE"),sql);
    }

    @Test void stockWorkspaceChecksBothWarehousesAndNeverWritesByPersonLink() throws Exception {
        var configuration=new com.baomidou.mybatisplus.core.MybatisConfiguration();
        String path="mapper/system/design/PageRecordDao.xml";
        try(var in=org.apache.ibatis.io.Resources.getResourceAsStream(path)){
            new com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder(in,configuration,path,configuration.getSqlFragments()).parse();
        }
        var rows=configuration.getMappedStatement(PageRecordDao.class.getName()+".rows");
        var self=new ResolvedDataScope(ResolvedDataScope.Kind.SELF,17L,List.of());
        var warehouses=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,17L,List.of(),null,List.of(3L,5L));
        var linked=new ResolvedDataScope(ResolvedDataScope.Kind.SELF,17L,List.of(),null,List.of(),
                new ResolvedDataScope.ReadLinks("stockTransfer",List.of(),List.of("ext_123")));
        var query=new PageRecords.Query("stockTransfer","stockTransfer","stock_document","transfer",
                false,false,true,false,true,linked,List.of(warehouses),null,null,List.of(),0,20,null,false,false,warehouses);
        String sql=rows.getBoundSql(query).getSql().replaceAll("\\s+"," ");
        assertTrue(sql.contains("FROM stock_document") && sql.contains("t.kind=?") && sql.contains("t.status='DRAFT'"),sql);
        assertTrue(sql.contains("support_page_value pv") && sql.replace(" ","").contains("t.create_by=?"),sql);
        // 展示时查询范围与可编辑标记各自核对两仓。
        assertEquals(2,sql.split("t\\.target_warehouse_id IN",-1).length-1,sql);
        assertEquals(2,sql.split("t\\.warehouse_id IN",-1).length-1,sql);
        var lock=new PageRecords.Query("stockTransfer","stockTransfer","stock_document","transfer",
                false,false,true,false,true,self,List.of(warehouses,warehouses),null,null,List.of(),0,1,6L,true,false,null);
        sql=rows.getBoundSql(lock).getSql().replaceAll("\\s+"," ");
        assertTrue(sql.contains("FOR UPDATE") && !sql.contains("support_page_value"),sql);
        // 实际修改必须同时通过仓库查看与操作范围，不能只看调出仓。
        assertEquals(2,sql.split("t\\.target_warehouse_id IN",-1).length-1,sql);
        assertEquals(2,sql.split("t\\.warehouse_id IN",-1).length-1,sql);
        var count=new PageRecords.Query("stockCount","stockCount","stock_document","count",
                false,false,false,false,true,self,List.of(warehouses),null,null,List.of(),0,20,null,false,false,warehouses);
        sql=rows.getBoundSql(count).getSql();
        // 未获任一类别时，动态工作区与盘点列表按同一单据的全部批次排除。
        assertTrue(sql.contains("sl.style_id IS NOT NULL") && sql.contains("mi.accessory_flag=0")
                && sql.contains("mi.accessory_flag=1") && sql.contains("sl.document_id=t.id"),sql);
        assertFalse(sql.contains("target_warehouse_id") || sql.contains("t.number"),sql);
        assertFalse(sql.contains("source_type"),sql);
        for (var module : List.of(PageModule.supplyFabricQuality,PageModule.supplyAccessoryQuality)) {
            for (var operation : List.of(warehouses,self)) {
                var inspection = new PageRecords.Query(module.name(),module.source,module.table,module.kind,
                        false,false,true,false,true,self,List.of(warehouses),List.of(15L),null,List.of(),0,20,null,false,false,operation);
                String statement=rows.getBoundSql(inspection).getSql().replaceAll("\\s+"," ");
                assertTrue(statement.contains("t.status='DRAFT' AND ((t.warehouse_id IS NULL AND t.source_type IN ('MATERIAL','PURCHASE','DELIVERY'))"),statement);
                assertEquals(operation==warehouses ? 2 : 1,statement.split("OR t.warehouse_id IN",-1).length-1,statement);
            }
        }
    }

    /** 生成真实映射 SQL -> 检查财务写入范围、检验员列和配货转单约束 -> 规格按款号关联并按 SKU 定位。 */
    @Test void businessPageSqlKeepsOwnersAndTransitionsSeparate() throws Exception {
        // 只编译映射，不连接数据库。
        var configuration=new MybatisConfiguration();
        // 与主入口相同的工作区 mapper。
        String path="mapper/system/design/PageRecordDao.xml";
        // 解析包含复用片段的完整 XML。
        try (var in=Resources.getResourceAsStream(path)) {
            // 主表条件、写入范围及仓库条件需支持同一份参数。
            new MybatisXMLMapperBuilder(in,configuration,path,configuration.getSqlFragments()).parse();
        }
        // 读取和写入分开验证，不能让本人关联的附加查询权变成写权。
        var rows=configuration.getMappedStatement(PageRecordDao.class.getName()+".rows");
        // 写入的实际绑定参数以 q 接收原锁定查询。
        var touch=configuration.getMappedStatement(PageRecordDao.class.getName()+".touch");
        // 为单据指定仅本人权限，方便发现漏掉创建人条件的 SQL。
        var self=new ResolvedDataScope(ResolvedDataScope.Kind.SELF,17L,List.of());
        // 仓库查与改须同时生效。
        var warehouse=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,17L,List.of(),null,List.of(5L));
        // 验证新类型单据在共表中按类型、状态与归属隔离。
        for (var module : List.of(PageModule.financeAdvance, PageModule.stockSale, PageModule.supplyFabricQuality,
                PageModule.noticeFabric, PageModule.noticeAccessory)) {
            // 模拟无转单权限、已锁定的动态字段更新。
            var lock=new PageRecords.Query(module.name(),module.source,module.table,module.kind,false,false,true,false,true,
                    self,module.finance()!=null ? List.of() : List.of(warehouse,warehouse),null,null,List.of(),0,1,6L,true,false,null);
            // 只允许草稿命中，来源转单与本人范围均应在更新 SQL 中继续生效。
            var sql=touch.getBoundSql(Map.of("q",lock,"version",1,"user",17L)).getSql().replaceAll("\\s+","");
            // 业务类别、逻辑删除和版本条件均须存在。
            assertTrue(sql.contains("UPDATE"+module.table+"tSET") && sql.contains("t.kind=?")
                    && sql.contains("t.create_by=?") && sql.contains("t.status='DRAFT'")
                    && sql.contains("t.deleted=0") && sql.contains("version=?"),sql);
            assertEquals(module==PageModule.stockSale,sql.contains("sl.source_line_idISNOTNULL"),sql);
            assertEquals(module.finance()==null ? 2 : 0,sql.split("t.warehouse_idIN",-1).length-1,sql);
        }
        // 排产动态列修改与批量导入只允许未锁排草稿，锁排限制不能误用于其他类型。
        for (var module:List.of(PageModule.supplySchedule, PageModule.supplyProgress, PageModule.supplyOutsource,
                PageModule.supplyAccept, PageModule.supplyIssue, PageModule.supplyExtra, PageModule.supplyRefund)) {
            // 使用本人原始写范围模拟单行锁定。
            var lock=new PageRecords.Query(module.name(),module.source,module.table,module.kind,false,false,true,false,true,
                    self,List.of(),null,null,List.of(),0,1,6L,true,false,null);
            // 读取和版本更新生成的两个 SQL 必须同时保护状态、类别、范围与锁排。
            for (var statement:List.of(rows.getBoundSql(lock),touch.getBoundSql(Map.of("q",lock,"version",1,"user",17L)))) {
                // 归一化动态片段两侧空白后比较。
                var sql=statement.getSql().replaceAll("\\s+","");
                assertTrue(sql.contains("t.status='DRAFT'") && sql.contains("t.create_by=?") && sql.contains("t.kind=?"),sql);
                assertEquals(module==PageModule.supplySchedule,sql.contains("t.schedule_locked=0"),sql);
            }
        }
        // 送货、制单和销售不依赖仓库，独立的销售、制单表没有共表类别列。
        for (var module:List.of(PageModule.salesOrder, PageModule.mpsOrder, PageModule.financePrepayment,
                PageModule.supplyFabricDelivery, PageModule.supplyAccessoryDelivery,
                PageModule.financeReceivablestatement, PageModule.financePayablestatement, PageModule.financeReceipt, PageModule.financePayout)) {
            var lock=new PageRecords.Query(module.name(),module.source,module.table,module.kind,false,false,true,false,true,
                    self,List.of(),null,null,List.of(),0,1,6L,true,false,null);
            var update=touch.getBoundSql(Map.of("q",lock,"version",1,"user",17L)).getSql().replaceAll("\\s+","");
            assertTrue(update.contains("UPDATE"+module.table+"tSET") && update.contains("t.create_by=?")
                    && update.contains("t.status='DRAFT'") && update.contains("t.deleted=0") && !update.contains("warehouse_id"),update);
            assertEquals(!module.kind.isEmpty(),update.contains("t.kind=?"),update);
            var select=rows.getBoundSql(lock).getSql().replaceAll("\\s+","");
            assertTrue(select.contains("t.number") && select.contains("t.create_by=?") && select.contains("FORUPDATE"),select);
            assertEquals(!module.kind.isEmpty(),select.contains("t.kind=?"),select);
        }
        // 各表只引用真实列。仅任务和检验有部门范围，材料价格表无逻辑删除列。
        for (var module:List.of(PageModule.orderTask, PageModule.finishedInspection, PageModule.materialPricing, PageModule.qualityPlan)) {
            var person=module==PageModule.orderTask ? List.of(new Filter("person_assigneeId",List.of("17"),false)) : List.<Filter>of();
            var lock=new PageRecords.Query(module.name(),module.source,module.table,module.kind,false,false,
                    !module.codeField.isEmpty(),!module.nameField.isEmpty(),true,module.scope()==null ? null : self,
                    List.of(),List.of(6L),null,person,0,1,6L,true,false,null);
            var select=rows.getBoundSql(lock).getSql().replaceAll("\\s+","");
            var update=touch.getBoundSql(Map.of("q",lock,"version",1,"user",17L)).getSql().replaceAll("\\s+","");
            for (var statement:List.of(select,update)) {
                assertTrue(statement.contains(module.table+"t") && !statement.contains("t.kind=?"),statement);
                assertEquals(module!=PageModule.materialPricing,statement.contains("t.deleted=0"),statement);
                assertEquals(module.scope()!=null,statement.contains("t.create_by=?"),statement);
            }
            if (module==PageModule.orderTask) {
                assertTrue(select.contains("t.title") && select.contains("t.assignee_id") && update.contains("t.statusIN('PENDING','ACCEPTED')"));
            } else if (module==PageModule.qualityPlan) {
                assertTrue(select.contains("t.published=0") && update.contains("AND1=0"));
            } else assertTrue(select.contains("t.status='DRAFT'") && update.contains("t.status='DRAFT'"));
        }
        // 日历按自然日期定位已生成记录，不得引用不存在的逻辑删除列。
        var calendar=new PageRecords.Query("workday","workday","basic_workday","",false,false,true,false,true,
                null,List.of(),null,null,List.of(),0,1,6L,true,false,null);
        // 工作簿按日期列读取，但写入必须经过原日历审计。
        var days=rows.getBoundSql(calendar).getSql().replaceAll("\\s+","");
        assertTrue(days.contains("CAST(t.work_dateASCHAR)") && days.contains("basic_workday") && !days.contains("t.deleted"),days);
        var saveDay=touch.getBoundSql(Map.of("q",calendar,"version",1,"user",17L)).getSql().replaceAll("\\s+","");
        assertTrue(saveDay.contains("UPDATEbasic_workdaytSET") && saveDay.contains("AND1=0") && !saveDay.contains("t.deleted"),saveDay);
        // 检验员使用真实主表人员列，不进入自定义字段值表。
        var inspection=new PageRecords.Query("supplyAccessoryQuality","supplyAccessoryQuality","supply_record","AccessoryQuality",
                false,false,true,false,true,self,List.of(warehouse),List.of(1L),null,
                List.of(new Filter("person_inspectorId",List.of("9"),false)),0,20,null,false,true,warehouse);
        // 两类检验单的人员筛选都由同一白名单片段处理。
        assertTrue(rows.getBoundSql(inspection).getSql().contains("t.inspector_id"));
        // 价格只读投影按规格筛选、按款号取值，不能把空价候选行误作价格记录。
        var price=new PageRecords.Query("productPrice","productItem","product_item","",false,false,true,true,false,
                self,List.of(),List.of(7L),null,List.of(new Filter(KEY,List.of("a"),true)),0,20,null,false,false,null);
        // 来源主键、行主键及权限约束应互相独立。
        var sql=rows.getBoundSql(price).getSql().replaceAll("\\s+","");
        assertTrue(sql.contains("sku.idIN") && sql.contains("ev.record_id=t.id") && sql.contains("t.owner_set_idISNULL")
                && sql.contains("sku.price_approved_flag=1") && sql.contains("t.create_by=?"),sql);
    }

    /** 同款双规格 -> 一次读取授权字段 -> 不替换两行的 SKU 主键。 */
    @Test void skuProjectionReadsOnlyDistinctVisibleParentKeys() {
        // 两个规格引用同一款号，产品字段只授权一列。
        var first=new PageRecords.Entry();
        // 保留展示用 SKU 主键与取值用来源主键。
        first.setId(11L);
        first.setItemId(9L);
        // 第二个规格有独立身份。
        var second=new PageRecords.Entry();
        // 相同所属款号应复用同一份值。
        second.setId(12L);
        second.setItemId(9L);
        // 仅返回产品档案下授权的原值。
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        when(dao.cells(RESOURCE,List.of(9L),List.of(KEY))).thenReturn(List.of(new PageDesignDao.Cell(9L,KEY,"1")));
        // 回填使用去重款号主键。
        service.fill(RESOURCE,List.of(first,second),PageRecords.Entry::getItemId);
        // 独立选行身份不受影响，两个 SKU 都应读到父记录的授权值。
        assertEquals(11L,first.getId());
        assertEquals(12L,second.getId());
        assertEquals(Map.of(KEY,List.of("1")),first.getExtensions());
        assertEquals(first.getExtensions(),second.getExtensions());
        verify(dao).cells(RESOURCE,List.of(9L),List.of(KEY));
    }

    /**
     * 启用者无字段查看权时仍冻结完整值 -> 按版本和当前授权回读 -> 旧版本不回填现值，撤权不再读取。
     */
    @Test
    void packagingUsesSeparateHeaderValuesPerActivation() {
        // 包装物列由明细历史独立保存，主表不能串用其字段。
        var resource = "salesPackaging";
        var page = new PageDesignDao.Page(resource, 1, """
                {"fields":[{"code":"ext_123","name":"标签","kind":"MULTI","dictionary":"ip","anchor":"name","active":true},
                {"code":"ext_234","name":"规格","kind":"TEXT","anchor":"rows.lines","active":true}],"actions":[]}
                """);
        // 启用与回读使用同一个设计，启用前原方案具有按顺序排列的两个选项。
        when(dao.current(resource)).thenReturn(page);
        when(dao.pages()).thenReturn(List.of(page));
        when(dao.cells(resource, List.of(5L), List.of(KEY))).thenReturn(List.of(
                new PageDesignDao.Cell(5L, KEY, "2"), new PageDesignDao.Cell(5L, KEY, "1")));
        // 冻结不授予启用人读取或修改字段的权限。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(7L);
        RequestUtil.setRequestUser(user);
        try {
            // 验证主表行键、多选顺序以及历史与原档的主键隔离。
            service.saveHeaderSnapshot(resource, 5L, 9L);
            verify(dao).insertDetails(eq(resource), eq(9L), argThat(batch -> batch.size() == 2
                    && batch.stream().allMatch(cell -> cell.rowId() == 0L && KEY.equals(cell.fieldCode()))
                    && batch.getFirst().position() == 0 && "2".equals(batch.getFirst().storedValue())
                    && batch.getLast().position() == 1 && "1".equals(batch.getLast().storedValue())), eq(7L));
            assertThrows(BusinessException.class, () -> service.saveHeaderSnapshot(resource, 5L, 5L));
            // 后台已校验同一方案的两个版本，旧版本没有留存值，不能从方案现值补齐。
            var current = new PageRecords.Entry();
            var legacy = new PageRecords.Entry();
            current.setId(5L);
            legacy.setId(5L);
            current.setItemId(9L);
            legacy.setItemId(6L);
            when(access.canView(resource, KEY)).thenReturn(true);
            when(dao.cells(resource, List.of(9L, 6L), List.of(KEY))).thenReturn(List.of(
                    new PageDesignDao.Cell(9L, KEY, "2"), new PageDesignDao.Cell(9L, KEY, "1")));
            // 列表保留原方案 ID，只以各次历史主键批量取值。
            service.fill(resource, List.of(current, legacy), PageRecords.Entry::getItemId);
            assertEquals(Map.of(KEY, List.of("2", "1")), current.getExtensions());
            assertTrue(legacy.getExtensions().isEmpty());
            assertEquals(5L, current.getId());
            // 撤权后的新请求不能读取历史记录中冻结的字段值。
            when(access.canView(resource, KEY)).thenReturn(false);
            service.fill(resource, List.of(current, legacy), PageRecords.Entry::getItemId);
            verify(dao, times(1)).cells(resource, List.of(9L, 6L), List.of(KEY));
        } finally {
            // 清理测试用户，避免影响其他授权用例。
            RequestUtil.remove();
        }
    }

    @Test void exactDecimalsAndValidDates() {
        assertEquals("0.00000011", canonical(Kind.NUMBER,"0.0000001100"));
        assertEquals("1000",canonical(Kind.NUMBER,"1000.00000"));
        assertThrows(BusinessException.class,() -> canonical(Kind.DATE,"2026-02-29"));
        assertEquals("2028-02-29",canonical(Kind.DATE,"2028-02-29"));
    }

    @Test void detailColumnsRespectGroupAndSeparateCreationFromEditing() {
        var page = new PageDesignDao.Page(RESOURCE,2,"""
            {"fields":[{"code":"ext_123","name":"批色","kind":"TEXT","anchor":"rows.colors",
            "searchable":true,"active":true,"required":true}],"actions":[]}
            """);
        when(dao.current(RESOURCE)).thenReturn(page);
        when(dao.pages()).thenReturn(List.of(page));
        when(access.canView(RESOURCE,KEY)).thenReturn(true);
        when(access.canEdit(RESOURCE,KEY+"_new")).thenReturn(true);
        var row = mock(DetailColumn.class);
        var rows = List.of(row);
        var keys = List.of(22L);
        var added = java.util.Collections.singletonList((Long)null);
        when(row.getRowExtensions()).thenReturn(Map.of(KEY,List.of("红")));
        assertThrows(BusinessException.class, () -> service.filters(RESOURCE,FILTER));
        assertThrows(BusinessException.class, () -> service.saveRows(RESOURCE,3L,"colors",rows,added,keys,true));
        when(access.canView(RESOURCE,"colors")).thenReturn(true);
        when(access.canEdit(RESOURCE,"colors")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.saveRows(RESOURCE,3L,"sizes",rows,added,keys,true));
        assertThrows(BusinessException.class, () -> service.save(RESOURCE,3L,row.getRowExtensions(),true));
        assertThrows(BusinessException.class, () -> service.saveRows(RESOURCE,3L,"colors",rows,keys,keys,false));
        assertTrue(service.saveRows(RESOURCE,3L,"colors",rows,added,keys,false));
        when(row.getRowExtensions()).thenReturn(Map.of());
        assertThrows(BusinessException.class, () -> service.saveRows(RESOURCE,3L,"colors",rows,added,keys,false));
        assertFalse(service.saveRows(RESOURCE,3L,"colors",rows,keys,keys,false));
        when(dao.detailCells(eq(RESOURCE),eq(3L),any())).thenReturn(List.of(new PageDesignDao.DetailCell(22L,KEY,0,"红")));
        when(access.canEdit(RESOURCE,KEY)).thenReturn(true);
        when(row.getRowExtensions()).thenReturn(Map.of(KEY,List.of()));
        assertThrows(BusinessException.class, () -> service.saveRows(RESOURCE,3L,"colors",rows,keys,keys,false));
        when(access.canView(RESOURCE,KEY)).thenReturn(false);
        when(row.getRowExtensions()).thenReturn(Map.of());
        assertFalse(service.saveRows(RESOURCE,3L,"colors",rows,keys,keys,false));
        assertThrows(BusinessException.class, () -> service.saveRows(RESOURCE,3L,"colors",List.of(),List.of(),List.of(),false));
        assertTrue(service.saveRows(RESOURCE,3L,"colors",rows,keys,List.of(23L),false));
    }

    /** 制单重复工序按明细主键回显，重新排序不改值。撤销来源权限后筛选、回填和删行都受限。 */
    @Test void mpsStepRowsKeepIdentityAndRequireSourcePermission() {
        var resource = "mpsOrder";
        var page = new PageDesignDao.Page(resource,2,"""
            {"fields":[{"code":"ext_123","name":"机位","kind":"TEXT","anchor":"rows.steps",
            "searchable":true,"active":true}],"actions":[]}
            """);
        when(dao.current(resource)).thenReturn(page);
        when(dao.pages()).thenReturn(List.of(page));
        when(dao.detailCells(resource,3L,List.of(KEY))).thenReturn(List.of(
                new PageDesignDao.DetailCell(22L,KEY,0,"一号机"), new PageDesignDao.DetailCell(23L,KEY,0,"二号机")));
        when(access.canView(anyString(),anyString())).thenReturn(true);
        when(access.canEdit(resource,"steps")).thenReturn(true);
        when(access.canEdit(resource,KEY)).thenReturn(true);
        var first = new MpsStep();
        first.id = 22L;
        first.operationId = 12L;
        var second = new MpsStep();
        second.id = 23L;
        second.operationId = first.operationId;
        var rows = List.of(second, first);
        var keys = rows.stream().map(MpsStep::getId).toList();
        var rights = mock(UserPermission.class);
        when(rights.getPermissionList()).thenReturn(List.of("mps:order:query","process:operation:query"));
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            service.fillRows(resource,3L,"steps",rows,MpsStep::getId);
            assertEquals(List.of("二号机"),second.rowExtensions.get(KEY));
            assertEquals(List.of("一号机"),first.rowExtensions.get(KEY));
            assertFalse(service.saveRows(resource,3L,"steps",rows,keys,keys,false));
            assertEquals(1,service.filters(resource,FILTER).size());
            when(access.canView("processOperation","name")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.filters(resource,FILTER));
            assertThrows(BusinessException.class, () -> service.saveRows(resource,3L,"steps",rows,keys,keys,false));
            assertThrows(BusinessException.class, () -> service.saveRows(resource,3L,"steps",List.of(),List.of(),List.of(),false));
            first.rowExtensions = null;
            second.rowExtensions = null;
            service.fillRows(resource,3L,"steps",rows,MpsStep::getId);
            assertNull(first.rowExtensions);
            assertNull(second.rowExtensions);
        }
    }

    @Test void matchingPoAndSizeConditionsMustReferToOnePhysicalLine() {
        var resource = "productionOrder";
        var page = new PageDesignDao.Page(resource,3,"""
            {"fields":[{"code":"ext_123","name":"包装","kind":"TEXT","anchor":"rows.poRows",
            "searchable":true,"active":true},{"code":"ext_124","name":"余量","kind":"NUMBER",
            "anchor":"rows.lines","searchable":true,"active":true}],"actions":[]}
            """);
        when(dao.pages()).thenReturn(List.of(page));
        when(access.canView(eq(resource),anyString())).thenReturn(true);
        var tests = service.filters(resource,"""
            {"ext_123":["整箱"],"ext_124":["0.0000001100"]}
            """);
        assertEquals(1,tests.size());
        assertEquals(1,tests.getFirst().sameRow().size());
        var args = new java.util.ArrayList<Object>();
        assertTrue(tests.getFirst().correlatedConditions(args).contains("rv.row_id=pv.row_id"));
        assertEquals(List.of("ext_124","0.00000011"),args);
    }

    /**
     * 核对排产三档的页面模块配置、明细分组映射、可设计/受保护字段分离、主字段校验类型与审计枚举。
     *
     * 执行流程：步骤一 -> 验证三档 PageModule 元数据、分组名、权限前缀与数据范围 ->
     * 步骤二 -> 验证 DetailColumn 分组定义、独立物理行组键与父组权限映射 ->
     * 步骤三 -> 验证 configurable 与 protectedFields 互斥及 FieldRule.mainKind 数值/文本/空类型分派 ->
     * 步骤四 -> 验证三档 DataChangeLogBusinessTypeEnum 稳定编码唯一性。
     */
    @Test
    void apsModulesRegisterDetailSectionsFieldRulesAndAuditTypes() {
        // 核对三档在 PageModule 中的表名、投影列、数据范围及开放平台组名配置。
        assertEquals("生产节点", PageModule.apsNode.title);
        assertEquals("aps:node:", PageModule.apsNode.prefix);
        assertEquals("aps_node", PageModule.apsNode.table);
        assertEquals("name", PageModule.apsNode.nameField);
        assertEquals("排产档案·生产节点", PageModule.apsNode.group());
        assertEquals(DataScopeTypeEnum.APS_NODE, PageModule.apsNode.scope());
        assertEquals("design:apsNode:webhook", PageModule.apsNode.webhookPermission());
        assertTrue(PageModule.apsNode.aps());
        assertFalse(PageModule.apsNode.projection());

        assertEquals("生产流程", PageModule.apsWorkflow.title);
        assertEquals("aps:workflow:", PageModule.apsWorkflow.prefix);
        assertEquals("aps_workflow", PageModule.apsWorkflow.table);
        assertEquals("name", PageModule.apsWorkflow.nameField);
        assertEquals("排产档案·生产流程", PageModule.apsWorkflow.group());
        assertEquals(DataScopeTypeEnum.APS_WORKFLOW, PageModule.apsWorkflow.scope());
        assertEquals("design:apsWorkflow:webhook", PageModule.apsWorkflow.webhookPermission());
        assertTrue(PageModule.apsWorkflow.aps());

        assertEquals("生产周期", PageModule.apsPeriod.title);
        assertEquals("aps:period:", PageModule.apsPeriod.prefix);
        assertEquals("aps_period", PageModule.apsPeriod.table);
        assertEquals("name", PageModule.apsPeriod.nameField);
        assertEquals("排产档案·生产周期", PageModule.apsPeriod.group());
        assertEquals(DataScopeTypeEnum.APS_PERIOD, PageModule.apsPeriod.scope());
        assertEquals("design:apsPeriod:webhook", PageModule.apsPeriod.webhookPermission());
        assertTrue(PageModule.apsPeriod.aps());

        // 验证三档明细组注册及父组权限映射，保证四个独立物理表组不混用行键。
        assertTrue(DetailColumn.sections("apsNode").isEmpty());
        assertEquals(Map.of("rows", "流程节点", "calculations", "推算目标", "terms", "推算参与项", "children", "流程子节点"),
                DetailColumn.sections("apsWorkflow"));
        assertEquals(Map.of("rows", "周期明细", "children", "周期子节点"), DetailColumn.sections("apsPeriod"));
        for (String section : List.of("rows", "calculations", "terms", "children")) {
            assertEquals(section, DetailColumn.group(section), section);
        }
        assertEquals("rows", DetailColumn.permission("rows"));
        assertEquals("calculations", DetailColumn.permission("calculations"));
        assertEquals("terms", DetailColumn.permission("terms"));
        assertEquals("children", DetailColumn.permission("children"));

        // 核对三档可设计字段与系统受保护必填字段互不重叠。
        assertEquals(Set.of("name"), protectedFields("apsNode"));
        assertEquals(Set.of("name", "orderType"), protectedFields("apsWorkflow"));
        assertEquals(Set.of("name", "workflowId"), protectedFields("apsPeriod"));
        for (String module : List.of("apsNode", "apsWorkflow", "apsPeriod")) {
            // 取出可配置字段集，确保不包含系统必填和基础内部列。
            Set<String> keys = configurable(module);
            assertFalse(keys.isEmpty(), module);
            assertTrue(Collections.disjoint(keys, protectedFields(module)), module);
            assertTrue(Collections.disjoint(keys, List.of("id", "version", "deleted", "disabledFlag")), module);
        }

        // 核对所有排产数字字段归类为 NUMBER，包括以 Id 结尾的普通整数 externalId。
        List<String> numberFields = List.of("externalId", "sortOrder", "reachRate", "fullCapacityRate",
                "previousDayRate", "flexibleDays", "fabricWarningDays", "accessoryWarningDays", "expiryLeadDays");
        for (String key : numberFields) {
            assertEquals(Kind.NUMBER, FieldRule.mainKind(key), key);
        }
        // 核对排产可选文本字段保持 TEXT。
        for (String key : List.of("shortName", "remark")) {
            assertEquals(Kind.TEXT, FieldRule.mainKind(key), key);
        }
        // 核对所有枚举、字典编码、关联主键、集合键及开关均返回 null，避免误套文本规则。
        List<String> nonRuleFields = List.of("nodeType", "orderType", "sourceType", "dateType", "dateSource",
                "termType", "materialSource", "processGroupType", "sendType", "processMatchType", "reportNodeCode",
                "finishPercentType", "qtySource", "actualRateType", "handoverQtyType", "releaseStockType",
                "reverseDateType", "startDateCalc", "orderClass", "billTag", "reportType", "forwardDateType",
                "delayDayType", "workflowId", "processGroupId", "externalProcessId", "processId",
                "categoryIds", "sendDepartmentIds", "onlineFlag", "disabledFlag", "manualFinishFlag");
        for (String key : nonRuleFields) {
            assertNull(FieldRule.mainKind(key), key);
        }

        // 核对三档数据变更日志业务编码唯一且与数据范围编码保持一致。
        assertEquals(801, DataChangeLogBusinessTypeEnum.APS_NODE.getValue());
        assertEquals(802, DataChangeLogBusinessTypeEnum.APS_WORKFLOW.getValue());
        assertEquals(803, DataChangeLogBusinessTypeEnum.APS_PERIOD.getValue());
        long distinctAuditCodes = Arrays.stream(DataChangeLogBusinessTypeEnum.values())
                .map(DataChangeLogBusinessTypeEnum::getValue).distinct().count();
        assertEquals(DataChangeLogBusinessTypeEnum.values().length, distinctAuditCodes);
    }

    /**
     * 验证排产空表发布、设计权与业务写权分离、发布版本核对及隐藏列保留。
     *
     * 执行流程：步骤一 -> 以仅持有设计权、无业务写权账号在空表发布主档文本及四类明细列 ->
     * 步骤二 -> 验证普通无字段权读者读不到未授权动态列 ->
     * 步骤三 -> 验证流程 terms 与周期 rows 在新建父记录时沿用原资源写权、校验新增必填并保留隐藏列 ->
     * 步骤四 -> 验证节点新建主字段值规则与 verifyRevision 对过期发布版本的拦截。
     */
    @Test
    void apsEmptyTablePublishRevisionAndRowPermissionsWorkWithoutCreateVariant() {
        // 构造不具超级管理员身份的设计师会话，仅授予查询和页面设计权。
        RequestUser designer = mock(RequestUser.class);
        when(designer.getAdministratorFlag()).thenReturn(false);
        when(designer.getUserId()).thenReturn(31L);
        RequestUtil.setRequestUser(designer);
        try {
            // 准备空表初始页面布局与可用字典选项。
            String workflow = "apsWorkflow";
            PageDesignDao.Page emptyWorkflow = new PageDesignDao.Page(workflow, 1, "{\"fields\":[],\"actions\":[]}");
            when(dao.pages()).thenReturn(List.of(emptyWorkflow));
            when(dao.current(workflow)).thenReturn(emptyWorkflow);
            when(dao.dictionaries()).thenReturn(List.of(new PageDesignDao.Choice("301", "工艺标签", "tag")));
            when(dao.choices(eq("tag"), anyBoolean())).thenReturn(List.of(new PageDesignDao.Choice("1", "标准", "S")));
            // 仅授予字段、明细与必填权而未授布局权时，新增上表列（inList=true）应被拒绝。
            grant("aps:workflow:query", "design:apsWorkflow:edit", "design:apsWorkflow:fields",
                    "design:apsWorkflow:rows", "design:apsWorkflow:required", "design:apsWorkflow:publish");

            // 发布主档文本与明细数值、日期、字典单选、字典多选共五类动态字段。
            List<Field> publishedFields = List.of(
                    new Field(null, "流程说明", Kind.TEXT, null, "record", true, true, true, false, true),
                    new Field(null, "工时系数", Kind.NUMBER, null, "rows.rows", true, false, true, true, true),
                    new Field(null, "生效日期", Kind.DATE, null, "rows.calculations", true, false, true, false, true),
                    new Field(null, "参与标签", Kind.SINGLE, "tag", "rows.terms", true, false, true, true, true),
                    new Field(null, "子项标签", Kind.MULTI, "tag", "rows.children", true, false, true, false, true));
            Publication draft = new Publication(1, publishedFields, List.of(), Appearance.safe(null));
            assertThrows(BusinessException.class, () -> service.publish(workflow, draft));
            // 补齐布局权（仍无任何业务写权）后，空表可正常发布全部主档与明细动态列。
            grant("aps:workflow:query", "design:apsWorkflow:edit", "design:apsWorkflow:fields",
                    "design:apsWorkflow:layout", "design:apsWorkflow:rows", "design:apsWorkflow:required",
                    "design:apsWorkflow:publish");
            ArgumentCaptor<String> capturedLayout = ArgumentCaptor.forClass(String.class);
            when(dao.publish(eq(workflow), eq(1), capturedLayout.capture(), eq(31L))).thenReturn(1);
            service.publish(workflow, draft);

            // 模拟发布升级到版本 2，验证草稿旧版本被 verifyRevision 拦下。
            PageDesignDao.Page revised = new PageDesignDao.Page(workflow, 2, capturedLayout.getValue());
            when(dao.pages()).thenReturn(List.of(revised));
            when(dao.current(workflow)).thenReturn(revised);
            assertDoesNotThrow(() -> service.verifyRevision(workflow, 2));
            assertThrows(BusinessException.class, () -> service.verifyRevision(workflow, 1));

            // 同一设计师未获业务字段查看权时，运行态 schema 不暴露已发布字段。
            assertTrue(service.schema(workflow).fields().isEmpty());

            // 提取已发布的推算参与项字段编码，验证 terms 走独立父组 terms 且不依赖 apsWorkflowCreate。
            String termCode = decode(revised).fields().stream()
                    .filter(f -> "rows.terms".equals(f.anchor())).findFirst().orElseThrow().code();
            DetailColumn termRow = mock(DetailColumn.class);
            when(termRow.getRowExtensions()).thenReturn(Map.of(termCode, List.of("1")));
            List<Long> newOldKey = Collections.singletonList(null);
            // 仅授予列查看和新增填写权但缺少父组 terms 权限时拒绝写入。
            when(access.canView(workflow, termCode)).thenReturn(true);
            when(access.canEdit(workflow, termCode + "_new")).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.saveRows(
                    workflow, 10L, "terms", List.of(termRow), newOldKey, List.of(101L), true));
            // 补齐父组 terms 的查看与修改权后，新建父记录无需 apsWorkflowCreate 即可保存。
            when(access.canView(workflow, "terms")).thenReturn(true);
            when(access.canEdit(workflow, "terms")).thenReturn(true);
            assertTrue(service.saveRows(workflow, 10L, "terms", List.of(termRow), newOldKey, List.of(101L), true));

            // 变更原行时撤回动态列查看权，验证隐藏列在换键迁移中完整保留不丢失。
            when(dao.detailCells(eq(workflow), eq(10L), any())).thenReturn(
                    List.of(new PageDesignDao.DetailCell(101L, termCode, 0, "1")));
            when(access.canView(workflow, termCode)).thenReturn(false);
            when(termRow.getRowExtensions()).thenReturn(Map.of());
            assertTrue(service.saveRows(workflow, 10L, "terms", List.of(termRow), List.of(101L), List.of(102L), false));

            // 验证生产节点新建时主字段校验沿用 apsNode 写权而非 apsNodeCreate。
            String node = "apsNode";
            PageDesignDao.Page nodePage = new PageDesignDao.Page(node, 1, """
                    {"fields":[],"actions":[],"appearance":{"order":[],"hidden":[],"formHidden":[],"buttons":[],
                    "requiredFields":["sortOrder"],"valueRules":{"reachRate":{"kind":"NUMBER","min":"0","max":"100","scale":2}}}}
                    """);
            when(dao.current(node)).thenReturn(nodePage);
            when(access.canView(node, "sortOrder")).thenReturn(true);
            when(access.canEdit(node, "sortOrder")).thenReturn(true);
            when(access.canView(node, "reachRate")).thenReturn(true);
            when(access.canEdit(node, "reachRate")).thenReturn(true);
            FieldAccess.Definition sortDef = new FieldAccess.Definition(node, "生产节点", "sortOrder", "序号", true);
            FieldAccess.Definition rateDef = new FieldAccess.Definition(node, "生产节点", "reachRate", "达成率", true);
            when(access.definition(node, "sortOrder")).thenReturn(sortDef);
            when(access.definition(node, "reachRate")).thenReturn(rateDef);
            record NodeDraft(Integer sortOrder, BigDecimal reachRate) {
                public Integer getSortOrder() { return sortOrder; }
                public BigDecimal getReachRate() { return reachRate; }
            }
            assertThrows(BusinessException.class, () -> service.validateRequired(node, new NodeDraft(null, null), null));
            assertThrows(BusinessException.class, () -> service.validateRequired(node, new NodeDraft(0, new BigDecimal("100.01")), null));
            assertDoesNotThrow(() -> service.validateRequired(node, new NodeDraft(0, new BigDecimal("0.00")), null));
        } finally {
            RequestUtil.remove();
        }
    }

    /**
     * 验证排产三档按更新权和启用状态返回可编辑标记、通用写入与主档文件入口被拦截、明细草稿保留及开放路由分类。
     *
     * 执行流程：步骤一 -> 离线解析 PageRecordDao.xml 验证三档表名、name 投影、范围及可编辑 SQL 分支 ->
     * 步骤二 -> 验证 PageRecordController 拦截三档通用更新和主档导入导出 ->
     * 步骤三 -> 验证 PageRecords.list 按更新权传递 writable，同时 update 拦截三档且 excel 仅放行流程和周期草稿 ->
     * 步骤四 -> 装载仅含 PageRecordController 的 MVC 上下文验证 OpenRoutes 分类与路由过滤。
     *
     * @throws Exception XML 加载或 MVC 初始化失败时抛出
     */
    @Test
    void apsGenericRecordEndpointsBlockWritesAndMainFilesWhileKeepingDesignReadAndDetailDraft() throws Exception {
        // 解析真实工作区映射 XML，核对排产三张主表查询投影、范围及按更新权和周期启用状态生成的可编辑标记。
        MybatisConfiguration configuration = new MybatisConfiguration();
        String xmlPath = "mapper/system/design/PageRecordDao.xml";
        try (var in = Resources.getResourceAsStream(xmlPath)) {
            new MybatisXMLMapperBuilder(in, configuration, xmlPath, configuration.getSqlFragments()).parse();
        }
        var rowsStmt = configuration.getMappedStatement(PageRecordDao.class.getName() + ".rows");
        ResolvedDataScope selfScope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 19L, List.of());
        for (PageModule module : List.of(PageModule.apsNode, PageModule.apsWorkflow, PageModule.apsPeriod)) {
            // 有更新权（writable=true）时：节点与流程返回 TRUE，周期按 t.disabled_flag=0 拦截禁用记录。
            PageRecords.Query editableQuery = new PageRecords.Query(module.name(), module.source, module.table, module.kind,
                    false, false, false, true, true, selfScope, List.of(), null, null, List.of(), 0, 20, null, false, false, null);
            String editableSql = rowsStmt.getBoundSql(editableQuery).getSql().replaceAll("\\s+", " ");
            assertTrue(editableSql.contains("FROM " + module.table + " t"), editableSql);
            assertTrue(editableSql.contains("t.name label"), editableSql);
            assertTrue(editableSql.contains("NULL code"), editableSql);
            assertTrue(editableSql.contains("t.deleted=0"), editableSql);
            assertTrue(editableSql.replace(" ", "").contains("t.create_by=?"), editableSql);
            String expectedEditable = module == PageModule.apsPeriod ? "( t.disabled_flag=0 ) editable" : "( TRUE ) editable";
            assertTrue(editableSql.contains(expectedEditable), editableSql);

            // 无更新权（writable=false）时：三张表在 SQL 层一律返回 FALSE。
            PageRecords.Query readonlyQuery = new PageRecords.Query(module.name(), module.source, module.table, module.kind,
                    false, false, false, true, false, selfScope, List.of(), null, null, List.of(), 0, 20, null, false, false, null);
            String readonlySql = rowsStmt.getBoundSql(readonlyQuery).getSql().replaceAll("\\s+", " ");
            assertTrue(readonlySql.contains("( FALSE ) editable"), readonlySql);
        }

        // 验证控制器层对三档通用更新、主档导出与主档导入全部直接拦截且不触及底层服务。
        PageRecords mockRecords = mock(PageRecords.class);
        PageWorkbook mockWorkbook = mock(PageWorkbook.class);
        PageRecordController controller = new PageRecordController(mockRecords, mockWorkbook, mock(WebhookService.class), null, null);
        PageRecords.Patch patch = new PageRecords.Patch(1L, 0, 1, Map.of());
        HttpServletResponse response = mock(HttpServletResponse.class);
        MultipartFile file = mock(MultipartFile.class);
        for (PageModule module : List.of(PageModule.apsNode, PageModule.apsWorkflow, PageModule.apsPeriod)) {
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> controller.updateValues(module, patch)).getErrorCode());
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> controller.exportFields(module, null, null, false, response)).getErrorCode());
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> controller.importFields(module, file)).getErrorCode());
        }
        verifyNoInteractions(mockRecords, mockWorkbook);

        // 验证服务层按更新权驱动 list 的 writable 标志，同时继续拦截三档通用更新与节点工作簿。
        PageRecordDao recordDao = mock(PageRecordDao.class);
        DataScopeResolver scopeResolver = mock(DataScopeResolver.class);
        when(scopeResolver.read(any())).thenReturn(selfScope);
        when(recordDao.count(any())).thenReturn(0L);
        PageRecords realRecords = new PageRecords(service, dao, recordDao, access,
                scopeResolver, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        RequestUser user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(false);
        when(user.getUserId()).thenReturn(19L);
        RequestUtil.setRequestUser(user);
        try {
            when(dao.pages()).thenReturn(List.of(
                    new PageDesignDao.Page("apsNode", 1, "{\"fields\":[],\"actions\":[]}"),
                    new PageDesignDao.Page("apsWorkflow", 1, "{\"fields\":[],\"actions\":[]}"),
                    new PageDesignDao.Page("apsPeriod", 1, "{\"fields\":[],\"actions\":[]}")));
            grant("aps:node:query", "aps:node:update", "aps:node:export", "aps:node:import",
                    "aps:workflow:query", "aps:workflow:update", "aps:workflow:export", "aps:workflow:import",
                    "aps:period:query", "aps:period:update", "aps:period:export", "aps:period:import");
            // 具备更新权时，三档查询传递给 DAO 的 writable 为 true，支撑详情页编辑态内嵌动态字段。
            ArgumentCaptor<PageRecords.Query> queryCaptor = ArgumentCaptor.forClass(PageRecords.Query.class);
            for (PageModule module : List.of(PageModule.apsNode, PageModule.apsWorkflow, PageModule.apsPeriod)) {
                realRecords.list(module, null, null, 1, 20, List.of(1L));
                assertThrows(BusinessException.class, () -> realRecords.update(module, List.of(patch)));
            }
            verify(recordDao, times(3)).count(queryCaptor.capture());
            for (PageRecords.Query captured : queryCaptor.getAllValues()) {
                assertTrue(captured.writable(), captured.module());
            }
            assertThrows(BusinessException.class, () -> realRecords.excel(PageModule.apsNode, false));
            assertThrows(BusinessException.class, () -> realRecords.excel(PageModule.apsNode, true));
            assertEquals(1, realRecords.excel(PageModule.apsWorkflow, false).revision());
            assertEquals(1, realRecords.excel(PageModule.apsWorkflow, true).revision());
            assertEquals(1, realRecords.excel(PageModule.apsPeriod, false).revision());
            assertEquals(1, realRecords.excel(PageModule.apsPeriod, true).revision());
            // 缺少更新权时，三档 list 查询传递 writable=false，且周期明细草稿导入必须被拒绝。
            reset(recordDao);
            when(recordDao.count(any())).thenReturn(0L);
            grant("aps:node:query", "aps:workflow:query", "aps:period:query", "aps:period:import");
            ArgumentCaptor<PageRecords.Query> readonlyCaptor = ArgumentCaptor.forClass(PageRecords.Query.class);
            for (PageModule module : List.of(PageModule.apsNode, PageModule.apsWorkflow, PageModule.apsPeriod)) {
                realRecords.list(module, null, null, 1, 20, List.of(1L));
            }
            verify(recordDao, times(3)).count(readonlyCaptor.capture());
            for (PageRecords.Query captured : readonlyCaptor.getAllValues()) {
                assertFalse(captured.writable(), captured.module());
            }
            assertThrows(BusinessException.class, () -> realRecords.excel(PageModule.apsPeriod, true));
        } finally {
            RequestUtil.remove();
        }

        // 构造轻量 MVC 映射验证 OpenRoutes 的 aps 分类及排产通用写/文件路由排除。
        try (StaticWebApplicationContext context = new StaticWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            context.getBeanFactory().registerSingleton("pageRecordController", controller);
            context.refresh();
            RequestMappingHandlerMapping mapping = new RequestMappingHandlerMapping();
            mapping.setApplicationContext(context);
            mapping.afterPropertiesSet();
            OpenRoutes routes = new OpenRoutes(mapping);
            routes.afterSingletonsInstantiated();
            Set<String> keys = routes.catalog().stream().map(OpenRoutes.Route::key)
                    .collect(Collectors.toSet());
            Map<String, OpenRoutes.Group> groups = routes.groups("", "").stream()
                    .collect(Collectors.toMap(OpenRoutes.Group::name, g -> g));
            for (PageModule module : List.of(PageModule.apsNode, PageModule.apsWorkflow, PageModule.apsPeriod)) {
                String base = "/openapi/pageFields/" + module.name();
                assertTrue(keys.contains("GET " + base + "/extensions"), base);
                assertTrue(keys.contains("GET " + base + "/page"), base);
                assertTrue(keys.contains("POST " + base + "/webhook-events"), base);
                assertFalse(keys.contains("PUT " + base + "/values"), base);
                assertFalse(keys.contains("GET " + base + "/export"), base);
                assertFalse(keys.contains("POST " + base + "/import"), base);
                assertEquals("排产档案", groups.get(module.group()).category());
            }
        }
    }

    /**
     * 验证页面设计表存在当前版本未登记资源（含未来新版扩展字段）时，权限目录与动态字段查询均安全跳过不报错。
     *
     * 执行流程：步骤一 -> 构造包含已登记款号资源、未登记 salesOrder 及未知属性未来资源的查询结果 ->
     * 步骤二 -> 注册扩展定义回调并触发目录拉取，核对未登记资源被跳过且已登记动态及关联人员定义完整保留 ->
     * 步骤三 -> 授予查询与字段查看权后调用 schema，核对正常业务动态字段读取不受影响。
     */
    @Test
    @SuppressWarnings("unchecked")
    void unregisteredDatabaseResourcesAreIgnoredWithoutBreakingCatalogOrDesign() {
        // 已登记的款号资源，同时包含普通动态字段和动态人员字段
        PageDesignDao.Page registered = new PageDesignDao.Page(RESOURCE, 2, """
                {"fields":[
                  {"code":"ext_123","name":"IP","kind":"MULTI","dictionary":"ip","anchor":"name","searchable":true,"inList":true,"active":true},
                  {"code":"ext_456","name":"协作人","kind":"USER","anchor":"name","searchable":true,"inList":false,"active":true}
                ],"actions":[]}
                """);
        // 当前版本 PageModule 尚未登记的共享库资源，直接复现登录加载字段目录时的未知枚举场景
        PageDesignDao.Page salesOrder = new PageDesignDao.Page("salesOrder", 0, "{\"fields\":[],\"actions\":[]}");
        // 模拟更高版本带有当前未识别 JSON 属性的未知资源，验证未登记资源不会触发反序列化异常
        PageDesignDao.Page futureResource = new PageDesignDao.Page("futureModule", 1,
                "{\"fields\":[],\"actions\":[],\"futureExtensionFlag\":true}");
        // 注入包含已登记与未登记资源的混合页面列表
        when(dao.pages()).thenReturn(List.of(registered, salesOrder, futureResource));

        // 触发扩展字段定义注册并捕获回调，复现登录阶段 FieldAccess.catalog() 的真实调用链
        ArgumentCaptor<Supplier<List<FieldAccess.Definition>>> supplierCaptor = ArgumentCaptor.forClass(Supplier.class);
        service.register();
        verify(access).setExtensionDefinitions(supplierCaptor.capture());

        // 执行扩展目录构建并验证不会抛出未知枚举或反序列化异常
        List<FieldAccess.Definition> definitions = assertDoesNotThrow(() -> supplierCaptor.getValue().get());
        // 核对未登记资源既不进入字段目录，也不生成本人关联只读目录
        assertFalse(definitions.stream().anyMatch(d -> "salesOrder".equals(d.resourceCode())
                || "salesOrderRelated".equals(d.resourceCode())
                || "futureModule".equals(d.resourceCode())));
        // 核对已登记款号资源的动态字段、新增填写项及本人关联只读项均完整保留
        assertTrue(definitions.stream().anyMatch(d -> RESOURCE.equals(d.resourceCode()) && KEY.equals(d.fieldCode())));
        assertTrue(definitions.stream().anyMatch(d -> RESOURCE.equals(d.resourceCode()) && (KEY + "_new").equals(d.fieldCode())));
        assertTrue(definitions.stream().anyMatch(d -> (RESOURCE + "Related").equals(d.resourceCode()) && "technologistId".equals(d.fieldCode())));
        assertTrue(definitions.stream().anyMatch(d -> (RESOURCE + "Related").equals(d.resourceCode()) && "ext_456".equals(d.fieldCode())));

        // 授予款号查询与字段查看权，验证存在未登记库记录时运行态 schema 读取保持正常
        grant("product:item:query");
        try {
            when(access.canView(RESOURCE, KEY)).thenReturn(true);
            Schema schema = service.schema(RESOURCE);
            assertEquals(2, schema.revision());
            assertEquals(1, schema.fields().size());
            assertEquals(KEY, schema.fields().getFirst().field().code());
        } finally {
            RequestUtil.remove();
        }
    }
}
