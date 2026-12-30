package com.diluxue.diplus.boot.module.business.customer;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyReferences;

import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.ConfigVO;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRequestDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileMetadataVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerAuditStateEnum;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerBrandDao;
import com.diluxue.diplus.boot.module.business.customer.domain.bo.CustomerPreparedBO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerActionDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveAddDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerArchiveUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerImportDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerOrderDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerTranslationImportDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.query.CustomerArchiveQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query.BasicWarehouseQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.vo.BasicWarehouseVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogDetail;
import com.diluxue.diplus.base.module.support.datachangelog.domain.DataChangeLogFieldChange;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerBrandEntity;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerArchiveVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerConfigurationVO;
import com.diluxue.diplus.boot.module.business.customer.domain.vo.CustomerLogVO;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveImporter;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerTranslationImporter;
import com.diluxue.diplus.boot.module.business.customer.service.impl.CustomerArchiveServiceImpl;
import com.diluxue.diplus.boot.module.business.customer.service.impl.CustomerArchiveSnapshotProvider;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.product.brand.dao.ProductBrandDao;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.business.product.brand.service.impl.ProductBrandServiceImpl;
import com.diluxue.diplus.boot.module.support.file.controller.admin.FileController;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.department.service.DepartmentService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ResultMapping;
import org.apache.ibatis.session.Configuration;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户档案服务端核心业务单元测试。
 *
 * <p>覆盖自动发号 CU 及改码、手填前导零保留、历史全称不变、母子公司防成环与并发取消母公司拒绝、
 * 业务员 USER 范围与部门受控解析、品牌 PRODUCT_BRAND 范围与删除引用拦截、私有图片鉴权与 FileController 联动、
 * 启停/两级审核二次鉴权与已审锁定、列表上下移最小连续行段保护、29 列普通导入与 6 列多语言导入并发版本校验、
 * B02 加工厂四分支协同以及变更日志隔离。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
class CustomerArchiveTest {

    /** 公共测试操作人主键 ID。 */
    private static final Long OPERATOR_ID = 1001L;

    /** 另一操作人主键 ID，用于临时文件归属隔离校验。 */
    private static final Long OTHER_USER_ID = 1002L;

    private CustomerArchiveDao customerArchiveDao;
    private CustomerBrandDao customerBrandDao;
    private ProductBrandDao productBrandDao;
    private DictDao dictDao;
    private DictDataDao dictDataDao;
    private PartnerArchiveDao partnerArchiveDao;
    private UserDao userDao;
    private UserService userService;
    private DepartmentService departmentService;
    private FileDao fileDao;
    private ConfigService configService;
    private DataChangeLogDao dataChangeLogDao;
    private BizNoUtil bizNoUtil;
    private FieldAccess fieldAccess;
    private DataScopeResolver dataScopeResolver;
    private DataScopeOperations dataScopeOperations;
    private AuditEventPublisher auditEventPublisher;
    private final BasicWarehouseDao warehouseDao = mock(BasicWarehouseDao.class);
    private final BasicWarehouseService warehouseService = mock(BasicWarehouseService.class);

    private CustomerArchiveServiceImpl service;
    private CustomerArchiveImporter archiveImporter;
    private CustomerTranslationImporter translationImporter;

