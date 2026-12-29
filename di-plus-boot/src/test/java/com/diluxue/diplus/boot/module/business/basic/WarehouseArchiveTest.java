package com.diluxue.diplus.boot.module.business.basic;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import cn.dev33.satoken.stp.StpLogic;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.location.controller.admin.BasicLocationController;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationAddDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.dto.BasicLocationUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationService;
import com.diluxue.diplus.boot.module.business.basic.location.service.impl.BasicLocationServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseQualityEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseAddDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.BasicWarehouseUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.impl.BasicWarehouseServiceImpl;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.role.service.RoleDataScopeService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 仓库、库位字段授权、目标选择和整批动作。
 * @author lzl
 */
class WarehouseArchiveTest {

    /** 注册实际目录，并为每个用例隔离当前用户。 */
    private final FieldAccess fields = MvcConfig.fieldAccess();
    private final BasicWarehouseDao warehouses = mock(BasicWarehouseDao.class);
    private final BasicLocationDao locations = mock(BasicLocationDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    /** 安装真实字段目录，隔离外部登录与授权存储。 */
    @BeforeEach
    void login() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(warehouses.lockRoot()).thenReturn(1L);
    }

    /** 清理当前线程权限。 */
    @AfterEach
    void logout() {
        RequestUtil.remove();
    }

    /** 真实目录中只对人工操作字段授予编辑权限。 */
    @Test
    void catalogAndAudit() throws Exception {
        assertTrue(fields.isInputType(BasicWarehouseAddDTO.class));
        assertTrue(fields.isInputType(BasicLocationUpdateDTO.class));
        assertTrue(fields.definition("basicLocation", "customerIds").editable());
        assertTrue(fields.definition("basicWarehouse", "isAutoAllot").editable());
        assertFalse(fields.definition("basicWarehouse", "createTime").editable());
        var create = BasicWarehouseServiceImpl.class.getMethod("create", BasicWarehouseAddDTO.class);
        assertEquals("#result", create.getAnnotation(DataChangeAudit.class).targetDataId());
        var delete = BasicLocationServiceImpl.class.getMethod("deletePrepared", BasicLocationEntity.class);
        assertEquals("#row.id", delete.getAnnotation(DataChangeAudit.class).targetDataId());
    }

    /** 同一类型目录控制手工选择与导入。 */
    @Test
    void typesAndEligibility() {
        assertEquals(21, WarehouseTypeEnum.values().length);
        assertEquals(5, WarehouseQualityEnum.values().length);
        for (int code = 1; code <= 21; code++) {
            var type = WarehouseTypeEnum.of(code);
            assertEquals(List.of(1, 9, 18, 19).contains(code), type.customerTarget());
            assertEquals(List.of(1, 3, 9).contains(code), type.transferTarget());
            assertEquals(List.of(3, 4).contains(code), type.multipleReceipts());
        }
    }

    /** 按真实新增模型检查长度、文本外部编号和允许零的整数。 */
    @Test
    void inputBoundaries() {
        var warehouse = new BasicWarehouseAddDTO();
        warehouse.setParentId(1L);
        warehouse.setName("仓".repeat(160));
        warehouse.setOracleNsErpId("00001-A");
        warehouse.setHeavyGoodsMaxLayerNo(0);
        assertTrue(validator.validate(warehouse).isEmpty());
        warehouse.setName("仓".repeat(161));
        assertFalse(validator.validate(warehouse).isEmpty());
        var location = new BasicLocationAddDTO();
        location.setWarehouseId(2L);
        location.setName("位".repeat(100));
        location.setLayerHeight(0);
        assertTrue(validator.validate(location).isEmpty());
        location.setLayerHeight(-1);
        location.setName("位".repeat(101));
        assertEquals(2, validator.validate(location).size());
        String two = ReflectionTestUtils.invokeMethod(BasicLocationServiceImpl.class, "naturalKey", "A2");
        String ten = ReflectionTestUtils.invokeMethod(BasicLocationServiceImpl.class, "naturalKey", "A10");
        assertTrue(two.compareTo(ten) < 0);
    }

