package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.order.domain.vo.TradeOrderVO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.vo.ProductBrandVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 业务端的公司外观必须与可见字段、人员目录以及工作簿列同步收窄。 */
class PageDesignRuntimeScopeTest {
    /** 普通成员的品牌查询入口，不持有设计或导出操作。 */
    private static final String BRAND = "productBrand";
    /** 演练样本只使用内存中的模拟字段与规则，不依赖历史记录或开发库。 */
    private final PageDesignDao dao = mock(PageDesignDao.class);

    /**
     * 步骤一 -> 清空测试的单次权限源 -> 步骤二 -> 清理线程登录态，防止影响下一用例。
     */
    @AfterEach
    void clearIdentity() {
        // 解除本例的字段授权和当前操作员。
        RequestUtil.setPermissionSource(null);
        RequestUtil.setRequestUser(null);
    }

    /**
     * 步骤一 -> 用调用方指定的字段注册表装配服务 -> 步骤二 -> 暴露当前测试布局，注册动态字段目录。
     *
     * @param access 本例使用的字段授权来源
     * @param layout 合成的公司配置原文
     * @return 仅使用模拟存储和消息协作对象的服务
     */
    private PageDesignService service(FieldAccess access, String layout) {
        // 使用品牌发布版，并附加一个本版本不可识别的资源，验证不会解码未知方案。
        when(dao.pages()).thenReturn(List.of(new PageDesignDao.Page(BRAND, 38, layout),
                new PageDesignDao.Page("futureSource", 1, "not-a-layout")));
        // 不启动应用或连接数据库，直接使用真实的设计服务逻辑。
        var service = new PageDesignService(dao, access, mock(SnowflakeIdGenerator.class), mock(PageNotifications.class));
        // 注册表按当前请求读取本例发布稿。
        service.register();
        return service;
    }

    /**
     * 步骤一 -> 装配查询与指定字段查看权 -> 步骤二 -> 安装当前测试权限源，模拟同一原稿的不同读取身份。
     *
     * @param columns 当前身份显式获得的品牌查看键
     */
    private void authorize(String... columns) {
        // 只授权品牌查询，动态人员仍需单独授予人员查询和姓名查看。
        var rights = new UserPermission();
        // 维持品牌入口权限不变，只切换本批字段。
        rights.setPermissionList(List.of("product:brand:query"));
        // 只有精确的业务字段有查看权，不授修改权限。
        rights.setFieldPermissions(Arrays.stream(columns).map(key ->
                new UserPermission.FieldGrant(BRAND, key, true, false)).toList());
        // 每次 schema 都须重新核验。
        RequestUtil.setPermissionSource(() -> rights);
    }

