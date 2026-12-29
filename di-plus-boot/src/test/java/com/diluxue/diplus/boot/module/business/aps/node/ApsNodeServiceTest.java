package com.diluxue.diplus.boot.module.business.aps.node;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictDataEntity;
import com.diluxue.diplus.base.module.support.dict.domain.entity.DictEntity;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.diluxue.diplus.boot.module.business.aps.node.audit.ApsNodeSnapshotProvider;
import com.diluxue.diplus.boot.module.business.aps.node.controller.admin.ApsNodeController;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeActionDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeAddDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.query.ApsNodeQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeExcelVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.impl.ApsNodeServiceImpl;
import com.diluxue.diplus.boot.module.business.aps.period.controller.admin.ApsPeriodController;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.query.ApsPeriodQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.controller.admin.ApsWorkflowController;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query.ApsWorkflowQueryDTO;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.category.service.impl.MaterialCategoryServiceImpl;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.process.category.service.ProcessCategoryService;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationPartDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationBatchDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.operation.service.impl.ProcessOperationServiceImpl;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.process.part.dao.ProcessPartDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 排产档案生产节点核心业务、53 种数据来源规则、来源切换清除权限、同号最小连续段调序、
 * 删改跨表与订单引用拦截、上游档案反向引用拦截、XML 动态 SQL 及控制器契约单元测试。
 *
 * @author lzl
 * @since 2026/12/28
 */
class ApsNodeServiceTest {

    private static final long OPERATOR_ID = 1001L;
    private static final long DEPT_A = 10L;
    private static final long DEPT_B = 20L;
    private static final long NODE_ID_1 = 900719925474099301L;
    private static final long NODE_ID_2 = 900719925474099302L;
    private static final long NODE_ID_3 = 900719925474099303L;
    private static final long NODE_ID_4 = 900719925474099304L;
    private static final long GROUP_ID = 2933058779095903001L;
    private static final long PROCESS_ID = 2933058779095904001L;
    private static final long EXT_HANDOVER_ID = 3933058779095901001L;
    private static final long EXT_FABRIC_ID = 3933058779095901002L;
    private static final long FACTORY_ID_1 = 4933058779095905001L;
    private static final long FACTORY_ID_2 = 4933058779095905002L;
    private static final long FABRIC_CAT_ID = 5933058779095906001L;
    private static final long ACCESSORY_CAT_ID = 5933058779095906002L;
    private static final long FABRIC_KIND_ID = 6933058779095907001L;
    private static final long ACCESSORY_KIND_ID = 6933058779095907002L;

    private ApsNodeDao apsNodeDao;
    private FieldAccess fieldAccess;
    private DataScopeOperations dataScopeOperations;
    private DataScopeResolver dataScopeResolver;
    private PageDesignService pageDesignService;
    private SnowflakeIdGenerator snowflakeIdGenerator;
    private UserService userService;
    private AuditEventPublisher auditEventPublisher;
    private ProductionMilestoneDao productionMilestoneDao;
    private ProcessGroupDao processGroupDao;
    private ProcessOperationDao processOperationDao;
    private ProcessOutsourceDao processOutsourceDao;
    private PartnerArchiveDao partnerArchiveDao;
    private MaterialCategoryDao materialCategoryDao;
    private MaterialCategoryService materialCategoryService;
    private DictDao dictDao;
    private DictDataDao dictDataDao;
    private ApsNodeServiceImpl service;