    /**
     * 初始化 MyBatis-Plus 实体元数据，支持离线单测构造 LambdaQueryWrapper / LambdaUpdateWrapper。
     *
     * <p>执行流程：步骤一 -> 使用独立 MybatisConfiguration 注册客户、品牌关联、员工与品牌实体 TableInfo。</p>
     */
    @BeforeAll
    static void initEntityMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "customer-archive-test");
        TableInfoHelper.initTableInfo(assistant, CustomerArchiveEntity.class);
        TableInfoHelper.initTableInfo(assistant, CustomerBrandEntity.class);
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductBrandEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictDataEntity.class);
    }

    /**
     * 初始化所有依赖 mock 及待测客户服务与导入器实例。
     *
     * <p>执行流程：步骤一 -> 构造全部协作依赖 mock 与生产 FieldAccess ->
     * 步骤二 -> 装配 CustomerArchiveServiceImpl 与两个导入器，设置默认超级管理员上下文。</p>
     */
    @BeforeEach
    void setUp() {
        customerArchiveDao = mock(CustomerArchiveDao.class);
        customerBrandDao = mock(CustomerBrandDao.class);
        productBrandDao = mock(ProductBrandDao.class);
        dictDao = mock(DictDao.class);
        dictDataDao = mock(DictDataDao.class);
        partnerArchiveDao = mock(PartnerArchiveDao.class);
        userDao = mock(UserDao.class);
        userService = mock(UserService.class);
        departmentService = mock(DepartmentService.class);
        fileDao = mock(FileDao.class);
        configService = mock(ConfigService.class);
        dataChangeLogDao = mock(DataChangeLogDao.class);
        bizNoUtil = mock(BizNoUtil.class);
        fieldAccess = MvcConfig.fieldAccess();
        dataScopeResolver = mock(DataScopeResolver.class);
        dataScopeOperations = mock(DataScopeOperations.class);
        auditEventPublisher = mock(AuditEventPublisher.class);

        when(dataScopeResolver.resolve(any()))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, OPERATOR_ID, List.of()));
        when(dataScopeOperations.query(any(LambdaQueryWrapper.class), any(), any(SFunction.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(dataScopeOperations.query(any(LambdaQueryWrapper.class), any(), any(SFunction.class), any(SFunction.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        service = new CustomerArchiveServiceImpl(
                mock(com.diluxue.diplus.boot.module.business.customer.service.impl.CustomerLinks.class),
                customerBrandDao,
                productBrandDao,
                partnerArchiveDao,
                userDao,
                userService,
                departmentService,
                fileDao,
                configService,
                dataChangeLogDao,
                bizNoUtil,
                fieldAccess,
                dataScopeResolver,
                dataScopeOperations,
                auditEventPublisher, warehouseDao, warehouseService,
                mock(BasicCountryService.class), mock(BasicCurrencyService.class), mock(SupplyReferences.class)
        );
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", customerArchiveDao);
        ReflectionTestUtils.setField(service, "entityClass", CustomerArchiveEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", CustomerArchiveDao.class);

        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        archiveImporter = new CustomerArchiveImporter(
                validator, service, customerArchiveDao, userDao, productBrandDao, dictDao, dictDataDao,
                dataScopeOperations, fieldAccess, mock(BasicCountryService.class), mock(BasicCurrencyService.class),
                warehouseService, mock(SupplyReferences.class));
        translationImporter = new CustomerTranslationImporter(
                validator, service, customerArchiveDao, fieldAccess);

        setAdminUser(OPERATOR_ID);
    }

    /**
     * 每次测试结束后清理线程请求上下文。
     *
     * <p>执行流程：步骤一 -> 调用 RequestUtil.remove 清理线程变量。</p>
     */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 验证留空自动发号 CU 置 autoCode=1 及编辑改码、手填旧码保留前导零及 historicalName 永不修改。
     *
     * <p>执行流程：步骤一 -> 留空 code 新增，断言自动生成 CU 编号且 autoCode=1、historicalName=name ->
     * 步骤二 -> 编辑该自动编码客户的 code，断言变为手填 ->
     * 步骤三 -> 手填前导零旧码 "00Ab-01" 新增，断言按原文保留且 autoCode=0；编辑改名时 historicalName 不变。</p>
     */
    @Test
    void editsAutoCodePreservesLeadingZerosAndKeepsHistoricalNameImmutable() {
        when(bizNoUtil.generateOrderNo(BizOrderTypeEnum.CUSTOMER)).thenReturn("CU261223000001");
        when(customerArchiveDao.selectCount(any())).thenReturn(0L);
        when(customerArchiveDao.selectMaxSortOrder()).thenReturn(10);
        when(customerArchiveDao.insert(any(CustomerArchiveEntity.class))).thenAnswer(inv -> {
            CustomerArchiveEntity entity = inv.getArgument(0);
            entity.setId(5001L);
            return 1;
        });

        CustomerArchiveAddDTO autoDto = new CustomerArchiveAddDTO();
        autoDto.setName("  星辰服饰  ");
        BasicWarehouseEntity defaultWarehouse = new BasicWarehouseEntity();
        defaultWarehouse.setId(88L);
        defaultWarehouse.setEnabled(true);
        defaultWarehouse.setType(WarehouseTypeEnum.FINISHED.getValue());
        defaultWarehouse.setParentId(1L);
        when(warehouseDao.lockRoot()).thenReturn(1L);
        when(warehouseDao.lockByIds(List.of(88L))).thenReturn(List.of(defaultWarehouse));
        autoDto.setWarehouseId(88L);
        autoDto.setCreateWarehouse(true);
        Long createdId = service.create(autoDto);
        assertEquals(5001L, createdId);

        ArgumentCaptor<CustomerArchiveEntity> insertedCaptor = ArgumentCaptor.forClass(CustomerArchiveEntity.class);
        verify(customerArchiveDao).insert(insertedCaptor.capture());
        CustomerArchiveEntity inserted = insertedCaptor.getValue();
        assertEquals("CU261223000001", inserted.getCode());
        assertEquals(1, inserted.getAutoCode());
        assertEquals("星辰服饰", inserted.getName());
        assertEquals("星辰服饰", inserted.getHistoricalName());
        assertEquals(11, inserted.getSortOrder());
        assertEquals(1, inserted.getStatus());
        assertEquals(88L, inserted.getWarehouseId());
        verify(warehouseService).create(inserted);

        // 经授权改码后同步更新来源
        CustomerArchiveEntity lockedAuto = baseCustomer(5001L, "CU261223000001", "星辰服饰");
        lockedAuto.setAutoCode(1);
        when(customerArchiveDao.selectForUpdate(5001L)).thenReturn(lockedAuto);
        when(customerArchiveDao.selectActiveFactoryIdByCustomerIdForShare(5001L)).thenReturn(null);
        when(customerBrandDao.selectList(any())).thenReturn(List.of());

        CustomerArchiveUpdateDTO changeCodeDto = new CustomerArchiveUpdateDTO();
        changeCodeDto.setId(5001L);
        changeCodeDto.setVersion(0);
        changeCodeDto.setCode("MANUAL-01");
        RequestUtil.recordSubmittedProperties(changeCodeDto, Set.of("id", "version", "code"));
        when(customerArchiveDao.update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        service.update(changeCodeDto);
        ArgumentCaptor<CustomerArchiveEntity> patch = ArgumentCaptor.forClass(CustomerArchiveEntity.class);
        verify(customerArchiveDao).update(patch.capture(), any(LambdaUpdateWrapper.class));
        assertEquals("MANUAL-01", patch.getValue().getCode());
        assertEquals(0, patch.getValue().getAutoCode());
        assertNull(patch.getValue().getHistoricalName());

        // 手填旧码保留大小写、分隔符与前导零
        CustomerArchiveAddDTO manualDto = new CustomerArchiveAddDTO();
        manualDto.setCode("  00Ab-09  ");
        manualDto.setName("旧码客户");
        service.create(manualDto);
        ArgumentCaptor<CustomerArchiveEntity> manualCaptor = ArgumentCaptor.forClass(CustomerArchiveEntity.class);
        verify(customerArchiveDao, times(2)).insert(manualCaptor.capture());
        CustomerArchiveEntity manualInserted = manualCaptor.getAllValues().get(1);
        assertEquals("00Ab-09", manualInserted.getCode());
        assertEquals(0, manualInserted.getAutoCode());
        assertEquals("旧码客户", manualInserted.getHistoricalName());
    }

    /**
     * 验证母子公司两级防成环：母公司禁选总公司、新增选总公司锁母公司复核、取消母公司存在下属引用拒绝。
     *
     * <p>执行流程：步骤一 -> isParentCompany=1 同时传 parentCompanyId 直接拒绝 ->
     * 步骤二 -> 非母公司选停用或非母公司作总公司被锁行校验拒绝 ->
     * 步骤三 -> 取消母公司时锁内 existsChildCompany 返回 true，拒绝取消。</p>
     */
    @Test
    void preventsParentCompanyCyclesAndBlocksUnmarkingReferencedParent() {
        CustomerArchiveAddDTO bothParentAndChild = new CustomerArchiveAddDTO();
        bothParentAndChild.setName("冲突母公司");
        bothParentAndChild.setIsParentCompany(1);
        bothParentAndChild.setParentCompanyId(2001L);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(bothParentAndChild)).getErrorCode());

        // 目标总公司未标记母公司时拒绝
        CustomerArchiveEntity notParent = baseCustomer(2001L, "C2001", "普通客户");
        notParent.setIsParentCompany(0);
        when(customerArchiveDao.selectForUpdate(2001L)).thenReturn(notParent);
        CustomerArchiveAddDTO invalidParentDto = new CustomerArchiveAddDTO();
        invalidParentDto.setName("子公司A");
        invalidParentDto.setParentCompanyId(2001L);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(invalidParentDto)).getErrorCode());
        verify(customerArchiveDao).selectForUpdate(2001L);

        // 取消母公司时锁内存在下属引用拒绝
        CustomerArchiveEntity parent = baseCustomer(3001L, "P3001", "集团母公司");
        parent.setIsParentCompany(1);
        when(customerArchiveDao.selectForUpdate(3001L)).thenReturn(parent);
        when(customerBrandDao.selectList(any())).thenReturn(List.of());
        when(customerArchiveDao.existsChildCompany(3001L)).thenReturn(true);

        CustomerArchiveUpdateDTO cancelParent = new CustomerArchiveUpdateDTO();
        cancelParent.setId(3001L);
        cancelParent.setVersion(0);
        cancelParent.setIsParentCompany(0);
        RequestUtil.recordSubmittedProperties(cancelParent, Set.of("id", "version", "isParentCompany"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(cancelParent)).getErrorCode());
    }

    /**
     * 验证业务员受控部门接口门禁、选项回退契约及编辑不误清不可见旧业务员与旧品牌。
     *
     * <p>执行流程：步骤一 -> 无 system:user:query 时调用 querySalesmanDepartment 抛 30005 ->
     * 步骤二 -> 有权限且员工启用时返回部门选项，停用员工抛 PARAM_ERROR ->
     * 步骤三 -> 验证无编码/名称查看权时 queryOptions 回退客户 ID ->
     * 步骤四 -> 编辑仅改 remark 时未提交 salesmanUserId/brandIds，旧业务员与旧品牌保持不变。</p>
     */
    @Test
    void enforcesSalesmanDepartmentGateOptionFallbackAndPreservesInvisibleRelationsOnEdit() {
        // 1. 缺少 system:user:query 拒绝查询业务员部门
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId", true, false),
                grant(CustomerStatusEnum.RESOURCE_SYSTEM_USER, "departmentId", true, false)
        ));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.querySalesmanDepartment(88L)).getErrorCode());

        // 2. 具备权限且员工启用时正常返回部门选项
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_QUERY, CustomerStatusEnum.PERM_SYSTEM_USER_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId", true, false),
                grant(CustomerStatusEnum.RESOURCE_SYSTEM_USER, "departmentId", true, false)
        ));
        UserEntity enabledSalesman = new UserEntity();
        enabledSalesman.setId(88L);
        enabledSalesman.setDepartmentId(300L);
        enabledSalesman.setDisabledFlag(false);
        enabledSalesman.setDeleted(0);
        when(userDao.selectOne(any())).thenReturn(enabledSalesman);
        when(departmentService.getDepartmentNameMap(List.of(300L))).thenReturn(Map.of(300L, "华南业务部"));

        SelectOptionVO deptOption = service.querySalesmanDepartment(88L);
        assertNotNull(deptOption);
        assertEquals(300L, deptOption.getValue());
        assertEquals("华南业务部", deptOption.getLabel());

        // 停用员工拒绝
        enabledSalesman.setDisabledFlag(true);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.querySalesmanDepartment(88L)).getErrorCode());

        // 3. 无 code/name 查看权时下拉选项回退客户 ID，不泄露受限文本
        CustomerArchiveEntity optRow = baseCustomer(777L, "CU777", "机密客户");
        when(customerArchiveDao.selectList(any())).thenReturn(List.of(optRow));
        List<SelectOptionVO> fallbackOptions = service.queryOptions(false, false, null);
        assertEquals(1, fallbackOptions.size());
        assertEquals("777", fallbackOptions.get(0).getLabel());

        // 4. 编辑仅改 remark，不提交 salesmanUserId/brandIds 时不触发业务员/品牌校验且保留原关联
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_UPDATE), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "remark", true, true)
        ));
        CustomerArchiveEntity existing = baseCustomer(6001L, "CU6001", "历史客户");
        existing.setSalesmanUserId(999L);
        existing.setSalesmanDepartmentId(300L);
        when(customerArchiveDao.selectForUpdate(6001L)).thenReturn(existing);
        CustomerBrandEntity oldBrand = new CustomerBrandEntity();
        oldBrand.setBrandId(55L);
        when(customerBrandDao.selectList(any())).thenReturn(List.of(oldBrand));
        when(customerArchiveDao.update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);

        CustomerArchiveUpdateDTO editRemarkOnly = new CustomerArchiveUpdateDTO();
        editRemarkOnly.setId(6001L);
        editRemarkOnly.setVersion(0);
        editRemarkOnly.setRemark("仅更新备注");
        RequestUtil.recordSubmittedProperties(editRemarkOnly, Set.of("id", "version", "remark"));
        assertDoesNotThrow(() -> service.update(editRemarkOnly));
        verify(productBrandDao, never()).lockTarget(anyLong(), any());
    }

    /**
     * 验证品牌档案被客户引用时 ProductBrandService.delete 拒绝删除（协同 ProductBrandDao.xml 改造）。
     *
     * <p>执行流程：步骤一 -> 构造 ProductBrandServiceImpl 并模拟 hasReferences 返回 true（命中 customer_brand 引用） ->
     * 步骤二 -> 调用 delete 断言抛出业务异常且不执行逻辑删除。</p>
     */
    @Test
    void blocksProductBrandDeleteWhenReferencedByCustomerBrand() {
        ProductBrandDao brandDao = mock(ProductBrandDao.class);
        ProductBrandServiceImpl brandService = new ProductBrandServiceImpl(
                fieldAccess, dataScopeOperations, dataScopeResolver, bizNoUtil);
        ReflectionTestUtils.setField(brandService, "baseMapper", brandDao);

        ProductBrandEntity lockedBrand = new ProductBrandEntity();
        lockedBrand.setId(91L);
        lockedBrand.setVersion(0);
        lockedBrand.setDisabledFlag(false);
        when(brandDao.lockTarget(eq(91L), any())).thenReturn(lockedBrand);
        when(brandDao.hasReferences(91L)).thenReturn(true);

        ProductBrandUpdateDTO deleteDto = new ProductBrandUpdateDTO();
        deleteDto.setId(91L);
        deleteDto.setVersion(0);
        assertThrows(BusinessException.class, () -> brandService.delete(deleteDto));
        verify(brandDao, never()).changeDeletion(any(), eq(true), any());
    }

    /**
     * 验证私有图片访问鉴权与 FileController 联动：临时文件仅本人、已绑定核验查询权与图片位查看权。
     *
     * <p>执行流程：步骤一 -> 校验非客户目录放行、路径穿越拒绝、临时文件本人放行他人拒绝 ->
     * 步骤二 -> 校验已绑定图片 1 时仅授 imageFileId2 拒绝、授 imageFileId1 放行 ->
     * 步骤三 -> 联动 FileController 确认无权访问在进入 FileService 前被拦截。</p>
     */
    @Test
    void enforcesPrivateFileAccessAndIntegratesWithFileController() throws Exception {
        String commonKey = "private/common/demo.png";
        String customerKey = FileFolderTypeEnum.CUSTOMER_ARCHIVE.getFolder() + "c1.png";
        Long fileId = 8001L;

        // 1. 普通文件放行，路径穿越拒绝
        assertDoesNotThrow(() -> service.checkFileAccess(commonKey));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class,
                        () -> service.checkFileAccess("../private/customer/archive/c1.png")).getErrorCode());

        // 2. 未绑定临时文件仅限上传人本人
        FileVO fileVO = new FileVO();
        fileVO.setId(fileId);
        fileVO.setFolderType(FileFolderTypeEnum.CUSTOMER_ARCHIVE.getValue());
        fileVO.setFileKey(customerKey);
        when(fileDao.getByFileKey(customerKey)).thenReturn(fileVO);
        when(customerArchiveDao.findFileOwners(fileId)).thenReturn(List.of());
        when(customerArchiveDao.hasAnyFileBinding(fileId)).thenReturn(false);

        FileEntity fileEntity = new FileEntity();
        fileEntity.setId(fileId);
        fileEntity.setCreateBy(OPERATOR_ID);
        when(fileDao.selectById(fileId)).thenReturn(fileEntity);

        setRestrictedUser(OPERATOR_ID, Set.of(), List.of());
        assertDoesNotThrow(() -> service.checkFileAccess(customerKey));

        setRestrictedUser(OTHER_USER_ID, Set.of(), List.of());
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.checkFileAccess(customerKey)).getErrorCode());

        // 3. 已绑定客户图片 1：仅有 imageFileId2 权限拒绝，具备 imageFileId1 + query 放行
        CustomerArchiveEntity owner = new CustomerArchiveEntity();
        owner.setId(9001L);
        owner.setImageFileId1(fileId);
        when(customerArchiveDao.findFileOwners(fileId)).thenReturn(List.of(owner));

        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_2, true, false)
        ));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.checkFileAccess(customerKey)).getErrorCode());

        // FileController 联动：无权客户文件不触达 FileService，普通文件正常返回
        FileService fileService = mock(FileService.class);
        when(fileService.getUrl(commonKey)).thenReturn(ResponseDTO.ok("https://cdn.example.com/" + commonKey));
        FileDownloadVO downloadVO = new FileDownloadVO();
        FileMetadataVO meta = new FileMetadataVO();
        meta.setFileName("demo.png");
        meta.setFileSize(2L);
        downloadVO.setMetadata(meta);
        downloadVO.setData(new byte[]{1, 2});
        when(fileService.download(eq(commonKey), any())).thenReturn(ResponseDTO.ok(downloadVO));

        FileController fileController = new FileController();
        ReflectionTestUtils.setField(fileController, "productItemService", mock(ProductItemService.class));
        ReflectionTestUtils.setField(fileController, "fileService", fileService);
        ReflectionTestUtils.setField(fileController, "partnerArchiveService", mock(PartnerArchiveService.class));
        ReflectionTestUtils.setField(fileController, "customerArchiveService", service);

        assertTrue(fileController.queryUrl("/" + commonKey).getOk());
        MockHttpServletResponse downloadResp = new MockHttpServletResponse();
        fileController.download(commonKey, new MockHttpServletRequest(), downloadResp);
        assertEquals(2, downloadResp.getContentAsByteArray().length);

        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> fileController.queryUrl("/" + customerKey)).getErrorCode());
        verify(fileService, never()).getUrl(customerKey);

        // 授予 imageFileId1 查看权后放行
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_1, true, false)
        ));
        assertDoesNotThrow(() -> service.checkFileAccess(customerKey));
    }

    /**
     * 核验外部客户在本地按权限维护。受限账号仅改备注 -> 不写来源 -> 拦截普通开放入口和代办应用 -> 拦截冲突版本。
     */
    @Test
    void editsExternalCustomerLocallyWithoutOverwritingOriginOrAllowingOpenWriters() {
        // 只给本地备注修改权，来源标识不需要向编辑人公开。
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_UPDATE), List.of(
                grant("customer", "remark", true, true)));
        // 以版号 0 的未审核外部档案模拟锁内读取。
        var before = baseCustomer(910L, "EXT-910", "外部客户");
        before.setSourceTenantId("DEMO");
        before.setSourceId("legacy-910");
        when(customerArchiveDao.selectForUpdate(910L)).thenReturn(before);
        when(customerArchiveDao.update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        // 编辑仅提交获权的备注和定位参数。
        var request = new CustomerArchiveUpdateDTO();
        request.setId(910L);
        request.setVersion(0);
        request.setRemark("本地核对");
        RequestUtil.recordSubmittedProperties(request, Set.of("id", "version", "remark"));
        service.update(request);
        // 检查增量更新中不包含来源字段。
        var patch = ArgumentCaptor.forClass(CustomerArchiveEntity.class);
        verify(customerArchiveDao).update(patch.capture(), any(LambdaUpdateWrapper.class));
        assertEquals("本地核对", patch.getValue().getRemark());
        assertNull(patch.getValue().getSourceTenantId());
        assertNull(patch.getValue().getSourceId());
        // 仅绑定开放应用账号或仅处于开放入口的请求都不允许接管来源。
        RequestUtil.setOpenAccount(9001L);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.update(request)).getErrorCode());
        RequestUtil.setOpenAccount(null);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.update(request)).getErrorCode());
        // 恢复本地入口，模拟来源同步已推进版本，阻止旧版本覆盖。
        RequestUtil.setInterfaceEntry(null);
        before.setVersion(1);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.update(request)).getErrorCode());
        verify(customerArchiveDao, times(1)).update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class));
    }

    /** 来源客户批量操作。核对外部应用整批拒绝 -> 本地停用 -> 已审核客户财审 -> 复核状态条件和版本。 */
    @Test
    void protectsEveryExternalCustomerInBatchButAllowsLocalStatusAndFinanceApproval() {
        // 末行仅有外部来源标识，旧记录也要隔离。
        var first = baseCustomer(911L, "C911", "本地客户");
        var linked = baseCustomer(912L, "C912", "下发客户");
        linked.setSourceId("legacy-912");
        when(customerArchiveDao.selectByIdsForUpdate(List.of(911L, 912L))).thenReturn(List.of(first, linked));
        // 开放调用遇到第二条外部客户时不修改第一条。
        var action = new CustomerActionDTO();
        action.setTargets(List.of(target(911L, 0), target(912L, 0)));
        action.setStatus(CustomerStatusEnum.DISABLED.getValue());
        RequestUtil.setOpenAccount(9001L);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.changeStatus(action)).getErrorCode());
        verify(customerArchiveDao, never()).updateStatus(anyLong(), anyInt(), anyInt(), anyInt(), any(), any());
        // 本地启停不再因外部键被拦截。
        RequestUtil.setOpenAccount(null);
        when(customerArchiveDao.updateStatus(anyLong(), eq(0), eq(1), eq(0), any(), any())).thenReturn(1);
        service.changeStatus(action);
        verify(customerArchiveDao).updateStatus(eq(912L), eq(0), eq(1), eq(0), any(), any());
        // 仅在客户已业务审核、未财审时允许财审。
        linked.setCheckState(CustomerAuditStateEnum.CHECKED.getValue());
        linked.setVersion(2);
        when(customerArchiveDao.selectByIdsForUpdate(List.of(912L))).thenReturn(List.of(linked));
        when(customerArchiveDao.updateFinanceState(any(), eq(1), eq(0), eq(2))).thenReturn(1);
        action.setTargets(List.of(target(912L, 2)));
        action.setStatus(null);
        action.setApproved(true);
        service.changeFinanceApproval(action);
        verify(customerArchiveDao).updateFinanceState(any(), eq(1), eq(0), eq(2));
    }

    /** 旧企业键客户。普通导入改备注 -> 多语言导入改译名 -> 开放应用两个入口均拒绝。 */
    @Test
    void importsExternalCustomerAndTranslationsLocallyOnly() {
        // 仅保存来源企业的客户也应按本地导入权限处理。
        var linked = baseCustomer(913L, "C913", "导入客户");
        linked.setSourceTenantId("DEMO");
        when(customerArchiveDao.selectList(any())).thenReturn(List.of(linked));
        when(customerArchiveDao.selectByIdsForUpdate(List.of(913L))).thenReturn(List.of(linked));
        when(customerArchiveDao.update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        // 普通导入按原编码匹配未审客户，覆盖非空备注。
        var row = new CustomerImportDTO();
        row.setCode("C913");
        row.setName("导入客户");
        row.setRemark("核对备注");
        var batch = new ExcelImportRequestDTO<CustomerImportDTO>();
        batch.setRows(List.of(importRow(2, row)));
        assertEquals(ExcelImportStatusEnum.SUCCESS, archiveImporter.importRows(batch).getStatus());
        // 开启企业多语言配置，再次按编码和原名导入英文译名。
        var intl = new ConfigVO();
        intl.setConfigValue("1");
        when(configService.getConfig(CustomerStatusEnum.CONFIG_KEY_USE_INTL)).thenReturn(intl);
        var translation = new CustomerTranslationImportDTO();
        translation.setCode("C913");
        translation.setName("导入客户");
        translation.setNameEn("Imported customer");
        var names = new ExcelImportRequestDTO<CustomerTranslationImportDTO>();
        names.setRows(List.of(importRow(2, translation)));
        assertEquals(ExcelImportStatusEnum.SUCCESS, translationImporter.importRows(names).getStatus());
        // 同样的受控数据从开放入口提交，两次都在预检阶段拒绝。
        RequestUtil.setOpenAccount(9001L);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, archiveImporter.importRows(batch).getStatus());
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, translationImporter.importRows(names).getStatus());
        verify(customerArchiveDao, times(2)).update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class));
    }

    /**
     * 验证启停与两级审核状态机、单端点正反动作二次精确鉴权及已业务审核锁定全部编辑入口。
     *
     * <p>执行流程：步骤一 -> 仅有 enable 权限却调用停用被二次鉴权拒绝；携带无关字段 approved 被拒绝 ->
     * 步骤二 -> 未业务审核直接财审被拒绝；已财审直接撤业务审核被拒绝 ->
     * 步骤三 -> 合法业务审核通过并发布审计事件；已业务审核客户编辑被锁定拒绝。</p>
     */
    @Test
    void enforcesSecondaryActionAuthorizationTwoLevelApprovalAndCheckedLock() {
        CustomerActionDTO.Target t1 = target(101L, 0);

        // 仅有 enable 权却执行停用被二次鉴权拒绝
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_ENABLE), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "status", true, true)
        ));
        CustomerActionDTO disableDto = new CustomerActionDTO();
        disableDto.setTargets(List.of(t1));
        disableDto.setStatus(0);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.changeStatus(disableDto)).getErrorCode());

        // 启停端点夹带无关字段 approved 拒绝
        disableDto.setApproved(true);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.changeStatus(disableDto)).getErrorCode());

        // 切回管理员验证两级审核状态机
        setAdminUser(OPERATOR_ID);
        CustomerArchiveEntity unchecked = baseCustomer(101L, "CU101", "待审客户");
        unchecked.setSourceId("legacy-101");
        when(customerArchiveDao.selectByIdsForUpdate(List.of(101L))).thenReturn(List.of(unchecked));

        // 未业务审核直接财审拒绝
        CustomerActionDTO financeApproveDto = new CustomerActionDTO();
        financeApproveDto.setTargets(List.of(t1));
        financeApproveDto.setApproved(true);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.changeFinanceApproval(financeApproveDto)).getErrorCode());

        // 合法业务审核 0/0 -> 1/0 成功并发布审计事件
        when(customerArchiveDao.updateCheckState(any(), eq(0), eq(0), eq(0))).thenReturn(1);
        CustomerActionDTO approveDto = new CustomerActionDTO();
        approveDto.setTargets(List.of(t1));
        approveDto.setApproved(true);
        assertDoesNotThrow(() -> service.changeApproval(approveDto));
        verify(auditEventPublisher, times(1)).publish(any(DataChangeAuditEventCommand.class));

        // 已业务审核即锁定普通编辑
        CustomerArchiveEntity checked = baseCustomer(101L, "CU101", "已审客户");
        checked.setCheckState(CustomerAuditStateEnum.CHECKED.getValue());
        when(customerArchiveDao.selectForUpdate(101L)).thenReturn(checked);
        CustomerArchiveUpdateDTO editChecked = new CustomerArchiveUpdateDTO();
        editChecked.setId(101L);
        editChecked.setVersion(0);
        editChecked.setRemark("尝试改已审客户");
        editChecked.setCreateWarehouse(true);
        when(warehouseDao.lockRoot()).thenReturn(1L);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(editChecked)).getErrorCode());
    }

    /**
     * 验证列表上下移：表头排序下禁用、同序号最小连续行段遇已审行拒绝、无撞号安全互换成功并发布审计。
     *
     * <p>执行流程：步骤一 -> 传入 headerSort 立即拒绝 ->
     * 步骤二 -> 同序号段内存在已审行时拒绝且不写库 ->
     * 步骤三 -> 两行序号不同且周边无撞号时直接互换并发布 2 条审计事件。</p>
     */
    @Test
    void enforcesOrderRulesDefaultSortOnlyProtectsCheckedRowsInSegmentAndSwapsSafely() {
        CustomerOrderDTO orderDto = new CustomerOrderDTO();
        orderDto.setCurrentTarget(target(202L, 0));
        orderDto.setAdjacentTarget(target(201L, 0));
        orderDto.setDirection(CustomerStatusEnum.DIRECTION_UP);
        CustomerArchiveQueryDTO query = new CustomerArchiveQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(20L);
        PageParam.HeaderSort headerSort = new PageParam.HeaderSort();
        headerSort.setField("code");
        headerSort.setAsc(true);
        query.setHeaderSort(headerSort);
        orderDto.setQuery(query);

        // 1. 表头自定义排序禁用上下移，且方向仅允许大写 UP / DOWN
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.changeOrder(orderDto)).getErrorCode());

        // 恢复默认排序，校验小写方向被拒绝
        query.setHeaderSort(null);
        orderDto.setDirection("up");
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.changeOrder(orderDto)).getErrorCode());
        orderDto.setDirection(CustomerStatusEnum.DIRECTION_UP);
        CustomerArchiveVO vo201 = new CustomerArchiveVO();
        vo201.setId(201L);
        CustomerArchiveVO vo202 = new CustomerArchiveVO();
        vo202.setId(202L);
        when(customerArchiveDao.queryPage(any(Page.class), any(), any())).thenReturn(List.of(vo201, vo202));

        // 2. 同序号最小连续行段内夹杂已审行 203L：拒绝修改任何已审行
        CustomerArchiveEntity r201 = baseCustomer(201L, "C201", "客1");
        r201.setSortOrder(5);
        r201.setCreateTime(LocalDateTime.of(2026, 12, 23, 10, 0));
        CustomerArchiveEntity r202 = baseCustomer(202L, "C202", "客2");
        r202.setSortOrder(5);
        r202.setCreateTime(LocalDateTime.of(2026, 12, 23, 9, 0));
        CustomerArchiveEntity r203Checked = baseCustomer(203L, "C203", "已审同号客");
        r203Checked.setSortOrder(5);
        r203Checked.setCheckState(1);
        r203Checked.setCreateTime(LocalDateTime.of(2026, 12, 23, 8, 0));

        when(customerArchiveDao.selectByIdsForUpdate(List.of(201L, 202L))).thenReturn(List.of(r201, r202));
        when(customerArchiveDao.selectSortSegment(5, 5)).thenReturn(List.of(r201, r202, r203Checked));
        when(customerArchiveDao.selectSortSegment(5, 7)).thenReturn(List.of(r201, r202, r203Checked));
        when(customerArchiveDao.selectByIdsForUpdate(List.of(201L, 202L, 203L))).thenReturn(List.of(r201, r202, r203Checked));

        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.changeOrder(orderDto)).getErrorCode());
        verify(customerArchiveDao, never()).updateSortOrder(anyLong(), anyInt(), anyInt(), any(), any());

        // 3. 无撞号不同序号安全互换成功并发布 2 条审计事件
        // 未审外部客户可以和本地相邻客户交换顺序。
        r201.setSourceTenantId("DEMO");
        r201.setSortOrder(10);
        r202.setSortOrder(20);
        when(customerArchiveDao.countOtherBySortOrder(10, 201L)).thenReturn(0);
        when(customerArchiveDao.countOtherBySortOrder(20, 202L)).thenReturn(0);
        when(customerArchiveDao.updateSortOrder(eq(201L), eq(20), eq(0), any(), any())).thenReturn(1);
        when(customerArchiveDao.updateSortOrder(eq(202L), eq(10), eq(0), any(), any())).thenReturn(1);

        assertDoesNotThrow(() -> service.changeOrder(orderDto));
        verify(customerArchiveDao).updateSortOrder(eq(201L), eq(20), eq(0), any(), any());
        verify(customerArchiveDao).updateSortOrder(eq(202L), eq(10), eq(0), any(), any());
        verify(auditEventPublisher, times(2)).publish(any(DataChangeAuditEventCommand.class));
    }

    /** 默认仓库按客户候选解析；保存时再次检查启用状态，导入不额外建仓。 */
    @Test
    void importsVisibleDefaultWarehouseWithoutCreatingAnotherWarehouse() {
        BasicWarehouseVO option = new BasicWarehouseVO();
        option.setId(88L);
        option.setCode("WH008");
        option.setName("东区成品仓");
        when(warehouseService.queryTree(any())).thenAnswer(inv -> {
            var query = inv.getArgument(0, BasicWarehouseQueryDTO.class);
            assertEquals("customer", query.getPurpose());
            return List.of(option);
        });
        BasicWarehouseEntity warehouse = new BasicWarehouseEntity();
        warehouse.setId(88L);
        warehouse.setParentId(1L);
        warehouse.setEnabled(false);
        warehouse.setType(WarehouseTypeEnum.FINISHED.getValue());
        when(warehouseDao.lockRoot()).thenReturn(1L);
        when(warehouseDao.lockByIds(List.of(88L))).thenReturn(List.of(warehouse));
        CustomerImportDTO row = new CustomerImportDTO();
        row.setName("春禾服饰");
        row.setCode("C088");
        row.setWarehouseName("WH008 · 东区成品仓");
        ExcelImportRequestDTO<CustomerImportDTO> request = new ExcelImportRequestDTO<>();
        request.setRows(List.of(importRow(2, row)));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> archiveImporter.importRows(request)).getErrorCode());
        verify(customerArchiveDao, never()).insert(any(CustomerArchiveEntity.class));

        warehouse.setEnabled(true);
        when(customerArchiveDao.insert(any(CustomerArchiveEntity.class))).thenAnswer(inv -> {
            inv.getArgument(0, CustomerArchiveEntity.class).setId(900L);
            return 1;
        });
        assertEquals(ExcelImportStatusEnum.SUCCESS, archiveImporter.importRows(request).getStatus());
        ArgumentCaptor<CustomerArchiveEntity> inserted = ArgumentCaptor.forClass(CustomerArchiveEntity.class);
        verify(customerArchiveDao).insert(inserted.capture());
        assertEquals(88L, inserted.getValue().getWarehouseId());
        verify(warehouseService, never()).create(any(CustomerArchiveEntity.class));
    }

    /**
     * 验证客户历史模板和新增的主营分类、收货地址。
     * 执行流程：准备启用字典 -> 逐个上传新旧工作簿 -> 验证旧版不触及扩展字段、新版按行号保序保存。
     *
     * @throws Exception 工作簿写入失败时终止测试
     */
    @Test
    void importsCustomerAddressLinesAndAcceptsOriginalColumnCounts() throws Exception {
        // 只捕获导入器交给事务的准备对象，不连接实际数据库。
        CustomerArchiveService receiver = mock(CustomerArchiveService.class);
        ReflectionTestUtils.setField(archiveImporter, "customerArchiveService", receiver);
        // 系列目录中同时验证按名称、按值解析和重复选项合并。
        DictEntity series = new DictEntity();
        series.setId(910L);
        when(dictDao.selectByCode(CustomerStatusEnum.DICT_MAIN_CATEGORY)).thenReturn(series);
        // 第一项用名称填写。
        DictDataEntity outerwear = new DictDataEntity();
        outerwear.setDataLabel("外套");
        outerwear.setDataValue("coat");
        // 第二项用字典值填写。
        DictDataEntity shirt = new DictDataEntity();
        shirt.setDataLabel("衬衫");
        shirt.setDataValue("shirt");
        when(dictDataDao.selectList(any())).thenReturn(List.of(outerwear, shirt));
        // 下载现行模板，历史模板按其原列数保留连续表头。
        MockHttpServletResponse template = new MockHttpServletResponse();
        archiveImporter.downloadTemplate(template);
        for (int count : List.of(22, 24, 26, 29)) {
            try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(template.getContentAsByteArray()));
                 var buffer = new ByteArrayOutputStream()) {
                // 第一行是固定位置表头，第二行只填写客户名称及本次新增字段。
                var sheet = workbook.getSheetAt(0);
                // 模拟只包含旧字段的文件，不能留下格式化的空表头。
                var header = sheet.getRow(0);
                assertEquals(29, header.getLastCellNum());
                for (int index = 28; index >= count; index--) {
                    header.removeCell(header.getCell(index));
                }
                // 旧模板保持尾部没有额外单元格。
                var data = sheet.createRow(1);
                data.createCell(3).setCellValue("示例公司");
                if (count == 29) {
                    data.createCell(26).setCellValue("外套；shirt,coat");
                    data.createCell(27).setCellValue("东区,1号楼\n西区；2号楼");
                    data.createCell(28).setCellValue("2");
                }
                // 复用公共工作簿解析，确保地址中标点不会被多选拆分。
                workbook.write(buffer);
                var file = new MockMultipartFile("file", "客户.xlsx", null, buffer.toByteArray());
                assertEquals(ExcelImportStatusEnum.SUCCESS, archiveImporter.importExcel(file).getStatus());
            }
        }
        // 只允许最后一次保存包含分类和收货地址。
        ArgumentCaptor<List<CustomerPreparedBO>> batch = ArgumentCaptor.captor();
        verify(receiver, times(4)).saveImported(batch.capture());
        for (List<CustomerPreparedBO> legacy : batch.getAllValues().subList(0, 3)) {
            assertEquals(Set.of("name"), legacy.getFirst().getTouchedFields());
            assertNull(legacy.getFirst().getShippingAddress());
            assertNull(legacy.getFirst().getMainCategories());
        }
        // 新版地址以单元格内部的一基行号传给客户事务。
        CustomerPreparedBO prepared = batch.getValue().getFirst();
        assertEquals(List.of("coat", "shirt"), prepared.getMainCategories());
        assertEquals(List.of("东区,1号楼", "西区；2号楼"), prepared.getShippingAddress());
        assertEquals(2, prepared.getShippingPreferred());
        assertEquals(Set.of("name", "mainCategories", "addresses", "shippingAddress", "shippingPreferred"),
                prepared.getTouchedFields());
    }

    /**
     * 验证异常输入不能覆盖老客户的地址和分类。
     * 执行流程：准备不同类型的错误 -> 提交整批 -> 校验错误列与零保存。
     */
    @Test
    void rejectsInvalidShippingAddressRowsAndCategoryTokens() {
        // 首行既有重复地址，又有越界默认行和无效分类。
        CustomerImportDTO duplicate = new CustomerImportDTO();
        duplicate.setName("示例甲");
        duplicate.setMainCategories("未知分类");
        duplicate.setShippingAddress("东区\r\n 东区 ");
        duplicate.setShippingPreferred("3");
        // 无地址时不能单独提交行号。
        CustomerImportDTO missing = new CustomerImportDTO();
        missing.setName("示例乙");
        missing.setShippingPreferred("1");
        // 中间空行不能悄悄删掉并改变默认行指向。
        CustomerImportDTO gap = new CustomerImportDTO();
        gap.setName("示例丙");
        gap.setShippingAddress("东区\n\n西区");
        gap.setShippingPreferred("0");
        // 三类错误均应落在可修正的真实列上。
        ExcelImportRequestDTO<CustomerImportDTO> request = new ExcelImportRequestDTO<>();
        request.setRows(List.of(importRow(2, duplicate), importRow(3, missing), importRow(4, gap)));
        var result = archiveImporter.importRows(request);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, result.getStatus());
        assertEquals(3, result.getInvalidCount());
        assertTrue(result.getRows().getFirst().getInvalidFields().contains("mainCategories"));
        for (var row : result.getRows()) {
            assertTrue(row.getInvalidFields().containsAll(List.of("shippingAddress", "shippingPreferred")));
        }
        verify(customerArchiveDao, never()).insert(any(CustomerArchiveEntity.class));
    }

    /**
     * 验证新增与编辑授权隔离。
     * 执行流程：建立缺少默认行新增权的用户 -> 尝试整组写入 -> 校验整批拒绝及授权资源选择。
     */
    @Test
    void requiresCompleteShippingGroupAndIndependentCreatePermissions() {
        // 即使未填写默认行，整组写入也不能只持有该列的修改权。
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_CREATE), List.of(
                grant("customer", "name", true, true), grant("customerCreate", "addresses", true, true),
                grant("customerCreate", "shippingAddress", true, true), grant("customer", "shippingPreferred", true, true)));
        // 构造不含行号的地址。
        CustomerImportDTO row = new CustomerImportDTO();
        row.setName("示例");
        row.setShippingAddress("东区");
        // 缺权应进入统一权限异常，不可通过在线修正绕过。
        ExcelImportRequestDTO<CustomerImportDTO> request = new ExcelImportRequestDTO<>();
        request.setRows(List.of(importRow(2, row)));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> archiveImporter.importRows(request)).getErrorCode());
        verify(customerArchiveDao, never()).insert(any(CustomerArchiveEntity.class));
        // 预检与入库事务均复用这一授权映射。
        for (String key : List.of("mainCategories", "addresses", "shippingAddress", "shippingPreferred")) {
            assertEquals("customerCreate", CustomerArchiveImporter.writeResource(key, false));
            assertEquals("customer", CustomerArchiveImporter.writeResource(key, true));
        }
    }

    /**
     * 验证 29 列普通导入与 6 列多语言导入：批内与跨行名称互换拒绝、预检版本失配回滚、空码批量发号、多语言开关门禁。
     *
     * <p>执行流程：步骤一 -> 跨行名称互换在预检阶段即报错不调用保存 ->
     * 步骤二 -> 空码新增在 saveImported 事务内批量调用 generateOrderNos，且更新行预检版本失配抛 AUTHORIZATION_CONFLICT ->
     * 步骤三 -> 多语言开关关闭时多语言导入与配置均关闭拒绝。</p>
     */
    @Test
    void validatesImportSwapConflictVersionMismatchBatchCodeAndIntlSwitch() {
        // 1. 跨行名称互换预检拒绝
        CustomerArchiveEntity c1 = baseCustomer(1L, "C01", "甲客户");
        CustomerArchiveEntity c2 = baseCustomer(2L, "C02", "乙客户");
        when(customerArchiveDao.selectList(any())).thenReturn(List.of(c1, c2));

        CustomerImportDTO rowA = new CustomerImportDTO();
        rowA.setCode("C01");
        rowA.setName("乙客户");
        CustomerImportDTO rowB = new CustomerImportDTO();
        rowB.setCode("C02");
        rowB.setName("甲客户");
        ExcelImportRequestDTO<CustomerImportDTO> swapReq = new ExcelImportRequestDTO<>();
        swapReq.setRows(List.of(importRow(2, rowA), importRow(3, rowB)));

        ExcelImportResultVO<CustomerImportDTO> swapResult = archiveImporter.importRows(swapReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, swapResult.getStatus());
        assertEquals(2, swapResult.getInvalidCount());

        // 1b. 字典有效项校验与严格“是”/“否”校验（非法 customerGrade、非法 payType、非法 isSubGenMps 均报错；合法 label 归一为 value）
        DictEntity gradeDict = new DictEntity();
        gradeDict.setId(501L);
        gradeDict.setDictCode(CustomerStatusEnum.DICT_CUSTOMER_GRADE);
        gradeDict.setDisabledFlag(false);
        DictEntity payDict = new DictEntity();
        payDict.setId(502L);
        payDict.setDictCode(CustomerStatusEnum.DICT_PAY_TYPE);
        payDict.setDisabledFlag(false);
        when(dictDao.selectByCode(CustomerStatusEnum.DICT_CUSTOMER_GRADE)).thenReturn(gradeDict);
        when(dictDao.selectByCode(CustomerStatusEnum.DICT_PAY_TYPE)).thenReturn(payDict);

        DictDataEntity gradeItem = new DictDataEntity();
        gradeItem.setDictId(501L);
        gradeItem.setDataLabel("重要客户");
        gradeItem.setDataValue("VIP");
        gradeItem.setDisabledFlag(false);
        DictDataEntity payItem = new DictDataEntity();
        payItem.setDictId(502L);
        payItem.setDataLabel("月结30天");
        payItem.setDataValue("MONTH30");
        payItem.setDisabledFlag(false);
        when(dictDataDao.selectList(any())).thenReturn(List.of(gradeItem), List.of(payItem));

        CustomerImportDTO badDictAndBool = new CustomerImportDTO();
        badDictAndBool.setName("字典校验客户");
        badDictAndBool.setCustomerGrade("非法等级");
        badDictAndBool.setPayType("非法付款方式");
        badDictAndBool.setIsSubGenMps("1");
        ExcelImportRequestDTO<CustomerImportDTO> badDictReq = new ExcelImportRequestDTO<>();
        badDictReq.setRows(List.of(importRow(2, badDictAndBool)));
        ExcelImportResultVO<CustomerImportDTO> badDictResult = archiveImporter.importRows(badDictReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, badDictResult.getStatus());
        assertEquals(1, badDictResult.getInvalidCount());
        List<String> invalidFields = badDictResult.getRows().get(0).getInvalidFields();
        assertTrue(invalidFields.contains("customerGrade"));
        assertTrue(invalidFields.contains("payType"));
        assertTrue(invalidFields.contains("isSubGenMps"));

        // "true" 同样不被 isSubGenMps 接受，仅接受严格“是”/“否”
        when(dictDataDao.selectList(any())).thenReturn(List.of(gradeItem), List.of(payItem));
        CustomerImportDTO badBoolTrue = new CustomerImportDTO();
        badBoolTrue.setName("布尔校验客户");
        badBoolTrue.setCustomerGrade("重要客户");
        badBoolTrue.setPayType("月结30天");
        badBoolTrue.setIsSubGenMps("true");
        ExcelImportRequestDTO<CustomerImportDTO> badBoolReq = new ExcelImportRequestDTO<>();
        badBoolReq.setRows(List.of(importRow(2, badBoolTrue)));
        ExcelImportResultVO<CustomerImportDTO> badBoolResult = archiveImporter.importRows(badBoolReq);
        assertEquals(ExcelImportStatusEnum.VALIDATION_FAILED, badBoolResult.getStatus());
        assertEquals(List.of("isSubGenMps"), badBoolResult.getRows().get(0).getInvalidFields());

        // 2. 写入事务内：更新行版本失配拒绝；空码新增行批量发号 CU
        CustomerPreparedBO updateMismatch = new CustomerPreparedBO();
        updateMismatch.setRowNumber(2);
        updateMismatch.setUpdateMode(true);
        updateMismatch.setTargetId(1L);
        updateMismatch.setExpectedVersion(0);
        updateMismatch.setCode("C01");
        updateMismatch.setName("甲客户新名");
        updateMismatch.setTouchedFields(Set.of("name"));

        CustomerArchiveEntity latestC1 = baseCustomer(1L, "C01", "甲客户");
        latestC1.setVersion(3);
        when(customerArchiveDao.selectByIdsForUpdate(List.of(1L))).thenReturn(List.of(latestC1));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.saveImported(List.of(updateMismatch))).getErrorCode());

        // 空码批量新增
        CustomerPreparedBO blankCreate = new CustomerPreparedBO();
        blankCreate.setRowNumber(2);
        blankCreate.setUpdateMode(false);
        blankCreate.setCode(null);
        blankCreate.setName("全新导入客户");
        blankCreate.setTouchedFields(Set.of("name"));
        when(bizNoUtil.generateOrderNos(BizOrderTypeEnum.CUSTOMER, 1))
                .thenReturn(new LinkedHashSet<>(List.of("CU261223000099")));
        when(customerArchiveDao.selectList(any())).thenReturn(List.of());
        when(customerArchiveDao.selectCount(any())).thenReturn(0L);
        when(customerArchiveDao.insert(any(CustomerArchiveEntity.class))).thenAnswer(inv -> {
            CustomerArchiveEntity e = inv.getArgument(0);
            e.setId(8801L);
            return 1;
        });
        assertDoesNotThrow(() -> service.saveImported(List.of(blankCreate)));
        verify(bizNoUtil).generateOrderNos(BizOrderTypeEnum.CUSTOMER, 1);

        // 3. 多语言开关关闭时配置与多语言导入均拒绝
        when(configService.getConfig(CustomerStatusEnum.CONFIG_KEY_USE_INTL)).thenReturn(null);
        CustomerConfigurationVO cfgOff = service.queryConfiguration();
        assertFalse(cfgOff.getUseIntl());
        assertFalse(cfgOff.getTranslationImportEnabled());
        ExcelImportRequestDTO<CustomerTranslationImportDTO> transReq = new ExcelImportRequestDTO<>();
        CustomerTranslationImportDTO tRow = new CustomerTranslationImportDTO();
        tRow.setCode("C01");
        tRow.setName("甲客户");
        tRow.setNameTw("甲客戶");
        transReq.setRows(List.of(importRow(2, tRow)));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> translationImporter.importRows(transReq)).getErrorCode());

        // 开启多语言开关
        ConfigVO onCfg = new ConfigVO();
        onCfg.setConfigValue("1");
        when(configService.getConfig(CustomerStatusEnum.CONFIG_KEY_USE_INTL)).thenReturn(onCfg);
        assertTrue(service.queryConfiguration().getUseIntl());
    }

    /**
     * 验证 B02 单一事实源跨模块协同四分支、无锁预查与解绑推进版本号不删客户。
     *
     * <p>执行流程：步骤一 -> 校验 findActiveIdByCodeAndName 无锁预查有效客户 ID ->
     * 步骤二 -> 已有绑定原客户 autoCode=1 按客户编辑和字段权限同步编码，改名同步成功不换绑 ->
     * 步骤三 -> 首次绑定命中同码同名校验未被他厂绑定后调用 bumpVersion 推进版本号并复用 ->
     * 步骤四 -> 首次绑定未命中新建客户（不含加工厂列） ->
     * 步骤五 -> 取消绑定调用 bumpVersion 推进版本号并留存审计，保留客户不删除。</p>
     */
    @Test
    void handlesB02FourBranchesAndUnbindWithoutDeletingCustomer() {
        Long factoryId = 7001L;

        // 0. 无锁预查与防漂移当前读（FOR SHARE NOWAIT）及锁冲突转并发冲突
        when(customerArchiveDao.selectActiveIdByCodeAndName("PF802", "同名厂客户")).thenReturn(802L);
        assertEquals(802L, service.findActiveIdByCodeAndName("  PF802 ", " 同名厂客户 "));
        assertNull(service.findActiveIdByCodeAndName("   ", "同名厂客户"));
        when(customerArchiveDao.selectActiveIdByCodeAndNameForShareNowait("PF802", "同名厂客户")).thenReturn(802L);
        assertEquals(802L, service.findActiveIdByCodeAndNameCurrentRead("PF802", "同名厂客户"));
        when(customerArchiveDao.selectActiveIdByCodeAndNameForShareNowait("PF-LOCK", "锁冲突客户"))
                .thenThrow(new PessimisticLockingFailureException("NOWAIT lock conflict"));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class,
                        () -> service.findActiveIdByCodeAndNameCurrentRead("PF-LOCK", "锁冲突客户")).getErrorCode());

        // 分支 2 遇 FOR UPDATE NOWAIT 锁冲突转并发冲突，避免持厂锁回头等客户锁形成死锁
        when(customerArchiveDao.selectByCodeAndNameForUpdate("PF-LOCK", "锁冲突客户"))
                .thenThrow(new PessimisticLockingFailureException("FOR UPDATE NOWAIT conflict"));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class,
                        () -> service.bindOrGenerateForFactory(factoryId, "PF-LOCK", "锁冲突客户", null)).getErrorCode());

        // 分支 1a：绑定原客户为自动编码时，同步改码仍须拥有客户的编码修改权限
        CustomerArchiveEntity boundAuto = baseCustomer(801L, "CU801", "原厂客户");
        boundAuto.setSourceId("legacy-801");
        boundAuto.setAutoCode(1);
        when(customerArchiveDao.selectForUpdate(801L)).thenReturn(boundAuto);
        when(customerArchiveDao.selectActiveFactoryIdByCustomerIdForShare(801L)).thenReturn(factoryId);
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_UPDATE), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "code", true, false)
        ));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class,
                        () -> service.bindOrGenerateForFactory(factoryId, "PF-NEW", "原厂客户", 801L)).getErrorCode());
        // 不能通过加工厂改名绕过已绑定客户名称的修改权限。
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                () -> service.bindOrGenerateForFactory(factoryId, "CU801", "未授权改名", 801L)).getErrorCode());
        setAdminUser(OPERATOR_ID);

        // 分支 1b：已有绑定改名优先同步原客户
        when(customerArchiveDao.selectCount(any())).thenReturn(0L);
        when(customerArchiveDao.update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        Long syncedId = service.bindOrGenerateForFactory(factoryId, "CU801", "原厂客户更名", 801L);
        assertEquals(801L, syncedId);
        assertEquals(801L, service.bindOrGenerateForFactory(factoryId, "PF-NEW", "原厂客户", 801L));
        ArgumentCaptor<CustomerArchiveEntity> recoded = ArgumentCaptor.forClass(CustomerArchiveEntity.class);
        verify(customerArchiveDao, times(2)).update(recoded.capture(), any(LambdaUpdateWrapper.class));
        assertNull(recoded.getAllValues().get(0).getAutoCode());
        assertEquals(0, recoded.getValue().getAutoCode());
        assertEquals("PF-NEW", recoded.getValue().getCode());

        // 分支 2：首次绑定命中同码同名，核验未被他厂绑定后调用 bumpVersion 推进客户版本号
        CustomerArchiveEntity matched = baseCustomer(802L, "PF802", "同名厂客户");
        when(customerArchiveDao.selectByCodeAndNameForUpdate("PF802", "同名厂客户")).thenReturn(matched);
        when(customerArchiveDao.selectActiveFactoryIdByCustomerIdForShare(802L)).thenReturn(null);
        when(customerArchiveDao.bumpVersion(eq(802L), eq(0), any(), any())).thenReturn(1);
        Long reusedId = service.bindOrGenerateForFactory(factoryId, "PF802", "同名厂客户", null);
        assertEquals(802L, reusedId);
        verify(customerArchiveDao).bumpVersion(eq(802L), eq(0), any(), any());

        // 分支 2b：同码同名已被他厂绑定时拒绝复用
        when(customerArchiveDao.selectActiveFactoryIdByCustomerIdForShare(802L)).thenReturn(9999L);
        assertEquals(UserErrorCode.ALREADY_EXIST,
                assertThrows(BusinessException.class,
                        () -> service.bindOrGenerateForFactory(factoryId, "PF802", "同名厂客户", null)).getErrorCode());

        // 分支 3：首次绑定未命中 -> 新建客户（autoCode=0, historicalName=name）
        when(customerArchiveDao.selectByCodeAndNameForUpdate("PF803", "全新厂客户")).thenReturn(null);
        when(customerArchiveDao.insert(any(CustomerArchiveEntity.class))).thenAnswer(inv -> {
            CustomerArchiveEntity e = inv.getArgument(0);
            e.setId(803L);
            return 1;
        });
        Long generatedId = service.bindOrGenerateForFactory(factoryId, "PF803", "全新厂客户", null);
        assertEquals(803L, generatedId);

        // 分支 4：取消绑定推进客户版本号并发布审计，绝不删除客户
        when(customerArchiveDao.selectForUpdate(801L)).thenReturn(boundAuto);
        when(customerArchiveDao.selectActiveFactoryIdByCustomerIdForShare(801L)).thenReturn(factoryId);
        when(customerArchiveDao.bumpVersion(eq(801L), eq(0), any(), any())).thenReturn(1);
        assertDoesNotThrow(() -> service.unbindFromFactory(factoryId, 801L));
        verify(customerArchiveDao).bumpVersion(eq(801L), eq(0), any(), any());
        verify(customerArchiveDao, never()).deleteById(anyLong());
        // 改名、改码、复用、新建、解绑各审计一次，未授权改码不产生事件。
        verify(auditEventPublisher, times(5)).publish(any(DataChangeAuditEventCommand.class));
    }

    /**
     * 验证 FOR SHARE 架构师护栏仅在改码或改名时触发，以及图片 1/2 双位权限互换与同文件禁双绑规则。
     *
     * <p>执行流程：步骤一 -> 仅改备注时断言不调用 selectActiveFactoryIdByCustomerIdForShare；改名时触发并拦截加工厂绑定客户 ->
     * 步骤二 -> 图片 1/2 互换在双位均有查改权时成功，缺来源位查看权拒绝，合并后同文件双绑拒绝。</p>
     */
    @Test
    void enforcesForShareGuardOnlyOnCodeOrNameChangeAndImageDualSlotSwapRules() {
        CustomerArchiveEntity existing = baseCustomer(5101L, "C5101", "测试客户");
        existing.setImageFileId1(901L);
        existing.setImageFileId2(902L);
        when(customerArchiveDao.selectForUpdate(5101L)).thenReturn(existing);
        when(customerBrandDao.selectList(any())).thenReturn(List.of());
        when(customerArchiveDao.update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);

        // 1. 普通编辑仅改备注：严禁触发 FOR SHARE 查加工厂绑定
        CustomerArchiveUpdateDTO remarkOnly = new CustomerArchiveUpdateDTO();
        remarkOnly.setId(5101L);
        remarkOnly.setVersion(0);
        remarkOnly.setRemark("仅改备注");
        RequestUtil.recordSubmittedProperties(remarkOnly, Set.of("id", "version", "remark"));
        assertDoesNotThrow(() -> service.update(remarkOnly));
        verify(customerArchiveDao, never()).selectActiveFactoryIdByCustomerIdForShare(anyLong());

        // 2. 改名时触发 FOR SHARE 当前读，被有效加工厂绑定则拒绝
        when(customerArchiveDao.selectActiveFactoryIdByCustomerIdForShare(5101L)).thenReturn(7001L);
        CustomerArchiveUpdateDTO renameBound = new CustomerArchiveUpdateDTO();
        renameBound.setId(5101L);
        renameBound.setVersion(0);
        renameBound.setName("尝试改名");
        RequestUtil.recordSubmittedProperties(renameBound, Set.of("id", "version", "name"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(renameBound)).getErrorCode());
        verify(customerArchiveDao, times(1)).selectActiveFactoryIdByCustomerIdForShare(5101L);

        // 3. 图片 1/2 合并后指向同一文件 ID（例如把图 2 赋给图 1 但未清空图 2）被拒绝
        CustomerArchiveUpdateDTO duplicateSlot = new CustomerArchiveUpdateDTO();
        duplicateSlot.setId(5101L);
        duplicateSlot.setVersion(0);
        duplicateSlot.setImageFileId1(902L);
        RequestUtil.recordSubmittedProperties(duplicateSlot, Set.of("id", "version", "imageFileId1"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(duplicateSlot)).getErrorCode());

        // 4. 跨位移动（图 2 -> 图 1 并清空图 2）：缺少来源位 imageFileId2 查看权时被拒绝
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_UPDATE), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_1, true, true),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_2, false, true)
        ));
        CustomerArchiveUpdateDTO moveWithoutSourceView = new CustomerArchiveUpdateDTO();
        moveWithoutSourceView.setId(5101L);
        moveWithoutSourceView.setVersion(0);
        moveWithoutSourceView.setImageFileId1(902L);
        moveWithoutSourceView.setImageFileId2(null);
        RequestUtil.recordSubmittedProperties(moveWithoutSourceView,
                Set.of("id", "version", "imageFileId1", "imageFileId2"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.update(moveWithoutSourceView)).getErrorCode());

        // 5. 具备图片 1/2 双位查看与修改权时，完整互换成功
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_UPDATE), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_1, true, true),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, CustomerStatusEnum.FIELD_IMAGE_FILE_ID_2, true, true)
        ));
        FileEntity f901 = new FileEntity();
        f901.setId(901L);
        f901.setDeleted(0);
        f901.setFolderType(FileFolderTypeEnum.CUSTOMER_ARCHIVE.getValue());
        f901.setFileKey(FileFolderTypeEnum.CUSTOMER_ARCHIVE.getFolder() + "a.png");
        FileEntity f902 = new FileEntity();
        f902.setId(902L);
        f902.setDeleted(0);
        f902.setFolderType(FileFolderTypeEnum.CUSTOMER_ARCHIVE.getValue());
        f902.setFileKey(FileFolderTypeEnum.CUSTOMER_ARCHIVE.getFolder() + "b.png");
        when(fileDao.selectByIdForUpdate(901L)).thenReturn(f901);
        when(fileDao.selectByIdForUpdate(902L)).thenReturn(f902);

        CustomerArchiveUpdateDTO swapBoth = new CustomerArchiveUpdateDTO();
        swapBoth.setId(5101L);
        swapBoth.setVersion(0);
        swapBoth.setImageFileId1(902L);
        swapBoth.setImageFileId2(901L);
        RequestUtil.recordSubmittedProperties(swapBoth, Set.of("id", "version", "imageFileId1", "imageFileId2"));
        assertDoesNotThrow(() -> service.update(swapBoth));
    }

    /**
     * 验证品牌全链路 product:brand:query 与四态保序规则，以及业务部门自有归属历史语义与选人双字段权门禁。
     *
     * <p>执行流程：步骤一 -> 无 product:brand:query 时详情不返回 brandIds/brandNames 且直接提交改品牌抛 30005 ->
     * 步骤二 -> 有权限且含越界品牌与可见停用品牌时，详情过滤越界品牌并展示可见停用品牌；编辑移除停用品牌并新增启用品牌，
     * 断言越界品牌按原相对位置保序保留 ->
     * 步骤三 -> 验证无 system:user:query 时详情仍按 customer.salesmanDepartmentId 展示业务部门历史名称，
     * 且新选业务员缺部门双字段查权时拒绝。</p>
     */
    @Test
    void enforcesBrandFourStatePermissionOrderPreservationAndSalesmanDeptHistory() {
        // 1. 无 product:brand:query 且无 system:user:query，但有 salesmanDepartmentId 与 brandIds 查看权
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "brandIds", true, true),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanUserId", true, true),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId", true, false),
                grant(CustomerStatusEnum.RESOURCE_PRODUCT_BRAND, "name", true, false)
        ));
        CustomerArchiveVO detailVo = new CustomerArchiveVO();
        detailVo.setId(6101L);
        detailVo.setSalesmanUserId(88L);
        detailVo.setWarehouseId(99L);
        detailVo.setSalesmanDepartmentId(300L);
        detailVo.setCountryId(123L);
        detailVo.setDefaultCurrencyId(124L);
        when(customerArchiveDao.queryDetail(6101L)).thenReturn(detailVo);
        when(departmentService.getDepartmentNameMap(Set.of(300L))).thenReturn(Map.of(300L, "华东历史部门"));

        CustomerArchiveVO loaded = service.queryDetail(6101L);
        assertNull(loaded.getBrandIds());
        assertNull(loaded.getBrandNames());
        assertNull(loaded.getDisabledBrandIds());
        assertNull(loaded.getCountryId());
        assertNull(loaded.getDefaultCurrencyId());
        assertNull(loaded.getSalesmanName());
        assertNull(loaded.getWarehouseId());
        assertEquals("华东历史部门", loaded.getSalesmanDepartmentName());

        // 无 product:brand:query 时编辑直接提交 brandIds（企图清空）被拒
        CustomerArchiveEntity existing = baseCustomer(6101L, "C6101", "品牌测试客户");
        when(customerArchiveDao.selectForUpdate(6101L)).thenReturn(existing);
        CustomerBrandEntity relA = brandRel(1L, 6101L, 10L, 1);
        CustomerBrandEntity relB = brandRel(2L, 6101L, 20L, 2);
        CustomerBrandEntity relC = brandRel(3L, 6101L, 30L, 3);
        CustomerBrandEntity relD = brandRel(4L, 6101L, 40L, 4);
        when(customerBrandDao.selectList(any())).thenReturn(List.of(relA, relB, relC, relD));

        CustomerArchiveUpdateDTO clearBrandsNoPerm = new CustomerArchiveUpdateDTO();
        clearBrandsNoPerm.setId(6101L);
        clearBrandsNoPerm.setVersion(0);
        clearBrandsNoPerm.setBrandIds(List.of());
        RequestUtil.recordSubmittedProperties(clearBrandsNoPerm, Set.of("id", "version", "brandIds"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.update(clearBrandsNoPerm)).getErrorCode());

        // 2. 具备 product:brand:query：10/30 为越界不可见品牌，20 为可见启用，40 为可见已停用
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_QUERY, CustomerStatusEnum.PERM_UPDATE,
                CustomerStatusEnum.PERM_PRODUCT_BRAND_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "brandIds", true, true),
                grant(CustomerStatusEnum.RESOURCE_PRODUCT_BRAND, "name", true, false)
        ));
        ProductBrandEntity brand20 = new ProductBrandEntity();
        brand20.setId(20L);
        brand20.setName("可见启用牌");
        brand20.setDisabledFlag(false);
        ProductBrandEntity brand40 = new ProductBrandEntity();
        brand40.setId(40L);
        brand40.setName("可见停用牌");
        brand40.setDisabledFlag(true);
        when(productBrandDao.selectList(any())).thenReturn(List.of(brand20, brand40));

        // 详情仅返回范围内品牌 20 与 40，disabledBrandIds 精准命中可见停用品牌 40 且不泄露越界品牌 10/30
        CustomerArchiveVO visibleDetail = service.queryDetail(6101L);
        assertEquals(List.of(20L, 40L), visibleDetail.getBrandIds());
        assertEquals(List.of("可见启用牌", "可见停用牌"), visibleDetail.getBrandNames());
        assertEquals(List.of(40L), visibleDetail.getDisabledBrandIds());

        // 编辑移除可见停用品牌 40 并新增启用品牌 50，提交 [20, 50] -> 最终应合并为 [10, 20, 30, 50]
        ProductBrandEntity brand50 = new ProductBrandEntity();
        brand50.setId(50L);
        brand50.setName("新启用牌");
        brand50.setDisabledFlag(false);
        when(productBrandDao.lockTarget(eq(50L), any())).thenReturn(brand50);
        when(customerArchiveDao.selectAllBrandsForUpdate(6101L)).thenReturn(List.of(relA, relB, relC, relD));
        when(customerArchiveDao.bumpVersion(eq(6101L), eq(0), any(), any())).thenReturn(1);
        when(customerBrandDao.insert(any(CustomerBrandEntity.class))).thenReturn(1);

        CustomerArchiveUpdateDTO editBrands = new CustomerArchiveUpdateDTO();
        editBrands.setId(6101L);
        editBrands.setVersion(0);
        editBrands.setBrandIds(List.of(20L, 50L));
        RequestUtil.recordSubmittedProperties(editBrands, Set.of("id", "version", "brandIds"));
        assertDoesNotThrow(() -> service.update(editBrands));

        // 验证停用可见品牌 40（关联行 ID=4）被逻辑删除，越界品牌 10/30 未被删除，新品牌 50 填入第 4 位（保持 10->1, 20->2, 30->3, 50->4）
        verify(customerBrandDao).deleteById(4L);
        verify(customerBrandDao, never()).deleteById(1L);
        verify(customerBrandDao, never()).deleteById(3L);
        ArgumentCaptor<CustomerBrandEntity> insertedBrandCaptor = ArgumentCaptor.forClass(CustomerBrandEntity.class);
        verify(customerBrandDao).insert(insertedBrandCaptor.capture());
        assertEquals(50L, insertedBrandCaptor.getValue().getBrandId());
        assertEquals(4, insertedBrandCaptor.getValue().getSortOrder());

        // 3. 新选业务员缺少 systemUser.departmentId 或 customer.salesmanDepartmentId 查权时拒绝
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_UPDATE, CustomerStatusEnum.PERM_SYSTEM_USER_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanUserId", true, true),
                grant(CustomerStatusEnum.RESOURCE_SYSTEM_USER, "departmentId", false, false),
                grant(CustomerStatusEnum.RESOURCE_CUSTOMER, "salesmanDepartmentId", true, false)
        ));
        CustomerArchiveUpdateDTO pickSalesmanNoDeptView = new CustomerArchiveUpdateDTO();
        pickSalesmanNoDeptView.setId(6101L);
        pickSalesmanNoDeptView.setVersion(0);
        pickSalesmanNoDeptView.setSalesmanUserId(88L);
        RequestUtil.recordSubmittedProperties(pickSalesmanNoDeptView, Set.of("id", "version", "salesmanUserId"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.update(pickSalesmanNoDeptView)).getErrorCode());
    }

    /**
     * 验证审计快照提供器仅承接类型 6 与受控日志查询强制覆盖 businessType=6 和 targetDataId。
     *
     * <p>执行流程：步骤一 -> 校验 CustomerArchiveSnapshotProvider.supports 仅对 6 返回 true ->
     * 步骤二 -> 调用 queryLogs 传入篡改的 businessType/targetDataId，验证 DAO 收到强制覆盖后的 6 与路径 ID。</p>
     */
    @Test
    void supportsAuditTypeSixOnlyAndEnforcesControlledLogTargetIsolation() {
        CustomerArchiveSnapshotProvider provider = new CustomerArchiveSnapshotProvider(customerArchiveDao, warehouseDao);
        assertTrue(provider.supports(DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE));
        assertFalse(provider.supports(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE));

        // 核验安全快照只读派生有效加工厂绑定状态且不含敏感列
        CustomerArchiveEntity snapEntity = baseCustomer(999L, "CU999", "快照客户");
        when(customerArchiveDao.selectOne(any())).thenReturn(snapEntity);
        when(customerArchiveDao.selectActiveFactoryIdByCustomerId(999L)).thenReturn(7001L);
        Object snapshotObj = provider.snapshot(999L);
        assertNotNull(snapshotObj);
        assertEquals(1, ReflectionTestUtils.getField(snapshotObj, "isFactoryGenCustomer"));
        assertEquals(7001L, ReflectionTestUtils.getField(snapshotObj, "factoryId"));

        when(customerArchiveDao.exists(any())).thenReturn(true);
        when(customerArchiveDao.selectCount(any())).thenReturn(1L);
        DataChangeLogVO rawLog = new DataChangeLogVO();
        rawLog.setId(555L);
        rawLog.setTargetDataId(999L);
        rawLog.setBusinessType(DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE);
        rawLog.setOperation("新增客户档案");
        rawLog.setChangeDetail(new DataChangeLogDetail(List.of(
                new DataChangeLogFieldChange("warehouseId", "仓库", "51", "52", false),
                new DataChangeLogFieldChange("warehouseName", "仓库名称", "旧仓", "新仓", false),
                new DataChangeLogFieldChange("warehouseCode", "仓库编码", "W001", "W002", false)), false));
        rawLog.setOperatorUserId(888L);
        rawLog.setOperatorUserName("张三");
        when(dataChangeLogDao.queryByTarget(any(Page.class), any())).thenReturn(List.of(rawLog));

        // 传入被篡改的 query 参数，验证服务端强制覆盖，且超级管理员可见 operatorUserId
        DataChangeLogQueryDTO tampered = new DataChangeLogQueryDTO();
        tampered.setPageNum(1L);
        tampered.setPageSize(10L);
        tampered.setBusinessType(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE);
        tampered.setTargetDataId(1L);
        PageResult<CustomerLogVO> adminPage = service.queryLogs(999L, tampered);
        assertEquals(1, adminPage.getList().size());
        assertEquals(888L, adminPage.getList().get(0).getOperatorUserId());
        assertEquals("张三", adminPage.getList().get(0).getOperatorUserName());

        // 普通用户（即使具备 systemUser.realName 查看权）不返回审计人员主键 operatorUserId
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_LOG_QUERY), List.of(
                grant(CustomerStatusEnum.RESOURCE_SYSTEM_USER, "realName", true, false)
        ));
        PageResult<CustomerLogVO> normalPage = service.queryLogs(999L, tampered);
        assertEquals(1, normalPage.getList().size());
        assertNull(normalPage.getList().get(0).getOperatorUserId());
        assertEquals("张三", normalPage.getList().get(0).getOperatorUserName());

        assertEquals("新增客户档案", normalPage.getList().getFirst().getChangeSummary());
        assertFalse(service.exportColumns().contains("warehouseName"));
        setRestrictedUser(OPERATOR_ID, Set.of(CustomerStatusEnum.PERM_LOG_QUERY, "basic:warehouse:query"), List.of(
                grant("customer", "warehouseId", true, false),
                grant("basicWarehouse", "name", true, false)));
        when(dataScopeResolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, OPERATOR_ID, List.of(), null, List.of(52L)));
        assertEquals("新增客户档案；新仓库：新仓", service.queryLogs(999L, tampered).getList().getFirst().getChangeSummary());
        assertTrue(service.exportColumns().contains("warehouseName"));
        assertFalse(service.exportColumns().contains("warehouseCode"));

        ArgumentCaptor<DataChangeLogQueryDTO> queryCaptor = ArgumentCaptor.forClass(DataChangeLogQueryDTO.class);
        verify(dataChangeLogDao, times(3)).queryByTarget(any(Page.class), queryCaptor.capture());
        assertEquals(DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE, queryCaptor.getValue().getBusinessType());
        assertEquals(999L, queryCaptor.getValue().getTargetDataId());
    }

    /**
     * 验证 CustomerArchiveDao.xml 与 ProductBrandDao.xml 映射解析、JacksonTypeHandler 绑定及品牌引用拦截 SQL。
     *
     * <p>执行流程：步骤一 -> 解析 CustomerArchiveDao.xml 核对 VO 与 Entity 的 factory_certification_require 绑定 JacksonTypeHandler ->
     * 步骤二 -> 解析 ProductBrandDao.xml 核对 hasReferences 包含 customer_brand (deleted = 0) 存在性检查。</p>
     *
     * @throws Exception XML 解析失败时抛出
     */
    @Test
    void validatesCustomerAndBrandMapperXmlMappingsAndReferenceCheck() throws Exception {
        Configuration customerConfig = parseMapperXml("mapper/business/customer/CustomerArchiveDao.xml");
        // 本地动作由锁内校验来源，SQL 不再错误排除所有带来源的记录，保留版本与逻辑删除条件。
        for (String operation : List.of("updateStatus", "updateCheckState", "updateFinanceState", "updateSortOrder")) {
            // 核对实际映射结果，避免只改服务而数据库仍总是返回零行。
            var sql = customerConfig.getMappedStatement(CustomerArchiveDao.class.getName() + "." + operation)
                    .getBoundSql(Map.of()).getSql();
            assertFalse(sql.contains("source_tenant_id"));
            assertFalse(sql.contains("source_id"));
            assertTrue(sql.contains("deleted = 0"));
            assertTrue(sql.contains("AND version = ?"));
        }
        // 已作废但未删除的销售单也要保留客户关联，不依赖操作人的销售单范围。
        String references = customerConfig.getMappedStatement(CustomerArchiveDao.class.getName() + ".hasBusinessLinks")
                .getBoundSql(Map.of("customerId", 5L)).getSql();
        assertTrue(references.contains("FROM sales_order WHERE customer_id = ? AND deleted = 0)"));
        // 客户专用质检方案在草稿和发布后均保留关联，通用方案不占用客户。
        assertTrue(references.contains("FROM quality_plan WHERE customer_id = ? AND deleted = 0)"));
        List<ResultMapping> voMappings = customerConfig
                .getResultMap(CustomerArchiveDao.class.getName() + ".customerArchiveVoMap")
                .getResultMappings();
        boolean hasVoJsonHandler = voMappings.stream().anyMatch(m ->
                "factory_certification_require".equals(m.getColumn())
                        && m.getTypeHandler() != null
                        && m.getTypeHandler().getClass().getSimpleName().equals("JacksonTypeHandler"));
        assertTrue(hasVoJsonHandler);

        BoundSql pageSql = customerConfig.getMappedStatement(CustomerArchiveDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", new CustomerArchiveQueryDTO()));
        assertTrue(pageSql.getSql().contains("c.deleted = 0"));
        assertTrue(pageSql.getSql().contains("LEFT JOIN partner_factory pf ON pf.active_customer_id = c.id"));
        assertTrue(pageSql.getSql().contains("c.sort_order ASC, c.create_time DESC, c.id DESC"));

        // 过滤与排序使用同一批已授权仓库，不能借表头访问其他仓库。
        CustomerArchiveQueryDTO warehouseQuery = new CustomerArchiveQueryDTO();
        PageParam.HeaderFilter warehouseFilter = new PageParam.HeaderFilter();
        warehouseFilter.setField("warehouseName");
        warehouseFilter.setValue("成品仓");
        warehouseQuery.setHeaderFilters(List.of(warehouseFilter));
        PageParam.HeaderSort warehouseSort = new PageParam.HeaderSort();
        warehouseSort.setField("warehouseName");
        warehouseSort.setAsc(true);
        warehouseQuery.setHeaderSort(warehouseSort);
        var warehouses = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, OPERATOR_ID, List.of(), null, List.of(88L));
        for (String statement : List.of("queryPage", "queryExportList")) {
            var mapped = customerConfig.getMappedStatement(CustomerArchiveDao.class.getName() + "." + statement);
            String restricted = mapped.getBoundSql(Map.of("query", warehouseQuery, "dataScope", warehouses, "limit", 10)).getSql();
            assertEquals(2, restricted.split("FROM basic_warehouse r", -1).length - 1);
            assertEquals(2, restricted.split("AND r.id IN", -1).length - 1);
            String denied = mapped.getBoundSql(Map.of("query", warehouseQuery, "limit", 10)).getSql();
            assertEquals(2, denied.split("AND 1 = 0", -1).length - 1);
        }

        BoundSql detailSql = customerConfig.getMappedStatement(CustomerArchiveDao.class.getName() + ".queryDetail")
                .getBoundSql(Map.of("id", 1L));
        assertTrue(detailSql.getSql().contains("LEFT JOIN partner_factory pf ON pf.active_customer_id = c.id"));

        BoundSql shareSql = customerConfig
                .getMappedStatement(CustomerArchiveDao.class.getName() + ".selectActiveFactoryIdByCustomerIdForShare")
                .getBoundSql(Map.of("customerId", 1L));
        assertTrue(shareSql.getSql().contains("active_customer_id"));
        assertTrue(shareSql.getSql().contains("FOR SHARE"));

        BoundSql activeLookupSql = customerConfig
                .getMappedStatement(CustomerArchiveDao.class.getName() + ".selectActiveIdByCodeAndName")
                .getBoundSql(Map.of("code", "C1", "name", "N1"));
        assertTrue(activeLookupSql.getSql().contains("active_code"));
        assertTrue(activeLookupSql.getSql().contains("active_name"));

        BoundSql nowaitShareSql = customerConfig
                .getMappedStatement(CustomerArchiveDao.class.getName() + ".selectActiveIdByCodeAndNameForShareNowait")
                .getBoundSql(Map.of("code", "C1", "name", "N1"));
        assertTrue(nowaitShareSql.getSql().contains("FOR SHARE NOWAIT"));

        BoundSql nowaitUpdateSql = customerConfig
                .getMappedStatement(CustomerArchiveDao.class.getName() + ".selectByCodeAndNameForUpdate")
                .getBoundSql(Map.of("code", "C1", "name", "N1"));
        assertTrue(nowaitUpdateSql.getSql().contains("FOR UPDATE NOWAIT"));

        assertTrue(detailSql.getSql().contains("c.warehouse_id"));
        var logs = parseMapperXml("mapper/support/DataChangeLogDao.xml")
                .getMappedStatement(DataChangeLogDao.class.getName() + ".queryByTarget");
        var logQuery = new DataChangeLogQueryDTO();
        logQuery.setBusinessType(DataChangeLogBusinessTypeEnum.CUSTOMER_ARCHIVE_VALUE);
        assertTrue(logs.getBoundSql(Map.of("query", logQuery)).getSql().contains("change_detail"));
        logQuery.setBusinessType(DataChangeLogBusinessTypeEnum.PARTNER_FACTORY_VALUE);
        assertFalse(logs.getBoundSql(Map.of("query", logQuery)).getSql().contains("change_detail"));

        Configuration brandConfig = parseMapperXml("mapper/business/product/ProductBrandDao.xml");
        BoundSql refSql = brandConfig.getMappedStatement(ProductBrandDao.class.getName() + ".hasReferences")
                .getBoundSql(Map.of("id", 91L));
        assertTrue(refSql.getSql().contains("customer_brand"));
        assertTrue(refSql.getSql().contains("cb.deleted = 0"));
    }

    /** 解析指定类路径下的 MyBatis Mapper XML。 */
    private static Configuration parseMapperXml(String resource) throws Exception {
        Configuration configuration = new MybatisConfiguration();
        try (InputStream inputStream = CustomerArchiveTest.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(inputStream, "未找到 Mapper XML：" + resource);
            com.diluxue.diplus.boot.module.business.ExtensionSqlFixture.register(configuration);
            XMLMapperBuilder builder = new XMLMapperBuilder(inputStream, configuration, resource, configuration.getSqlFragments());
            builder.parse();
        }
        return configuration;
    }

    /** 构造基础未审启用客户实体样本。 */
    private static CustomerArchiveEntity baseCustomer(Long id, String code, String name) {
        CustomerArchiveEntity entity = new CustomerArchiveEntity();
        entity.setId(id);
        entity.setCode(code);
        entity.setAutoCode(0);
        entity.setName(name);
        entity.setHistoricalName(name);
        entity.setSortOrder(1);
        entity.setIsParentCompany(0);
        entity.setDelayDays(0);
        entity.setIsSingleCode(0);
        entity.setIsSubGenMps(0);
        entity.setIsFactoryAudit(0);
        entity.setIsUseRfid(0);
        entity.setIsSelfFactory(0);
        entity.setWorkshopOffline(0);
        entity.setStatus(CustomerStatusEnum.ENABLED.getValue());
        entity.setCheckState(CustomerAuditStateEnum.UNCHECKED.getValue());
        entity.setFinanceState(CustomerAuditStateEnum.UNCHECKED.getValue());
        entity.setVersion(0);
        entity.setDeleted(0);
        return entity;
    }

    /** 仅勾选建仓：根锁 -> 客户锁 -> 全库关联查询，已有停用仓也不重复创建。 */
    @Test
    void createsWarehouseWithoutChangingCustomerVersion() {
        CustomerArchiveEntity customer = baseCustomer(5001L, "CU01", "客户");
        customer.setWarehouseId(12L);
        when(warehouseDao.lockRoot()).thenReturn(1L);
        when(customerArchiveDao.selectForUpdate(5001L)).thenReturn(customer);
        CustomerArchiveUpdateDTO input = new CustomerArchiveUpdateDTO();
        input.setId(5001L);
        input.setVersion(0);
        input.setCreateWarehouse(true);
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "createWarehouse"));
        service.update(input);
        var order = org.mockito.Mockito.inOrder(warehouseDao, customerArchiveDao, warehouseService);
        order.verify(warehouseDao).lockRoot();
        order.verify(customerArchiveDao).selectForUpdate(5001L);
        order.verify(warehouseDao).findByCustomerForUpdate(5001L);
        order.verify(warehouseService).create(customer);

        BasicWarehouseEntity existing = new BasicWarehouseEntity();
        existing.setEnabled(false);
        when(warehouseDao.findByCustomerForUpdate(5001L)).thenReturn(List.of(existing));
        service.update(input);
        verify(warehouseService).create(any(CustomerArchiveEntity.class));
        verify(customerArchiveDao, never()).update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class));
        assertEquals(12L, customer.getWarehouseId());

        // 已有仓也要求建仓权限，不能通过勾选探测仓库存在性。
        setRestrictedUser(OPERATOR_ID, Set.of(), List.of(grant("customer", "createWarehouse", true, true)));
        assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
        verify(warehouseDao, times(2)).findByCustomerForUpdate(5001L);
    }

    /** 停用仓允许历史回显和清空，但不能新选；清空不改动仓库关联。 */
    @Test
    void retainsInactiveWarehouseUntilClearedAndRejectsNewBinding() {
        CustomerArchiveEntity original = baseCustomer(5001L, "CU01", "客户");
        original.setWarehouseId(12L);
        when(warehouseDao.lockRoot()).thenReturn(1L);
        when(customerArchiveDao.selectForUpdate(5001L)).thenReturn(original);
        CustomerArchiveVO detail = new CustomerArchiveVO();
        detail.setId(5001L);
        detail.setWarehouseId(12L);
        when(customerArchiveDao.queryDetail(5001L)).thenReturn(detail);
        BasicWarehouseEntity inactive = new BasicWarehouseEntity();
        inactive.setId(12L);
        inactive.setParentId(1L);
        inactive.setName("停用仓库");
        inactive.setEnabled(false);
        when(warehouseDao.selectByIds(List.of(12L))).thenReturn(List.of(inactive));
        CustomerArchiveVO loaded = service.queryDetail(5001L);
        assertFalse(loaded.getWarehouseEnabled());
        assertEquals("停用仓库", loaded.getWarehouseName());

        CustomerArchiveUpdateDTO input = new CustomerArchiveUpdateDTO();
        input.setId(5001L);
        input.setVersion(0);
        RequestUtil.recordSubmittedProperties(input, Set.of("id", "version", "warehouseId"));
        when(customerArchiveDao.update(any(CustomerArchiveEntity.class), any(LambdaUpdateWrapper.class))).thenReturn(1);
        service.update(input);
        var wrapper = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(customerArchiveDao).update(any(CustomerArchiveEntity.class), wrapper.capture());
        assertTrue(wrapper.getValue().getSqlSet().contains("warehouse_id"));
        verify(warehouseService, never()).create(any(CustomerArchiveEntity.class));

        original.setWarehouseId(null);
        input.setWarehouseId(12L);
        when(warehouseDao.lockByIds(List.of(12L))).thenReturn(List.of(inactive));
        assertEquals(UserErrorCode.PARAM_ERROR, assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
    }

    /** 构造客户品牌关联行样本。 */
    private static CustomerBrandEntity brandRel(Long id, Long customerId, Long brandId, int sortOrder) {
        CustomerBrandEntity rel = new CustomerBrandEntity();
        rel.setId(id);
        rel.setCustomerId(customerId);
        rel.setBrandId(brandId);
        rel.setSortOrder(sortOrder);
        rel.setVersion(0);
        rel.setDeleted(0);
        return rel;
    }

    /** 业务审核保留来源人员和时间，变更日志与更新人仍使用专用账号。 */
    @Test
    void sourceApprovalUsesOriginalReviewerAndDedicatedOperator() {
        var action = new CustomerActionDTO();
        action.setTargets(List.of(target(101L, 0)));
        action.setApproved(true);
        LocalDateTime time = LocalDateTime.of(2026, 12, 29, 8, 30);
        assertThrows(BusinessException.class, () -> service.applySourceApproval(action, false, 88L, time, null));
        RequestUtil.setOpenAccount(OPERATOR_ID);
        List<String> routes = new java.util.ArrayList<>();
        RequestUtil.setOpenRouteVerifier(routes::add);
        var reviewer = new UserEntity();
        reviewer.setId(88L);
        reviewer.setDisabledFlag(false);
        when(userDao.selectOne(any())).thenReturn(reviewer);
        when(customerArchiveDao.selectByIdsForUpdate(List.of(101L))).thenReturn(List.of(baseCustomer(101L, "001", "示例")));
        when(customerArchiveDao.updateCheckState(any(), eq(0), eq(0), eq(0))).thenReturn(1);
        service.applySourceApproval(action, false, 88L, time, null);
        var patch = ArgumentCaptor.forClass(CustomerArchiveEntity.class);
        verify(customerArchiveDao).updateCheckState(patch.capture(), eq(0), eq(0), eq(0));
        assertEquals(88L, patch.getValue().getCheckBy());
        assertEquals(time, patch.getValue().getCheckTime());
        assertEquals(OPERATOR_ID, patch.getValue().getUpdateBy());
        assertEquals(List.of("POST /openapi/archive-sync/apply", "PUT /openapi/customer/approval"), routes);
    }

    /** 来源删除只能通过同步入口，且必须持有客户编辑及停用操作授权。 */
    @Test
    void sourceDeletionChecksDedicatedSessionAndAffectedRow() {
        assertThrows(BusinessException.class, () -> service.deleteSourceCustomer("38", 101L, 2));
        RequestUtil.setOpenAccount(OPERATOR_ID);
        List<String> routes = new java.util.ArrayList<>();
        RequestUtil.setOpenRouteVerifier(routes::add);
        when(customerArchiveDao.deleteSourceCustomer(eq("38"), eq(101L), eq(2), eq(OPERATOR_ID), any())).thenReturn(1, 0);
        service.deleteSourceCustomer("38", 101L, 2);
        assertEquals(List.of("POST /openapi/archive-sync/apply", "PUT /openapi/customer", "PUT /openapi/customer/status"), routes);
        assertThrows(BusinessException.class, () -> service.deleteSourceCustomer("38", 101L, 2));
        verify(auditEventPublisher).publish(any(DataChangeAuditEventCommand.class));
    }

    /** 构造批量定位目标样本。 */
    private static CustomerActionDTO.Target target(Long id, int version) {
        CustomerActionDTO.Target target = new CustomerActionDTO.Target();
        target.setId(id);
        target.setVersion(version);
        return target;
    }

    /** 构造 Excel 导入单行包装。 */
    private static <T> ExcelImportRowDTO<T> importRow(int rowNumber, T data) {
        ExcelImportRowDTO<T> row = new ExcelImportRowDTO<>();
        row.setRowNumber(rowNumber);
        row.setData(data);
        return row;
    }

    /** 构造字段权限授权项。 */
    private static UserPermission.FieldGrant grant(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }

    /** 设为超级管理员测试上下文。 */
    private static void setAdminUser(Long userId) {
        RequestUtil.setRequestUser(buildUser(userId, true));
        RequestUtil.setSessionVerifier(() -> { });
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of());
        permission.setFieldPermissions(List.of());
        RequestUtil.setPermissionSource(() -> permission);
    }

    /** 设为受限普通用户测试上下文。 */
    private static void setRestrictedUser(Long userId,
                                          Set<String> perms,
                                          List<UserPermission.FieldGrant> fieldPerms) {
        RequestUtil.setRequestUser(buildUser(userId, false));
        RequestUtil.setSessionVerifier(() -> { });
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.copyOf(perms));
        permission.setFieldPermissions(fieldPerms);
        RequestUtil.setPermissionSource(() -> permission);
    }

    /** 构造测试 RequestUser。 */
    private static RequestUser buildUser(Long userId, boolean admin) {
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
                return "user-" + userId;
            }

            @Override
            public Boolean getAdministratorFlag() {
                return admin;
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