    /**
     * 步骤一 -> 发布无预设和流程的共享布局 -> 步骤二 -> 以仅有编码和名称的身份读取 ->
     * 步骤三 -> 同请求切换字段权并撤销，逐次核验显示名映射、动态列与原有公司隐藏。
     *
     * @throws Exception JSON 序列化或响应字段断言异常
     */
    @Test
    void plainLayoutKeepsOnlyPermittedKeysAndRegisteredDisplayNames() throws Exception {
        // 真实的品牌输出声明把 createByName 映射到 createBy，未知键和主键均不能据此获权。
        var service = service(new FieldAccess(ProductBrandVO.class), """
                {"fields":[
                  {"code":"ext_101","name":"动态列","kind":"TEXT","anchor":"record","active":true,"inList":true},
                  {"code":"ext_102","name":"历史列","kind":"TEXT","anchor":"record","active":false,"inList":true},
                  {"code":"ext_103","name":"负责人","kind":"USERS","anchor":"record","active":true,"inList":true}
                ],"actions":[],"appearance":{
                  "order":["createByName","code","ext_101","name","ext_102","updateByName","ext_103",
                           "remark","sortOrder","grossMarginRate","nameEn","nameTw","nameJa","nameVi","disabledFlag","tianxinCode"],
                  "hidden":["ext_101","ext_102","ext_103","updateByName","remark","id","unknownName","ext_101_new"],
                  "formHidden":["remark","ext_101","ext_102","ext_103","missing"],"buttons":[]
                }}
                """);
        // 同一请求缓存设计稿，换权后仍须使用当前身份重新计算外观。
        var previous = RequestContextHolder.getRequestAttributes();
        try {
            // 在一次模拟请求中复用发布稿缓存。
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
            // 只授予编码、名称以及某列的新增填写，不得带出该列的查看键。
            authorize("code", "name", "ext_101_new");
            // 该页面没有附加规则、流程或默认条件。
            var first = service.schema(BRAND);
            // 保留获权列的相对顺序。
            assertEquals(List.of("code", "name"), first.appearance().order());
            assertTrue(first.fields().isEmpty());
            assertTrue(first.appearance().hidden().isEmpty());
            assertTrue(first.appearance().formHidden().isEmpty());
            // 实际 JSON 中也不应出现其他字段键。
            var wire = new ObjectMapper().writeValueAsString(first);
            assertFalse(wire.contains("ext_") || wire.contains("createByName") || wire.contains("grossMarginRate"));
            // 已授权但已停用、人员条件不全的字段仍需排除。
            authorize("createBy", "code", "ext_101", "ext_102", "ext_103", "unknownName");
            // 工作簿报表依旧使用公司隐藏结果，不能因过滤其他列而重新开放。
            var second = service.schema(BRAND);
            assertEquals(List.of("createByName", "code", "ext_101"), second.appearance().order());
            assertEquals(List.of("ext_101"), second.appearance().hidden());
            assertEquals(List.of("ext_101"), second.appearance().formHidden());
            assertEquals(List.of("ext_101"), second.fields().stream().map(item -> item.field().code()).toList());
            assertTrue(PageWorkbook.reportColumns(second).isEmpty());
            // 撤回原权限，改授更新人，确保未复用前次的字段集合。
            authorize("updateBy", "remark");
            // 各清单均以其自身的原顺序为准。
            var last = service.schema(BRAND).appearance();
            assertEquals(List.of("updateByName", "remark"), last.order());
            assertEquals(List.of("updateByName", "remark"), last.hidden());
            assertEquals(List.of("remark"), last.formHidden());
            // 本次只读核验，未改原稿缓存，未发生二次布局读取。
            verify(dao, times(1)).pages();
        } finally {
            // 归还此前线程的请求环境。
            RequestContextHolder.setRequestAttributes(previous);
        }
    }

    /**
     * 步骤一 -> 在同一发布稿下核对仅编码、空授权及同名外资源授权 ->
     * 步骤二 -> 仅授真实审计字段，核对已注册的输出键 -> 步骤三 -> 撤权并验证列表及详情隐藏键同步收回。
     */
    @Test
    void codeOnlyEmptyAndCrossResourceGrantsNeverRestoreDisplayAliases() {
        // 同一审计字段的展示名必须取自受控输出声明，不能靠名称后缀反推。
        var service = service(new FieldAccess(ProductBrandVO.class), """
                {"fields":[],"actions":[],"appearance":{
                 "order":["code","name","createByName","createByDisplayName","updateByName","createBy","ext_900"],
                 "hidden":["createByName","updateByName"],"formHidden":["createBy","updateBy"],"buttons":[]}}
                """);
        // 模拟历史回看用户只能查看编码。
        authorize("code");
        assertEquals(List.of("code"), service.schema(BRAND).appearance().order());
        // 只授另一个资源的创建人和当前资源的未登记名，均不能代表目标字段。
        var other = new UserPermission();
        other.setPermissionList(List.of("product:brand:query"));
        other.setFieldPermissions(List.of(new UserPermission.FieldGrant("productItem", "createBy", true, false),
                new UserPermission.FieldGrant(BRAND, "createByName", true, false)));
        RequestUtil.setPermissionSource(() -> other);
        assertTrue(service.schema(BRAND).appearance().order().isEmpty());
        // 原角色或个人授权合成的创建人查看权只允许“创建人”和已登记映射键。
        authorize("createBy");
        var allowed = service.schema(BRAND).appearance();
        assertEquals(List.of("createByName", "createBy"), allowed.order());
        assertEquals(List.of("createByName"), allowed.hidden());
        assertEquals(List.of("createBy"), allowed.formHidden());
        // 清空授权后再次回读，不保留前一轮的别名和列键。
        authorize();
        var cleared = service.schema(BRAND).appearance();
        assertTrue(cleared.order().isEmpty());
        assertTrue(cleared.hidden().isEmpty());
        assertTrue(cleared.formHidden().isEmpty());
    }