    /**
     * 初始化 MyBatis-Plus 离线实体表元数据，支持 LambdaWrapper 离线执行。
     *
     * <p>执行流程：步骤一 -> 逐个注册测试涉及的实体表信息。</p>
     */
    @BeforeAll
    static void initMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "aps-node-test");
        TableInfoHelper.initTableInfo(assistant, ApsNodeEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessGroupEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessOperationEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessOutsourceEntity.class);
        TableInfoHelper.initTableInfo(assistant, PartnerArchiveEntity.class);
        TableInfoHelper.initTableInfo(assistant, MaterialCategoryEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictDataEntity.class);
    }

    /**
     * 每个用例前重建全部依赖替身、真实 FieldAccess 注册表与默认超管线程上下文。
     *
     * <p>执行流程：步骤一 -> 构造全部 Mock 与真实字段注册表 ->
     * 步骤二 -> 装配 ApsNodeServiceImpl 并预设默认全局数据范围与雪花发号器。</p>
     */
    @BeforeEach
    void setUp() {
        apsNodeDao = mock(ApsNodeDao.class);
        dataScopeOperations = mock(DataScopeOperations.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        pageDesignService = mock(PageDesignService.class);
        snowflakeIdGenerator = mock(SnowflakeIdGenerator.class);
        userService = mock(UserService.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        productionMilestoneDao = mock(ProductionMilestoneDao.class);
        processGroupDao = mock(ProcessGroupDao.class);
        processOperationDao = mock(ProcessOperationDao.class);
        processOutsourceDao = mock(ProcessOutsourceDao.class);
        partnerArchiveDao = mock(PartnerArchiveDao.class);
        materialCategoryDao = mock(MaterialCategoryDao.class);
        materialCategoryService = mock(MaterialCategoryService.class);
        dictDao = mock(DictDao.class);
        dictDataDao = mock(DictDataDao.class);

        fieldAccess = new FieldAccess(
                UserVO.class,
                ProcessGroupVO.class,
                StubProcessOperationVO.class,
                ProcessOutsourceVO.class,
                StubPartnerFactoryVO.class,
                MaterialCategoryVO.class,
                MaterialCategoryUpdateDTO.class,
                ApsNodeVO.class,
                ApsNodeAddDTO.class,
                ApsNodeUpdateDTO.class,
                ApsNodeExcelVO.class
        );

        service = new ApsNodeServiceImpl(
                fieldAccess,
                dataScopeOperations,
                dataScopeResolver,
                pageDesignService,
                snowflakeIdGenerator,
                userService,
                auditEventPublisher,
                productionMilestoneDao,
                processGroupDao,
                processOperationDao,
                processOutsourceDao,
                partnerArchiveDao,
                materialCategoryDao,
                materialCategoryService,
                dictDao,
                dictDataDao
        );
        ReflectionTestUtils.setField(service, "baseMapper", apsNodeDao);
        ReflectionTestUtils.setField(service, "entityClass", ApsNodeEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", ApsNodeDao.class);

        AtomicLong idSeq = new AtomicLong(800000000000000001L);
        when(snowflakeIdGenerator.nextLongId()).thenAnswer(inv -> idSeq.getAndIncrement());
        ResolvedDataScope allScope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.APS_NODE)).thenReturn(allScope);
        when(dataScopeResolver.read(DataScopeTypeEnum.APS_NODE)).thenReturn(allScope);
        when(dataScopeOperations.query(any(LambdaQueryWrapper.class), eq(DataScopeTypeEnum.APS_NODE), any()))
                .thenAnswer(inv -> inv.getArgument(0));
        when(dataScopeOperations.update(any(LambdaUpdateWrapper.class), eq(DataScopeTypeEnum.APS_NODE), any()))
                .thenAnswer(inv -> inv.getArgument(0));
        when(apsNodeDao.selectCount(any())).thenReturn(0L);
        when(apsNodeDao.selectMaxSortOrder()).thenReturn(10);
        when(apsNodeDao.insert(any(ApsNodeEntity.class))).thenAnswer(inv -> {
            ApsNodeEntity row = inv.getArgument(0);
            if (row.getId() == null) {
                row.setId(NODE_ID_1);
            }
            return 1;
        });

        setCurrentUser(OPERATOR_ID, DEPT_A, true, List.of(), List.of());
    }

    /** 释放线程变量，防止用例间污染。 */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /**
     * 参数化全量核验 53 种数据来源枚举的日期来源、明细日期、主料/结案、外发工序、生产工序、物料分类、上报编码、数量来源与实际达成率边界。
     *
     * <p>执行流程：步骤一 -> 校验每一种来源在无专属越界字段时可通过新建校验 ->
     * 步骤二 -> 针对当前来源允许与禁止的日期来源、明细日期(6)、上线工序、主料标志、多选加工工序与数量来源逐一验证放行与拦截。</p>
     *
     * @param source 53 种数据来源枚举项之一
     */
    @ParameterizedTest
    @EnumSource(ApsNodeEntity.SourceType.class)
    void all53SourceTypesFollowExactFieldRules(ApsNodeEntity.SourceType source) {
        assertEquals(53, ApsNodeEntity.SourceType.values().length);

        // 1. 每种来源仅填其允许的第一个日期来源时可成功建档
        ApsNodeAddDTO valid = new ApsNodeAddDTO();
        valid.setName("来源测试-" + source.getValue());
        valid.setSourceType(source.getValue());
        if (source.supportsDateSource()) {
            valid.setDateSource(source.allowedDateSources().iterator().next());
        }
        assertEquals(NODE_ID_1, service.create(valid));

        // 2. 日期类型=6（明细日期）仅限生产订单 23
        ApsNodeAddDTO detailDate = new ApsNodeAddDTO();
        detailDate.setName("明细日期测试-" + source.getValue());
        detailDate.setSourceType(source.getValue());
        detailDate.setDateType(ApsNodeEntity.DateType.DETAIL.getValue());
        if (source == ApsNodeEntity.SourceType.PRODUCTION_ORDER) {
            detailDate.setDateSource(12);
            assertEquals(NODE_ID_1, service.create(detailDate));
        } else {
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> service.create(detailDate)).getErrorCode());
        }

        // 3. 日期来源=12（结案日期）仅限生产订单 23；来源 46 允许 1/6/11 但拒绝 2
        if (source != ApsNodeEntity.SourceType.PRODUCTION_ORDER) {
            ApsNodeAddDTO invalidDateSource = new ApsNodeAddDTO();
            invalidDateSource.setName("越界日期来源-" + source.getValue());
            invalidDateSource.setSourceType(source.getValue());
            invalidDateSource.setDateSource(12);
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> service.create(invalidDateSource)).getErrorCode());
        }
        if (source == ApsNodeEntity.SourceType.SAMPLE_SALES_ORDER) {
            ApsNodeAddDTO s46Valid = new ApsNodeAddDTO();
            s46Valid.setName("样销财审日期");
            s46Valid.setSourceType(46);
            s46Valid.setDateSource(11);
            assertEquals(NODE_ID_1, service.create(s46Valid));

            ApsNodeAddDTO s46Invalid = new ApsNodeAddDTO();
            s46Invalid.setName("样销非法交货日期");
            s46Invalid.setSourceType(46);
            s46Invalid.setDateSource(2);
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> service.create(s46Invalid)).getErrorCode());
        }

        // 4. 上线工序=1 仅限产量录入单(3)
        ApsNodeAddDTO onlineDto = new ApsNodeAddDTO();
        onlineDto.setName("上线测试-" + source.getValue());
        onlineDto.setSourceType(source.getValue());
        onlineDto.setOnlineFlag(1);
        if (source == ApsNodeEntity.SourceType.PRODUCE_RECORD) {
            assertEquals(NODE_ID_1, service.create(onlineDto));
        } else {
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> service.create(onlineDto)).getErrorCode());
        }

        // 5. 数量来源仅限工艺路线(40)；实际达成率类型仅限 5/17
        ApsNodeAddDTO qtyDto = new ApsNodeAddDTO();
        qtyDto.setName("数量来源-" + source.getValue());
        qtyDto.setSourceType(source.getValue());
        qtyDto.setQtySource(2);
        if (source == ApsNodeEntity.SourceType.PROCESS_ROUTE) {
            assertEquals(NODE_ID_1, service.create(qtyDto));
        } else {
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> service.create(qtyDto)).getErrorCode());
        }

        ApsNodeAddDTO rateTypeDto = new ApsNodeAddDTO();
        rateTypeDto.setName("达成率类型-" + source.getValue());
        rateTypeDto.setSourceType(source.getValue());
        rateTypeDto.setActualRateType(1);
        if (source == ApsNodeEntity.SourceType.FINISHED_IN || source == ApsNodeEntity.SourceType.FINISHED_OUT) {
            assertEquals(NODE_ID_1, service.create(rateTypeDto));
        } else {
            assertEquals(UserErrorCode.PARAM_ERROR,
                    assertThrows(BusinessException.class, () -> service.create(rateTypeDto)).getErrorCode());
        }
    }

    /**
     * 验证达成率 0～100 两端及小数位、可空节点类型、负值外部 ID、上线与生产工序互斥、
     * 外发工序筛选（3/4 限交接点 2/4、6/18 限面料加工）、物料分类隔离、订单上报排除 009 及并发重名转 ALREADY_EXIST。
     *
     * <p>执行流程：步骤一 -> 校验达成率 0.00/100.00/100.01、空 nodeType、负值 externalId 与并发重名 ->
     * 步骤二 -> 校验来源 3 下 processId 与 onlineFlag=1 互斥及外发工序交接点限制 ->
     * 步骤三 -> 校验面料/辅料分类严格隔离及订单进度上报排除 009 且保留前导零 001。</p>
     */
    @Test
    void createValidatesRatesMutexOutsourceCategoryIsolationReportCodeAndDuplicate() {
        // 1. 达成率 0.00、100.00、空 nodeType、负值 externalId 合法
        ApsNodeAddDTO boundary = new ApsNodeAddDTO();
        boundary.setName("边界节点");
        boundary.setExternalId(-12);
        boundary.setNodeType(null);
        boundary.setReachRate(new BigDecimal("100.00"));
        boundary.setFullCapacityRate(new BigDecimal("0.0000"));
        assertEquals(NODE_ID_1, service.create(boundary));

        ApsNodeAddDTO zeroRate = new ApsNodeAddDTO();
        zeroRate.setName("零达成率节点");
        zeroRate.setReachRate(new BigDecimal("0.00"));
        assertEquals(NODE_ID_1, service.create(zeroRate));

        ApsNodeAddDTO overRate = new ApsNodeAddDTO();
        overRate.setName("超百达成率");
        overRate.setReachRate(new BigDecimal("100.01"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(overRate)).getErrorCode());

        // 2. 来源 3：processId 与 onlineFlag=1 互斥
        ApsNodeAddDTO mutex = new ApsNodeAddDTO();
        mutex.setName("互斥测试");
        mutex.setSourceType(3);
        mutex.setProcessId(PROCESS_ID);
        mutex.setOnlineFlag(1);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(mutex)).getErrorCode());

        // 3. 来源 3 外发工序限交接点 2/4，传交接点 3（车缝）拒绝；来源 6 限面料加工(6)
        ProcessOutsourceEntity sendThree = outsourceEntity(EXT_HANDOVER_ID, 4, 3, 1);
        when(processOutsourceDao.selectByIdsForUpdate(List.of(EXT_HANDOVER_ID))).thenReturn(List.of(sendThree));
        ApsNodeAddDTO badHandover = new ApsNodeAddDTO();
        badHandover.setName("交接点不符");
        badHandover.setSourceType(3);
        badHandover.setExternalProcessId(EXT_HANDOVER_ID);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(badHandover)).getErrorCode());

        ProcessOutsourceEntity fabricOutsource = outsourceEntity(EXT_FABRIC_ID, 6, 6, 1);
        when(processOutsourceDao.selectByIdsForUpdate(List.of(EXT_FABRIC_ID))).thenReturn(List.of(fabricOutsource));
        ApsNodeAddDTO validFabric = new ApsNodeAddDTO();
        validFabric.setName("产量上报选面料加工");
        validFabric.setSourceType(6);
        validFabric.setExternalProcessId(EXT_FABRIC_ID);
        assertEquals(NODE_ID_1, service.create(validFabric));

        // 4. 物料分类隔离：面料 BOM(36) 选辅料分类拒绝，选面料分类放行并写 ref_type=4
        mockMaterialCategories();
        ApsNodeAddDTO wrongCat = new ApsNodeAddDTO();
        wrongCat.setName("面料混选辅料");
        wrongCat.setSourceType(36);
        wrongCat.setMaterialCategoryIds(List.of(ACCESSORY_CAT_ID));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(wrongCat)).getErrorCode());

        ApsNodeAddDTO rightCat = new ApsNodeAddDTO();
        rightCat.setName("面料BOM正常");
        rightCat.setSourceType(36);
        rightCat.setMaterialCategoryIds(List.of(FABRIC_CAT_ID));
        assertEquals(NODE_ID_1, service.create(rightCat));
        ArgumentCaptor<List<ApsNodeDao.RefRow>> refCaptor = ArgumentCaptor.forClass(List.class);
        verify(apsNodeDao).insertRefs(refCaptor.capture(), anyLong(), any());
        assertEquals(ApsNodeEntity.RefType.FABRIC_CATEGORY.getValue(), refCaptor.getValue().get(0).getRefType());

        // 5. 订单进度上报(19) 排除 009 且保留前导零 001
        ApsNodeAddDTO forbidden009 = new ApsNodeAddDTO();
        forbidden009.setName("禁止009");
        forbidden009.setSourceType(19);
        forbidden009.setReportNodeCode("009");
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.create(forbidden009)).getErrorCode());

        mockReportDict(ApsNodeEntity.DICT_ORDER_REPORT_NODE, 901L, "001", "确认办", false);
        ApsNodeAddDTO valid001 = new ApsNodeAddDTO();
        valid001.setName("订单上报001");
        valid001.setSourceType(19);
        valid001.setReportNodeCode("001");
        assertEquals(NODE_ID_1, service.create(valid001));

        // 6. 数据库唯一索引并发冲突转为 ALREADY_EXIST
        when(apsNodeDao.insert(any(ApsNodeEntity.class))).thenThrow(new DuplicateKeyException("uk_name"));
        ApsNodeAddDTO dup = new ApsNodeAddDTO();
        dup.setName("并发重名");
        assertEquals(UserErrorCode.ALREADY_EXIST,
                assertThrows(BusinessException.class, () -> service.create(dup)).getErrorCode());
    }

    /**
     * 验证来源切换（3->4、36->14、19->20）时旧值自动清除、同口径保留及缺少清除字段修改权直接拒改(30005)。
     *
     * <p>执行流程：步骤一 -> 产量录入(3) 切车间交接(4) 缺 processId 修改权抛 30005；全权时清除 processGroup/processId/onlineFlag 并保留同口径 externalProcessId ->
     * 步骤二 -> 面料 BOM(36) 切辅料入库(14) 清除原面料分类（softDelete ref_type=4） ->
     * 步骤三 -> 订单进度上报(19) 切样板上报(20) 强制清除原 reportNodeCode。</p>
     */
    @Test
    void sourceSwitchClearanceChecksPermissionAndClearsIncompatibleFields() {
        // 1. 来源 3 节点：含 processGroupId、processId、externalProcessId
        ApsNodeEntity source3 = nodeEntity(NODE_ID_1, "车缝节点", 1, DEPT_A, 1);
        source3.setSourceType(3);
        source3.setProcessGroupType(2);
        source3.setProcessGroupId(GROUP_ID);
        source3.setProcessId(PROCESS_ID);
        source3.setProcessMatchType(0);
        source3.setExternalProcessId(EXT_HANDOVER_ID);
        when(apsNodeDao.lockNodes(List.of(NODE_ID_1))).thenReturn(List.of(source3));
        when(apsNodeDao.queryRefs(List.of(NODE_ID_1))).thenReturn(List.of());
        when(apsNodeDao.update(any(ApsNodeEntity.class), any())).thenReturn(1);

        // 缺少 processId 修改权时切 3 -> 4 必须抛 30005
        setCurrentUser(OPERATOR_ID, DEPT_A, false, List.of(ApsNodeEntity.PERM_UPDATE), List.of(
                grant(ApsNodeEntity.RESOURCE, "sourceType", true, true),
                grant(ApsNodeEntity.RESOURCE, "processGroupType", true, true),
                grant(ApsNodeEntity.RESOURCE, "processGroupId", true, true),
                grant(ApsNodeEntity.RESOURCE, "processMatchType", true, true),
                grant(ApsNodeEntity.RESOURCE, "processId", true, false)
        ));
        ApsNodeUpdateDTO switch3to4 = new ApsNodeUpdateDTO();
        switch3to4.setId(NODE_ID_1);
        switch3to4.setVersion(1);
        switch3to4.setSourceType(4);
        RequestUtil.recordSubmittedProperties(switch3to4, Set.of("id", "version", "sourceType"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.update(switch3to4)).getErrorCode());

        // 恢复超管切 3 -> 4：清除 3 专属字段并保留同口径 externalProcessId
        setCurrentUser(OPERATOR_ID, DEPT_A, true, List.of(), List.of());
        RequestUtil.recordSubmittedProperties(switch3to4, Set.of("id", "version", "sourceType"));
        service.update(switch3to4);
        verify(apsNodeDao, times(1)).update(any(ApsNodeEntity.class), any());

        // 2. 面料 BOM(36) 切辅料入库(14)：清除原面料分类 ref_type=4
        ApsNodeEntity source36 = nodeEntity(NODE_ID_2, "面料BOM节点", 2, DEPT_A, 1);
        source36.setSourceType(36);
        ApsNodeDao.RefRow fabricRef = new ApsNodeDao.RefRow();
        fabricRef.setId(701L);
        fabricRef.setNodeId(NODE_ID_2);
        fabricRef.setRefType(ApsNodeEntity.RefType.FABRIC_CATEGORY.getValue());
        fabricRef.setRefId(FABRIC_CAT_ID);
        when(apsNodeDao.lockNodes(List.of(NODE_ID_2))).thenReturn(List.of(source36));
        when(apsNodeDao.queryRefs(List.of(NODE_ID_2))).thenReturn(List.of(fabricRef));

        ApsNodeUpdateDTO switch36to14 = new ApsNodeUpdateDTO();
        switch36to14.setId(NODE_ID_2);
        switch36to14.setVersion(1);
        switch36to14.setSourceType(14);
        RequestUtil.recordSubmittedProperties(switch36to14, Set.of("id", "version", "sourceType"));
        service.update(switch36to14);
        verify(apsNodeDao).softDeleteRefs(eq(NODE_ID_2), eq(ApsNodeEntity.RefType.FABRIC_CATEGORY.getValue()),
                eq(List.of(FABRIC_CAT_ID)), anyLong(), any());

        // 3. 订单进度上报(19) 切样板上报(20)：即使编码相同，缺 reportNodeCode 修改权也拒绝切换
        ApsNodeEntity source19 = nodeEntity(NODE_ID_3, "订单上报节点", 3, DEPT_A, 1);
        source19.setSourceType(19);
        source19.setReportNodeCode("001");
        when(apsNodeDao.lockNodes(List.of(NODE_ID_3))).thenReturn(List.of(source19));
        when(apsNodeDao.queryRefs(List.of(NODE_ID_3))).thenReturn(List.of());

        setCurrentUser(OPERATOR_ID, DEPT_A, false, List.of(ApsNodeEntity.PERM_UPDATE), List.of(
                grant(ApsNodeEntity.RESOURCE, "sourceType", true, true),
                grant(ApsNodeEntity.RESOURCE, "reportNodeCode", true, false)
        ));
        ApsNodeUpdateDTO switch19to20 = new ApsNodeUpdateDTO();
        switch19to20.setId(NODE_ID_3);
        switch19to20.setVersion(1);
        switch19to20.setSourceType(20);
        RequestUtil.recordSubmittedProperties(switch19to20, Set.of("id", "version", "sourceType"));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.update(switch19to20)).getErrorCode());
    }

    /**
     * 验证跨外发工序筛选模式切换数据来源并显式回传原外发工序 ID 时，必须重新校验兼容性与启用态，不得绕过。
     *
     * <p>执行流程：步骤一 -> 来源 20(SINGLE_ANY) 切 3(SINGLE_HANDOVER_2_4) 显式回传交接点为 3 的原外发工序，校验拒改 ->
     * 步骤二 -> 来源 20 切 6(SINGLE_FABRIC_6) 显式回传非面料加工的原外发工序，校验拒改 ->
     * 步骤三 -> 来源 20 切 3 显式回传交接点为 2 但已停用的原外发工序，校验拒改 ->
     * 步骤四 -> 同口径 3 切 4 保留原外发工序时放行保存。</p>
     */
    @Test
    void sourceSwitchRevalidatesReSubmittedExternalProcessCompatibilityAndStatus() {
        ApsNodeEntity source20 = nodeEntity(NODE_ID_1, "样板上报外发", 1, DEPT_A, 1);
        source20.setSourceType(ApsNodeEntity.SourceType.SAMPLE_REPORT.getValue());
        source20.setExternalProcessId(EXT_HANDOVER_ID);
        when(apsNodeDao.lockNodes(List.of(NODE_ID_1))).thenReturn(List.of(source20));
        when(apsNodeDao.queryRefs(List.of(NODE_ID_1))).thenReturn(List.of());
        when(apsNodeDao.update(any(ApsNodeEntity.class), any())).thenReturn(1);

        // 1. 来源 20 -> 3：显式回传原外发工序，但交接点为 3（非 2/4）必须拒绝
        ProcessOutsourceEntity sendThreeEnabled = outsourceEntity(EXT_HANDOVER_ID, 4, 3, 1);
        when(processOutsourceDao.selectByIdsForUpdate(List.of(EXT_HANDOVER_ID))).thenReturn(List.of(sendThreeEnabled));
        ApsNodeUpdateDTO switch20to3BadSend = new ApsNodeUpdateDTO();
        switch20to3BadSend.setId(NODE_ID_1);
        switch20to3BadSend.setVersion(1);
        switch20to3BadSend.setSourceType(ApsNodeEntity.SourceType.PRODUCE_RECORD.getValue());
        switch20to3BadSend.setExternalProcessId(EXT_HANDOVER_ID);
        RequestUtil.recordSubmittedProperties(switch20to3BadSend, Set.of("id", "version", "sourceType", "externalProcessId"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(switch20to3BadSend)).getErrorCode());

        // 2. 来源 20 -> 6：显式回传原外发工序，但加工类型为 4（非面料加工 6）必须拒绝
        ProcessOutsourceEntity nonFabricEnabled = outsourceEntity(EXT_HANDOVER_ID, 4, 2, 1);
        when(processOutsourceDao.selectByIdsForUpdate(List.of(EXT_HANDOVER_ID))).thenReturn(List.of(nonFabricEnabled));
        ApsNodeUpdateDTO switch20to6NonFabric = new ApsNodeUpdateDTO();
        switch20to6NonFabric.setId(NODE_ID_1);
        switch20to6NonFabric.setVersion(1);
        switch20to6NonFabric.setSourceType(ApsNodeEntity.SourceType.OUTPUT_REPORT.getValue());
        switch20to6NonFabric.setExternalProcessId(EXT_HANDOVER_ID);
        RequestUtil.recordSubmittedProperties(switch20to6NonFabric, Set.of("id", "version", "sourceType", "externalProcessId"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(switch20to6NonFabric)).getErrorCode());

        // 3. 来源 20 -> 3：显式回传交接点为 2 但已停用（status=0）的原外发工序必须拒绝
        ProcessOutsourceEntity disabledHandover = outsourceEntity(EXT_HANDOVER_ID, 4, 2, 0);
        when(processOutsourceDao.selectByIdsForUpdate(List.of(EXT_HANDOVER_ID))).thenReturn(List.of(disabledHandover));
        ApsNodeUpdateDTO switch20to3Disabled = new ApsNodeUpdateDTO();
        switch20to3Disabled.setId(NODE_ID_1);
        switch20to3Disabled.setVersion(1);
        switch20to3Disabled.setSourceType(ApsNodeEntity.SourceType.PRODUCE_RECORD.getValue());
        switch20to3Disabled.setExternalProcessId(EXT_HANDOVER_ID);
        RequestUtil.recordSubmittedProperties(switch20to3Disabled, Set.of("id", "version", "sourceType", "externalProcessId"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(switch20to3Disabled)).getErrorCode());
        verify(apsNodeDao, never()).update(any(ApsNodeEntity.class), any());

        // 4. 同口径来源 3 -> 4：保留原已停用外发工序不阻断保存
        ApsNodeEntity source3 = nodeEntity(NODE_ID_2, "产量录入外发", 2, DEPT_A, 1);
        source3.setSourceType(ApsNodeEntity.SourceType.PRODUCE_RECORD.getValue());
        source3.setExternalProcessId(EXT_HANDOVER_ID);
        when(apsNodeDao.lockNodes(List.of(NODE_ID_2))).thenReturn(List.of(source3));
        when(apsNodeDao.queryRefs(List.of(NODE_ID_2))).thenReturn(List.of());
        ApsNodeUpdateDTO switch3to4SameMode = new ApsNodeUpdateDTO();
        switch3to4SameMode.setId(NODE_ID_2);
        switch3to4SameMode.setVersion(1);
        switch3to4SameMode.setSourceType(ApsNodeEntity.SourceType.WORKSHOP_HANDOVER.getValue());
        RequestUtil.recordSubmittedProperties(switch3to4SameMode, Set.of("id", "version", "sourceType"));
        service.update(switch3to4SameMode);
        verify(apsNodeDao, times(1)).update(any(ApsNodeEntity.class), any());
    }

    /**
     * 验证相邻调序在三行同号移动时仅顺延最短连续撞号段、禁跳隐藏行、连带跨范围整笔拒绝及缺 sortOrder 修改权拒绝。
     *
     * <p>执行流程：步骤一 -> 缺 sortOrder 修改权抛 30005 ->
     * 步骤二 -> 三行同号 [A(5), B(5), C(5)] + D(10) 中 B 上移到 A，仅更新 A->6、C->7，D(10) 不变 ->
     * 步骤三 -> 传入越过隐藏行的 adjacentId 抛 30038；连带撞号行超出写范围整笔抛 30005 且不写库。</p>
     */
    @Test
    void moveOrderHandlesSameSortOrderMinimalSegmentHiddenRowAndScopeCheck() {
        // 1. 缺 sortOrder 修改权拒绝
        setCurrentUser(OPERATOR_ID, DEPT_A, false, List.of(ApsNodeEntity.PERM_SORT), List.of(
                grant(ApsNodeEntity.RESOURCE, "sortOrder", true, false)
        ));
        ApsNodeActionDTO moveNoPerm = moveDto(NODE_ID_2, 1, ApsNodeEntity.DIRECTION_UP, NODE_ID_1, 1);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.moveOrder(moveNoPerm)).getErrorCode());

        // 2. 三行同号 [A(5), B(5), C(5)] + D(10)，B 上移到 A：仅更新 A->6 与 C->7，B(5) 与 D(10) 不更新
        setCurrentUser(OPERATOR_ID, DEPT_A, true, List.of(), List.of());
        ApsNodeEntity a = nodeEntity(NODE_ID_1, "A", 5, DEPT_A, 1);
        ApsNodeEntity b = nodeEntity(NODE_ID_2, "B", 5, DEPT_A, 1);
        ApsNodeEntity c = nodeEntity(NODE_ID_3, "C", 5, DEPT_A, 1);
        ApsNodeEntity d = nodeEntity(NODE_ID_4, "D", 10, DEPT_A, 1);
        when(apsNodeDao.selectAllForOrderMove()).thenReturn(new java.util.ArrayList<>(List.of(a, b, c, d)));
        when(apsNodeDao.updateSortOrder(anyLong(), anyInt(), anyInt(), anyLong(), any(), any())).thenReturn(1);

        service.moveOrder(moveDto(NODE_ID_2, 1, ApsNodeEntity.DIRECTION_UP, NODE_ID_1, 1));
        verify(apsNodeDao).updateSortOrder(eq(NODE_ID_1), eq(6), eq(1), anyLong(), any(), any());
        verify(apsNodeDao).updateSortOrder(eq(NODE_ID_3), eq(7), eq(1), anyLong(), any(), any());
        verify(apsNodeDao, never()).updateSortOrder(eq(NODE_ID_2), anyInt(), anyInt(), anyLong(), any(), any());
        verify(apsNodeDao, never()).updateSortOrder(eq(NODE_ID_4), anyInt(), anyInt(), anyLong(), any(), any());

        // 3. 越过隐藏行（C 上移但 adjacentId 误传 A）抛 AUTHORIZATION_CONFLICT
        when(apsNodeDao.selectAllForOrderMove()).thenReturn(new java.util.ArrayList<>(List.of(a, b, c, d)));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () ->
                        service.moveOrder(moveDto(NODE_ID_3, 1, ApsNodeEntity.DIRECTION_UP, NODE_ID_1, 1))).getErrorCode());

        // 4. 连带撞号行 C 属于 DEPT_B（超出当前用户 DEPT_A 写范围），整笔抛 30005 且零更新
        ApsNodeEntity cOtherDept = nodeEntity(NODE_ID_3, "C", 5, DEPT_B, 1);
        when(dataScopeResolver.resolve(DataScopeTypeEnum.APS_NODE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, OPERATOR_ID, List.of(DEPT_A)));
        when(apsNodeDao.selectAllForOrderMove()).thenReturn(new java.util.ArrayList<>(List.of(a, b, cOtherDept, d)));
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () ->
                        service.moveOrder(moveDto(NODE_ID_2, 1, ApsNodeEntity.DIRECTION_UP, NODE_ID_1, 1))).getErrorCode());
    }

    /**
     * 验证删除引用拦截（工厂/流程/子流程/订单）、改节点类型（7 <-> 非 7）拦截及改适用订单类型被订单/流程拦截。
     *
     * <p>执行流程：步骤一 -> 加工厂/流程引用或生产订单引用均拦截删除并仅返回脱敏提示 ->
     * 步骤二 -> 节点类型 7 改非 7 有子项被拦、非 7 改 7 已作子项被拦 ->
     * 步骤三 -> 通用/订单节点改板单(1) 时存在生产订单引用被拦，存在不兼容流程引用被拦。</p>
     */
    @Test
    void deleteAndTypeOrOrderTypeUpdateGuardReferences() {
        ApsNodeEntity node = nodeEntity(NODE_ID_1, "裁剪", 1, DEPT_A, 2);
        when(apsNodeDao.lockNodes(List.of(NODE_ID_1))).thenReturn(List.of(node));

        // 1. 删除被工厂/流程引用拦截（不泄露引用对象名称）
        when(apsNodeDao.referenced(NODE_ID_1)).thenReturn(true);
        ApsNodeActionDTO del = deleteDto(NODE_ID_1, 2);
        BusinessException refEx = assertThrows(BusinessException.class, () -> service.delete(del));
        assertEquals(UserErrorCode.PARAM_ERROR, refEx.getErrorCode());
        assertTrue(refEx.getMessage().contains("存在关联"));

        // 2. 删除被生产订单引用拦截
        when(apsNodeDao.referenced(NODE_ID_1)).thenReturn(false);
        when(productionMilestoneDao.referencesNode(NODE_ID_1)).thenReturn(true);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.delete(del)).getErrorCode());

        // 3. 解除引用后删除同步软删 aps_node_ref 并发布审计事件
        when(productionMilestoneDao.referencesNode(NODE_ID_1)).thenReturn(false);
        when(apsNodeDao.softDeleteByIdAndVersion(eq(NODE_ID_1), eq(2), anyLong(), any(), any())).thenReturn(1);
        service.delete(del);
        verify(apsNodeDao).softDeleteAllRefsByNodeIds(eq(List.of(NODE_ID_1)), anyLong(), any());
        verify(auditEventPublisher, times(1)).publish(any());

        // 4. 改节点类型：7 -> 1 若有子项被拦；1 -> 7 若作为子节点存在被拦
        ApsNodeEntity subNode = nodeEntity(NODE_ID_2, "子流程节点", 2, DEPT_A, 1);
        subNode.setNodeType(ApsNodeEntity.NodeType.SUB_PROCESS.getValue());
        when(apsNodeDao.lockNodes(List.of(NODE_ID_2))).thenReturn(List.of(subNode));
        when(apsNodeDao.queryRefs(List.of(NODE_ID_2))).thenReturn(List.of());
        when(apsNodeDao.existsWorkflowChildrenUnderNode(NODE_ID_2)).thenReturn(true);

        ApsNodeUpdateDTO from7 = new ApsNodeUpdateDTO();
        from7.setId(NODE_ID_2);
        from7.setVersion(1);
        from7.setNodeType(1);
        RequestUtil.recordSubmittedProperties(from7, Set.of("id", "version", "nodeType"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(from7)).getErrorCode());

        ApsNodeEntity normalNode = nodeEntity(NODE_ID_3, "普通节点", 3, DEPT_A, 1);
        normalNode.setNodeType(1);
        normalNode.setOrderType(null);
        when(apsNodeDao.lockNodes(List.of(NODE_ID_3))).thenReturn(List.of(normalNode));
        when(apsNodeDao.queryRefs(List.of(NODE_ID_3))).thenReturn(List.of());
        when(apsNodeDao.existsAsWorkflowChild(NODE_ID_3)).thenReturn(true);

        ApsNodeUpdateDTO to7 = new ApsNodeUpdateDTO();
        to7.setId(NODE_ID_3);
        to7.setVersion(1);
        to7.setNodeType(7);
        RequestUtil.recordSubmittedProperties(to7, Set.of("id", "version", "nodeType"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(to7)).getErrorCode());

        // 5. 适用范围改出大货（null -> 1 板单）被生产订单引用拦截
        when(apsNodeDao.existsIncompatibleWorkflowOrderType(NODE_ID_3, 1)).thenReturn(false);
        when(productionMilestoneDao.referencesNode(NODE_ID_3)).thenReturn(true);
        ApsNodeUpdateDTO toSample = new ApsNodeUpdateDTO();
        toSample.setId(NODE_ID_3);
        toSample.setVersion(1);
        toSample.setOrderType(1);
        RequestUtil.recordSubmittedProperties(toSample, Set.of("id", "version", "orderType"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(toSample)).getErrorCode());
    }

    /**
     * 验证上游服务（生产工序删除、物料分类删除与改类，以及物料分类停用不阻断生产节点引用）的反向拦截行为。
     *
     * <p>执行流程：步骤一 -> 验证 ProcessOperationServiceImpl.delete 被生产节点引用时整批拒绝 ->
     * 步骤二 -> 验证 MaterialCategoryServiceImpl.delete 与改 kindId 被生产节点引用时拒绝 ->
     * 步骤三 -> 验证 MaterialCategoryServiceImpl.updateStatus(disabledFlag=true) 停用不阻断生产节点引用。</p>
     */
    @Test
    void upstreamProcessOperationAndMaterialCategoryReverseGuards() {
        // 1. 生产工序删除：存在生产节点引用时拒绝
        ProcessOperationDao opDao = mock(ProcessOperationDao.class);
        ProcessOperationServiceImpl opService = new ProcessOperationServiceImpl(
                fieldAccess, mock(BizNoUtil.class), userService, mock(UserDao.class),
                mock(ProcessCategoryService.class), mock(ProcessCategoryDao.class),
                processGroupDao, mock(ProcessPartDao.class), mock(ProcessOperationPartDao.class),
                mock(DataChangeLogDao.class), auditEventPublisher
        );
        ReflectionTestUtils.setField(opService, "apsNodeDao", apsNodeDao);
        ReflectionTestUtils.setField(opService, "baseMapper", opDao);
        ReflectionTestUtils.setField(opService, "entityClass", ProcessOperationEntity.class);
        ReflectionTestUtils.setField(opService, "mapperClass", ProcessOperationDao.class);

        ProcessOperationEntity op = new ProcessOperationEntity();
        op.setId(PROCESS_ID);
        op.setCode("PO001");
        op.setName("平车车缝");
        op.setVersion(1);
        op.setCheckState(0);
        op.setDeleted(0);
        when(opDao.selectByIdsForUpdate(List.of(PROCESS_ID))).thenReturn(List.of(op));
        when(opDao.existsPreOperationRef(PROCESS_ID, List.of(PROCESS_ID))).thenReturn(false);
        when(opDao.existsPartDefaultRef(PROCESS_ID)).thenReturn(false);
        when(opDao.existsOutsourceRef(PROCESS_ID)).thenReturn(false);
        when(apsNodeDao.existsByProcessId(PROCESS_ID)).thenReturn(true);

        ProcessOperationBatchDTO.Item opTarget = new ProcessOperationBatchDTO.Item();
        opTarget.setId(PROCESS_ID);
        opTarget.setVersion(1);
        ProcessOperationBatchDTO opBatch = new ProcessOperationBatchDTO();
        opBatch.setItems(List.of(opTarget));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> opService.delete(opBatch)).getErrorCode());

        // 2. 物料分类删除、改类拦截生产节点引用，停用放行
        MaterialCategoryDao catDao = mock(MaterialCategoryDao.class);
        MaterialOverageControlDao overageDao = mock(MaterialOverageControlDao.class);
        MaterialCategoryServiceImpl catService = new MaterialCategoryServiceImpl(
                fieldAccess, dictDataDao, mock(BizNoUtil.class), overageDao
        );
        ReflectionTestUtils.setField(catService, "apsNodeDao", apsNodeDao);
        ReflectionTestUtils.setField(catService, "pageFields", pageDesignService);
        ReflectionTestUtils.setField(catService, "auditUsers", userService);
        ReflectionTestUtils.setField(catService, "baseMapper", catDao);
        ReflectionTestUtils.setField(catService, "entityClass", MaterialCategoryEntity.class);
        ReflectionTestUtils.setField(catService, "mapperClass", MaterialCategoryDao.class);

        MaterialCategoryEntity cat = new MaterialCategoryEntity();
        cat.setId(FABRIC_CAT_ID);
        cat.setCode("MC01");
        cat.setName("针织布");
        cat.setKindId(FABRIC_KIND_ID);
        cat.setDisabledFlag(false);
        cat.setAutoCode(false);
        cat.setVersion(1);
        cat.setDeleted(false);
        when(catDao.lockVersion(FABRIC_CAT_ID)).thenReturn(1);
        when(catDao.selectById(FABRIC_CAT_ID)).thenReturn(cat);
        when(catDao.selectOne(any(), anyBoolean())).thenReturn(cat);
        when(catDao.selectOne(any())).thenReturn(cat);
        when(catDao.referenced(FABRIC_CAT_ID)).thenReturn(false);
        when(overageDao.existsByCategoryId(FABRIC_CAT_ID)).thenReturn(false);
        when(apsNodeDao.existsByMaterialCategoryId(FABRIC_CAT_ID)).thenReturn(true);

        // 删除被拦截
        MaterialCategoryUpdateDTO delCat = new MaterialCategoryUpdateDTO();
        delCat.setId(FABRIC_CAT_ID);
        delCat.setVersion(1);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> catService.delete(delCat)).getErrorCode());

        // 改类（kindId 变更）被拦截
        when(dictDataDao.lockActiveLabel("material_kind", ACCESSORY_KIND_ID)).thenReturn("辅料");
        MaterialCategoryUpdateDTO changeKind = new MaterialCategoryUpdateDTO();
        changeKind.setId(FABRIC_CAT_ID);
        changeKind.setVersion(1);
        changeKind.setKindId(ACCESSORY_KIND_ID);
        RequestUtil.recordSubmittedProperties(changeKind, Set.of("id", "version", "kindId"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> catService.update(changeKind)).getErrorCode());

        // 停用放行（不阻断生产节点引用）
        when(catDao.update(any(MaterialCategoryEntity.class), any())).thenReturn(1);
        MaterialCategoryUpdateDTO.Status disableStatus = new MaterialCategoryUpdateDTO.Status();
        disableStatus.setId(FABRIC_CAT_ID);
        disableStatus.setVersion(1);
        disableStatus.setDisabledFlag(true);
        catService.updateStatus(disableStatus);
        verify(catDao, times(1)).update(any(MaterialCategoryEntity.class), any());
    }

    /**
     * 验证候选下拉防泄露裁剪、引用查询按顺序返回、导出判界、快照提供器、XML 动态 SQL 及控制器 8 个端点契约。
     *
     * <p>执行流程：步骤一 -> 校验 queryOptions 在无 name 查看权时返回空标签及 queryReferences 保序返回 ->
     * 步骤二 -> 校验 ApsNodeSnapshotProvider 支持 801 并聚合多选关联 ->
     * 步骤三 -> 离线解析 ApsNodeDao.xml 核验关键 SQL 片段并反射校验 ApsNodeController 全部 8 个端点与权限码。</p>
     */
    @Test
    void optionsReferencesSnapshotXmlSqlAndControllerContract() throws Exception {
        // 1. queryOptions 缺名称查看权时不泄露节点名称
        ApsNodeEntity n1 = nodeEntity(NODE_ID_1, "裁剪节点", 1, DEPT_A, 1);
        ApsNodeEntity n2 = nodeEntity(NODE_ID_2, "车缝节点", 2, DEPT_A, 1);
        when(apsNodeDao.selectList(any())).thenReturn(List.of(n1, n2));

        setCurrentUser(OPERATOR_ID, DEPT_A, false, List.of(ApsNodeEntity.PERM_QUERY), List.of());
        List<SelectOptionVO> maskedOptions = service.queryOptions(new ApsNodeQueryDTO());
        assertEquals(2, maskedOptions.size());
        assertEquals("", maskedOptions.get(0).getLabel());

        // 2. queryReferences 按入参顺序返回
        List<ApsNodeVO> refs = service.queryReferences(List.of(NODE_ID_2, NODE_ID_1), 0);
        assertEquals(List.of(NODE_ID_2, NODE_ID_1), refs.stream().map(ApsNodeVO::getId).toList());

        // 3. queryPage 无数据时正常返回空分页，queryExport 空集报 DATA_NOT_EXIST
        setCurrentUser(OPERATOR_ID, DEPT_A, true, List.of(), List.of());
        when(apsNodeDao.queryPage(any(), any(), any())).thenReturn(List.of());
        ApsNodeQueryDTO pageQuery = new ApsNodeQueryDTO();
        pageQuery.setPageNum(1L);
        pageQuery.setPageSize(20L);
        PageResult<ApsNodeVO> emptyPage = service.queryPage(pageQuery);
        assertTrue(emptyPage.getList().isEmpty());

        when(apsNodeDao.queryExportList(any(), any(), eq(ApsNodeEntity.MAX_EXPORT_ROWS + 1))).thenReturn(List.of());
        assertEquals(UserErrorCode.DATA_NOT_EXIST,
                assertThrows(BusinessException.class, () -> service.queryExport(new ApsNodeQueryDTO())).getErrorCode());

        // 4. 快照提供器支持 801 并聚合多选关联
        ApsNodeSnapshotProvider provider = new ApsNodeSnapshotProvider(apsNodeDao);
        assertTrue(provider.supports(DataChangeLogBusinessTypeEnum.APS_NODE_VALUE));
        assertFalse(provider.supports(DataChangeLogBusinessTypeEnum.PROCESS_GROUP_VALUE));
        when(apsNodeDao.selectOne(any())).thenReturn(n1);
        when(apsNodeDao.queryRefs(List.of(NODE_ID_1))).thenReturn(List.of());
        assertNotNull(provider.snapshot(NODE_ID_1));

        // 5. 离线解析 ApsNodeDao.xml 核对全部核心 SQL
        Configuration config = new Configuration();
        String resource = "mapper/business/aps/node/ApsNodeDao.xml";
        try (InputStream inputStream = Resources.getResourceAsStream(resource)) {
            ExtensionSqlFixture.register(config);
            XMLMapperBuilder builder = new XMLMapperBuilder(inputStream, config, resource, config.getSqlFragments());
            builder.parse();
        }

        ApsNodeQueryDTO query = new ApsNodeQueryDTO();
        query.setName("车缝");
        query.setOrderType(0);
        BoundSql pageSql = config.getMappedStatement(ApsNodeDao.class.getName() + ".queryPage")
                .getBoundSql(Map.of("query", query,
                        "dataScope", new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, OPERATOR_ID, List.of(DEPT_A))));
        String normalizedPage = normalizeSql(pageSql.getSql());
        assertTrue(normalizedPage.contains("n.deleted = 0"));
        assertTrue(normalizedPage.contains("n.department_id IN"));
        assertTrue(normalizedPage.contains("n.sort_order ASC, n.create_time DESC, n.id DESC"));

        BoundSql lockSql = config.getMappedStatement(ApsNodeDao.class.getName() + ".lockNodes")
                .getBoundSql(Map.of("ids", List.of(NODE_ID_1, NODE_ID_2)));
        assertTrue(normalizeSql(lockSql.getSql()).contains("ORDER BY id ASC FOR UPDATE"));

        BoundSql refSql = config.getMappedStatement(ApsNodeDao.class.getName() + ".referenced")
                .getBoundSql(Map.of("id", NODE_ID_1));
        String normalizedRef = normalizeSql(refSql.getSql());
        assertTrue(normalizedRef.contains("partner_factory_node"));
        assertTrue(normalizedRef.contains("aps_workflow_row"));
        assertTrue(normalizedRef.contains("aps_workflow_child"));

        BoundSql extRefSql = config.getMappedStatement(ApsNodeDao.class.getName() + ".existsByExternalProcessIds")
                .getBoundSql(Map.of("ids", List.of(EXT_HANDOVER_ID)));
        String normalizedExtRef = normalizeSql(extRefSql.getSql());
        assertTrue(normalizedExtRef.contains("external_process_id IN"));
        assertTrue(normalizedExtRef.contains("r.ref_type = 6"));

        BoundSql catRefSql = config.getMappedStatement(ApsNodeDao.class.getName() + ".existsByMaterialCategoryId")
                .getBoundSql(Map.of("categoryId", FABRIC_CAT_ID));
        assertTrue(normalizeSql(catRefSql.getSql()).contains("r.ref_type IN (4, 5)"));

        // 6. 反射校验 ApsNodeController 全部 8 个端点、权限码与 @RepeatSubmit
        Method mPage = ApsNodeController.class.getMethod("queryPage", ApsNodeQueryDTO.class);
        assertArrayEquals(new String[]{"/page"}, mPage.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_QUERY}, mPage.getAnnotation(SaCheckPermission.class).value());

        Method mDetail = ApsNodeController.class.getMethod("queryDetail", Long.class);
        assertArrayEquals(new String[]{"/{id}"}, mDetail.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_QUERY}, mDetail.getAnnotation(SaCheckPermission.class).value());

        Method mOptions = ApsNodeController.class.getMethod("queryOptions", ApsNodeQueryDTO.class);
        assertArrayEquals(new String[]{"/options"}, mOptions.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_QUERY}, mOptions.getAnnotation(SaCheckPermission.class).value());

        Method mCreate = ApsNodeController.class.getMethod("create", ApsNodeAddDTO.class);
        assertNotNull(mCreate.getAnnotation(PostMapping.class));
        assertNotNull(mCreate.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_ADD}, mCreate.getAnnotation(SaCheckPermission.class).value());

        Method mUpdate = ApsNodeController.class.getMethod("update", ApsNodeUpdateDTO.class);
        assertNotNull(mUpdate.getAnnotation(PutMapping.class));
        assertNotNull(mUpdate.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_UPDATE}, mUpdate.getAnnotation(SaCheckPermission.class).value());

        Method mDelete = ApsNodeController.class.getMethod("delete", ApsNodeActionDTO.class);
        assertNotNull(mDelete.getAnnotation(DeleteMapping.class));
        assertNotNull(mDelete.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_DELETE}, mDelete.getAnnotation(SaCheckPermission.class).value());

        Method mSeq = ApsNodeController.class.getMethod("updateSequence", ApsNodeActionDTO.class);
        assertArrayEquals(new String[]{"/sequence"}, mSeq.getAnnotation(PutMapping.class).value());
        assertNotNull(mSeq.getAnnotation(RepeatSubmit.class));
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_SORT}, mSeq.getAnnotation(SaCheckPermission.class).value());

        Method mExport = ApsNodeController.class.getMethod("exportExcel", ApsNodeQueryDTO.class, HttpServletResponse.class);
        assertArrayEquals(new String[]{"/exports"}, mExport.getAnnotation(GetMapping.class).value());
        assertArrayEquals(new String[]{ApsNodeEntity.PERM_EXPORT}, mExport.getAnnotation(SaCheckPermission.class).value());
    }

    /** 构造基础生产节点持久化样本。 */
    private ApsNodeEntity nodeEntity(long id, String name, int sortOrder, long departmentId, int version) {
        ApsNodeEntity entity = new ApsNodeEntity();
        entity.setId(id);
        entity.setName(name);
        entity.setSortOrder(sortOrder);
        entity.setDepartmentId(departmentId);
        entity.setCreateBy(OPERATOR_ID);
        entity.setDateType(ApsNodeEntity.DateType.LATEST.getValue());
        entity.setFinishPercentType(ApsNodeEntity.FinishPercentType.ORDER_QTY.getValue());
        entity.setOnlineFlag(0);
        entity.setManualFinishFlag(0);
        entity.setOrderClosedFlag(0);
        entity.setMergeFlag(0);
        entity.setByFinishQtyFlag(0);
        entity.setPreciseTimeFlag(0);
        entity.setVersion(version);
        entity.setDeleted(0);
        return entity;
    }

    /** 构造外发工序样本。 */
    private ProcessOutsourceEntity outsourceEntity(long id, int outsourceType, int sendType, int status) {
        ProcessOutsourceEntity entity = new ProcessOutsourceEntity();
        entity.setId(id);
        entity.setOutsourceType(outsourceType);
        entity.setSendType(sendType);
        entity.setStatus(status);
        entity.setName("外发-" + id);
        return entity;
    }

    /** 预置面料与辅料分类及物料类型字典替身。 */
    private void mockMaterialCategories() {
        MaterialCategoryEntity fabric = new MaterialCategoryEntity();
        fabric.setId(FABRIC_CAT_ID);
        fabric.setName("针织面料");
        fabric.setKindId(FABRIC_KIND_ID);
        fabric.setDisabledFlag(false);
        MaterialCategoryEntity accessory = new MaterialCategoryEntity();
        accessory.setId(ACCESSORY_CAT_ID);
        accessory.setName("拉链辅料");
        accessory.setKindId(ACCESSORY_KIND_ID);
        accessory.setDisabledFlag(false);
        when(materialCategoryService.active(FABRIC_CAT_ID)).thenReturn(fabric);
        when(materialCategoryService.active(ACCESSORY_CAT_ID)).thenReturn(accessory);

        DictDataEntity dFabric = new DictDataEntity();
        dFabric.setId(FABRIC_KIND_ID);
        dFabric.setDataValue("面料");
        DictDataEntity dAccessory = new DictDataEntity();
        dAccessory.setId(ACCESSORY_KIND_ID);
        dAccessory.setDataValue("辅料");
        when(dictDataDao.selectList(any())).thenReturn(List.of(dFabric, dAccessory));
    }

    /** 预置上报节点字典项替身。 */
    private void mockReportDict(String dictCode, long dictId, String value, String label, boolean disabled) {
        DictEntity dict = new DictEntity();
        dict.setId(dictId);
        dict.setDictCode(dictCode);
        dict.setDisabledFlag(false);
        DictDataEntity item = new DictDataEntity();
        item.setId(dictId + 100);
        item.setDictId(dictId);
        item.setDataValue(value);
        item.setDataLabel(label);
        item.setDisabledFlag(disabled);
        when(dictDao.selectByCode(dictCode)).thenReturn(dict);
        when(dictDataDao.selectByDictIdAndValue(dictId, value)).thenReturn(item);
        when(dictDataDao.lockItem(dictId, item.getId())).thenReturn(item);
    }

    /** 构造调序动作请求体。 */
    private ApsNodeActionDTO moveDto(long id, int version, String direction, long adjacentId, int adjacentVersion) {
        ApsNodeActionDTO dto = new ApsNodeActionDTO();
        dto.setId(id);
        dto.setVersion(version);
        dto.setDirection(direction);
        dto.setAdjacentId(adjacentId);
        dto.setAdjacentVersion(adjacentVersion);
        return dto;
    }

    /** 构造单条删除动作请求体。 */
    private ApsNodeActionDTO deleteDto(long id, int version) {
        ApsNodeActionDTO.Item item = new ApsNodeActionDTO.Item();
        item.setId(id);
        item.setVersion(version);
        ApsNodeActionDTO dto = new ApsNodeActionDTO();
        dto.setItems(List.of(item));
        return dto;
    }

    /** 设置当前线程请求用户、部门与权限上下文。 */
    private void setCurrentUser(long userId, long departmentId, boolean admin,
                                List<String> perms, List<UserPermission.FieldGrant> grants) {
        RequestUtil.remove();
        RequestUser user = new StubRequestUser(userId, departmentId, admin);
        UserPermission permission = new UserPermission();
        permission.setPermissionList(perms);
        permission.setFieldPermissions(grants);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> {
        });
    }

    /** 构造字段权限授予项。 */
    private UserPermission.FieldGrant grant(String resource, String field, boolean view, boolean edit) {
        return new UserPermission.FieldGrant(resource, field, view, edit);
    }

    /**
     * 核对排产三档非分页 GET 接口均使用 {@link PageParam.Filter} 分组校验，且无分页参数放行、非法筛选拦截。
     *
     * <p>执行流程：步骤一 -> 反射校验三档 Controller 的 9 个非分页 GET 端点标注 {@code @Validated(PageParam.Filter.class)} ->
     * 步骤二 -> 用 Bean Validation 验证三份 QueryDTO 在未传 pageNum/pageSize 时通过 Filter 分组，非法筛选字段仍被拦截。</p>
     */
    @Test
    void nonPagedApsControllerEndpointsUseFilterValidationGroup() throws Exception {
        // 核对生产节点非分页入口使用 Filter 校验组，分页入口仍保留 @Valid
        assertFilterValidated(ApsNodeController.class.getMethod("queryOptions", ApsNodeQueryDTO.class), 0);
        assertFilterValidated(ApsNodeController.class.getMethod("exportExcel", ApsNodeQueryDTO.class, HttpServletResponse.class), 0);
        assertNotNull(ApsNodeController.class.getMethod("queryPage", ApsNodeQueryDTO.class).getParameters()[0].getAnnotation(Valid.class));

        // 核对生产流程非分页入口使用 Filter 校验组，分页入口仍保留 @Valid
        assertFilterValidated(ApsWorkflowController.class.getMethod("queryOptions", ApsWorkflowQueryDTO.class), 0);
        assertFilterValidated(ApsWorkflowController.class.getMethod("queryRows", Long.class, ApsWorkflowQueryDTO.class), 1);
        assertFilterValidated(ApsWorkflowController.class.getMethod("queryCalculations", Long.class, ApsWorkflowQueryDTO.class), 1);
        assertFilterValidated(ApsWorkflowController.class.getMethod("exportExcel", ApsWorkflowQueryDTO.class, HttpServletResponse.class), 0);
        assertNotNull(ApsWorkflowController.class.getMethod("queryPage", ApsWorkflowQueryDTO.class).getParameters()[0].getAnnotation(Valid.class));

        // 核对生产周期非分页入口使用 Filter 校验组，分页入口仍保留 @Valid
        assertFilterValidated(ApsPeriodController.class.getMethod("queryOptions", ApsPeriodQueryDTO.class), 0);
        assertFilterValidated(ApsPeriodController.class.getMethod("queryRows", Long.class, ApsPeriodQueryDTO.class), 1);
        assertFilterValidated(ApsPeriodController.class.getMethod("exportExcel", ApsPeriodQueryDTO.class, HttpServletResponse.class), 0);
        assertNotNull(ApsPeriodController.class.getMethod("queryPage", ApsPeriodQueryDTO.class).getParameters()[0].getAnnotation(Valid.class));

        // 使用真实 Bean Validator 验证未传分页参数放行且业务筛选约束仍生效
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            // Bean Validation 校验器实例，用于验证 Filter 分组与默认分组行为
            Validator validator = factory.getValidator();

            // 构造不含分页参数的合法节点、流程与周期查询对象，验证 Filter 分组全部放行
            ApsNodeQueryDTO validNodeQuery = new ApsNodeQueryDTO();
            validNodeQuery.setApplicableOrderType(0);
            assertTrue(validator.validate(validNodeQuery, PageParam.Filter.class).isEmpty());
            assertFalse(validator.validate(validNodeQuery).isEmpty());

            ApsWorkflowQueryDTO validWorkflowQuery = new ApsWorkflowQueryDTO();
            validWorkflowQuery.setRequireMainRow(Boolean.TRUE);
            assertTrue(validator.validate(validWorkflowQuery, PageParam.Filter.class).isEmpty());

            ApsPeriodQueryDTO validPeriodQuery = new ApsPeriodQueryDTO();
            validPeriodQuery.setOrderType(0);
            validPeriodQuery.setOnlyEnabled(Boolean.TRUE);
            assertTrue(validator.validate(validPeriodQuery, PageParam.Filter.class).isEmpty());

            // 构造非法筛选入参，确认 Filter 分组仍准确拦截越界或负主键
            ApsNodeQueryDTO badNodeQuery = new ApsNodeQueryDTO();
            badNodeQuery.setApplicableOrderType(9);
            assertFalse(validator.validate(badNodeQuery, PageParam.Filter.class).isEmpty());

            ApsWorkflowQueryDTO badWorkflowQuery = new ApsWorkflowQueryDTO();
            badWorkflowQuery.setNodeId(-1L);
            assertFalse(validator.validate(badWorkflowQuery, PageParam.Filter.class).isEmpty());

            ApsPeriodQueryDTO badPeriodQuery = new ApsPeriodQueryDTO();
            badPeriodQuery.setDisabledFlag(9);
            assertFalse(validator.validate(badPeriodQuery, PageParam.Filter.class).isEmpty());
        }
    }

    /** 断言指定方法参数标注 {@code @Validated(PageParam.Filter.class)} 且未误标 {@code @Valid}。 */
    private void assertFilterValidated(Method method, int paramIndex) {
        // 读取目标形参上的 @Validated 与 @Valid 注解
        Validated validated = method.getParameters()[paramIndex].getAnnotation(Validated.class);
        assertNotNull(validated, method.getDeclaringClass().getSimpleName() + "#" + method.getName() + " 必须标注 @Validated(PageParam.Filter.class)");
        assertArrayEquals(new Class<?>[]{PageParam.Filter.class}, validated.value());
        assertNull(method.getParameters()[paramIndex].getAnnotation(Valid.class));
    }

    /** 折叠空白以便断言 MyBatis 动态 SQL 结构。 */
    private String normalizeSql(String sql) {
        return sql.replaceAll("\\s+", " ").trim();
    }

    /** 生产工序字段权限最小桩类。 */
    @FieldResource(value = ProcessEnums.RESOURCE_PROCESS_OPERATION, name = "工序档案", purpose = FieldResource.Purpose.OUTPUT)
    private static final class StubProcessOperationVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编码", editable = true, order = 1)
        private String code;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private String name;
    }

    /** 加工厂字段权限最小桩类。 */
    @FieldResource(value = "partnerFactory", name = "加工厂档案", purpose = FieldResource.Purpose.OUTPUT)
    private static final class StubPartnerFactoryVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private String name;
    }

    /** 测试认证用户替身（携带建档部门）。 */
    private record StubRequestUser(long userId, long departmentId, boolean admin) implements RequestUser {
        @Override
        public Long getId() {
            return userId;
        }

        @Override
        public Long getDepartmentId() {
            return departmentId;
        }

        @Override
        public String getUserName() {
            return "排产节点测试员";
        }

        @Override
        public UserTypeEnum getUserType() {
            return UserTypeEnum.ADMIN_USER;
        }

        @Override
        public String getIp() {
            return "127.0.0.1";
        }

        @Override
        public String getUserAgent() {
            return "JUnit";
        }

        @Override
        public Boolean getAdministratorFlag() {
            return admin;
        }
    }
}