    /** 明确要求停用必须拦截，不影响其他无权字段的常规跳过。 */
    @Test
    void explicitDisableCannotBecomeEnabled() throws Exception {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grant = new UserPermission();
        grant.setFieldPermissions(List.of(new UserPermission.FieldGrant("basicLocation", "name", true, true),
                new UserPermission.FieldGrant("basicLocation", "warehouseId", true, true)));
        RequestUtil.setPermissionSource(() -> grant);
        var method = BasicLocationController.class.getMethod("create", BasicLocationAddDTO.class);
        var parameter = new MethodParameter(method, 0);
        var advice = new FieldRequestAdvice(fields, new ObjectMapper());
        var denied = new MockHttpInputMessage("{\"enabled\":false}".getBytes(StandardCharsets.UTF_8));
        var failure = assertThrows(BusinessException.class, () -> advice.beforeBodyRead(denied, parameter,
                BasicLocationAddDTO.class, MappingJackson2HttpMessageConverter.class));
        assertEquals("缺少字段修改权限：" + fields.definition("basicLocation", "enabled").fieldName(), failure.getMessage());
        var ignored = new MockHttpInputMessage("{\"enabled\":true,\"shelfNo\":7}".getBytes(StandardCharsets.UTF_8));
        var result = advice.beforeBodyRead(ignored, parameter, BasicLocationAddDTO.class, MappingJackson2HttpMessageConverter.class);
        assertEquals("{}", new String(result.getBody().readAllBytes(), StandardCharsets.UTF_8));
    }

    /** 真实服务执行批处理，只将 DAO 与审计代理替换为隔离测试对象。 */
    static BasicLocationServiceImpl locationService(BasicWarehouseDao owners, BasicLocationDao rows,
                                                     DataScopeResolver scopes, FieldAccess access,
                                                     BasicLocationService proxy) {
        ObjectProvider<BasicLocationService> self = mock(ObjectProvider.class);
        when(self.getObject()).thenReturn(proxy);
        var service = new BasicLocationServiceImpl(self, access, scopes, null, null, null, null, null, owners, null, null);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", rows);
        return service;
    }