    /**
     * 步骤一 -> 以生产订单读取共用订单模型 -> 步骤二 -> 只授采购字段时不能显示生产订单映射 ->
     * 步骤三 -> 授予生产订单原字段，核对公司隐藏和列序，撤回后重新收窄。
     */
    @Test
    void sharedOrderModelKeepsDisplayAliasesOnlyWithTargetGrants() {
        // 通用布局入口直接指定生产订单，当前请求没有选择非默认的共用模型。
        var access = new FieldAccess(List.of(new FieldAccess.Variant("fabricPurchase", "productionOrder",
                "生产订单", () -> false, Set.of("contractTitleId"))), TradeOrderVO.class);
        // 公司顺序包含采购专属列和生产订单仍会用到的审计列。
        when(dao.pages()).thenReturn(List.of(new PageDesignDao.Page("productionOrder", 1, """
                {"fields":[],"actions":[],"appearance":{
                  "order":["createByName","contractTitleName","updateByName"],
                  "hidden":["createByName","contractTitleName"],"formHidden":[],"buttons":[]}}
                """)));
        // 用真实页面投影核对共用模型别名，所有发布数据只在本例内存中存在。
        var service = new PageDesignService(dao, access, mock(SnowflakeIdGenerator.class), mock(PageNotifications.class));
        service.register();
        // 面料采购单的创建人权限、生产订单中未登记的合同抬头都不能放行对应列。
        var rights = new UserPermission();
        rights.setPermissionList(List.of("order:productionorder:query"));
        rights.setFieldPermissions(List.of(new UserPermission.FieldGrant("fabricPurchase", "createBy", true, false),
                new UserPermission.FieldGrant("productionOrder", "contractTitleId", true, false)));
        RequestUtil.setPermissionSource(() -> rights);
        assertTrue(service.schema("productionOrder").appearance().order().isEmpty());
        // 目标授权保留登记的显示名及原有隐藏要求，不能带出另一个审计列。
        rights.setFieldPermissions(List.of(new UserPermission.FieldGrant("productionOrder", "createBy", true, false)));
        var appearance = service.schema("productionOrder").appearance();
        assertEquals(List.of("createByName"), appearance.order());
        assertEquals(List.of("createByName"), appearance.hidden());
        assertFalse(access.canViewMappedColumn("fabricPurchase", "createByName"));
        // 撤回目标字段后，本轮布局不能继续返回历史隐藏项。
        rights.setFieldPermissions(List.of());
        assertTrue(service.schema("productionOrder").appearance().hidden().isEmpty());
    }

    /**
     * 步骤一 -> 设置公司必填、仅前端校验与合法按钮名称 -> 步骤二 -> 读取部分字段权限下的布局 ->
     * 步骤三 -> 验证规则与字段权限同步，按钮提示保留，流程绑定目标和越权字段均不泄露。
     *
     * @throws Exception 运行态结构无法序列化
     */
    @Test
    void additionalRulesFollowTheirFixedFieldsWithoutRemovingButtonHints() throws Exception {
        // “保存”与“导入”是动作标识，不能错误地按字段授权剔除。
        var service = service(new FieldAccess(ProductBrandVO.class), """
                {"fields":[],"actions":[],"appearance":{
                  "order":["remark","code","missing"],"hidden":[],"formHidden":[],
                  "requiredFields":["remark","name"],"clientOnlyFields":["remark","name"],
                  "buttons":["导入"],"aliases":{"详情·保存":"确认保存"},
                  "flows":{"列表·独立发送":{"kind":"WEBHOOK","hook":"never-return-target","trigger":"manual"}},
                  "valueRules":{"remark":{"kind":"TEXT","pattern":"do-not-return"},"name":{"kind":"TEXT"}}
                }}
                """);
        // 未授备注及其规则。
        authorize("name", "code");
        // 按业务端实际结构读回。
        var visible = service.schema(BRAND).appearance();
        assertEquals(List.of("code"), visible.order());
        assertEquals(List.of("name"), visible.requiredFields());
        assertEquals(List.of("name"), visible.clientOnlyFields());
        assertEquals(List.of("name"), List.copyOf(visible.valueRules().keySet()));
        assertEquals(List.of("导入"), visible.buttons());
        assertEquals(Map.of("详情·保存", "确认保存"), visible.aliases());
        assertEquals("", visible.flows().get("列表·独立发送").hook());
        // 字段键和流程目标不能经其它属性回流。
        var wire = new ObjectMapper().writeValueAsString(visible);
        assertFalse(wire.contains("remark") || wire.contains("never-return-target"));
    }

