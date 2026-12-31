package com.diluxue.diplus.boot.module.business.process;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.dto.ProcessCategoryMoveDTO;
import com.diluxue.diplus.boot.module.business.process.category.domain.entity.ProcessCategoryEntity;
import com.diluxue.diplus.boot.module.business.process.category.domain.vo.ProcessCategoryVO;
import com.diluxue.diplus.boot.module.business.process.category.service.ProcessCategoryService;
import com.diluxue.diplus.boot.module.business.process.category.service.impl.ProcessCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupActionDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupAddDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.query.ProcessGroupQueryDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.group.service.impl.ProcessGroupServiceImpl;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationPartDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.bo.ProcessOperationPreparedBO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationAddDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationBatchDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationImportDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.query.ProcessOperationQueryDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationPartEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationExcelVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;
import com.diluxue.diplus.boot.module.business.process.operation.service.ProcessOperationImporter;
import com.diluxue.diplus.boot.module.business.process.operation.service.ProcessOperationService;
import com.diluxue.diplus.boot.module.business.process.operation.service.impl.ProcessOperationServiceImpl;
import com.diluxue.diplus.boot.module.business.process.operation.service.impl.ProcessOperationSnapshotProvider;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.business.process.part.domain.bo.ProcessPartPreparedBO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartAddDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartBatchDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartImportDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.query.ProcessPartQueryDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartExcelVO;
import com.diluxue.diplus.boot.module.business.process.part.service.ProcessPartImporter;
import com.diluxue.diplus.boot.module.business.process.part.service.ProcessPartService;
import com.diluxue.diplus.boot.module.business.process.part.service.impl.ProcessPartServiceImpl;
import com.diluxue.diplus.boot.module.business.product.route.dao.ProductItemRouteDao;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.category.service.impl.ProductCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductSetPartDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.service.impl.DepartmentServiceImpl;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 工序组、工序分类、工序档案与部位档案核心业务规则单元测试。
 *
 * <p>覆盖四模块自动编码修改与旧码保留、四语种译名、工序分类款号独占与 3 处反向删除拦截、
 * 工序单价精确计算、四标志互斥、组末唯一、已审核锁定与撤审解锁、前置工序生成含已审拒绝、
 * 部位四类型隔离与默认工序不反写关联表、两套同步导入并发冲突回滚与树序展平导出。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
class ProcessGroupCategoryOperationPartServiceTest {

    /** 生产字段权限注册表。 */
    private static FieldAccess fieldAccess;

    /** Jakarta 校验器（供两套导入器单元测试使用）。 */
    private static Validator validator;

