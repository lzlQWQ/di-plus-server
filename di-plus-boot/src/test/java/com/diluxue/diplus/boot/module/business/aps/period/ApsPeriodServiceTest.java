package com.diluxue.diplus.boot.module.business.aps.period;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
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
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.period.audit.ApsPeriodSnapshotProvider;
import com.diluxue.diplus.boot.module.business.aps.period.controller.admin.ApsPeriodController;
import com.diluxue.diplus.boot.module.business.aps.period.dao.ApsPeriodDao;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodActionDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodAddDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodRowDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.query.ApsPeriodQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodExcelVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.period.service.impl.ApsPeriodServiceImpl;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowRowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.service.ApsWorkflowService;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.business.product.category.dao.ProductCategoryDao;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.category.domain.vo.ProductCategoryVO;
import com.diluxue.diplus.boot.module.business.product.category.service.impl.ProductCategoryServiceImpl;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.domain.vo.UserVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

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
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 排产档案生产周期核心业务、子流程串并行汇总、主节点相差天数算例（先算后裁与待填路径置空）、
 * 启禁用状态与权限校验、款号分类差异与删除反向保护、订单复用 {@code queryForOrder}/{@code matchNames}、
 * 无提前期与只读计算列拒绝、XML 映射与字段权限契约单元测试。
 *
 * @author lzl
 * @since 2026/12/28
 */
class ApsPeriodServiceTest {

    private static final long OPERATOR_ID = 3001L;
    private static final long DEPT_A = 10L;
    private static final long DEPT_B = 20L;
    private static final long PERIOD_ID = 900719925474099801L;
    private static final long WF_ID = 900719925474099501L;
    private static final long WF_ID_2 = 900719925474099502L;
    private static final long CAT_1 = 900719925474099101L;
    private static final long CAT_2 = 900719925474099102L;
    private static final long CAT_HIDDEN = 900719925474099103L;

    private static final long WF_ROW_A = 900719925474099601L;
    private static final long WF_ROW_B = 900719925474099602L;
    private static final long WF_ROW_MAIN = 900719925474099603L;
    private static final long WF_ROW_C = 900719925474099604L;
    private static final long WF_ROW_D = 900719925474099605L;
    private static final long WF_ROW_SUB = 900719925474099606L;

    private static final long WF_CHILD_1 = 900719925474099701L;
    private static final long WF_CHILD_2 = 900719925474099702L;
    private static final long WF_CHILD_3 = 900719925474099703L;

    private static final long NODE_A = 900719925474099301L;
    private static final long NODE_B = 900719925474099302L;
    private static final long NODE_MAIN = 900719925474099303L;
    private static final long NODE_C = 900719925474099304L;
    private static final long NODE_D = 900719925474099305L;
    private static final long NODE_SUB = 900719925474099306L;

    private ApsPeriodDao apsPeriodDao;
    private FieldAccess fieldAccess;
    private DataScopeOperations dataScopeOperations;
    private DataScopeResolver dataScopeResolver;
    private PageDesignService pageDesignService;
    private SnowflakeIdGenerator snowflakeIdGenerator;
    private UserService userService;
    private AuditEventPublisher auditEventPublisher;
    private ApsWorkflowService apsWorkflowService;
    private ApsWorkflowDao apsWorkflowDao;
    private ApsNodeService apsNodeService;
    private ApsNodeDao apsNodeDao;
    private ProductCategoryDao productCategoryDao;
    private TradeOrderDao tradeOrderDao;
    private ApsPeriodServiceImpl service;
    private AtomicLong idSeq;

