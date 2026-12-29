package com.diluxue.diplus.boot.module.business.product;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.boot.module.business.product.brand.dao.ProductBrandDao;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandAddDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.business.product.brand.domain.vo.ProductBrandVO;
import com.diluxue.diplus.boot.module.business.product.brand.service.impl.ProductBrandServiceImpl;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.query.ProductCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.category.domain.vo.ProductCategoryVO;
import com.diluxue.diplus.boot.module.business.product.category.service.impl.ProductCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.product.color.dao.ProductColorDao;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorAddDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.entity.ProductColorEntity;
import com.diluxue.diplus.boot.module.business.product.color.domain.vo.ProductColorVO;
import com.diluxue.diplus.boot.module.business.product.color.service.impl.ProductColorServiceImpl;
import com.diluxue.diplus.boot.module.business.product.colorcategory.dao.ProductColorCategoryDao;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.vo.ProductColorCategoryVO;
import com.diluxue.diplus.boot.module.business.product.size.dao.ProductSizeDao;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeAddDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import com.diluxue.diplus.boot.module.business.product.size.domain.vo.ProductSizeVO;
import com.diluxue.diplus.boot.module.business.product.size.service.impl.ProductSizeServiceImpl;
import com.diluxue.diplus.boot.module.business.product.sizegroup.dao.ProductSizeGroupDao;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.vo.ProductSizeGroupVO;
import com.diluxue.diplus.boot.module.business.product.style.dao.ProductStyleDao;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleAddDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.entity.ProductStyleEntity;
import com.diluxue.diplus.boot.module.business.product.style.domain.vo.ProductStyleVO;
import com.diluxue.diplus.boot.module.business.product.style.service.impl.ProductStyleServiceImpl;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 直接使用七个档案的 Mapper、授权元数据和业务服务验证范围、并发以及关系约束。
 *
 * @author Codex
 * @since 2026/12/22
 */
class ProductArchiveTest {

    /** 解析交付 XML，检查真实绑定后的 SQL，不连接任何业务库。 */
    private static final MybatisConfiguration CONFIG = new MybatisConfiguration();

    /** 参与作用域验证的真实持久层入口。 */
    private static final List<Class<?>> MAPPERS = List.of(
            ProductCategoryDao.class, ProductStyleDao.class, ProductBrandDao.class,
            ProductColorCategoryDao.class, ProductColorDao.class, ProductSizeGroupDao.class, ProductSizeDao.class);

    /** 授权目录覆盖所有基础档案的输入输出对应关系。 */
    private static final FieldAccess FIELDS = new FieldAccess(
            ProductCategoryVO.class, ProductCategoryAddDTO.class, ProductCategoryUpdateDTO.class,
            ProductStyleVO.class, ProductStyleAddDTO.class, ProductStyleUpdateDTO.class,
            ProductBrandVO.class, ProductBrandAddDTO.class, ProductBrandUpdateDTO.class,
            ProductColorCategoryVO.class, ProductColorCategoryAddDTO.class, ProductColorCategoryUpdateDTO.class,
            ProductColorVO.class, ProductColorAddDTO.class, ProductColorUpdateDTO.class,
            ProductSizeGroupVO.class, ProductSizeGroupAddDTO.class, ProductSizeGroupUpdateDTO.class,
            ProductSizeVO.class, ProductSizeAddDTO.class, ProductSizeUpdateDTO.class);