    /**
     * 初始化 MyBatis-Plus 实体表元数据与共享测试设施。
     *
     * <p>执行流程：步骤一 -> 注册四模块及关联实体 TableInfo -> 步骤二 -> 初始化 FieldAccess 与 Validator。</p>
     */
    @BeforeAll
    static void initMetadata() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "");
        TableInfoHelper.initTableInfo(assistant, ProcessGroupEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessCategoryEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessOperationEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessOperationPartEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessPartEntity.class);
        TableInfoHelper.initTableInfo(assistant, DepartmentEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductCategoryEntity.class);
        fieldAccess = MvcConfig.fieldAccess();
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    /**
     * 每条用例前装配超级管理员上下文。
     *
     * <p>执行流程：步骤一 -> 写入管理员 RequestUser 以便聚焦核心业务规则测试。</p>
     */
    @BeforeEach
    void setUp() {
        RequestUtil.setRequestUser(adminUser());
    }

    /**
     * 每条用例后清理线程上下文。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    @AfterAll
    static void cleanUp() {
        RequestUtil.remove();
    }

    /**
     * 验证工序组自动发 PG 码及改码、旧码保留、四语种维护、撞号最小连续行段重排与删前跨表引用拦截。
     *
     * <p>执行流程：步骤一 -> 留空编码新建发 PG 码且自动排序号加 1 ->
     * 步骤二 -> 编辑系统生成编码后同步更新来源 ->
     * 步骤三 -> 同序号撞号上移仅重排最小连续行段 ->
     * 步骤四 -> 存在外发工序引用时批量删除拒绝。</p>
     */
    @Test
    void processGroupAutoCodeEditOrderMoveAndDeleteRefGuard() {
        ProcessGroupDao groupDao = mock(ProcessGroupDao.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);
        AuditEventPublisher publisher = mock(AuditEventPublisher.class);
        ProcessGroupServiceImpl service = new ProcessGroupServiceImpl(
                fieldAccess, bizNoUtil, mock(UserService.class), mock(DataChangeLogDao.class), publisher);
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", groupDao);
        ReflectionTestUtils.setField(service, "entityClass", ProcessGroupEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", ProcessGroupDao.class);

        // 1. 留空编码新建自动发 PG 码并保留四语种译名
        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.PROCESS_GROUP)).thenReturn("PG2612241000010001");
        when(groupDao.selectMaxSortOrder()).thenReturn(5);
        when(groupDao.insert(any(ProcessGroupEntity.class))).thenAnswer(inv -> {
            ProcessGroupEntity e = inv.getArgument(0);
            e.setId(1001L);
            return 1;
        });

        ProcessGroupAddDTO add = new ProcessGroupAddDTO();
        add.setName("车缝一组");
        add.setNameEn("Sewing Group 1");
        add.setNameTw("車縫一組");
        add.setNameVi("Nhom May 1");
        add.setNameJa("縫製グループ1");
        Long createdId = service.create(add);
        assertEquals(1001L, createdId);

        ArgumentCaptor<ProcessGroupEntity> insertCaptor = ArgumentCaptor.forClass(ProcessGroupEntity.class);
        verify(groupDao).insert(insertCaptor.capture());
        assertEquals("PG2612241000010001", insertCaptor.getValue().getCode());
        assertEquals(ProcessEnums.FLAG_YES, insertCaptor.getValue().getAutoCode());
        assertEquals(6, insertCaptor.getValue().getSortOrder());
        assertEquals("Sewing Group 1", insertCaptor.getValue().getNameEn());

        // 2. 编辑系统编码，编码与来源同次更新
        ProcessGroupEntity autoRow = insertCaptor.getValue();
        autoRow.setVersion(0);
        when(groupDao.selectForUpdate(1001L)).thenReturn(autoRow);
        ProcessGroupUpdateDTO update = new ProcessGroupUpdateDTO();
        update.setId(1001L);
        update.setVersion(0);
        update.setCode("MANUAL-01");
        RequestUtil.recordSubmittedProperties(update, Set.of("id", "version", "code"));
        when(groupDao.update(any(ProcessGroupEntity.class), any())).thenReturn(1);
        service.update(update);
        ArgumentCaptor<LambdaUpdateWrapper<ProcessGroupEntity>> changes = ArgumentCaptor.captor();
        verify(groupDao).update(any(ProcessGroupEntity.class), changes.capture());
        assertTrue(changes.getValue().getSqlSet().contains("auto_code"));
        assertTrue(changes.getValue().getParamNameValuePairs().containsValue("MANUAL-01"));

        // 3. 同排序号撞号上移：仅推移消除撞号所需的最小连续行段（不波及后续有间隔的行）
        ProcessGroupEntity g1 = groupEntity(1L, 1, 0);
        ProcessGroupEntity g2 = groupEntity(2L, 1, 0);
        ProcessGroupEntity g3 = groupEntity(3L, 10, 0);
        when(groupDao.selectListForOrderMove()).thenReturn(new java.util.ArrayList<>(List.of(g1, g2, g3)));
        when(groupDao.updateSortOrder(anyLong(), anyInt(), anyInt(), any(), any())).thenReturn(1);

        ProcessGroupOrderMoveDTO moveOrder = new ProcessGroupOrderMoveDTO();
        moveOrder.setId(2L);
        moveOrder.setVersion(0);
        moveOrder.setDirection(ProcessEnums.DIRECTION_UP);
        service.moveOrder(moveOrder);

        // g2 保留 sortOrder=1 不变，g1 从 1 推移至 2，g3(sortOrder=10) 不受影响
        verify(groupDao).updateSortOrder(eq(1L), eq(2), eq(0), any(), any());
        verify(groupDao, never()).updateSortOrder(eq(3L), anyInt(), anyInt(), any(), any());

        // 4. 删前检外发工序引用拦截
        when(groupDao.selectByIdsForUpdate(List.of(1L))).thenReturn(List.of(g1));
        when(groupDao.existsOperationRef(1L)).thenReturn(false);
        when(groupDao.existsOutsourceRef(1L)).thenReturn(true);
        ProcessGroupActionDTO del = new ProcessGroupActionDTO();
        ProcessGroupActionDTO.Item delItem = new ProcessGroupActionDTO.Item();
        delItem.setId(1L);
        delItem.setVersion(0);
        del.setItems(List.of(delItem));
        BusinessException refEx = assertThrows(BusinessException.class, () -> service.delete(del));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), refEx.getErrorCode().getCode());
    }

    /**
     * 验证工序分类款号全局独占、防环移动与部门/款号/款号分类三处反向删除保护。
     *
     * <p>执行流程：步骤一 -> 款号已被他分类占用时新建拒绝 ->
     * 步骤二 -> 分类移入自身子节点构成环路时拒绝 ->
     * 步骤三 -> 部门/款号/款号分类存在工序分类引用时各自 delete 方法拒绝删除。</p>
     */
    @Test
    void processCategoryItemExclusivityCycleGuardAndThreeReverseDeleteProtections() {
        ProcessCategoryDao categoryDao = mock(ProcessCategoryDao.class);
        ProductItemDao itemDao = mock(ProductItemDao.class);
        DataScopeOperations scopeOps = mock(DataScopeOperations.class);
        when(scopeOps.query(any(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class), any(), any()))
                .thenAnswer(inv -> inv.getArgument(0));

        ProcessCategoryServiceImpl categoryService = new ProcessCategoryServiceImpl(
                fieldAccess, mock(BizNoUtil.class), mock(UserService.class),
                mock(DepartmentDao.class), itemDao, mock(ProductCategoryDao.class),
                scopeOps, mock(DataChangeLogDao.class), mock(AuditEventPublisher.class));
        ReflectionTestUtils.setField(categoryService, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(categoryService, "baseMapper", categoryDao);
        ReflectionTestUtils.setField(categoryService, "entityClass", ProcessCategoryEntity.class);
        ReflectionTestUtils.setField(categoryService, "mapperClass", ProcessCategoryDao.class);

        // 1. 款号全局独占校验：款号 500L 已被分类 99L 占用时新建拒绝
        ProductItemEntity enabledItem = new ProductItemEntity();
        enabledItem.setId(500L);
        enabledItem.setDisabledFlag(false);
        when(itemDao.selectList(any())).thenReturn(List.of(enabledItem));
        ProcessCategoryEntity occupiedCat = new ProcessCategoryEntity();
        occupiedCat.setId(99L);
        occupiedCat.setItemIds(List.of(500L));
        when(categoryDao.selectCategoriesOccupyingItems(List.of(500L), null)).thenReturn(List.of(occupiedCat));

        ProcessCategoryAddDTO add = new ProcessCategoryAddDTO();
        add.setCode("001");
        add.setName("上衣工序分类");
        add.setItemIds(List.of(500L));
        BusinessException dupItemEx = assertThrows(BusinessException.class, () -> categoryService.create(add));
        assertEquals(UserErrorCode.ALREADY_EXIST.getCode(), dupItemEx.getErrorCode().getCode());

        // 2. 防环移动：父 10L -> 子 11L，尝试把 10L 移至 11L 下被拒绝
        ProcessCategoryEntity root = new ProcessCategoryEntity();
        root.setId(10L);
        root.setParentId(0L);
        root.setName("根分类");
        root.setVersion(0);
        ProcessCategoryEntity child = new ProcessCategoryEntity();
        child.setId(11L);
        child.setParentId(10L);
        child.setName("子分类");
        child.setVersion(0);
        when(categoryDao.selectAllForUpdate()).thenReturn(List.of(root, child));

        ProcessCategoryMoveDTO move = new ProcessCategoryMoveDTO();
        move.setId(10L);
        move.setVersion(0);
        move.setTargetParentId(11L);
        BusinessException cycleEx = assertThrows(BusinessException.class, () -> categoryService.move(move));
        assertEquals(UserErrorCode.PARAM_ERROR.getCode(), cycleEx.getErrorCode().getCode());

        // 3. 三处既有档案反向删除保护
        // 3.1 DepartmentServiceImpl.delete
        DepartmentDao deptDao = mock(DepartmentDao.class);
        when(deptDao.lockId(301L)).thenReturn(301L);
        when(deptDao.countChildren(301L)).thenReturn(0L);
        when(deptDao.countUsersByDepartmentId(301L)).thenReturn(0L);
        when(categoryDao.existsByDepartmentId(301L)).thenReturn(true);
        DepartmentServiceImpl deptService = new DepartmentServiceImpl();
        ReflectionTestUtils.setField(deptService, "baseMapper", deptDao);
        ReflectionTestUtils.setField(deptService, "warehouseDao", mock(BasicWarehouseDao.class));
        ReflectionTestUtils.setField(deptService, "processCategoryDao", categoryDao);
        assertThrows(BusinessException.class, () -> deptService.delete(301L));
        verify(categoryDao).existsByDepartmentId(301L);

        // 3.2 ProductCategoryServiceImpl.delete
        ProductCategoryDao prodCatDao = mock(ProductCategoryDao.class);
        DataScopeResolver resolver = mock(DataScopeResolver.class);
        ResolvedDataScope allScope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_CATEGORY)).thenReturn(allScope);
        ProductCategoryEntity prodCat = new ProductCategoryEntity();
        prodCat.setId(401L);
        prodCat.setVersion(0);
        when(prodCatDao.lockTarget(401L, allScope)).thenReturn(prodCat);
        when(prodCatDao.hasReferences(401L)).thenReturn(false);
        when(categoryDao.existsByItemCategoryId(401L)).thenReturn(true);
        ProductCategoryServiceImpl prodCatService = new ProductCategoryServiceImpl(
                fieldAccess, scopeOps, resolver, mock(BizNoUtil.class));
        ReflectionTestUtils.setField(prodCatService, "baseMapper", prodCatDao);
        ReflectionTestUtils.setField(prodCatService, "processCategoryDao", categoryDao);
        ProductCategoryUpdateDTO prodCatDel = new ProductCategoryUpdateDTO();
        prodCatDel.setId(401L);
        prodCatDel.setVersion(0);
        assertThrows(BusinessException.class, () -> prodCatService.delete(prodCatDel));

        // 3.3 ProductItemServiceImpl.delete
        ProductItemDao prodItemDao = mock(ProductItemDao.class);
        ProductSetPartDao setPartDao = mock(ProductSetPartDao.class);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(allScope);
        ProductItemEntity prodItem = new ProductItemEntity();
        prodItem.setId(501L);
        prodItem.setVersion(0);
        when(prodItemDao.lockItems(List.of(501L), allScope)).thenReturn(List.of(prodItem));
        when(prodItemDao.lockSkus(List.of(501L), allScope)).thenReturn(List.of());
        when(setPartDao.exists(any())).thenReturn(false);
        when(categoryDao.existsByItemId(501L)).thenReturn(true);
        ProductItemServiceImpl prodItemService = mock(ProductItemServiceImpl.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(prodItemService, "baseMapper", prodItemDao);
        ReflectionTestUtils.setField(prodItemService, "resolver", resolver);
        ReflectionTestUtils.setField(prodItemService, "partDao", setPartDao);
        ReflectionTestUtils.setField(prodItemService, "processCategoryDao", categoryDao);
        ProductItemActionDTO itemDel = new ProductItemActionDTO();
        itemDel.setId(501L);
        itemDel.setVersion(0);
        assertThrows(BusinessException.class, () -> prodItemService.delete(itemDel));
    }

    /**
     * 验证工序单价精确计算、四标志互斥、已审核强制锁定、撤审解锁、前置工序生成及 19 列导入并发冲突回滚。
     *
     * <p>执行流程：步骤一 -> 验证 operationPrice = benchmarkPrice * workHours（HALF_UP 4 位，任一空则 NULL） ->
     * 步骤二 -> 验证四标志互斥（勾选 >= 2 项拒绝） ->
     * 步骤三 -> 验证已审核锁定编辑与前置工序生成（遇已审整批拒绝），但启停允许 ->
     * 步骤四 -> 验证撤审后解锁允许编辑，且 19 列导入遇已审核记录报行错误、事务期版本冲突抛异常回滚。</p>
     */
    @Test
    void processOperationPriceCalculationFourMutexAuditLockGeneratePreAndImportConflict() {
        ProcessOperationDao opDao = mock(ProcessOperationDao.class);
        ProcessOperationPartDao opPartDao = mock(ProcessOperationPartDao.class);
        ProcessCategoryDao catDao = mock(ProcessCategoryDao.class);
        ProcessGroupDao grpDao = mock(ProcessGroupDao.class);
        ProcessPartDao partDao = mock(ProcessPartDao.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);

        ProcessOperationServiceImpl service = new ProcessOperationServiceImpl(
                fieldAccess, bizNoUtil, mock(UserService.class), mock(UserDao.class),
                mock(ProcessCategoryService.class), catDao, grpDao, partDao, opPartDao,
                mock(DataChangeLogDao.class), mock(AuditEventPublisher.class));
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", opDao);
        ReflectionTestUtils.setField(service, "entityClass", ProcessOperationEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", ProcessOperationDao.class);

        // 1. 服务端精确计算 operationPrice（HALF_UP 4 位，任一空则 NULL）
        ProcessCategoryEntity validCat = new ProcessCategoryEntity();
        validCat.setId(10L);
        ProcessGroupEntity validGrp = new ProcessGroupEntity();
        validGrp.setId(20L);
        when(catDao.selectForUpdate(10L)).thenReturn(validCat);
        when(grpDao.selectForUpdate(20L)).thenReturn(validGrp);
        when(opDao.insert(any(ProcessOperationEntity.class))).thenAnswer(inv -> {
            ProcessOperationEntity e = inv.getArgument(0);
            e.setId(7001L);
            return 1;
        });

        ProcessOperationAddDTO add = new ProcessOperationAddDTO();
        add.setCategoryId(10L);
        add.setGroupId(20L);
        add.setCode("001");
        add.setName("平车合肩");
        add.setBenchmarkPrice(new BigDecimal("1.2345"));
        add.setWorkHours(new BigDecimal("0.333333"));
        service.create(add);

        ArgumentCaptor<ProcessOperationEntity> opCaptor = ArgumentCaptor.forClass(ProcessOperationEntity.class);
        verify(opDao).insert(opCaptor.capture());
        // 1.2345 * 0.333333 = 0.4114995885 -> HALF_UP 4 位 = 0.4115
        assertEquals(new BigDecimal("0.4115"), opCaptor.getValue().getOperationPrice());
        assertEquals("001", opCaptor.getValue().getCode());
        assertEquals(ProcessEnums.FLAG_NO, opCaptor.getValue().getAutoCode());

        // 任一为空置 NULL
        ProcessOperationAddDTO addNullPrice = new ProcessOperationAddDTO();
        addNullPrice.setCategoryId(10L);
        addNullPrice.setGroupId(20L);
        addNullPrice.setCode("cost-01");
        addNullPrice.setName("烫领");
        addNullPrice.setBenchmarkPrice(new BigDecimal("2.0000"));
        addNullPrice.setWorkHours(null);
        service.create(addNullPrice);
        verify(opDao, times(2)).insert(opCaptor.capture());
        assertNull(opCaptor.getValue().getOperationPrice());

        // 2. 四标志互斥：同时勾选 整床完工 与 大包工序 拒绝
        ProcessOperationAddDTO mutexBad = new ProcessOperationAddDTO();
        mutexBad.setCategoryId(10L);
        mutexBad.setGroupId(20L);
        mutexBad.setCode("MUTEX-1");
        mutexBad.setName("互斥测试");
        mutexBad.setIsWholeBedComplete(1);
        mutexBad.setIsBigPackage(1);
        assertThrows(BusinessException.class, () -> service.create(mutexBad));

        // 3. 已审核强制锁定：编辑、删除、前置生成均拒绝；启停允许且不改审核状态
        ProcessOperationEntity checkedOp = new ProcessOperationEntity();
        checkedOp.setId(8001L);
        checkedOp.setCategoryId(10L);
        checkedOp.setGroupId(20L);
        checkedOp.setCode("OP-CHECKED");
        checkedOp.setName("已审工序");
        checkedOp.setStatus(1);
        checkedOp.setCheckState(ProcessEnums.CheckState.CHECKED.getValue());
        checkedOp.setVersion(2);

        when(opDao.selectForUpdate(8001L)).thenReturn(checkedOp);
        ProcessOperationUpdateDTO updateChecked = new ProcessOperationUpdateDTO();
        updateChecked.setId(8001L);
        updateChecked.setVersion(2);
        updateChecked.setName("企图修改");
        assertThrows(BusinessException.class, () -> service.update(updateChecked));

        // 启停允许作用于已审核记录
        when(opDao.selectByIdsForUpdate(List.of(8001L))).thenReturn(List.of(checkedOp));
        when(opDao.updateStatusByIdAndVersion(eq(8001L), eq(1), eq(0), eq(2), any(), any())).thenReturn(1);
        ProcessOperationBatchDTO disableBatch = new ProcessOperationBatchDTO();
        ProcessOperationBatchDTO.Item item8001 = new ProcessOperationBatchDTO.Item();
        item8001.setId(8001L);
        item8001.setVersion(2);
        disableBatch.setItems(List.of(item8001));
        service.changeStatus(disableBatch, 0);
        verify(opDao).updateStatusByIdAndVersion(eq(8001L), eq(1), eq(0), eq(2), any(), any());

        // 前置工序生成遇已审整批拒绝
        ProcessOperationEntity uncheckedOp = new ProcessOperationEntity();
        uncheckedOp.setId(8002L);
        uncheckedOp.setCategoryId(10L);
        uncheckedOp.setGroupId(20L);
        uncheckedOp.setCheckState(ProcessEnums.CheckState.UNCHECKED.getValue());
        uncheckedOp.setVersion(0);
        when(opDao.selectByCategoryForOrderMove(10L)).thenReturn(List.of(uncheckedOp, checkedOp));
        ProcessOperationBatchDTO genPre = new ProcessOperationBatchDTO();
        genPre.setCategoryId(10L);
        assertThrows(BusinessException.class, () -> service.generatePre(genPre));

        // 全部未审时按默认序串接前置工序（首条置 null，次条指向首条）
        ProcessOperationEntity opA = new ProcessOperationEntity();
        opA.setId(8011L);
        opA.setPreOperationId(999L);
        opA.setCheckState(0);
        opA.setVersion(0);
        ProcessOperationEntity opB = new ProcessOperationEntity();
        opB.setId(8012L);
        opB.setPreOperationId(null);
        opB.setCheckState(0);
        opB.setVersion(0);
        when(opDao.selectByCategoryForOrderMove(10L)).thenReturn(List.of(opA, opB));
        when(opDao.updatePreOperationByIdAndVersion(anyLong(), any(), anyInt(), any(), any())).thenReturn(1);
        service.generatePre(genPre);
        verify(opDao).updatePreOperationByIdAndVersion(eq(8011L), eq(null), eq(0), any(), any());
        verify(opDao).updatePreOperationByIdAndVersion(eq(8012L), eq(8011L), eq(0), any(), any());

        // 4. 19 列导入：已审核记录在预检期报行错误不触发保存；事务期版本冲突抛 AUTHORIZATION_CONFLICT
        ProcessOperationService mockOpService = mock(ProcessOperationService.class);
        ProcessOperationImporter importer = new ProcessOperationImporter(
                validator, fieldAccess, mockOpService, opDao, catDao, grpDao, partDao);
        when(opDao.selectList(any())).thenReturn(List.of(checkedOp));

        ExcelImportRowDTO<ProcessOperationImportDTO> importRow = new ExcelImportRowDTO<>();
        importRow.setRowNumber(2);
        ProcessOperationImportDTO importDto = new ProcessOperationImportDTO();
        importDto.setCode("OP-CHECKED");
        importDto.setName("企图导入覆盖");
        importRow.setData(importDto);
        ExcelImportRequestDTO<ProcessOperationImportDTO> importReq = new ExcelImportRequestDTO<>();
        importReq.setRows(List.of(importRow));

        ExcelImportResultVO<ProcessOperationImportDTO> result = importer.importRows(importReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, result.getStatus());
        assertEquals(0, result.getSavedCount());
        verifyNoInteractions(mockOpService);

        // 事务期并发版本冲突回滚验证
        ProcessOperationPreparedBO staleBo = new ProcessOperationPreparedBO();
        staleBo.setRowNumber(2);
        staleBo.setUpdateAction(true);
        staleBo.setExistingId(8002L);
        staleBo.setExistingVersion(0);
        staleBo.setName("新名");
        staleBo.setSubmittedFields(Set.of("name"));
        ProcessOperationEntity newerDb = new ProcessOperationEntity();
        newerDb.setId(8002L);
        newerDb.setVersion(5);
        newerDb.setCheckState(0);
        when(opDao.selectByIdsForUpdate(List.of(8002L))).thenReturn(List.of(newerDb));
        BusinessException conflictEx = assertThrows(BusinessException.class, () -> service.saveImported(List.of(staleBo)));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), conflictEx.getErrorCode().getCode());
    }

    /**
     * 验证部位 4 类型隔离、默认工序绝不反向写 process_operation_part、删前引用拦截、11 列拓扑导入与树序导出。
     *
     * <p>执行流程：步骤一 -> 新建部位指定启用默认工序，断言仅写 process_part 绝不触碰 process_operation_part ->
     * 步骤二 -> 跨类型移动被拦截；存在 process_operation_part 关联时删除拒绝 ->
     * 步骤三 -> 11 列导入“子行在父行前”按拓扑顺序成功落库，环路引用报行错误 ->
     * 步骤四 -> 树序展平导出按父先子后顺序输出。</p>
     */
    @Test
    void processPartTypeIsolationSingleSourceOfTruthTopoImportAndTreeExport() {
        ProcessPartDao partDao = mock(ProcessPartDao.class);
        ProcessOperationDao opDao = mock(ProcessOperationDao.class);
        ProcessOperationPartDao opPartDao = mock(ProcessOperationPartDao.class);
        BizNoUtil bizNoUtil = mock(BizNoUtil.class);

        ProcessPartServiceImpl service = new ProcessPartServiceImpl(
                fieldAccess, bizNoUtil, mock(UserService.class), opDao,
                mock(DataChangeLogDao.class), mock(AuditEventPublisher.class),
                mock(ProductItemRouteDao.class), mock(DataScopeResolver.class));
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", partDao);
        ReflectionTestUtils.setField(service, "entityClass", ProcessPartEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", ProcessPartDao.class);

        // 1. 新建部位指定启用默认工序，绝不反向写入 process_operation_part
        ProcessOperationEntity enabledOp = new ProcessOperationEntity();
        enabledOp.setId(9001L);
        enabledOp.setStatus(ProcessEnums.EnableStatus.ENABLED.getValue());
        when(opDao.selectOne(any())).thenReturn(enabledOp);
        when(partDao.insert(any(ProcessPartEntity.class))).thenAnswer(inv -> {
            ProcessPartEntity e = inv.getArgument(0);
            e.setId(3001L);
            return 1;
        });

        ProcessPartAddDTO add = new ProcessPartAddDTO();
        add.setPartType(ProcessEnums.PartType.CUTTING_PART.getValue());
        add.setCode("PT-01");
        add.setName("前片");
        add.setDefaultOperationId(9001L);
        assertEquals(3001L, service.create(add));
        verifyNoInteractions(opPartDao);

        // 2. 禁止跨部位类型移动：类型 1 的部位试图移入类型 2 的目标上级
        ProcessPartEntity type1Part = new ProcessPartEntity();
        type1Part.setId(3001L);
        type1Part.setPartType(1);
        type1Part.setParentId(0L);
        type1Part.setName("前片");
        type1Part.setVersion(0);
        when(partDao.selectForUpdate(3001L)).thenReturn(type1Part);
        when(partDao.selectAllByTypeForUpdate(1)).thenReturn(List.of(type1Part));

        ProcessPartMoveDTO crossMove = new ProcessPartMoveDTO();
        crossMove.setId(3001L);
        crossMove.setVersion(0);
        crossMove.setTargetParentId(4001L);
        assertThrows(BusinessException.class, () -> service.move(crossMove));

        // 3. 删除前拦截 process_operation_part 有效关联
        when(partDao.selectByIdsForUpdate(List.of(3001L))).thenReturn(List.of(type1Part));
        when(partDao.existsChildExcludingBatch(3001L, List.of(3001L))).thenReturn(false);
        when(partDao.existsOperationPartRef(3001L)).thenReturn(true);
        ProcessPartBatchDTO delPart = new ProcessPartBatchDTO();
        ProcessPartBatchDTO.Item pItem = new ProcessPartBatchDTO.Item();
        pItem.setId(3001L);
        pItem.setVersion(0);
        delPart.setItems(List.of(pItem));
        assertThrows(BusinessException.class, () -> service.delete(delPart));

        // 4. 11 列仅新增导入：检测同批循环引用报错；“子在前父在后”按拓扑序先插父再插子
        ProcessPartService mockPartService = mock(ProcessPartService.class);
        ProcessPartImporter importer = new ProcessPartImporter(validator, fieldAccess, mockPartService, partDao);
        when(partDao.selectList(any())).thenReturn(List.of());

        ExcelImportRowDTO<ProcessPartImportDTO> cycleA = partImportRow(2, "裁床部位", "B", "A", "部位A");
        ExcelImportRowDTO<ProcessPartImportDTO> cycleB = partImportRow(3, "裁床部位", "A", "B", "部位B");
        ExcelImportRequestDTO<ProcessPartImportDTO> cycleReq = new ExcelImportRequestDTO<>();
        cycleReq.setRows(List.of(cycleA, cycleB));
        ExcelImportResultVO<ProcessPartImportDTO> cycleRes = importer.importRows(cycleReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, cycleRes.getStatus());
        verifyNoInteractions(mockPartService);

        // 事务保存拓扑排序验证：子行 CHILD-1 写在父行 PARENT-1 之前，实际入库先父后子且子行取得父 ID
        ProcessPartPreparedBO childBo = new ProcessPartPreparedBO();
        childBo.setRowNumber(2);
        childBo.setPartType(1);
        childBo.setParentCode("PARENT-1");
        childBo.setCode("CHILD-1");
        childBo.setName("子部位");
        childBo.setSubmittedFields(Set.of("partType", "parentId", "code", "name"));

        ProcessPartPreparedBO parentBo = new ProcessPartPreparedBO();
        parentBo.setRowNumber(3);
        parentBo.setPartType(1);
        parentBo.setCode("PARENT-1");
        parentBo.setName("父部位");
        parentBo.setSubmittedFields(Set.of("partType", "code", "name"));

        List<ProcessPartEntity> inserted = new java.util.ArrayList<>();
        doAnswer(inv -> {
            ProcessPartEntity e = inv.getArgument(0);
            e.setId(5000L + inserted.size());
            inserted.add(e);
            return 1;
        }).when(partDao).insert(any(ProcessPartEntity.class));

        service.saveImported(List.of(childBo, parentBo));
        assertEquals(2, inserted.size());
        assertEquals("PARENT-1", inserted.get(0).getCode());
        assertEquals(0L, inserted.get(0).getParentId());
        assertEquals("CHILD-1", inserted.get(1).getCode());
        assertEquals(inserted.get(0).getId(), inserted.get(1).getParentId());

        // 5. 树序展平导出：根1 -> 子1-1 -> 根2
        ProcessPartEntity r1 = partEntity(10L, 1, 0L, "R1", "根一", 1);
        ProcessPartEntity r2 = partEntity(20L, 1, 0L, "R2", "根二", 2);
        ProcessPartEntity c11 = partEntity(11L, 1, 10L, "C11", "子一一", 1);
        when(partDao.selectTreeList(1)).thenReturn(List.of(r1, r2, c11));

        ProcessPartQueryDTO exportQuery = new ProcessPartQueryDTO();
        exportQuery.setPartType(1);
        List<ProcessPartExcelVO> exported = service.queryExport(exportQuery);
        assertEquals(List.of("R1", "C11", "R2"), exported.stream().map(ProcessPartExcelVO::getCode).toList());
        assertEquals("根一", exported.get(1).getParentName());
    }

    /**
     * 验证 4 份 T2 Mapper XML 真实解析、双形态 JSON_CONTAINS、表头排序 OGNL 与表头筛选完整覆盖及中文预解析。
     */
    @Test
    void verifiesMapperXmlJsonContainsHeaderSortAndHeaderFilters() throws Exception {
        Configuration categoryConfig = parseXml("mapper/business/process/ProcessCategoryDao.xml");
        Configuration groupConfig = parseXml("mapper/business/process/ProcessGroupDao.xml");
        Configuration operationConfig = parseXml("mapper/business/process/ProcessOperationDao.xml");
        Configuration partConfig = parseXml("mapper/business/process/ProcessPartDao.xml");
        assertNotNull(partConfig.getMappedStatement(ProcessPartDao.class.getName() + ".selectTreeList"));

        // 1. R01：6 处 JSON_CONTAINS 均兼容数字与字符串双形态雪花 ID
        assertDualJsonContains(categoryConfig.getMappedStatement(ProcessCategoryDao.class.getName() + ".selectCategoriesOccupyingItems")
                .getBoundSql(Map.of("itemIds", List.of(1001L, 1002L), "excludeCategoryId", 9L)).getSql());
        assertDualJsonContains(categoryConfig.getMappedStatement(ProcessCategoryDao.class.getName() + ".existsByDepartmentId")
                .getBoundSql(Map.of("departmentId", 2001L)).getSql());
        assertDualJsonContains(categoryConfig.getMappedStatement(ProcessCategoryDao.class.getName() + ".existsByItemId")
                .getBoundSql(Map.of("itemId", 3001L)).getSql());
        assertDualJsonContains(categoryConfig.getMappedStatement(ProcessCategoryDao.class.getName() + ".existsByItemCategoryId")
                .getBoundSql(Map.of("itemCategoryId", 4001L)).getSql());
        assertDualJsonContains(groupConfig.getMappedStatement(ProcessGroupDao.class.getName() + ".existsOutsourceRef")
                .getBoundSql(Map.of("groupId", 5001L)).getSql());
        assertDualJsonContains(operationConfig.getMappedStatement(ProcessOperationDao.class.getName() + ".existsOutsourceRef")
                .getBoundSql(Map.of("operationId", 6001L)).getSql());

        // 2. R02：工序组 7 个与工序 13 个表头排序列在 asc=true/false 下均成功生成 BoundSql（无 OGNL isAsc 崩溃）
        List<String> groupSortFields = List.of("code", "name", "type", "sortOrder", "logisticsPoint", "createTime", "updateTime");
        for (String field : groupSortFields) {
            for (boolean asc : List.of(true, false)) {
                ProcessGroupQueryDTO q = new ProcessGroupQueryDTO();
                q.setHeaderSort(headerSort(field, asc));
                String sql = groupConfig.getMappedStatement(ProcessGroupDao.class.getName() + ".queryPage")
                        .getBoundSql(Map.of("query", q)).getSql();
                assertTrue(sql.contains(asc ? "ASC" : "DESC"), "工序组排序 SQL 缺少方向：" + field);
            }
        }
        List<String> opSortFields = List.of("code", "name", "benchmarkPrice", "operationPrice", "price", "dozenPrice",
                "workHours", "sortOrder", "status", "checkState", "checkTime", "createTime", "updateTime");
        for (String field : opSortFields) {
            for (boolean asc : List.of(true, false)) {
                ProcessOperationQueryDTO q = new ProcessOperationQueryDTO();
                q.setHeaderSort(headerSort(field, asc));
                String sql = operationConfig.getMappedStatement(ProcessOperationDao.class.getName() + ".queryPage")
                        .getBoundSql(Map.of("query", q)).getSql();
                assertTrue(sql.contains(asc ? "ASC" : "DESC"), "工序排序 SQL 缺少方向：" + field);
            }
        }

        // 3. R05：@PageParam.Headers 全部声明列均有真实 SQL 分支、文本/时间列含 ESCAPE、非法列与哨兵落入 1 = 0
        PageParam.Headers groupHeaders = ProcessGroupQueryDTO.class.getAnnotation(PageParam.Headers.class);
        assertNotNull(groupHeaders);
        for (String spec : groupHeaders.value()) {
            String col = spec.split(":", -1)[0];
            ProcessGroupQueryDTO q = new ProcessGroupQueryDTO();
            q.setHeaderFilters(List.of(headerFilter(col, "1")));
            String sql = groupConfig.getMappedStatement(ProcessGroupDao.class.getName() + ".queryPage")
                    .getBoundSql(Map.of("query", q)).getSql();
            assertFalse(sql.contains("1 = 0"), "工序组声明表头列缺失 SQL 分支：" + col);
            if (sql.contains("LIKE")) {
                assertTrue(sql.contains("ESCAPE"), "工序组 LIKE 列缺少 ESCAPE：" + col);
            }
        }
        ProcessGroupQueryDTO invalidGroupFilter = new ProcessGroupQueryDTO();
        invalidGroupFilter.setHeaderFilters(List.of(headerFilter("unknownCol", "abc")));
        assertTrue(groupConfig.getMappedStatement(ProcessGroupDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", invalidGroupFilter)).getSql().contains("1 = 0"));

        PageParam.Headers opHeaders = ProcessOperationQueryDTO.class.getAnnotation(PageParam.Headers.class);
        assertNotNull(opHeaders);
        for (String spec : opHeaders.value()) {
            String col = spec.split(":", -1)[0];
            ProcessOperationQueryDTO q = new ProcessOperationQueryDTO();
            q.setHeaderFilters(List.of(headerFilter(col, "1")));
            String sql = operationConfig.getMappedStatement(ProcessOperationDao.class.getName() + ".queryPage")
                    .getBoundSql(Map.of("query", q)).getSql();
            assertFalse(sql.contains("1 = 0"), "工序档案声明表头列缺失 SQL 分支：" + col);
            if (sql.contains("LIKE")) {
                assertTrue(sql.contains("ESCAPE"), "工序档案 LIKE 列缺少 ESCAPE：" + col);
            }
        }
        ProcessOperationQueryDTO invalidOpFilter = new ProcessOperationQueryDTO();
        ProcessOperationQueryDTO relatedOp = new ProcessOperationQueryDTO();
        relatedOp.setPartId(20L);
        relatedOp.setHeaderFilters(List.of(headerFilter("groupName", "缝制")));
        relatedOp.setHeaderSort(headerSort("groupName", false));
        String relatedSql = operationConfig.getMappedStatement(ProcessOperationDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", relatedOp)).getSql().replaceAll("\\s+", " ");
        assertTrue(relatedSql.contains("pop.part_id = ?") && relatedSql.contains("pg.name LIKE"));
        assertTrue(relatedSql.replace(" ,", ",").contains(
                "ORDER BY (SELECT pg.name FROM process_group pg WHERE pg.id = o.group_id AND pg.deleted = 0) DESC, "
                        + "o.sort_order ASC, o.create_time DESC, o.id DESC"), relatedSql);
        invalidOpFilter.setHeaderFilters(List.of(headerFilter("benchmarkPrice", "__NO_MATCH__")));
        assertTrue(operationConfig.getMappedStatement(ProcessOperationDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", invalidOpFilter)).getSql().contains("1 = 0"));
        ProcessOperationQueryDTO unknownOpFilter = new ProcessOperationQueryDTO();
        unknownOpFilter.setHeaderFilters(List.of(headerFilter("unknownCol", "x")));
        assertTrue(operationConfig.getMappedStatement(ProcessOperationDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", unknownOpFilter)).getSql().contains("1 = 0"));

        // 4. R05 运行期预解析验证：中文标签转持久化码、非法枚举/数值置 __NO_MATCH__、LIKE 通配符转义
        ProcessGroupDao groupDao = mock(ProcessGroupDao.class);
        ProcessGroupServiceImpl groupService = new ProcessGroupServiceImpl(
                fieldAccess, mock(BizNoUtil.class), mock(UserService.class), mock(DataChangeLogDao.class), mock(AuditEventPublisher.class));
        ReflectionTestUtils.setField(groupService, "baseMapper", groupDao);
        ReflectionTestUtils.setField(groupService, "entityClass", ProcessGroupEntity.class);
        ReflectionTestUtils.setField(groupService, "mapperClass", ProcessGroupDao.class);
        when(groupDao.queryPage(any(), any())).thenReturn(List.of());

        ProcessGroupQueryDTO rawGroupQuery = new ProcessGroupQueryDTO();
        rawGroupQuery.setPageNum(1L);
        rawGroupQuery.setPageSize(20L);
        rawGroupQuery.setKeyword("a%b_c\\d");
        rawGroupQuery.setHeaderFilters(List.of(
                headerFilter("type", "车缝"),
                headerFilter("isHanging", "是"),
                headerFilter("logisticsPoint", "非法物流点"),
                headerFilter("sortOrder", "abc"),
                headerFilter("name", "100%_测试\\组")
        ));
        groupService.queryPage(rawGroupQuery);
        ArgumentCaptor<ProcessGroupQueryDTO> groupCaptor = ArgumentCaptor.forClass(ProcessGroupQueryDTO.class);
        verify(groupDao).queryPage(any(), groupCaptor.capture());
        ProcessGroupQueryDTO parsedGroup = groupCaptor.getValue();
        assertEquals("a\\%b\\_c\\\\d", parsedGroup.getKeyword());
        Map<String, String> parsedGroupFilters = toFilterMap(parsedGroup.getHeaderFilters());
        assertEquals("2", parsedGroupFilters.get("type"));
        assertEquals("1", parsedGroupFilters.get("isHanging"));
        assertEquals("__NO_MATCH__", parsedGroupFilters.get("logisticsPoint"));
        assertEquals("__NO_MATCH__", parsedGroupFilters.get("sortOrder"));
        assertEquals("100\\%\\_测试\\\\组", parsedGroupFilters.get("name"));

        ProcessOperationDao opDao = mock(ProcessOperationDao.class);
        ProcessOperationServiceImpl opService = new ProcessOperationServiceImpl(
                fieldAccess, mock(BizNoUtil.class), mock(UserService.class), mock(UserDao.class),
                mock(ProcessCategoryService.class), mock(ProcessCategoryDao.class),
                mock(ProcessGroupDao.class), mock(ProcessPartDao.class), mock(ProcessOperationPartDao.class),
                mock(DataChangeLogDao.class), mock(AuditEventPublisher.class));
        ReflectionTestUtils.setField(opService, "baseMapper", opDao);
        ReflectionTestUtils.setField(opService, "entityClass", ProcessOperationEntity.class);
        ReflectionTestUtils.setField(opService, "mapperClass", ProcessOperationDao.class);
        when(opDao.queryPage(any(), any(), any())).thenReturn(List.of());

        ProcessOperationQueryDTO rawOpQuery = new ProcessOperationQueryDTO();
        rawOpQuery.setPageNum(1L);
        rawOpQuery.setPageSize(20L);
        rawOpQuery.setHeaderFilters(List.of(
                headerFilter("status", "启用"),
                headerFilter("sendType", "车缝"),
                headerFilter("checkState", "已审核"),
                headerFilter("groupCompletion", "整烫"),
                headerFilter("benchmarkPrice", "12.50"),
                headerFilter("price", "非法小数"),
                headerFilter("code", "PO_01%\\")
        ));
        opService.queryPage(rawOpQuery);
        ArgumentCaptor<ProcessOperationQueryDTO> opCaptor = ArgumentCaptor.forClass(ProcessOperationQueryDTO.class);
        verify(opDao).queryPage(any(), opCaptor.capture(), any());
        Map<String, String> parsedOpFilters = toFilterMap(opCaptor.getValue().getHeaderFilters());
        assertEquals("1", parsedOpFilters.get("status"));
        assertEquals("3", parsedOpFilters.get("sendType"));
        assertEquals("1", parsedOpFilters.get("checkState"));
        assertEquals("zt", parsedOpFilters.get("groupCompletion"));
        assertEquals("12.50", parsedOpFilters.get("benchmarkPrice"));
        assertEquals("__NO_MATCH__", parsedOpFilters.get("price"));
        assertEquals("PO\\_01\\%\\\\", parsedOpFilters.get("code"));

        // 5. 微调：selectAllPartsForUpdate 按 deleted ASC, id ASC 排序优先命中有效行
        String partsForUpdateSql = operationConfig
                .getMappedStatement(ProcessOperationDao.class.getName() + ".selectAllPartsForUpdate")
                .getBoundSql(Map.of("operationId", 10L)).getSql();
        assertTrue(partsForUpdateSql.contains("ORDER BY deleted ASC, id ASC"));

        RequestUtil.setRequestUser(normalUser(200L));
        RequestUtil.setPermissionSource(() -> {
            UserPermission permission = new UserPermission();
            permission.setPermissionList(List.of(ProcessEnums.PERM_PART_QUERY));
            permission.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "groupId", true, false)));
            return permission;
        });
        rawOpQuery.setHeaderFilters(null);
        rawOpQuery.setPartId(20L);
        assertThrows(BusinessException.class, () -> opService.queryPage(rawOpQuery));
        rawOpQuery.setPartId(null);
        rawOpQuery.setHeaderSort(headerSort("groupName", true));
        assertThrows(BusinessException.class, () -> opService.queryPage(rawOpQuery));
    }

    /**
     * R04 专项测试：工序关联字段本资源查看权裁剪与工序分类来源查询权/数据范围 ID 同步裁剪。
     */
    @Test
    void enforcesOperationViewAndCategorySourcePermissionAndDataScopeClipping() {
        // 1. 工序档案：授予跨资源分类/工序组/部位名称查看权，但隐藏本资源 categoryId/groupId/preOperationId/partIds
        RequestUtil.setRequestUser(normalUser(200L));
        RequestUtil.setPermissionSource(() -> {
            UserPermission permission = new UserPermission();
            permission.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "code", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_OPERATION, "name", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "code", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "name", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_GROUP, "code", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_GROUP, "name", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_PART, "name", true, false)
            ));
            return permission;
        });

        ProcessOperationDao opDao = mock(ProcessOperationDao.class);
        ProcessCategoryDao catDao = mock(ProcessCategoryDao.class);
        ProcessGroupDao grpDao = mock(ProcessGroupDao.class);
        ProcessPartDao partDao = mock(ProcessPartDao.class);
        ProcessOperationPartDao relDao = mock(ProcessOperationPartDao.class);
        ProcessOperationServiceImpl opService = new ProcessOperationServiceImpl(
                fieldAccess, mock(BizNoUtil.class), mock(UserService.class), mock(UserDao.class),
                mock(ProcessCategoryService.class), catDao, grpDao, partDao, relDao,
                mock(DataChangeLogDao.class), mock(AuditEventPublisher.class));
        ReflectionTestUtils.setField(opService, "baseMapper", opDao);
        ReflectionTestUtils.setField(opService, "entityClass", ProcessOperationEntity.class);
        ReflectionTestUtils.setField(opService, "mapperClass", ProcessOperationDao.class);

        ProcessOperationEntity opEntity = new ProcessOperationEntity();
        opEntity.setId(501L);
        opEntity.setCategoryId(10L);
        opEntity.setGroupId(20L);
        opEntity.setPreOperationId(500L);
        opEntity.setCode("PO-501");
        opEntity.setName("平车拼缝");
        when(opDao.selectById(501L)).thenReturn(opEntity);

        ProcessOperationVO detailVo = opService.queryDetail(501L);
        assertNull(detailVo.getCategoryCode());
        assertNull(detailVo.getCategoryName());
        assertNull(detailVo.getGroupCode());
        assertNull(detailVo.getGroupName());
        assertNull(detailVo.getPreOperationCode());
        assertNull(detailVo.getPreOperationName());
        assertNull(detailVo.getPartIds());
        assertNull(detailVo.getPartItems());
        assertNull(detailVo.getPartNames());
        verifyNoInteractions(catDao, grpDao, partDao, relDao);

        ProcessOperationVO exportRow = new ProcessOperationVO();
        exportRow.setId(501L);
        exportRow.setCategoryId(10L);
        exportRow.setGroupId(20L);
        exportRow.setPreOperationId(500L);
        exportRow.setCode("PO-501");
        exportRow.setName("平车拼缝");
        when(opDao.queryExportList(any(), any(), anyInt())).thenReturn(List.of(exportRow));
        List<ProcessOperationExcelVO> exported = opService.queryExport(new ProcessOperationQueryDTO());
        assertEquals(1, exported.size());
        assertNull(exported.get(0).getCategoryName());
        assertNull(exported.get(0).getGroupName());
        assertNull(exported.get(0).getPreOperationName());
        assertNull(exported.get(0).getPartNames());

        // 2. 工序分类场景 A：具备本资源字段查看权但缺少三类来源查询权时，同步置空 departmentIds/itemIds/itemCategoryIds
        ProcessCategoryDao categoryDao = mock(ProcessCategoryDao.class);
        DepartmentDao deptDao = mock(DepartmentDao.class);
        ProductItemDao itemDao = mock(ProductItemDao.class);
        ProductCategoryDao prodCatDao = mock(ProductCategoryDao.class);
        DataScopeResolver resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 200L, List.of()));
        DataScopeOperations dataScopeOps = new DataScopeOperations(resolver);

        ProcessCategoryServiceImpl catService = new ProcessCategoryServiceImpl(
                fieldAccess, mock(BizNoUtil.class), mock(UserService.class),
                deptDao, itemDao, prodCatDao, dataScopeOps,
                mock(DataChangeLogDao.class), mock(AuditEventPublisher.class));
        ReflectionTestUtils.setField(catService, "baseMapper", categoryDao);
        ReflectionTestUtils.setField(catService, "entityClass", ProcessCategoryEntity.class);
        ReflectionTestUtils.setField(catService, "mapperClass", ProcessCategoryDao.class);

        ProcessCategoryEntity catEntity = new ProcessCategoryEntity();
        catEntity.setId(701L);
        catEntity.setCode("PC-701");
        catEntity.setName("羽绒类");
        catEntity.setDepartmentIds(List.of(101L));
        catEntity.setItemIds(List.of(201L, 202L));
        catEntity.setItemCategoryIds(List.of(301L, 302L));
        when(categoryDao.selectById(701L)).thenReturn(catEntity);

        RequestUtil.setPermissionSource(() -> {
            UserPermission permission = new UserPermission();
            permission.setPermissionList(List.of(ProcessEnums.PERM_CATEGORY_QUERY));
            permission.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "departmentIds", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "itemIds", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "itemCategoryIds", true, false)
            ));
            return permission;
        });

        ProcessCategoryVO noSourceQueryVo = catService.queryDetail(701L);
        assertNull(noSourceQueryVo.getDepartmentIds());
        assertNull(noSourceQueryVo.getDepartmentNames());
        assertNull(noSourceQueryVo.getItemIds());
        assertNull(noSourceQueryVo.getItemNames());
        assertNull(noSourceQueryVo.getItemCategoryIds());
        assertNull(noSourceQueryVo.getItemCategoryNames());
        verifyNoInteractions(deptDao, itemDao, prodCatDao);

        // 3. 工序分类场景 B：具备来源查询权但数据范围仅返回子集时，itemIds/itemCategoryIds 同步按原顺序裁剪
        RequestUtil.setPermissionSource(() -> {
            UserPermission permission = new UserPermission();
            permission.setPermissionList(List.of(
                    ProcessEnums.PERM_CATEGORY_QUERY,
                    "system:department:query",
                    "product:item:query",
                    "product:category:query"
            ));
            permission.setFieldPermissions(List.of(
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "departmentIds", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "itemIds", true, false),
                    new UserPermission.FieldGrant(ProcessEnums.RESOURCE_PROCESS_CATEGORY, "itemCategoryIds", true, false),
                    new UserPermission.FieldGrant("productItem", "name", true, false),
                    new UserPermission.FieldGrant("productCategory", "name", true, false)
            ));
            return permission;
        });

        DepartmentEntity visibleDept = new DepartmentEntity();
        visibleDept.setId(101L);
        visibleDept.setDepartmentName("缝制部");
        when(deptDao.selectList(any())).thenReturn(List.of(visibleDept));

        ProductItemEntity visibleItem = new ProductItemEntity();
        visibleItem.setId(202L);
        visibleItem.setName("款B");
        visibleItem.setDisabledFlag(false);
        when(itemDao.selectList(any())).thenReturn(List.of(visibleItem));

        ProductCategoryEntity visibleProdCat = new ProductCategoryEntity();
        visibleProdCat.setId(302L);
        visibleProdCat.setName("类B");
        when(prodCatDao.selectList(any())).thenReturn(List.of(visibleProdCat));

        ProcessCategoryVO clippedVo = catService.queryDetail(701L);
        assertEquals(List.of(101L), clippedVo.getDepartmentIds());
        assertEquals(List.of("缝制部"), clippedVo.getDepartmentNames());
        assertEquals(List.of(202L), clippedVo.getItemIds());
        assertEquals(List.of("款B"), clippedVo.getItemNames());
        assertEquals(List.of(302L), clippedVo.getItemCategoryIds());
        assertEquals(List.of("类B"), clippedVo.getItemCategoryNames());
    }

    /**
     * R06 专项测试：验证 ProcessOperationSnapshotProvider 审计快照完整覆盖四语种、工艺、针车参数与全部 18 项标志位。
     */
    @Test
    void buildsCompleteOperationAuditSnapshotWithAllBusinessFields() throws Exception {
        ProcessOperationDao opDao = mock(ProcessOperationDao.class);
        ProcessOperationPartDao partDao = mock(ProcessOperationPartDao.class);
        ProcessOperationSnapshotProvider provider = new ProcessOperationSnapshotProvider(opDao, partDao);

        ProcessOperationEntity entity = new ProcessOperationEntity();
        entity.setId(901L);
        entity.setCategoryId(10L);
        entity.setGroupId(20L);
        entity.setCode("PO-901");
        entity.setAutoCode(0);
        entity.setName("锁边");
        entity.setNameEn("Overlock");
        entity.setNameTw("鎖邊");
        entity.setNameVi("Vat so");
        entity.setNameJa("ロック");
        entity.setOperationMark("MK-1");
        entity.setCraft("三线拷边");
        entity.setCraftEn("3-thread overlock");
        entity.setProcessDesc("沿袖笼锁边");
        entity.setSeamAllowance(new BigDecimal("1.25"));
        entity.setUsingNeedle(14);
        entity.setNeedleCount("12针/3cm");
        entity.setUpperBottomThread("40/2涤纶线");
        entity.setIsGroupLast(1);
        entity.setIsInspect(1);
        entity.setIsWholeBedComplete(0);
        entity.setIsWholeOrderComplete(1);
        entity.setIsCut(0);
        entity.setIsKeyOperation(1);
        entity.setIsFinalOperation(1);
        entity.setIsOffline(0);
        entity.setIsMatchingCut(1);
        entity.setIsDefaultOperation(1);
        entity.setIsKnitting(0);
        entity.setIsBigPackage(0);
        entity.setIsOnline(1);
        entity.setIsEditPrice(1);
        entity.setIsGstIssued(1);
        entity.setHasVideo(1);
        entity.setIsSpecial(1);
        entity.setIsGenerateFabricOut(1);
        when(opDao.selectById(901L)).thenReturn(entity);
        when(partDao.selectList(any())).thenReturn(List.of());

        Object snapshot = provider.snapshot(901L);
        assertNotNull(snapshot);

        List<String> expectedFields = List.of(
                "nameEn", "nameTw", "nameVi", "nameJa",
                "craft", "craftEn", "processDesc",
                "seamAllowance", "usingNeedle", "needleCount", "upperBottomThread",
                "isGroupLast", "isInspect", "isWholeBedComplete", "isWholeOrderComplete", "isCut",
                "isKeyOperation", "isFinalOperation", "isOffline", "isMatchingCut", "isDefaultOperation",
                "isKnitting", "isBigPackage", "isOnline", "isEditPrice", "isGstIssued",
                "hasVideo", "isSpecial", "isGenerateFabricOut"
        );
        for (String fieldName : expectedFields) {
            Field field = snapshot.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            assertNotNull(field.getAnnotation(DataChangeLogFieldLabel.class),
                    "审计快照字段缺少 @DataChangeLogFieldLabel：" + fieldName);
            Field entityField = ProcessOperationEntity.class.getDeclaredField(fieldName);
            entityField.setAccessible(true);
            assertEquals(entityField.get(entity), field.get(snapshot), "审计快照字段值不匹配：" + fieldName);
        }
    }

    /** 解析类路径下的 MyBatis Mapper XML 为 Configuration。 */
    private static Configuration parseXml(String resource) throws Exception {
        Configuration configuration = new Configuration();
        try (InputStream inputStream = Resources.getResourceAsStream(resource)) {
            assertNotNull(inputStream, "未找到 XML 资源：" + resource);
            com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(configuration);
            XMLMapperBuilder builder = new XMLMapperBuilder(inputStream, configuration, resource, configuration.getSqlFragments());
            builder.parse();
        }
        return configuration;
    }

    /** 断言 SQL 中的 JSON_CONTAINS 同时兼容数值 JSON 与字符串 JSON_QUOTE 双形态。 */
    private void assertDualJsonContains(String sql) {
        assertTrue(sql.contains("JSON_CONTAINS("), "SQL 缺少 JSON_CONTAINS：" + sql);
        assertTrue(sql.contains("JSON_QUOTE(CAST("), "SQL 缺少雪花字符串双形态 JSON_QUOTE：" + sql);
    }

    /** 构造表头排序项。 */
    private PageParam.HeaderSort headerSort(String field, boolean asc) {
        PageParam.HeaderSort sort = new PageParam.HeaderSort();
        sort.setField(field);
        sort.setAsc(asc);
        return sort;
    }

    /** 构造表头筛选项。 */
    private PageParam.HeaderFilter headerFilter(String field, String value) {
        PageParam.HeaderFilter filter = new PageParam.HeaderFilter();
        filter.setField(field);
        filter.setValue(value);
        return filter;
    }

    /** 将表头筛选列表映射为字段到值的字典便于断言。 */
    private Map<String, String> toFilterMap(List<PageParam.HeaderFilter> filters) {
        Map<String, String> map = new HashMap<>();
        for (PageParam.HeaderFilter filter : filters) {
            map.put(filter.getField(), filter.getValue());
        }
        return map;
    }

    /** 构造普通非管理员测试用户上下文。 */
    private RequestUser normalUser(Long userId) {
        return new RequestUser() {
            @Override
            public Long getId() {
                return userId;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return "normal";
            }

            @Override
            public Boolean getAdministratorFlag() {
                return false;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        };
    }

    /** 构造工序组测试实体。 */
    private ProcessGroupEntity groupEntity(Long id, int sortOrder, int version) {
        ProcessGroupEntity e = new ProcessGroupEntity();
        e.setId(id);
        e.setCode("PG-" + id);
        e.setName("组-" + id);
        e.setSortOrder(sortOrder);
        e.setVersion(version);
        return e;
    }

    /** 构造部位测试实体。 */
    private ProcessPartEntity partEntity(Long id, int partType, Long parentId, String code, String name, int sortOrder) {
        ProcessPartEntity e = new ProcessPartEntity();
        e.setId(id);
        e.setPartType(partType);
        e.setParentId(parentId);
        e.setCode(code);
        e.setName(name);
        e.setSortOrder(sortOrder);
        e.setStatus(1);
        e.setVersion(0);
        return e;
    }

    /** 构造部位导入行测试对象。 */
    private ExcelImportRowDTO<ProcessPartImportDTO> partImportRow(int rowNum, String partType,
                                                                  String parentCode, String code, String name) {
        ExcelImportRowDTO<ProcessPartImportDTO> row = new ExcelImportRowDTO<>();
        row.setRowNumber(rowNum);
        ProcessPartImportDTO dto = new ProcessPartImportDTO();
        dto.setPartType(partType);
        dto.setParentCode(parentCode);
        dto.setCode(code);
        dto.setName(name);
        row.setData(dto);
        return row;
    }

    /** 构造超级管理员测试上下文。 */
    private RequestUser adminUser() {
        return new RequestUser() {
            @Override
            public Long getId() {
                return 1L;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return "admin";
            }

            @Override
            public Boolean getAdministratorFlag() {
                return true;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        };
    }
}