    /** 重复、过期、已移仓、越权、仍被引用均不能产生部分删除。 */
    @Test
    void invalidBatchNeverStartsDeletion() {
        var proxy = mock(BasicLocationService.class);
        var service = locationService(warehouses, locations, resolver, fields, proxy);
        var input = new BasicLocationUpdateDTO();
        input.setWarehouseId(2L);
        var first = new BasicLocationUpdateDTO.Row(3L, 1);
        input.setRows(List.of(first, first));
        assertEquals("请勿重复选择同一库位",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        input.setRows(List.of(first, new BasicLocationUpdateDTO.Row(4L, 1)));
        var a = new BasicLocationEntity();
        a.setId(3L);
        a.setVersion(1);
        a.setWarehouseId(2L);
        var b = new BasicLocationEntity();
        b.setId(4L);
        b.setVersion(2);
        b.setWarehouseId(2L);
        when(locations.lockByIds(List.of(3L, 4L))).thenReturn(List.of(a, b));
        assertEquals("记录已变更，请刷新后核对",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        b.setVersion(1);
        b.setWarehouseId(5L);
        assertEquals("记录已变更，请刷新后核对",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        b.setWarehouseId(2L);
        when(locations.referenced(4L)).thenReturn(true);
        assertEquals("库位仍被调入仓库或物料货位引用",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        verifyNoInteractions(proxy);
        when(locations.referenced(4L)).thenReturn(false);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,
                1L, List.of(), null, List.of(9L)));
        assertEquals("缺少库位操作权限或超出授权范围",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        verifyNoInteractions(proxy);
    }

    /** 根与停用仓库不可作为新库位归属。 */
    @Test
    void rejectsNavigationRootAndDisabledOwner() {
        var service = locationService(warehouses, locations, resolver, fields, mock(BasicLocationService.class));
        var input = new BasicLocationAddDTO();
        input.setWarehouseId(2L);
        input.setName("东区");
        var owner = new BasicWarehouseEntity();
        owner.setEnabled(true);
        when(warehouses.lockByIds(List.of(2L))).thenReturn(List.of(owner));
        assertEquals("请选择启用的普通仓库",
                assertThrows(BusinessException.class, () -> service.create(input)).getMessage());
        owner.setParentId(1L);
        owner.setEnabled(false);
        assertEquals("请选择启用的普通仓库",
                assertThrows(BusinessException.class, () -> service.create(input)).getMessage());
        verifyNoInteractions(locations);
    }

    /** 只为自动编码场景提供号码。 */
    private final BizNoUtil numbers = mock(BizNoUtil.class);

    /** 对真实仓库服务注入可控 DAO。 */
    private BasicWarehouseServiceImpl warehouseService(RoleDataScopeService roles) {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), BasicWarehouseEntity.class);
        var service = new BasicWarehouseServiceImpl(null, fields, resolver, mock(UserService.class), null, numbers, null,
                null, null, null, locations, roles, null);
        ReflectionTestUtils.setField(service, "entityClass", BasicWarehouseEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", BasicWarehouseDao.class);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", warehouses);
        return service;
    }

    /** 组装简化的固定根、普通仓和下级。 */
    private static BasicWarehouseEntity node(long id, Long parent) {
        var row = new BasicWarehouseEntity();
        row.setId(id);
        row.setParentId(parent);
        row.setCode("CK" + id);
        row.setName("仓库" + id);
        row.setEnabled(true);
        row.setType(1);
        row.setVersion(1);
        return row;
    }

    /** 导航显示祖先，候选和授权选仓分别根据业务用途和目标角色核对。 */
    @Test
    void navigationCandidatesAndGrants() {
        var roles = mock(RoleDataScopeService.class);
        var service = warehouseService(roles);
        var root = node(1, null);
        var parent = node(2, 1L);
        var child = node(3, 2L);
        parent.setEnabled(false);
        when(warehouses.selectList(any())).thenReturn(List.of(root, parent, child));
        when(warehouses.selectByIds(anyCollection())).thenReturn(List.of(root, parent));
        var query = new BasicWarehouseQueryDTO();
        var logic = mock(StpLogic.class);
        when(logic.hasPermission(anyString())).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            auth.when(StpAdminUtil::getLogic).thenReturn(logic);
            query.setWarehouse("CK3");
            var tree = service.queryTree(query);
            assertEquals(List.of(1L, 2L, 3L), tree.stream().map(BasicWarehouseVO::getId).toList());
            assertFalse(tree.getFirst().getMatched());
            assertTrue(tree.getLast().getMatched());
            query.setWarehouse(null);
            query.setPurpose("customer");
            assertEquals(List.of(3L), service.queryTree(query).stream().map(BasicWarehouseVO::getId).toList());
            query.setPurpose("grantOperate");
            assertEquals("请指定唯一的授权目标",
                assertThrows(BusinessException.class, () -> service.queryTree(query)).getMessage());
            query.setRoleId(7L);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
            assertEquals(3, service.queryTree(query).size());
            verify(roles).getRoleDataScopeList(7L);
            when(logic.hasPermission("system:role:dataScope:update")).thenReturn(false);
            assertTrue(service.queryTree(query).isEmpty());
        }
    }