    /** 普通账号默认只能访问本人建立的记录。 */
    private final ResolvedDataScope self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of());

    /** 用固定行范围替代组织架构查询。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);

    /** 所有业务 Wrapper 均经过真实范围增强。 */
    private final DataScopeOperations scopes = new DataScopeOperations(resolver);

    /** 验证普通账号与超管在字段及额外操作上的区别。 */
    private final AdminRequestUser user = new AdminRequestUser();

    /**
     * 步骤一 -> 初始化全局逻辑删除约定和驼峰映射 -> 步骤二 -> 注册所有交付 Mapper 及其 SQL。
     *
     * @throws IOException Mapper 资源缺失时使测试失败
     */
    @BeforeAll
    static void loadMappings() throws IOException {
        // 初始化真实 Lambda 列映射，避免仅依赖字符串 SQL 检查。
        GlobalConfigUtils.setGlobalConfig(CONFIG, new GlobalConfig().setDbConfig(new GlobalConfig.DbConfig()));
        CONFIG.setMapUnderscoreToCamelCase(true);
        // 分类及品牌删除保护依赖品质方案的真实引用条件。
        com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(CONFIG);
        for (Class<?> mapper : MAPPERS) {
            // 从实际交付位置取对应 XML。
            CONFIG.addMapper(mapper);
            String path = "mapper/business/product/" + mapper.getSimpleName() + ".xml";
            try (InputStream input = Resources.getResourceAsStream(path)) {
                // 使用真实 MyBatis 的动态条件解释器验证分支和参数。
                new XMLMapperBuilder(input, CONFIG, path, CONFIG.getSqlFragments()).parse();
            }
        }
    }

    /** 步骤一 -> 绑定操作者和部门 -> 步骤二 -> 将业务类型解析为本人范围。 */
    @BeforeEach
    void bindUser() {
        // 默认以能够操作全部字段的测试用户验证业务规则。
        user.setId(8L);
        user.setDepartmentId(4L);
        user.setAdministratorFlag(true);
        RequestUtil.setRequestUser(user);
        // 即便开启字段管理权限，行级判断仍实际调用范围组件。
        when(resolver.resolve(any())).thenReturn(self);
    }

    /** 步骤一 -> 移除授权快照和提交痕迹，避免测试之间污染。 */
    @AfterEach
    void clearUser() {
        RequestUtil.remove();
    }

    /** 单独按关键词筛选时，业务 OR 条件必须完整保留并与权限范围分别分组。 */
    @Test
    void groupedKeywordSurvivesDataScope() {
        ProductCategoryQueryDTO query = new ProductCategoryQueryDTO();
        query.setKeyword("分类");
        for (ResolvedDataScope range : List.of(self,
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(4L, 5L)))) {
            when(resolver.resolve(any())).thenReturn(range);
            String sql = scopes.query(query.toWrapper(), DataScopeTypeEnum.PRODUCT_CATEGORY,
                    ProductCategoryEntity::getDepartmentId).getSqlSegment();
            assertTrue(sql.contains("code LIKE") && sql.contains("OR name LIKE"), sql);
            assertFalse(sql.contains("()"), sql);
            assertEquals(range.kind() != ResolvedDataScope.Kind.ALL, sql.contains(") AND (create_by"), sql);
            assertEquals(range.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, sql.contains("department_id IN"), sql);
        }
    }

    /** 步骤一 -> 遍历七组 Mapper 的行锁与变更语句 -> 步骤二 -> 遍历全部范围，缺失或仅有仓库范围时拒绝。 */
    @Test
    void locksAndDeletesRespectEveryScope() {
        // 相同范围在行锁、恢复和逻辑删除时应产生等价条件。
        for (Class<?> mapper : MAPPERS) {
            for (String operation : List.of("lockTarget", "lockDeleted", "changeDeletion")) {
                // 构造命名空间下的真实映射标识。
                var statement = CONFIG.getMappedStatement(mapper.getName() + "." + operation);
                // 数据权限参数缺失必须匹配零行。
                assertTrue(statement.getBoundSql(Map.of()).getSql().contains("1 = 0"));
                for (ResolvedDataScope.Kind kind : ResolvedDataScope.Kind.values()) {
                    // 纯部门和并集两种情况才允许传入非空部门集合。
                    boolean departments = kind == ResolvedDataScope.Kind.DEPARTMENTS
                            || kind == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS;
                    // 即使拥有有效仓库授权，也不能凭它锁定、删除或恢复产品档案。
                    boolean warehouses = kind == ResolvedDataScope.Kind.WAREHOUSES;
                    // 真实动态 SQL 必须把部门和本人条件包含在当前档案条件之内。
                    ResolvedDataScope scope = new ResolvedDataScope(kind, 8L,
                            departments ? List.of(4L, 5L) : List.of(), null, warehouses ? List.of(6L) : List.of());
                    String sql = statement.getBoundSql(Map.of("scope", scope)).getSql().replaceAll("\\s+", " ");
                    assertEquals(departments, sql.contains("t.department_id IN"));
                    assertEquals(kind == ResolvedDataScope.Kind.SELF || kind == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS,
                            sql.contains("t.create_by = ?"));
                    assertEquals(kind == ResolvedDataScope.Kind.NONE || warehouses, sql.contains("1 = 0"), sql);
                    if (operation.equals("changeDeletion")) {
                        // 版本检查和原删除标记都要在实际 SQL 中生效。
                        assertTrue(sql.contains("t.version = t.version + 1"));
                        assertTrue(sql.contains("t.version = ? AND t.deleted != ?"));
                    } else {
                        // 自定义读锁不依赖 MP 自动补充逻辑删除条件。
                        assertTrue(sql.contains("FOR UPDATE"));
                        assertTrue(sql.contains(operation.equals("lockDeleted") ? "t.deleted = 1" : "t.deleted = 0"));
                    }
                }
            }
        }
    }

    /** 步骤一 -> 仅授权颜色名称 -> 步骤二 -> 验证敏感字段和图片别名一起裁剪，不能操作审核状态。 */
    @Test
    void colorFieldGrantFiltersAliasAndRejectsApproval() {
        // 关闭超级管理员豁免，使用字段授权而不是前端隐藏列。
        user.setAdministratorFlag(false);
        UserPermission permission = new UserPermission();
        permission.setFieldPermissions(List.of(new UserPermission.FieldGrant("productColor", "name", true, false)));
        RequestUtil.setPermissionSource(() -> permission);
        // 在局部作用域使用真实 JSON 配置，避免改变其他测试的静态目录。
        try (var ignored = FIELDS.activate()) {
            // 创建安装项目序列化模块的测试映射器。
            Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
            new JsonConfig().customizer().customize(builder);
            ObjectMapper json = builder.build();
            // 即使源对象带文件标识，也不能把图片字段及别名泄漏给无权用户。
            ProductColorVO view = new ProductColorVO();
            view.setId(92000000000000001L);
            view.setImageFileId(7L);
            view.setName("蓝色");
            JsonNode node = json.valueToTree(view);
            assertEquals("92000000000000001", node.path("id").asText());
            assertEquals("蓝色", node.path("name").asText());
            assertFalse(node.has("imageFileId"));
            assertFalse(node.has("imageFile"));
            assertFalse(node.has("approvedFlag"));
        }
        // 独立审核入口不能靠控制器操作权限绕过字段权限。
        ProductColorServiceImpl service = new ProductColorServiceImpl(FIELDS, scopes, resolver, null, null, null, null, null);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> service.updateApproval(new ProductColorUpdateDTO.Approval())).getErrorCode());
    }

    /** 步骤一 -> 模拟修改分类挂到其子级 -> 步骤二 -> 验证循环和旧版本均在写入之前拒绝。 */
    @Test
    void movingCategoryCannotCreateCycleOrOverrideNewerVersion() {
        // 主分类与下级分类的真实归属以锁后状态为准。
        ProductCategoryDao dao = mock(ProductCategoryDao.class);
        ProductCategoryServiceImpl service = new ProductCategoryServiceImpl(FIELDS, scopes, resolver, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ProductCategoryEntity parent = category(10L, 0);
        ProductCategoryEntity child = category(11L, 1);
        child.setParentId(10L);
        when(dao.lockTarget(10L, self)).thenReturn(parent);
        when(dao.lockTarget(11L, self)).thenReturn(child);
        // 只合并明确提交的父级标识。
        ProductCategoryUpdateDTO input = new ProductCategoryUpdateDTO();
        input.setId(10L);
        input.setParentId(11L);
        input.setVersion(1);
        RequestUtil.recordSubmittedProperties(input, Set.of("parentId"));
        assertEquals(UserErrorCode.PARAM_ERROR, assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
        // 过期版本不进入关系锁和实际写入。
        input.setVersion(0);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
        verify(dao, never()).update(any(), any());
    }

    /** 步骤一 -> 以一组同序分类上移第二条 -> 步骤二 -> 核对实际更新覆盖的最小区间和创建人约束。 */
    @Test
    void tiedSiblingOrderingDoesNotTouchDistantRows() {
        // 前两条排序号相同，第三条留有足够空档。
        ProductCategoryDao dao = mock(ProductCategoryDao.class);
        ProductCategoryServiceImpl service = new ProductCategoryServiceImpl(FIELDS, scopes, resolver, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ProductCategoryEntity first = category(10L, 0);
        ProductCategoryEntity target = category(11L, 0);
        when(dao.lockTarget(11L, self)).thenReturn(target);
        when(dao.lockSiblings(null, self)).thenReturn(new ArrayList<>(List.of(first, target, category(12L, 20))));
        when(dao.update(any(), any())).thenReturn(1);
        // 以真实位置操作对象执行上移。
        ProductCategoryUpdateDTO.Position input = new ProductCategoryUpdateDTO.Position();
        input.setId(11L);
        input.setVersion(1);
        input.setDirection("up");
        service.updatePosition(input);
        // 第二条无需改值，只把旧第一条移至它之后，不重写远端序号。
        verify(dao).update(argThat(row -> row.getVersion() == 1), argThat(update ->
                update.getSqlSet().contains("sort_order") && update.getSqlSegment().contains("create_by")));
    }

    /**
     * 步骤一 -> 以合成主键、初始版本和排序生成分类，供级联与调序验证。
     *
     * @param id 合成分类标识
     * @param sort 档案原排序
     * @return 可被锁定查询返回的行
     */
    private ProductCategoryEntity category(long id, int sort) {
        // 所有测试行从相同的确定版本开始。
        ProductCategoryEntity row = new ProductCategoryEntity();
        row.setId(id);
        row.setVersion(1);
        row.setSortOrder(sort);
        return row;
    }

    /** 步骤一 -> 模拟生效品牌存在启用 SKU -> 步骤二 -> 禁止停用或删除被引用的品牌。 */
    @Test
    void activeBrandDependencyPreventsDisableAndDeletion() {
        // 禁用和删除分别检查在用规格与所有引用。
        ProductBrandDao dao = mock(ProductBrandDao.class);
        ProductBrandServiceImpl service = new ProductBrandServiceImpl(FIELDS, scopes, resolver, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ProductBrandEntity brand = new ProductBrandEntity();
        brand.setId(6L);
        brand.setDisabledFlag(false);
        brand.setVersion(0);
        when(dao.lockTarget(6L, self)).thenReturn(brand);
        when(dao.hasEnabledSku(6L)).thenReturn(true);
        when(dao.hasReferences(6L)).thenReturn(true);
        // 尝试将启用品牌停用。
        ProductBrandUpdateDTO.Status status = new ProductBrandUpdateDTO.Status();
        status.setId(6L);
        status.setVersion(0);
        status.setDisabledFlag(true);
        assertThrows(BusinessException.class, () -> service.updateStatus(status));
        // 尝试直接删除存在关联的品牌。
        ProductBrandUpdateDTO deletion = new ProductBrandUpdateDTO();
        deletion.setId(6L);
        deletion.setVersion(0);
        assertThrows(BusinessException.class, () -> service.delete(deletion));
        verify(dao, never()).changeDeletion(any(), eq(true), any());
        verify(dao, never()).update(any(), any());
    }

    /** 步骤一 -> 同一工时仅改变小数位数 -> 步骤二 -> 明确改为零并清空备注，验证只写入这两列。 */
    @Test
    void styleUpdateDistinguishesZeroClearAndOmission() {
        // 定义原本的精确小数及备注。
        ProductStyleDao dao = mock(ProductStyleDao.class);
        ProductStyleServiceImpl service = new ProductStyleServiceImpl(FIELDS, scopes, resolver);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ProductStyleEntity current = new ProductStyleEntity();
        current.setId(15L);
        current.setName("  夏季  ");
        current.setWorkMinutes(new BigDecimal("15.0000"));
        current.setRemark("原备注");
        current.setVersion(1);
        when(dao.lockTarget(15L, self)).thenReturn(current);
        when(dao.update(any(), any())).thenReturn(1);
        // 只有数值变化才更新，未提交名称保持原样。
        ProductStyleUpdateDTO input = new ProductStyleUpdateDTO();
        input.setId(15L);
        input.setVersion(1);
        input.setWorkMinutes(new BigDecimal("15"));
        RequestUtil.recordSubmittedProperties(input, Set.of("workMinutes"));
        service.update(input);
        verify(dao, never()).update(any(), any());
        // 零值和显式清空均是实质变更。
        input.setWorkMinutes(BigDecimal.ZERO);
        input.setRemark(" ");
        RequestUtil.recordSubmittedProperties(input, Set.of("workMinutes", "remark"));
        service.update(input);
        verify(dao).update(any(), argThat(update -> update.getSqlSet().contains("work_minutes")
                && update.getSqlSet().contains("remark") && !update.getSqlSet().contains("name")));
    }

    /** 混合编辑只推进一个版本，越权动态字段由专用校验器拒绝，固定字段不能先行落库。 */
    @Test
    void styleMixedUpdateUsesLockedIdentityAndChecksDynamicValuesBeforeWriting() {
        // 锁定行已有版本和不同的基准工时。
        var dao = mock(ProductStyleDao.class);
        var service = new ProductStyleServiceImpl(FIELDS, scopes, resolver);
        var design = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "pageFields", design);
        var current = new ProductStyleEntity();
        current.setId(15L);
        current.setVersion(1);
        current.setName("夏季");
        current.setWorkMinutes(BigDecimal.TEN);
        when(dao.lockTarget(15L, self)).thenReturn(current);
        when(dao.update(any(), any())).thenReturn(1);
        // 扩展容器是权限目录外的增量补丁，单独授权，值不允许穿透至普通字段。
        var input = new ProductStyleUpdateDTO();
        input.setId(15L);
        input.setVersion(1);
        input.setWorkMinutes(BigDecimal.ZERO);
        input.setExtensions(Map.of("ext_1", List.of("0.00000011")));
        RequestUtil.recordSubmittedProperties(input, Set.of("workMinutes", "extensions"));
        when(design.save("productStyle", 15L, input.getExtensions(), false))
                .thenThrow(new BusinessException(UserErrorCode.NO_PERMISSION)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.update(input));
        verify(dao, never()).update(any(), any());
        service.update(input);
        verify(dao).update(any(), argThat(w -> w.getSqlSet().contains("work_minutes")));
    }

    /** 步骤一 -> 只有分组字段修改权 -> 步骤二 -> 验证无移组操作权时不能通过编辑变更组。 */
    @Test
    void sizeMoveRequiresSeparatePermission() {
        // 赋予字段修改但不授予移组功能。
        user.setAdministratorFlag(false);
        UserPermission grants = new UserPermission();
        grants.setFieldPermissions(List.of(new UserPermission.FieldGrant("productSize", "groupId", true, true)));
        grants.setPermissionList(List.of("product:sizeGroup:update"));
        RequestUtil.setPermissionSource(() -> grants);
        // 修改有效尺码行，确保拒绝发生在新组写入之前。
        ProductSizeDao dao = mock(ProductSizeDao.class);
        ProductSizeServiceImpl service = new ProductSizeServiceImpl(FIELDS, scopes, resolver, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ProductSizeEntity row = new ProductSizeEntity();
        row.setId(21L);
        row.setGroupId(1L);
        row.setVersion(1);
        when(dao.lockTarget(21L, self)).thenReturn(row);
        ProductSizeUpdateDTO input = new ProductSizeUpdateDTO();
        input.setId(21L);
        input.setGroupId(2L);
        input.setVersion(1);
        RequestUtil.recordSubmittedProperties(input, Set.of("groupId"));
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
        verify(dao, never()).update(any(), any());
    }

    /** 步骤一 -> 尝试向不可见的指定部门范围建档 -> 步骤二 -> 拒绝越界，再验证当前部门作为唯一归属。 */
    @Test
    void creationUsesServerSideDepartment() {
        // 固定真实的登录部门为 4，范围仅允许部门 9。
        ProductStyleDao dao = mock(ProductStyleDao.class);
        ProductStyleServiceImpl service = new ProductStyleServiceImpl(FIELDS, scopes, resolver);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(9L)));
        // 客户端新增资料不含部门字段，不允许创建到他人部门。
        ProductStyleAddDTO input = new ProductStyleAddDTO();
        input.setName("  夏装  ");
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.create(input)).getErrorCode());
        verify(dao, never()).insert(any(ProductStyleEntity.class));
        // 本人范围允许创建，模拟框架分配超出 JS 安全整数范围的雪花主键。
        when(resolver.resolve(any())).thenReturn(self);
        when(dao.insert(any(ProductStyleEntity.class))).thenAnswer(call -> {
            // 核对真实归属、文字规范及主键来源。
            ProductStyleEntity created = call.getArgument(0);
            assertEquals(4L, created.getDepartmentId());
            assertEquals("夏装", created.getName());
            created.setId(91000000000000001L);
            return 1;
        });
        assertEquals("91000000000000001", service.create(input));
    }

    /** 步骤一 -> 按原键找回逻辑删除记录 -> 步骤二 -> 校验恢复沿用历史主键并按新版本合并。 */
    @Test
    void restorationPreservesIdentityAndUsesFreshVersion() {
        // 模拟同名历史风格，原备注不在本次提交范围内。
        ProductStyleDao dao = mock(ProductStyleDao.class);
        ProductStyleServiceImpl service = new ProductStyleServiceImpl(FIELDS, scopes, resolver);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ProductStyleEntity archived = new ProductStyleEntity();
        archived.setId(84L);
        archived.setVersion(2);
        ProductStyleEntity restored = new ProductStyleEntity();
        restored.setId(84L);
        restored.setVersion(3);
        restored.setName("童装");
        restored.setRemark("不展示的历史备注");
        when(dao.lockDeleted(any(), eq(self))).thenReturn(archived);
        when(dao.changeDeletion(archived, false, self)).thenReturn(1);
        when(dao.lockTarget(84L, self)).thenReturn(restored);
        when(dao.update(any(), any())).thenReturn(1);
        // 对已存在的对象只追加本次明确填写的工时。
        ProductStyleAddDTO input = new ProductStyleAddDTO();
        input.setName("童装");
        input.setWorkMinutes(new BigDecimal("3.25"));
        RequestUtil.recordSubmittedProperties(input, Set.of("name", "workMinutes"));
        assertEquals("84", service.create(input));
        verify(dao, never()).insert(any(ProductStyleEntity.class));
        verify(dao).update(argThat(row -> row.getVersion() == 3), argThat(update ->
                update.getSqlSet().contains("work_minutes") && !update.getSqlSet().contains("remark")));
    }

    /** 步骤一 -> 尝试变更已审核颜色并确认被拒 -> 步骤二 -> 撤审必须在一个受控更新中清空全部审核属性。 */
    @Test
    void approvedColorMustBeReopenedBeforeEditing() {
        // 直接调用业务服务，避免测试仅验证界面按钮状态。
        ProductColorDao dao = mock(ProductColorDao.class);
        ProductColorServiceImpl service = new ProductColorServiceImpl(FIELDS, scopes, resolver, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ProductColorEntity row = new ProductColorEntity();
        row.setId(35L);
        row.setApprovedFlag(true);
        row.setVersion(5);
        when(dao.lockTarget(35L, self)).thenReturn(row);
        when(dao.update(any(), any())).thenReturn(1);
        // 已审核内容不可直接编辑。
        ProductColorUpdateDTO edit = new ProductColorUpdateDTO();
        edit.setId(35L);
        edit.setVersion(5);
        edit.setName("深蓝");
        RequestUtil.recordSubmittedProperties(edit, Set.of("name"));
        assertThrows(BusinessException.class, () -> service.update(edit));
        verify(dao, never()).update(any(), any());
        // 独立撤审入口必须同时检查旧状态并清空审核人和审核时间。
        ProductColorUpdateDTO.Approval approval = new ProductColorUpdateDTO.Approval();
        approval.setId(35L);
        approval.setVersion(5);
        approval.setApprovedFlag(false);
        service.updateApproval(approval);
        verify(dao).update(argThat(entity -> entity.getVersion() == 5), argThat(update ->
                update.getSqlSegment().contains("approved_flag") && update.getSqlSet().contains("approved_by")
                        && update.getSqlSet().contains("approved_time") && update.getSqlSet().contains("approved_flag")));
    }
}