    /**
     * 步骤一 -> 允许多人字段、姓名和员工查询 -> 步骤二 -> 撤姓名、复授、再撤目录 ->
     * 步骤三 -> 对比原生筛选、布局与列表可导出列，均以本次实际可见字段为准。
     */
    @Test
    void employeeDirectoryAndNameRevocationAlsoRemoveLayoutAndFilterKeys() {
        // 员工目录和实际数据范围各自受控，保留字段权限也不能替代姓名读取。
        var access = mock(FieldAccess.class);
        // 模拟已启用的可搜索多人列。
        var service = service(access, """
                {"fields":[{"code":"ext_310","name":"跟单","kind":"USERS","anchor":"record","active":true,
                 "inList":true,"searchable":true}],"actions":[],"appearance":{
                 "order":["ext_310"],"hidden":[],"formHidden":["ext_310"],"buttons":[],
                 "preset":{"pins":["ext_310"],"values":{},"base":{}}}}
                """);
        // 查看人允许读取本人的姓名，且多人字段在四次读取中始终具有原字段权。
        var resolver = mock(DataScopeResolver.class);
        // 仅为本例注入数据范围组件。
        ReflectionTestUtils.setField(service, "staffResolver", resolver);
        // 目录中只有当前测试账号。
        when(resolver.employeeNameScope()).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 17L, List.of()));
        when(dao.staff(any())).thenReturn(List.of(new PageDesignDao.Choice("17", "仅本批", "仅本批")));
        when(access.canView(BRAND, "ext_310")).thenReturn(true);
        // 菜单变更与姓名权变更分开核验。
        var rights = new UserPermission();
        RequestUtil.setPermissionSource(() -> rights);
        // 每次仅改变一项条件，检查页面顺序、表单显隐、固定栏及报表列的一致性。
        for (int index = 0; index < 4; index++) {
            // 第二次撤回姓名，第四次撤回人员目录。
            rights.setPermissionList(index == 3 ? List.of("product:brand:query")
                    : List.of("product:brand:query", "system:user:query"));
            when(access.canView("systemUser", "realName")).thenReturn(index != 1);
            // 第一次授权及第三次复授权允许显示字段。
            var expected = index % 2 == 0 ? List.of("ext_310") : List.<String>of();
            // 运行态每次均按当前身份组装。
            var view = service.schema(BRAND);
            assertEquals(expected, view.appearance().order());
            assertEquals(expected, view.appearance().formHidden());
            assertEquals(expected, view.appearance().preset().pins());
            assertEquals(expected, PageWorkbook.reportColumns(view).stream().map(item -> item.field().code()).toList());
        }
    }

    /**
     * 步骤一 -> 用平台管理员读取带停用定义和未知键的布局 -> 步骤二 -> 核对业务响应不补回失效字段 ->
     * 步骤三 -> 重新读取设计器原稿，确认没有覆盖公司配置。
     */
    @Test
    void designRemainsIntactWhileBusinessSchemaRejectsUnknownAndInactiveKeys() {
        // 管理员仍只能在运行时看到当前版本注册且启用的字段。
        var service = service(new FieldAccess(ProductBrandVO.class), """
                {"fields":[{"code":"ext_901","name":"停用列","kind":"TEXT","anchor":"record","active":false}],
                 "actions":[],"appearance":{"order":["name","ext_901","missing","id"],"hidden":["ext_901"],
                  "formHidden":[],"buttons":[]}}
                """);
        // 模拟管理员会话，无需任何实际账号或外连。
        var admin = mock(RequestUser.class);
        when(admin.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(admin);
        // 设计端的历史定义不参与普通业务呈现。
        assertEquals(List.of("name"), service.schema(BRAND).appearance().order());
        // 设计器需要保留原停用项、原列序和未知旧键。
        var original = service.design(BRAND).page();
        assertEquals(List.of("name", "ext_901", "missing", "id"), original.appearance().order());
        assertEquals(List.of("ext_901"), original.appearance().hidden());
        assertEquals(38, original.revision());
    }
}