    /** 源仓连同下级移动，拒绝环、根和仍被引用的仓库。 */
    @Test
    void branchAndDelete() {
        var service = warehouseService(null);
        var input = new BasicWarehouseUpdateDTO();
        input.setId(2L);
        input.setVersion(1);
        input.setTargetParentId(3L);
        when(warehouses.lockByIds(List.of(2L))).thenReturn(List.of(node(2, 1L)));
        when(warehouses.selectList(any())).thenReturn(List.of(node(3, 2L)));
        assertEquals("不能移动到自身或下级仓库",
                assertThrows(BusinessException.class, () -> service.move(input)).getMessage());
        input.setTargetParentId(null);
        when(warehouses.referenced(2L)).thenReturn(true);
        assertEquals("仓库有下级、库位或已被引用，不能删除",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        input.setId(1L);
        when(warehouses.lockByIds(List.of(1L))).thenReturn(List.of(node(1, null)));
        assertEquals("不能修改根目录",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
    }

    /** 真实事务拦截器核对新增的主键、默认类型和唯一键冲突回滚。 */
    @Test
    void createReturnsPersistedIdAndRollsBackConflict() {
        var service = warehouseService(null);
        var manager = mock(PlatformTransactionManager.class);
        var success = mock(TransactionStatus.class);
        var conflict = mock(TransactionStatus.class);
        when(manager.getTransaction(any())).thenReturn(success, conflict);
        var proxy = new ProxyFactory(service);
        proxy.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        var endpoint = (BasicWarehouseService) proxy.getProxy();
        when(warehouses.lockByIds(List.of(1L))).thenReturn(List.of(node(1, null)));
        when(warehouses.insert(any(BasicWarehouseEntity.class))).thenAnswer(call -> {
            BasicWarehouseEntity saved = call.getArgument(0);
            assertEquals(1, saved.getType());
            assertEquals(1, saved.getWarehouseType());
            assertEquals(1, saved.getSortOrder());
            assertFalse(saved.getAutoCode());
            saved.setId(1234567890123456789L);
            return 1;
        }).thenThrow(new DuplicateKeyException("编码重复"));
        var input = new BasicWarehouseAddDTO();
        input.setParentId(1L);
        input.setCode("CK10");
        input.setName("东区仓库");
        var logic = mock(StpLogic.class);
        when(logic.hasPermission("basic:warehouse:add")).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            auth.when(StpAdminUtil::getLogic).thenReturn(logic);
            assertEquals(1234567890123456789L, endpoint.create(input));
            verify(manager).commit(success);
            assertEquals("仓库编码或名称已存在",
                assertThrows(BusinessException.class, () -> endpoint.create(input)).getMessage());
            verify(manager).rollback(conflict);
        }
    }

    /** 仅能看到一部分分支，不能移动或越过真实相邻仓库换序。 */
    @Test
    void hiddenBranchAndSameParent() {
        var service = warehouseService(null);
        var input = new BasicWarehouseUpdateDTO();
        input.setId(2L);
        input.setVersion(1);
        input.setTargetParentId(4L);
        var first = node(2, 1L);
        var adjacent = node(4, 1L);
        first.setSortOrder(1);
        adjacent.setSortOrder(3);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,
                1L, List.of(), null, List.of(1L, 2L, 4L)));
        when(warehouses.lockByIds(List.of(2L))).thenReturn(List.of(first));
        when(warehouses.selectList(any())).thenReturn(List.of(node(3, 2L)), List.of());
        assertEquals("缺少仓库操作权限或超出授权范围",
                assertThrows(BusinessException.class, () -> service.move(input)).getMessage());
        input.setTargetParentId(1L);
        service.move(input);
        verify(warehouses, never()).update(any(), any());
        input.setTargetParentId(null);
        input.setDirection("DOWN");
        input.setAdjacentId(4L);
        input.setAdjacentVersion(1);
        when(warehouses.lockByIds(List.of(2L, 4L))).thenReturn(List.of(first, adjacent));
        when(warehouses.selectOne(any())).thenReturn(node(3, 1L));
        var logic = mock(StpLogic.class);
        when(logic.hasPermission("basic:warehouse:down")).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            auth.when(StpAdminUtil::getLogic).thenReturn(logic);
            assertEquals("记录已变更，请刷新后核对",
                    assertThrows(BusinessException.class, () -> service.order(input)).getMessage());
            verify(warehouses).selectOne(any());
        }
        assertEquals("仓库不存在或不可访问",
                assertThrows(BusinessException.class, () -> service.queryDetail(3L)).getMessage());
        verify(warehouses, never()).selectById(3L);
    }

    /** 只有改码才写入手工来源，保留原编号时不触发版本更新。 */
    @Test
    void marksCodeManualOnlyWhenChanged() {
        var service = warehouseService(null);
        var old = node(2, 1L);
        old.setAutoCode(true);
        when(warehouses.lockByIds(List.of(2L))).thenReturn(List.of(old));
        var input = new BasicWarehouseUpdateDTO();
        input.setId(2L);
        input.setVersion(1);
        input.setCode(" CK2 ");
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "code"));
        service.update(input);
        verify(warehouses, never()).update(any(), any());

        when(warehouses.update(any(), any())).thenAnswer(call -> {
            LambdaUpdateWrapper<BasicWarehouseEntity> patch = call.getArgument(1);
            assertTrue(patch.getSqlSet().contains("auto_code"));
            assertTrue(patch.getParamNameValuePairs().containsValue(false));
            assertTrue(patch.getParamNameValuePairs().containsValue("001a"));
            return 1;
        });
        input.setCode(" 001a ");
        service.update(input);
        verify(warehouses).update(any(), any());
    }

    /** 由普通仓改为只能作为客户默认仓的线边仓，已有调入引用阻止变更。 */
    @Test
    void transferReferencePreventsTypeChange() {
        var service = warehouseService(null);
        var old = node(2, 1L);
        old.setAutoCode(false);
        var input = new BasicWarehouseUpdateDTO();
        input.setId(2L);
        input.setVersion(1);
        input.setType(18);
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "type"));
        when(warehouses.selectById(2L)).thenReturn(old);
        when(warehouses.lockByIds(List.of(2L))).thenReturn(List.of(old));
        when(warehouses.selectList(any())).thenReturn(List.of(node(5, 1L)));
        assertEquals("仓库仍被用作调入仓库，请先解除引用",
                assertThrows(BusinessException.class, () -> service.update(input)).getMessage());
        verify(warehouses).lockRoot();
        verify(warehouses, never()).update(any(), any());
    }

    /** 有效入库单仍引用库位时，在解除客户和辅料关系前拦截删除。 */
    @Test
    void rejectDeletingLocationWithSupplyReferences() {
        // 模拟当前仓、库位和对应的表单版本，不靠选中范围绕过反向引用。
        var proxy = mock(BasicLocationService.class);
        var service = locationService(warehouses, locations, resolver, fields, proxy);
        var input = new BasicLocationUpdateDTO();
        input.setWarehouseId(2L);
        input.setRows(List.of(new BasicLocationUpdateDTO.Row(3L, 1)));
        var row = new BasicLocationEntity();
        row.setId(3L);
        row.setWarehouseId(2L);
        row.setVersion(1);
        // 让版本和归属校验通过，仅由供货单据阻止删除。
        when(locations.lockByIds(List.of(3L))).thenReturn(List.of(row));
        when(locations.usedBySupply(List.of(3L))).thenReturn(true);
        assertEquals("库位仍被供货单据引用，不能删除",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        verifyNoInteractions(proxy);
    }

    /** 执行流程：原仓及版本通过校验 -> 整批库存占用命中 -> 拒绝移仓和删除且不返回下游单号。 */
    @Test
    void rejectMovingAndDeletingBinsUsedByStock() {
        // 对真实服务仅隔离数据库及批量写代理。
        var proxy = mock(BasicLocationService.class);
        var service = locationService(warehouses, locations, resolver, fields, proxy);
        // 从同一原仓选取两个库位。
        var input = new BasicLocationUpdateDTO();
        input.setWarehouseId(2L);
        input.setRows(List.of(new BasicLocationUpdateDTO.Row(3L, 1), new BasicLocationUpdateDTO.Row(4L, 1)));
        var ids = List.of(3L, 4L);
        // 仅库存引用命中，供货表没有引用。
        when(locations.lockByIds(ids)).thenReturn(ids.stream().map(id -> {
            var row = new BasicLocationEntity();
            row.setId(id);
            row.setWarehouseId(2L);
            row.setVersion(1);
            return row;
        }).toList());
        when(locations.usedByStock(2L, ids)).thenReturn(true);
        assertEquals("库位仍被库存单据引用，不能删除",
                assertThrows(BusinessException.class, () -> service.delete(input)).getMessage());
        // 移仓必须检查原仓下的库位，不能误用目标仓。
        input.setTargetWarehouseId(5L);
        when(warehouses.lockByIds(List.of(5L))).thenReturn(List.of(node(5, 1L)));
        assertEquals("库位仍被库存单据引用，不能移仓",
                assertThrows(BusinessException.class, () -> service.move(input)).getMessage());
        verifyNoInteractions(proxy);
    }

    /** 同状态行不写不审计，陈旧版本即使状态相同也拒绝。 */
    @Test
    void skipUnchangedStatusAfterCheckingVersion() {
        var proxy = mock(BasicLocationService.class);
        var service = locationService(warehouses, locations, resolver, fields, proxy);
        var input = new BasicLocationUpdateDTO();
        input.setWarehouseId(2L);
        input.setRows(List.of(new BasicLocationUpdateDTO.Row(3L, 1)));
        input.setEnabled(true);
        var row = new BasicLocationEntity();
        row.setId(3L);
        row.setWarehouseId(2L);
        row.setVersion(1);
        row.setEnabled(true);
        when(locations.lockByIds(List.of(3L))).thenReturn(List.of(row));
        var logic = mock(StpLogic.class);
        when(logic.hasPermission("basic:location:enable")).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            auth.when(StpAdminUtil::getLogic).thenReturn(logic);
            service.updateStatus(input);
            row.setVersion(2);
            assertEquals("记录已变更，请刷新后核对",
                    assertThrows(BusinessException.class, () -> service.updateStatus(input)).getMessage());
            verifyNoInteractions(proxy);
        }
    }

    /** 自动建仓用当前保存的客户，不要求额外的手工选客权限。 */
    @Test
    void createFromLockedCustomer() throws Exception {
        var service = warehouseService(null);
        var source = new CustomerArchiveEntity();
        source.setId(17L);
        source.setName("东区客户");
        when(warehouses.lockByIds(List.of(1L))).thenReturn(List.of(node(1, null)));
        when(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_WAREHOUSE)).thenReturn("CK01");
        when(warehouses.insert(any(BasicWarehouseEntity.class))).thenAnswer(call -> {
            BasicWarehouseEntity row = call.getArgument(0);
            assertEquals(source.getId(), row.getCustomerId());
            assertEquals(source.getName(), row.getName());
            assertEquals(1L, row.getParentId());
            assertEquals(1, row.getType());
            assertTrue(row.getAutoCode());
            row.setId(8L);
            return 1;
        });
        var logic = mock(StpLogic.class);
        when(logic.hasPermission("basic:warehouse:add")).thenReturn(true);
        try (var auth = mockStatic(StpAdminUtil.class, org.mockito.Mockito.CALLS_REAL_METHODS)) {
            auth.when(StpAdminUtil::getLogic).thenReturn(logic);
            assertEquals(8L, service.create(source));
            verify(logic, never()).hasPermission("customer:archive:query");
            var method = BasicWarehouseServiceImpl.class.getMethod("create", CustomerArchiveEntity.class);
            assertEquals("#result", method.getAnnotation(DataChangeAudit.class).targetDataId());
        }
    }
}