    @BeforeAll
    static void initMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "aps-period-test");
        TableInfoHelper.initTableInfo(assistant, ApsPeriodEntity.class);
        TableInfoHelper.initTableInfo(assistant, ApsWorkflowEntity.class);
        TableInfoHelper.initTableInfo(assistant, ApsNodeEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductCategoryEntity.class);
    }

    @BeforeEach
    void setUp() {
        apsPeriodDao = mock(ApsPeriodDao.class);
        dataScopeOperations = mock(DataScopeOperations.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        pageDesignService = mock(PageDesignService.class);
        snowflakeIdGenerator = mock(SnowflakeIdGenerator.class);
        userService = mock(UserService.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        apsWorkflowService = mock(ApsWorkflowService.class);
        apsWorkflowDao = mock(ApsWorkflowDao.class);
        apsNodeService = mock(ApsNodeService.class);
        apsNodeDao = mock(ApsNodeDao.class);
        productCategoryDao = mock(ProductCategoryDao.class);
        tradeOrderDao = mock(TradeOrderDao.class);
        idSeq = new AtomicLong(900719925474099900L);
        when(snowflakeIdGenerator.nextLongId()).thenAnswer(inv -> idSeq.incrementAndGet());

        fieldAccess = new FieldAccess(
                UserVO.class,
                ProcessGroupVO.class,
                StubProcessOperationVO.class,
                ProcessOutsourceVO.class,
                StubPartnerFactoryVO.class,
                MaterialCategoryVO.class,
                ProductCategoryVO.class,
                ApsNodeVO.class,
                ApsWorkflowVO.class,
                ApsWorkflowRowVO.class,
                ApsWorkflowRowVO.Child.class,
                ApsPeriodVO.class,
                ApsPeriodRowVO.class,
                ApsPeriodRowVO.Child.class,
                ApsPeriodAddDTO.class,
                ApsPeriodUpdateDTO.class,
                ApsPeriodExcelVO.class
        );

        service = new ApsPeriodServiceImpl(
                fieldAccess,
                dataScopeOperations,
                dataScopeResolver,
                pageDesignService,
                snowflakeIdGenerator,
                userService,
                auditEventPublisher,
                apsWorkflowService,
                apsWorkflowDao,
                apsNodeService,
                apsNodeDao,
                productCategoryDao,
                tradeOrderDao
        );
        ReflectionTestUtils.setField(service, "baseMapper", apsPeriodDao);

        ResolvedDataScope allScope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(any())).thenReturn(allScope);
        when(dataScopeResolver.read(any())).thenReturn(allScope);
        when(dataScopeOperations.read(any(com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper.class), any(), any()))
                .thenAnswer(inv -> inv.getArgument(0));
        when(dataScopeOperations.read(any(LambdaQueryWrapper.class), any(), any()))
                .thenAnswer(inv -> inv.getArgument(0));
        when(dataScopeOperations.update(any(LambdaUpdateWrapper.class), any(), any()))
                .thenAnswer(inv -> inv.getArgument(0));

        setAdminSession();
    }

    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    @Test
    void create_initializesDefaults_keepsExplicitZero_andSupportsHighPrecisionTargetCapacity() {
        ApsWorkflowVO wfVo = new ApsWorkflowVO();
        wfVo.setId(WF_ID);
        wfVo.setVersion(3);
        wfVo.setOrderType(0);
        when(apsWorkflowService.queryStructure(WF_ID, true)).thenReturn(wfVo);
        when(apsWorkflowDao.hasMainRow(WF_ID)).thenReturn(true);

        ApsWorkflowDao.RowRecord rMain = wfRow(WF_ROW_MAIN, WF_ID, NODE_MAIN, 1, 1, null, null);
        ApsWorkflowDao.RowRecord rNorm = wfRow(WF_ROW_C, WF_ID, NODE_C, 2, 2, WF_ROW_MAIN, null);
        ApsWorkflowDao.RowRecord rSub = wfRow(WF_ROW_SUB, WF_ID, NODE_SUB, 2, 3, WF_ROW_C, null);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rMain, rNorm, rSub));
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of(wfChild(WF_CHILD_1, WF_ROW_SUB, NODE_A, 2, 1)));
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_MAIN, "车缝", 1, DEPT_A),
                nodeEntity(NODE_C, "后整", 1, DEPT_A),
                nodeEntity(NODE_SUB, "外发子流程", 7, DEPT_A)
        ));
        when(productCategoryDao.lockTarget(eq(CAT_1), any())).thenReturn(categoryEntity(CAT_1, "衬衫"));
        when(apsPeriodDao.selectCount(any())).thenReturn(0L);
        when(apsPeriodDao.insert(any(ApsPeriodEntity.class))).thenAnswer(inv -> {
            ApsPeriodEntity e = inv.getArgument(0);
            e.setId(PERIOD_ID);
            return 1;
        });

        ApsPeriodRowDTO mainOverride = new ApsPeriodRowDTO();
        mainOverride.setWorkflowRowId(WF_ROW_MAIN);
        mainOverride.setProductionDays(0);
        mainOverride.setTargetCapacity(new BigDecimal("123.4500"));

        ApsPeriodRowDTO normOverride = new ApsPeriodRowDTO();
        normOverride.setWorkflowRowId(WF_ROW_C);
        normOverride.setTargetCapacity(new BigDecimal("0.0000"));

        ApsPeriodAddDTO add = new ApsPeriodAddDTO();
        add.setName("大货衬衫周期");
        add.setWorkflowId(WF_ID);
        add.setWorkflowVersion(3);
        add.setFlexibleDays(2);
        add.setCategoryIds(List.of(CAT_1));
        add.setRows(List.of(mainOverride, normOverride));

        Long createdId = service.create(add);
        assertEquals(PERIOD_ID, createdId);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ApsPeriodDao.RowRecord>> rowCaptor = ArgumentCaptor.forClass(List.class);
        verify(apsPeriodDao).insertRows(rowCaptor.capture(), eq(OPERATOR_ID), any());
        List<ApsPeriodDao.RowRecord> insertedRows = rowCaptor.getValue();
        assertEquals(3, insertedRows.size());

        ApsPeriodDao.RowRecord pMain = insertedRows.get(0);
        assertEquals(0, pMain.getReadyDays());
        assertEquals(0, pMain.getProductionDays());
        assertEquals(0, pMain.getWarningDays());
        assertEquals(new BigDecimal("123.4500"), pMain.getTargetCapacity());

        ApsPeriodDao.RowRecord pNorm = insertedRows.get(1);
        assertEquals(0, pNorm.getReadyDays());
        assertEquals(1, pNorm.getProductionDays());
        assertEquals(0, pNorm.getWarningDays());
        assertEquals(new BigDecimal("0.0000"), pNorm.getTargetCapacity());

        ApsPeriodDao.RowRecord pSub = insertedRows.get(2);
        assertNull(pSub.getReadyDays());
        assertNull(pSub.getProductionDays());
        assertEquals(1, pSub.getParallelFlag());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ApsPeriodDao.ChildRecord>> childCaptor = ArgumentCaptor.forClass(List.class);
        verify(apsPeriodDao).insertChildren(childCaptor.capture(), eq(OPERATOR_ID), any());
        assertEquals(1, childCaptor.getValue().size());
        ApsPeriodDao.ChildRecord pChild = childCaptor.getValue().get(0);
        assertEquals(1, pChild.getSelectedFlag());
        assertEquals(0, pChild.getReadyDays());
        assertEquals(0, pChild.getProductionDays());
        assertEquals(0, pChild.getWarningDays());
    }

    @Test
    void create_rejectsWorkflowWithoutMainRow_andWorkflowVersionMismatch() {
        ApsWorkflowVO wfVo = new ApsWorkflowVO();
        wfVo.setId(WF_ID);
        wfVo.setVersion(5);
        when(apsWorkflowService.queryStructure(WF_ID, true)).thenReturn(wfVo);
        when(apsPeriodDao.selectCount(any())).thenReturn(0L);

        ApsPeriodAddDTO staleVer = new ApsPeriodAddDTO();
        staleVer.setName("冲突周期");
        staleVer.setWorkflowId(WF_ID);
        staleVer.setWorkflowVersion(4);
        BusinessException verEx = assertThrows(BusinessException.class, () -> service.create(staleVer));
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT, verEx.getErrorCode());

        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(wfRow(WF_ROW_C, WF_ID, NODE_C, 2, 1, null, null)));
        when(apsWorkflowDao.hasMainRow(WF_ID)).thenReturn(false);
        ApsPeriodAddDTO noMain = new ApsPeriodAddDTO();
        noMain.setName("无主行周期");
        noMain.setWorkflowId(WF_ID);
        noMain.setWorkflowVersion(5);
        BusinessException noMainEx = assertThrows(BusinessException.class, () -> service.create(noMain));
        assertEquals(UserErrorCode.PARAM_ERROR, noMainEx.getErrorCode());
    }

    @Test
    void subProcessSummary_matchesSerial10_Parallel6_None0_andIgnoresUnselectedAndWarning() {
        ApsPeriodEntity period = periodEntity(PERIOD_ID, "子流程测试周期", WF_ID, 0, 1);
        mockReadPeriod(period);
        mockWorkflowReadable(WF_ID, 0, 2);

        ApsWorkflowDao.RowRecord rMain = wfRow(WF_ROW_MAIN, WF_ID, NODE_MAIN, 1, 1, null, null);
        ApsWorkflowDao.RowRecord rSub = wfRow(WF_ROW_SUB, WF_ID, NODE_SUB, 2, 2, WF_ROW_MAIN, null);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rMain, rSub));
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of(
                wfChild(WF_CHILD_1, WF_ROW_SUB, NODE_A, 2, 1),
                wfChild(WF_CHILD_2, WF_ROW_SUB, NODE_B, 2, 2),
                wfChild(WF_CHILD_3, WF_ROW_SUB, NODE_C, 2, 3)
        ));
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_MAIN, "车缝", 1, DEPT_A),
                nodeEntity(NODE_SUB, "工艺子流程", 7, DEPT_A)
        ));
        when(apsNodeService.queryReferences(anyList(), any())).thenReturn(List.of(
                nodeVo(NODE_MAIN, "车缝", 1),
                nodeVo(NODE_SUB, "工艺子流程", 7),
                nodeVo(NODE_A, "甲", 1),
                nodeVo(NODE_B, "乙", 1),
                nodeVo(NODE_C, "丙", 1)
        ));

        ApsPeriodDao.RowRecord pMain = periodRow(1001L, PERIOD_ID, WF_ROW_MAIN, 0, 2, 5, null, null);
        ApsPeriodDao.RowRecord pSub = periodRow(1002L, PERIOD_ID, WF_ROW_SUB, null, null, 9, null, 0);
        when(apsPeriodDao.queryRows(PERIOD_ID)).thenReturn(List.of(pMain, pSub));

        ApsPeriodDao.ChildRecord c1 = periodChild(2001L, 1002L, WF_CHILD_1, 1, 1, 3, 7);
        ApsPeriodDao.ChildRecord c2 = periodChild(2002L, 1002L, WF_CHILD_2, 1, 2, 4, 8);
        ApsPeriodDao.ChildRecord c3 = periodChild(2003L, 1002L, WF_CHILD_3, 0, 10, 20, 99);
        when(apsPeriodDao.queryChildrenByPeriodRowIds(anyList())).thenReturn(List.of(c1, c2, c3));

        ApsPeriodQueryDTO q = new ApsPeriodQueryDTO();
        q.setPeriodId(PERIOD_ID);
        ApsPeriodVO serialVo = service.queryRows(q);
        ApsPeriodRowVO subSerial = serialVo.getRows().get(1);
        assertEquals(10, subSerial.getSummaryDays());
        assertEquals(0, subSerial.getReadyDays());
        assertEquals(10, subSerial.getProductionDays());
        assertEquals(10, subSerial.getDiffDays());

        pSub.setParallelFlag(1);
        ApsPeriodVO parallelVo = service.queryRows(q);
        assertEquals(6, parallelVo.getRows().get(1).getSummaryDays());
        assertEquals(6, parallelVo.getRows().get(1).getDiffDays());

        c3.setReadyDays(50);
        c3.setProductionDays(60);
        c1.setWarningDays(88);
        ApsPeriodVO unchangedVo = service.queryRows(q);
        assertEquals(6, unchangedVo.getRows().get(1).getSummaryDays());

        c1.setSelectedFlag(0);
        c2.setSelectedFlag(0);
        ApsPeriodVO noneVo = service.queryRows(q);
        assertEquals(0, noneVo.getRows().get(1).getSummaryDays());
        assertEquals(0, noneVo.getRows().get(1).getDiffDays());
    }

    @Test
    void diffDays_matchesExample_minus4_0_0_plus3_plus5_andPreservesResultWhenMiddleRowFilteredOut() {
        ApsPeriodEntity period = periodEntity(PERIOD_ID, "标准算例周期", WF_ID, 0, 1);
        mockReadPeriod(period);
        mockWorkflowReadable(WF_ID, 0, 4);

        ApsWorkflowDao.RowRecord rA = wfRow(WF_ROW_A, WF_ID, NODE_A, 2, 1, null, WF_ROW_B);
        ApsWorkflowDao.RowRecord rB = wfRow(WF_ROW_B, WF_ID, NODE_B, 2, 2, null, WF_ROW_MAIN);
        ApsWorkflowDao.RowRecord rMain = wfRow(WF_ROW_MAIN, WF_ID, NODE_MAIN, 1, 3, null, null);
        ApsWorkflowDao.RowRecord rC = wfRow(WF_ROW_C, WF_ID, NODE_C, 2, 4, WF_ROW_MAIN, null);
        ApsWorkflowDao.RowRecord rD = wfRow(WF_ROW_D, WF_ID, NODE_D, 2, 5, WF_ROW_C, null);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rA, rB, rMain, rC, rD));
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of());
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_A, "甲", 1, DEPT_A),
                nodeEntity(NODE_B, "乙", 1, DEPT_A),
                nodeEntity(NODE_MAIN, "主", 1, DEPT_A),
                nodeEntity(NODE_C, "丙", 1, DEPT_A),
                nodeEntity(NODE_D, "丁", 1, DEPT_A)
        ));
        when(apsNodeService.queryReferences(anyList(), any())).thenReturn(List.of(
                nodeVo(NODE_A, "甲", 1),
                nodeVo(NODE_B, "乙", 1),
                nodeVo(NODE_MAIN, "主", 1),
                nodeVo(NODE_C, "丙", 1),
                nodeVo(NODE_D, "丁", 1)
        ));

        List<ApsPeriodDao.RowRecord> pRows = List.of(
                periodRow(101L, PERIOD_ID, WF_ROW_A, 2, 5, 0, new BigDecimal("123.4500"), null),
                periodRow(102L, PERIOD_ID, WF_ROW_B, 1, 3, 4, new BigDecimal("0.0000"), null),
                periodRow(103L, PERIOD_ID, WF_ROW_MAIN, 0, 2, 0, null, null),
                periodRow(104L, PERIOD_ID, WF_ROW_C, 1, 3, 0, null, null),
                periodRow(105L, PERIOD_ID, WF_ROW_D, 0, 2, 0, null, null)
        );
        when(apsPeriodDao.queryRows(PERIOD_ID)).thenReturn(pRows);

        ApsPeriodQueryDTO qAll = new ApsPeriodQueryDTO();
        qAll.setPeriodId(PERIOD_ID);
        ApsPeriodVO full = service.queryRows(qAll);
        assertEquals(List.of(-4, 0, 0, 3, 5), full.getRows().stream().map(ApsPeriodRowVO::getDiffDays).toList());

        rA.setSortOrder(2);
        rB.setSortOrder(1);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rB, rA, rMain, rC, rD));
        ApsPeriodVO reordered = service.queryRows(qAll);
        assertEquals("乙", reordered.getRows().get(0).getNodeName());
        assertEquals(1, reordered.getRows().get(0).getReadyDays());
        assertEquals(0, reordered.getRows().get(0).getDiffDays());
        assertEquals("甲", reordered.getRows().get(1).getNodeName());
        assertEquals(-4, reordered.getRows().get(1).getDiffDays());

        ApsPeriodQueryDTO qFiltered = new ApsPeriodQueryDTO();
        qFiltered.setPeriodId(PERIOD_ID);
        qFiltered.setNodeName("甲");
        List<ApsPeriodExcelVO> exported = service.queryExport(qFiltered);
        assertEquals(1, exported.size());
        assertEquals("甲", exported.get(0).getNodeName());
        assertEquals("-4", exported.get(0).getDiffDays());
        assertEquals("123.45", exported.get(0).getTargetCapacity());

        when(apsPeriodDao.queryRows(PERIOD_ID)).thenReturn(List.of(pRows.get(0), pRows.get(2), pRows.get(3), pRows.get(4)));
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rA, rB, rMain, rC, rD));
        ApsPeriodVO withPending = service.queryRows(qAll);
        assertTrue(Boolean.TRUE.equals(withPending.getRows().get(1).getPendingFlag()));
        assertNull(withPending.getRows().get(1).getDiffDays());
        assertNull(withPending.getRows().get(0).getDiffDays());
        assertEquals(0, withPending.getRows().get(2).getDiffDays());
        assertEquals(3, withPending.getRows().get(3).getDiffDays());
        assertEquals(5, withPending.getRows().get(4).getDiffDays());

        // 合法混合树形分支：B.nextRowId=main 且 A.previousRowId=B（A 顺推：0 + 5 = 5）；
        // C.previousRowId=main 且 D.nextRowId=C（D 倒推：3 - (1 + 3) = -1）
        ApsWorkflowDao.RowRecord branchB = wfRow(WF_ROW_B, WF_ID, NODE_B, 2, 1, null, WF_ROW_MAIN);
        ApsWorkflowDao.RowRecord branchA = wfRow(WF_ROW_A, WF_ID, NODE_A, 2, 2, WF_ROW_B, null);
        ApsWorkflowDao.RowRecord branchMain = wfRow(WF_ROW_MAIN, WF_ID, NODE_MAIN, 1, 3, null, null);
        ApsWorkflowDao.RowRecord branchC = wfRow(WF_ROW_C, WF_ID, NODE_C, 2, 4, WF_ROW_MAIN, null);
        ApsWorkflowDao.RowRecord branchD = wfRow(WF_ROW_D, WF_ID, NODE_D, 2, 5, null, WF_ROW_C);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(branchB, branchA, branchMain, branchC, branchD));
        when(apsPeriodDao.queryRows(PERIOD_ID)).thenReturn(pRows);
        ApsPeriodVO mixedBranch = service.queryRows(qAll);
        assertEquals(List.of(0, 5, 0, 3, -1),
                mixedBranch.getRows().stream().map(ApsPeriodRowVO::getDiffDays).toList());
    }

    @Test
    void saveRows_rejectsSummaryDays_diffDays_subProcessReadyOrProd_andDisabledPeriod() {
        ApsPeriodRowDTO badSummary = new ApsPeriodRowDTO();
        badSummary.setWorkflowRowId(WF_ROW_MAIN);
        badSummary.setSummaryDays(10);
        ApsPeriodActionDTO actSummary = new ApsPeriodActionDTO();
        actSummary.setId(PERIOD_ID);
        actSummary.setVersion(1);
        actSummary.setWorkflowVersion(2);
        actSummary.setRows(List.of(badSummary));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.saveRows(actSummary)).getErrorCode());

        ApsPeriodRowDTO badDiff = new ApsPeriodRowDTO();
        badDiff.setWorkflowRowId(WF_ROW_MAIN);
        badDiff.setDiffDays(-4);
        actSummary.setRows(List.of(badDiff));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.saveRows(actSummary)).getErrorCode());

        ApsPeriodEntity disabled = periodEntity(PERIOD_ID, "已停用周期", WF_ID, 1, 2);
        when(apsPeriodDao.selectById(PERIOD_ID)).thenReturn(disabled);
        when(apsPeriodDao.lockPeriod(PERIOD_ID)).thenReturn(disabled);
        ApsWorkflowVO wfVo = new ApsWorkflowVO();
        wfVo.setId(WF_ID);
        wfVo.setVersion(2);
        when(apsWorkflowService.queryStructure(WF_ID, true)).thenReturn(wfVo);

        ApsPeriodRowDTO normalRow = new ApsPeriodRowDTO();
        normalRow.setWorkflowRowId(WF_ROW_MAIN);
        normalRow.setReadyDays(1);
        ApsPeriodActionDTO disabledSave = new ApsPeriodActionDTO();
        disabledSave.setId(PERIOD_ID);
        disabledSave.setVersion(2);
        disabledSave.setWorkflowVersion(2);
        disabledSave.setRows(List.of(normalRow));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.saveRows(disabledSave)).getErrorCode());

        mockReadPeriod(disabled);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.queryWorkbookDetail(PERIOD_ID, true)).getErrorCode());

        disabled.setDisabledFlag(0);
        disabledSave.setWorkflowVersion(1);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.saveRows(disabledSave)).getErrorCode());
    }

    @Test
    void noAdvanceDaysAnywhereInModelsOrSql() throws Exception {
        for (Class<?> clazz : List.of(
                ApsPeriodEntity.class, ApsPeriodAddDTO.class, ApsPeriodUpdateDTO.class,
                ApsPeriodRowDTO.class, ApsPeriodRowDTO.Child.class,
                ApsPeriodVO.class, ApsPeriodRowVO.class, ApsPeriodRowVO.Child.class,
                ApsPeriodExcelVO.class, ApsPeriodDao.RowRecord.class, ApsPeriodDao.ChildRecord.class)) {
            for (Field field : clazz.getDeclaredFields()) {
                assertFalse(field.getName().toLowerCase().contains("advance"),
                        "不应存在提前期属性: " + clazz.getSimpleName() + "." + field.getName());
            }
        }
        try (InputStream in = Resources.getResourceAsStream("mapper/business/aps/period/ApsPeriodDao.xml")) {
            assertNotNull(in);
            String xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(xml.toLowerCase().contains("advance_days"), "XML 不应包含 advance_days 列");
            assertFalse(xml.toLowerCase().contains("advancedays"), "XML 不应包含 advanceDays 属性");
        }
    }

    @Test
    void update_validatesCategoryDiff_blocksWorkflowChangeWhenConfiguredOrBound_andBlocksDisabled() {
        ApsPeriodEntity current = periodEntity(PERIOD_ID, "原周期", WF_ID, 0, 2);
        when(apsPeriodDao.lockPeriod(PERIOD_ID)).thenReturn(current);

        ApsPeriodUpdateDTO overlap = new ApsPeriodUpdateDTO();
        overlap.setId(PERIOD_ID);
        overlap.setVersion(2);
        overlap.setAddedCategoryIds(List.of(CAT_1));
        overlap.setRemovedCategoryIds(List.of(CAT_1));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(overlap)).getErrorCode());

        when(productCategoryDao.lockTarget(eq(CAT_1), any())).thenReturn(categoryEntity(CAT_1, "衬衫"));
        when(apsPeriodDao.queryCategories(List.of(PERIOD_ID))).thenReturn(List.of(
                catRecord(1L, PERIOD_ID, CAT_1),
                catRecord(2L, PERIOD_ID, CAT_2),
                catRecord(3L, PERIOD_ID, CAT_HIDDEN)
        ));
        when(apsPeriodDao.touchVersion(eq(PERIOD_ID), eq(2), eq(OPERATOR_ID), any(), any())).thenReturn(1);

        ApsPeriodUpdateDTO removeCat = new ApsPeriodUpdateDTO();
        removeCat.setId(PERIOD_ID);
        removeCat.setVersion(2);
        removeCat.setRemovedCategoryIds(List.of(CAT_1));
        RequestUtil.recordSubmittedProperties(removeCat, Set.of("id", "version", "removedCategoryIds"));
        service.update(removeCat);
        verify(apsPeriodDao).softDeleteCategories(eq(PERIOD_ID), eq(List.of(CAT_1)), eq(OPERATOR_ID), any());

        when(apsPeriodDao.selectById(PERIOD_ID)).thenReturn(current);
        ApsWorkflowVO nextWf = new ApsWorkflowVO();
        nextWf.setId(WF_ID_2);
        nextWf.setVersion(1);
        when(apsWorkflowService.queryStructure(WF_ID_2, true)).thenReturn(nextWf);
        when(tradeOrderDao.referencesPeriod(PERIOD_ID)).thenReturn(false);
        when(apsPeriodDao.existsAnyRowOrChild(PERIOD_ID)).thenReturn(true);

        ApsPeriodUpdateDTO changeWf = new ApsPeriodUpdateDTO();
        changeWf.setId(PERIOD_ID);
        changeWf.setVersion(2);
        changeWf.setWorkflowId(WF_ID_2);
        RequestUtil.recordSubmittedProperties(changeWf, Set.of("id", "version", "workflowId"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(changeWf)).getErrorCode());

        current.setDisabledFlag(1);
        ApsPeriodUpdateDTO editDisabled = new ApsPeriodUpdateDTO();
        editDisabled.setId(PERIOD_ID);
        editDisabled.setVersion(2);
        editDisabled.setName("改名");
        RequestUtil.recordSubmittedProperties(editDisabled, Set.of("id", "version", "name"));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.update(editDisabled)).getErrorCode());
    }

    @Test
    void changeStatus_requiresOpAndFieldPermission_andUsesConditionalVersionUpdate() {
        ApsPeriodEntity current = periodEntity(PERIOD_ID, "状态周期", WF_ID, 0, 3);
        when(apsPeriodDao.lockPeriod(PERIOD_ID)).thenReturn(current);

        setRegularSession(
                Set.of(ApsPeriodEntity.PERM_DISABLE, ApsPeriodEntity.PERM_ENABLE),
                Map.of("apsPeriod:disabledFlag", 1)
        );
        ApsPeriodActionDTO disableAction = new ApsPeriodActionDTO();
        disableAction.setId(PERIOD_ID);
        disableAction.setVersion(3);
        disableAction.setCurrentDisabledFlag(0);
        disableAction.setTargetDisabledFlag(1);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.changeStatus(disableAction)).getErrorCode());

        setRegularSession(
                Set.of(ApsPeriodEntity.PERM_DISABLE),
                Map.of("apsPeriod:disabledFlag", 2)
        );
        when(apsPeriodDao.updateStatusByIdAndVersion(eq(PERIOD_ID), eq(3), eq(0), eq(1), eq(OPERATOR_ID), any(), any()))
                .thenReturn(0);
        assertEquals(UserErrorCode.AUTHORIZATION_CONFLICT,
                assertThrows(BusinessException.class, () -> service.changeStatus(disableAction)).getErrorCode());

        when(apsPeriodDao.updateStatusByIdAndVersion(eq(PERIOD_ID), eq(3), eq(0), eq(1), eq(OPERATOR_ID), any(), any()))
                .thenReturn(1);
        service.changeStatus(disableAction);
        verify(apsPeriodDao, org.mockito.Mockito.times(2))
                .updateStatusByIdAndVersion(eq(PERIOD_ID), eq(3), eq(0), eq(1), eq(OPERATOR_ID), any(), any());
    }

    @Test
    void delete_blocksOrderReferencedPeriod_andProductCategoryDeleteBlocksPeriodReference() {
        ApsPeriodEntity current = periodEntity(PERIOD_ID, "被引用周期", WF_ID, 0, 1);
        when(apsPeriodDao.lockPeriods(List.of(PERIOD_ID))).thenReturn(List.of(current));
        when(tradeOrderDao.referencesPeriod(PERIOD_ID)).thenReturn(true);

        ApsPeriodActionDTO.Item item = new ApsPeriodActionDTO.Item();
        item.setId(PERIOD_ID);
        item.setVersion(1);
        ApsPeriodActionDTO del = new ApsPeriodActionDTO();
        del.setItems(List.of(item));
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.delete(del)).getErrorCode());
        verify(apsPeriodDao, never()).softDeleteByIdAndVersion(anyLong(), anyInt(), anyLong(), any(), any());

        ProductCategoryServiceImpl catService = new ProductCategoryServiceImpl(
                fieldAccess, dataScopeOperations, dataScopeResolver, mock(BizNoUtil.class));
        ReflectionTestUtils.setField(catService, "baseMapper", productCategoryDao);
        ReflectionTestUtils.setField(catService, "apsPeriodDao", apsPeriodDao);

        ProductCategoryEntity cat = categoryEntity(CAT_1, "针织衫");
        cat.setVersion(2);
        when(productCategoryDao.lockTarget(eq(CAT_1), any())).thenReturn(cat);
        when(productCategoryDao.hasReferences(CAT_1)).thenReturn(false);
        when(apsPeriodDao.existsByCategoryId(CAT_1)).thenReturn(true);

        ProductCategoryUpdateDTO delCat = new ProductCategoryUpdateDTO();
        delCat.setId(CAT_1);
        delCat.setVersion(2);
        BusinessException catEx = assertThrows(BusinessException.class, () -> catService.delete(delCat));
        assertEquals(UserErrorCode.PARAM_ERROR, catEx.getErrorCode());
        verify(productCategoryDao, never()).changeDeletion(any(), anyBoolean(), any());

        // 未被订单引用时，删除生产周期须先清理 children 与 rows 两组明细动态值，再逻辑删除明细表与关联分类
        when(tradeOrderDao.referencesPeriod(PERIOD_ID)).thenReturn(false);
        when(apsPeriodDao.softDeleteByIdAndVersion(eq(PERIOD_ID), eq(1), eq(OPERATOR_ID), any(), any())).thenReturn(1);
        service.delete(del);

        InOrder deleteOrder = inOrder(pageDesignService, apsPeriodDao);
        deleteOrder.verify(pageDesignService).saveRows(
                ApsPeriodEntity.RESOURCE, PERIOD_ID, "children", List.of(), List.of(), List.of(), false);
        deleteOrder.verify(pageDesignService).saveRows(
                ApsPeriodEntity.RESOURCE, PERIOD_ID, "rows", List.of(), List.of(), List.of(), false);
        deleteOrder.verify(apsPeriodDao).softDeleteChildrenByPeriodIds(eq(List.of(PERIOD_ID)), eq(OPERATOR_ID), any());
        deleteOrder.verify(apsPeriodDao).softDeleteRowsByPeriodIds(eq(List.of(PERIOD_ID)), eq(OPERATOR_ID), any());
        deleteOrder.verify(apsPeriodDao).softDeleteCategoriesByPeriodIds(eq(List.of(PERIOD_ID)), eq(OPERATOR_ID), any());
    }

    @Test
    void queryForOrder_rejectsNonBulk_disabled_partialVisibleNodes_andLocksInFixedOrder() {
        ApsPeriodEntity period = periodEntity(PERIOD_ID, "大货标准周期", WF_ID, 0, 4);
        ApsWorkflowEntity bulkWf = workflowEntity(WF_ID, "大货流程", 0, 7, DEPT_A);

        ApsWorkflowDao.RowRecord rA = wfRow(WF_ROW_A, WF_ID, NODE_A, 2, 1, null, WF_ROW_MAIN);
        ApsWorkflowDao.RowRecord rMain = wfRow(WF_ROW_MAIN, WF_ID, NODE_MAIN, 1, 2, null, null);
        ApsWorkflowDao.RowRecord rC = wfRow(WF_ROW_C, WF_ID, NODE_C, 2, 3, WF_ROW_MAIN, null);

        mockReadPeriod(period);
        when(apsWorkflowDao.selectOne(any())).thenReturn(bulkWf);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rA, rMain, rC));
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_A, "裁剪", 1, DEPT_A),
                nodeEntity(NODE_MAIN, "车缝", 1, DEPT_A),
                nodeEntity(NODE_C, "出厂", 1, DEPT_A)
        ));

        ApsPeriodQueryDTO orderQuery = new ApsPeriodQueryDTO();
        orderQuery.setPeriodId(PERIOD_ID);
        orderQuery.setForOrder(true);
        ApsPeriodVO projected = service.queryRows(orderQuery);
        assertEquals(PERIOD_ID, projected.getId());
        assertEquals(4, projected.getVersion());
        assertEquals(7, projected.getWorkflowVersion());
        assertEquals(0, projected.getOrderType());
        assertEquals(3, projected.getRows().size());
        assertEquals(List.of("裁剪", "车缝", "出厂"),
                projected.getRows().stream().map(ApsPeriodRowVO::getNodeName).toList());
        assertEquals(List.of(1, 2, 3),
                projected.getRows().stream().map(ApsPeriodRowVO::getSortOrder).toList());

        bulkWf.setOrderType(1);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.queryForOrder(PERIOD_ID, false)).getErrorCode());
        bulkWf.setOrderType(0);

        period.setDisabledFlag(1);
        assertEquals(UserErrorCode.PARAM_ERROR,
                assertThrows(BusinessException.class, () -> service.queryForOrder(PERIOD_ID, false)).getErrorCode());
        period.setDisabledFlag(0);

        when(dataScopeResolver.read(DataScopeTypeEnum.APS_NODE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, OPERATOR_ID, List.of(DEPT_A)));
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_A, "裁剪", 1, DEPT_A),
                nodeEntity(NODE_MAIN, "车缝", 1, DEPT_B),
                nodeEntity(NODE_C, "出厂", 1, DEPT_A)
        ));
        BusinessException partialEx = assertThrows(BusinessException.class, () -> service.queryForOrder(PERIOD_ID, false));
        assertEquals(UserErrorCode.NO_PERMISSION, partialEx.getErrorCode());

        when(dataScopeResolver.read(DataScopeTypeEnum.APS_NODE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, OPERATOR_ID, List.of()));
        when(apsPeriodDao.selectById(PERIOD_ID)).thenReturn(period);
        when(apsNodeDao.lockNodes(List.of(NODE_A, NODE_MAIN, NODE_C))).thenReturn(List.of(
                nodeEntity(NODE_A, "裁剪", 1, DEPT_A),
                nodeEntity(NODE_MAIN, "车缝", 1, DEPT_A),
                nodeEntity(NODE_C, "出厂", 1, DEPT_A)
        ));
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(bulkWf);
        when(apsPeriodDao.lockPeriod(PERIOD_ID)).thenReturn(period);

        ApsPeriodVO lockedVo = service.queryForOrder(PERIOD_ID, true);
        assertEquals(3, lockedVo.getRows().size());
        InOrder lockOrder = inOrder(apsNodeDao, apsWorkflowDao, apsPeriodDao);
        lockOrder.verify(apsNodeDao).lockNodes(List.of(NODE_A, NODE_MAIN, NODE_C));
        lockOrder.verify(apsWorkflowDao).lockWorkflow(WF_ID);
        lockOrder.verify(apsPeriodDao).lockPeriod(PERIOD_ID);

        // R06：无 apsSelect 但具备 milestonePreview 与三档来源查看权时，queryRows(forOrder=true) 放行返回完整投影
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_A, "裁剪", 1, DEPT_A),
                nodeEntity(NODE_MAIN, "车缝", 1, DEPT_A),
                nodeEntity(NODE_C, "出厂", 1, DEPT_A)
        ));
        Map<String, Integer> orderViewFields = Map.ofEntries(
                Map.entry("apsPeriod:name", 1),
                Map.entry("apsPeriod:workflowId", 1),
                Map.entry("apsPeriod:disabledFlag", 1),
                Map.entry("apsPeriod:rows", 1),
                Map.entry("apsWorkflow:name", 1),
                Map.entry("apsWorkflow:orderType", 1),
                Map.entry("apsWorkflow:rows", 1),
                Map.entry("apsWorkflowRow:nodeId", 1),
                Map.entry("apsWorkflowRow:scheduleType", 1),
                Map.entry("apsWorkflowRow:sortOrder", 1),
                Map.entry("apsNode:name", 1),
                Map.entry("apsNode:nodeType", 1)
        );
        setRegularSession(Set.of(
                ApsPeriodEntity.PERM_ORDER_MILESTONE_PREVIEW,
                ApsPeriodEntity.PERM_QUERY,
                ApsWorkflowEntity.PERM_QUERY,
                ApsNodeEntity.PERM_QUERY
        ), orderViewFields);
        ApsPeriodVO previewAllowed = service.queryRows(orderQuery);
        assertEquals(3, previewAllowed.getRows().size());
        assertEquals(List.of("裁剪", "车缝", "出厂"),
                previewAllowed.getRows().stream().map(ApsPeriodRowVO::getNodeName).toList());

        // 既无 apsSelect 也无 milestonePreview 时拒绝
        setRegularSession(Set.of(
                ApsPeriodEntity.PERM_QUERY,
                ApsWorkflowEntity.PERM_QUERY,
                ApsNodeEntity.PERM_QUERY
        ), orderViewFields);
        assertEquals(UserErrorCode.NO_PERMISSION,
                assertThrows(BusinessException.class, () -> service.queryRows(orderQuery)).getErrorCode());
    }

    @Test
    void matchNames_trimsAndMapsEnabledBulkPeriods_andReturnsEmptyWhenUnauthorized() {
        ApsPeriodEntity p = periodEntity(PERIOD_ID, "大货标准", WF_ID, 0, 1);
        when(apsPeriodDao.queryEnabledBulkByNames(eq(List.of("大货标准", "不存在")), any(), any()))
                .thenReturn(List.of(p));

        Map<String, Long> matched = service.matchNames(List.of(" 大货标准 ", "不存在", "   "));
        assertEquals(Map.of("大货标准", PERIOD_ID), matched);

        setRegularSession(Set.of(ApsPeriodEntity.PERM_QUERY), Map.of());
        assertTrue(service.matchNames(List.of("大货标准")).isEmpty());
    }

    @Test
    void controllerAnnotations_snapshotProvider_andMybatisXmlBindingsAreValid() throws Exception {
        Tag tag = ApsPeriodController.class.getAnnotation(Tag.class);
        assertNotNull(tag);
        assertEquals("排产档案·生产周期", tag.name());
        RequestMapping rm = ApsPeriodController.class.getAnnotation(RequestMapping.class);
        assertNotNull(rm);
        assertEquals("/admin/aps/period", rm.value()[0]);

        Method updateRows = ApsPeriodController.class.getMethod("updateRows", ApsPeriodActionDTO.class);
        assertNotNull(updateRows.getAnnotation(RepeatSubmit.class));
        Method updateStatus = ApsPeriodController.class.getMethod("updateStatus", ApsPeriodActionDTO.class);
        assertNotNull(updateStatus.getAnnotation(RepeatSubmit.class));
        SaCheckPermission statusPerm = updateStatus.getAnnotation(SaCheckPermission.class);
        assertEquals(Set.of(ApsPeriodEntity.PERM_ENABLE, ApsPeriodEntity.PERM_DISABLE), Set.of(statusPerm.value()));

        setRegularSession(Set.of(), Map.of("apsPeriodRow:summaryDays", 2, "apsPeriodRow:diffDays", 2));
        assertFalse(fieldAccess.canEdit(ApsPeriodEntity.RESOURCE_ROW, "summaryDays"));
        assertFalse(fieldAccess.canEdit(ApsPeriodEntity.RESOURCE_ROW, "diffDays"));

        ApsPeriodSnapshotProvider provider = new ApsPeriodSnapshotProvider(apsPeriodDao);
        assertTrue(provider.supports(DataChangeLogBusinessTypeEnum.APS_PERIOD_VALUE));
        assertFalse(provider.supports(DataChangeLogBusinessTypeEnum.APS_WORKFLOW_VALUE));
        ApsPeriodEntity entity = periodEntity(PERIOD_ID, "审计周期", WF_ID, 0, 2);
        when(apsPeriodDao.selectOne(any())).thenReturn(entity);
        when(apsPeriodDao.queryCategories(List.of(PERIOD_ID))).thenReturn(List.of(catRecord(1L, PERIOD_ID, CAT_1)));
        when(apsPeriodDao.queryRows(PERIOD_ID)).thenReturn(List.of(periodRow(1L, PERIOD_ID, WF_ROW_MAIN, 0, 1, 0, null, null)));
        assertNotNull(provider.snapshot(PERIOD_ID));

        Configuration cfg = new Configuration();
        try (InputStream pageRecordXml = Resources.getResourceAsStream("mapper/system/design/PageRecordDao.xml");
             InputStream periodXml = Resources.getResourceAsStream("mapper/business/aps/period/ApsPeriodDao.xml")) {
            assertNotNull(pageRecordXml);
            assertNotNull(periodXml);
            new XMLMapperBuilder(pageRecordXml, cfg, "PageRecordDao.xml", cfg.getSqlFragments()).parse();
            new XMLMapperBuilder(periodXml, cfg, "ApsPeriodDao.xml", cfg.getSqlFragments()).parse();
        }
        String ns = ApsPeriodDao.class.getName() + ".";
        BoundSql existsCatSql = cfg.getMappedStatement(ns + "existsByCategoryId").getBoundSql(Map.of("categoryId", CAT_1));
        assertTrue(existsCatSql.getSql().contains("FOR SHARE"));
        assertTrue(existsCatSql.getSql().contains("aps_period_category"));

        BoundSql existsRowOrChildSql = cfg.getMappedStatement(ns + "existsAnyRowOrChild")
                .getBoundSql(Map.of("periodId", PERIOD_ID));
        assertTrue(existsRowOrChildSql.getSql().contains("EXISTS"));
        assertTrue(existsRowOrChildSql.getSql().contains("FOR SHARE"));
        Pattern illegalUnionLock = Pattern.compile("UNION\\s+ALL[\\s\\S]*?FOR\\s+(SHARE|UPDATE)",
                Pattern.CASE_INSENSITIVE);
        try (InputStream rawXml = Resources.getResourceAsStream("mapper/business/aps/period/ApsPeriodDao.xml")) {
            assertNotNull(rawXml);
            String xmlContent = new String(rawXml.readAllBytes(), StandardCharsets.UTF_8);
            assertFalse(illegalUnionLock.matcher(xmlContent).find(),
                    "ApsPeriodDao.xml 不得包含 MySQL 8 非法的 UNION ALL ... FOR SHARE/UPDATE 语法");
        }

        Map<String, Object> statusParams = new HashMap<>();
        statusParams.put("id", PERIOD_ID);
        statusParams.put("expectedVersion", 1);
        statusParams.put("expectedDisabledFlag", 0);
        statusParams.put("targetDisabledFlag", 1);
        statusParams.put("updateBy", OPERATOR_ID);
        statusParams.put("updateTime", java.time.LocalDateTime.now());
        statusParams.put("dataScope", new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, OPERATOR_ID, List.of(DEPT_A)));
        BoundSql statusSql = cfg.getMappedStatement(ns + "updateStatusByIdAndVersion").getBoundSql(statusParams);
        assertTrue(statusSql.getSql().contains("version = version + 1"));
        assertTrue(statusSql.getSql().contains("disabled_flag = ?"));

        Map<String, Object> matchParams = new HashMap<>();
        matchParams.put("names", List.of("大货标准"));
        matchParams.put("dataScope", new ResolvedDataScope(ResolvedDataScope.Kind.ALL, OPERATOR_ID, List.of()));
        matchParams.put("workflowScope", new ResolvedDataScope(ResolvedDataScope.Kind.ALL, OPERATOR_ID, List.of()));
        BoundSql matchSql = cfg.getMappedStatement(ns + "queryEnabledBulkByNames").getBoundSql(matchParams);
        assertTrue(matchSql.getSql().contains("w.order_type = 0"));
        assertTrue(matchSql.getSql().contains("p.disabled_flag = 0"));
    }

    private void setAdminSession() {
        RequestUtil.remove();
        UserPermission perm = new UserPermission();
        perm.setPermissionList(List.of());
        perm.setFieldPermissions(List.of());
        RequestUtil.setRequestUser(new StubRequestUser(OPERATOR_ID, DEPT_A, true));
        RequestUtil.setPermissionSource(() -> perm);
        RequestUtil.setSessionVerifier(() -> {
        });
    }

    private void setRegularSession(Set<String> perms, Map<String, Integer> fieldPerms) {
        RequestUtil.remove();
        UserPermission perm = new UserPermission();
        perm.setPermissionList(List.copyOf(perms));
        List<UserPermission.FieldGrant> grants = fieldPerms.entrySet().stream()
                .map(entry -> {
                    String[] parts = entry.getKey().split(":", 2);
                    int level = entry.getValue();
                    return new UserPermission.FieldGrant(parts[0], parts[1], level >= 1, level >= 2);
                })
                .toList();
        perm.setFieldPermissions(grants);
        RequestUtil.setRequestUser(new StubRequestUser(OPERATOR_ID, DEPT_A, false));
        RequestUtil.setPermissionSource(() -> perm);
        RequestUtil.setSessionVerifier(() -> {
        });
    }

    private void mockReadPeriod(ApsPeriodEntity entity) {
        when(apsPeriodDao.selectOne(any(LambdaQueryWrapper.class))).thenReturn(entity);
    }

    private void mockWorkflowReadable(Long workflowId, int orderType, int version) {
        ApsWorkflowEntity wf = workflowEntity(workflowId, "测试流程", orderType, version, DEPT_A);
        when(apsWorkflowDao.selectCount(any())).thenReturn(1L);
        when(apsWorkflowDao.selectById(workflowId)).thenReturn(wf);
        when(apsWorkflowDao.selectList(any())).thenReturn(List.of(wf));
    }

    private static ApsPeriodEntity periodEntity(Long id, String name, Long wfId, int disabledFlag, int version) {
        ApsPeriodEntity e = new ApsPeriodEntity();
        e.setId(id);
        e.setName(name);
        e.setWorkflowId(wfId);
        e.setFlexibleDays(0);
        e.setDisabledFlag(disabledFlag);
        e.setDepartmentId(DEPT_A);
        e.setCreateBy(OPERATOR_ID);
        e.setVersion(version);
        e.setDeleted(0);
        return e;
    }

    private static ApsWorkflowEntity workflowEntity(Long id, String name, int orderType, int version, Long deptId) {
        ApsWorkflowEntity e = new ApsWorkflowEntity();
        e.setId(id);
        e.setName(name);
        e.setOrderType(orderType);
        e.setVersion(version);
        e.setDepartmentId(deptId);
        e.setCreateBy(OPERATOR_ID);
        e.setDeleted(0);
        return e;
    }

    private static ApsWorkflowDao.RowRecord wfRow(Long id, Long wfId, Long nodeId,
                                                  int scheduleType, int sortOrder,
                                                  Long prevRowId, Long nextRowId) {
        ApsWorkflowDao.RowRecord r = new ApsWorkflowDao.RowRecord();
        r.setId(id);
        r.setWorkflowId(wfId);
        r.setNodeId(nodeId);
        r.setScheduleType(scheduleType);
        r.setSortOrder(sortOrder);
        r.setPreviousRowId(prevRowId);
        r.setNextRowId(nextRowId);
        r.setEndFlag(0);
        return r;
    }

    private static ApsWorkflowDao.ChildRecord wfChild(Long id, Long wfRowId, Long nodeId, int scheduleType, int sortOrder) {
        ApsWorkflowDao.ChildRecord c = new ApsWorkflowDao.ChildRecord();
        c.setId(id);
        c.setWorkflowRowId(wfRowId);
        c.setNodeId(nodeId);
        c.setScheduleType(scheduleType);
        c.setSortOrder(sortOrder);
        return c;
    }

    private static ApsPeriodDao.RowRecord periodRow(Long id, Long periodId, Long wfRowId,
                                                    Integer readyDays, Integer prodDays,
                                                    Integer warnDays, BigDecimal targetCapacity,
                                                    Integer parallelFlag) {
        ApsPeriodDao.RowRecord r = new ApsPeriodDao.RowRecord();
        r.setId(id);
        r.setPeriodId(periodId);
        r.setWorkflowRowId(wfRowId);
        r.setReadyDays(readyDays);
        r.setProductionDays(prodDays);
        r.setWarningDays(warnDays);
        r.setTargetCapacity(targetCapacity);
        r.setParallelFlag(parallelFlag);
        return r;
    }

    private static ApsPeriodDao.ChildRecord periodChild(Long id, Long periodRowId, Long wfChildId,
                                                        int selectedFlag, int readyDays, int prodDays, int warnDays) {
        ApsPeriodDao.ChildRecord c = new ApsPeriodDao.ChildRecord();
        c.setId(id);
        c.setPeriodRowId(periodRowId);
        c.setWorkflowChildId(wfChildId);
        c.setSelectedFlag(selectedFlag);
        c.setReadyDays(readyDays);
        c.setProductionDays(prodDays);
        c.setWarningDays(warnDays);
        return c;
    }

    private static ApsPeriodDao.CategoryRecord catRecord(Long id, Long periodId, Long catId) {
        ApsPeriodDao.CategoryRecord r = new ApsPeriodDao.CategoryRecord();
        r.setId(id);
        r.setPeriodId(periodId);
        r.setCategoryId(catId);
        return r;
    }

    private static ApsNodeEntity nodeEntity(Long id, String name, Integer nodeType, Long deptId) {
        ApsNodeEntity e = new ApsNodeEntity();
        e.setId(id);
        e.setName(name);
        e.setNodeType(nodeType);
        e.setDepartmentId(deptId);
        e.setCreateBy(OPERATOR_ID);
        e.setVersion(1);
        e.setDeleted(0);
        return e;
    }

    private static ApsNodeVO nodeVo(Long id, String name, Integer nodeType) {
        ApsNodeVO v = new ApsNodeVO();
        v.setId(id);
        v.setName(name);
        v.setNodeType(nodeType);
        return v;
    }

    private static ProductCategoryEntity categoryEntity(Long id, String name) {
        ProductCategoryEntity e = new ProductCategoryEntity();
        e.setId(id);
        e.setName(name);
        e.setDepartmentId(DEPT_A);
        e.setDeleted(false);
        return e;
    }

    /** 字段目录测试用最小生产工序桩模型。 */
    @FieldResource(value = "processOperation", name = "生产工序", purpose = FieldResource.Purpose.OUTPUT)
    static class StubProcessOperationVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序编码", editable = true, order = 1)
        private String code;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private String name;
    }

    /** 字段目录测试用最小加工厂桩模型。 */
    @FieldResource(value = "partnerFactory", name = "加工厂", purpose = FieldResource.Purpose.OUTPUT)
    static class StubPartnerFactoryVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private String name;
    }

    /** 单元测试请求会话桩实现。 */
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
            return "排产周期测试员";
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
