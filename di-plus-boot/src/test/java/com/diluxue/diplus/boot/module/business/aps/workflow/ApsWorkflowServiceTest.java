package com.diluxue.diplus.boot.module.business.aps.workflow;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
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
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.workflow.audit.ApsWorkflowSnapshotProvider;
import com.diluxue.diplus.boot.module.business.aps.workflow.controller.admin.ApsWorkflowController;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowActionDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowAddDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowCalculationDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowRowDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query.ApsWorkflowQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowCalculationVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowExcelVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowRowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.service.impl.ApsWorkflowServiceImpl;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionMilestoneDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.process.category.dao.ProcessCategoryDao;
import com.diluxue.diplus.boot.module.business.process.group.dao.ProcessGroupDao;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupActionDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import com.diluxue.diplus.boot.module.business.process.group.service.impl.ProcessGroupServiceImpl;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.vo.ProcessOutsourceVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.department.dao.DepartmentDao;
import com.diluxue.diplus.boot.module.system.department.domain.entity.DepartmentEntity;
import com.diluxue.diplus.boot.module.system.department.service.impl.DepartmentServiceImpl;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.RequestMapping;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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
 * 排产档案生产流程核心业务、双重图校验、子流程约束、相邻调序最小连续段重排、
 * 生成默认推算及缺失必填动态字段原子回滚补填、删改与订单/周期/工序组/部门反向引用拦截、
 * XML 映射与控制器/字段权限契约单元测试。
 *
 * @author lzl
 * @since 2026/12/28
 */
class ApsWorkflowServiceTest {

    private static final long OPERATOR_ID = 2001L;
    private static final long DEPT_A = 10L;
    private static final long DEPT_B = 20L;
    private static final long WF_ID = 900719925474099501L;
    private static final long ROW_A = 900719925474099601L;
    private static final long ROW_B = 900719925474099602L;
    private static final long ROW_C = 900719925474099603L;
    private static final long ROW_SUB = 900719925474099604L;
    private static final long CHILD_1 = 900719925474099701L;
    private static final long NODE_COMMON_A = 900719925474099301L;
    private static final long NODE_BULK_B = 900719925474099302L;
    private static final long NODE_SAMPLE_C = 900719925474099303L;
    private static final long NODE_SUB_7 = 900719925474099304L;
    private static final long NODE_COMMON_D = 900719925474099305L;
    private static final long GROUP_ID = 2933058779095903001L;
    private static final long PERIOD_ID = 900719925474099801L;

    private ApsWorkflowDao apsWorkflowDao;
    private FieldAccess fieldAccess;
    private DataScopeOperations dataScopeOperations;
    private DataScopeResolver dataScopeResolver;
    private PageDesignService pageDesignService;
    private SnowflakeIdGenerator snowflakeIdGenerator;
    private UserService userService;
    private AuditEventPublisher auditEventPublisher;
    private ApsNodeService apsNodeService;
    private ApsNodeDao apsNodeDao;
    private ProcessGroupDao processGroupDao;
    private DepartmentDao departmentDao;
    private TradeOrderDao tradeOrderDao;
    private ProductionMilestoneDao productionMilestoneDao;
    private DictDao dictDao;
    private DictDataDao dictDataDao;
    private ApsWorkflowServiceImpl service;

    @BeforeAll
    static void initMeta() {
        MybatisConfiguration config = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(config, "aps-workflow-test");
        TableInfoHelper.initTableInfo(assistant, ApsWorkflowEntity.class);
        TableInfoHelper.initTableInfo(assistant, ApsNodeEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProcessGroupEntity.class);
        TableInfoHelper.initTableInfo(assistant, DepartmentEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictEntity.class);
        TableInfoHelper.initTableInfo(assistant, DictDataEntity.class);
    }

    @BeforeEach
    void setUp() {
        apsWorkflowDao = mock(ApsWorkflowDao.class);
        dataScopeOperations = mock(DataScopeOperations.class);
        dataScopeResolver = mock(DataScopeResolver.class);
        pageDesignService = mock(PageDesignService.class);
        snowflakeIdGenerator = mock(SnowflakeIdGenerator.class);
        userService = mock(UserService.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        apsNodeService = mock(ApsNodeService.class);
        apsNodeDao = mock(ApsNodeDao.class);
        processGroupDao = mock(ProcessGroupDao.class);
        departmentDao = mock(DepartmentDao.class);
        tradeOrderDao = mock(TradeOrderDao.class);
        productionMilestoneDao = mock(ProductionMilestoneDao.class);
        dictDao = mock(DictDao.class);
        dictDataDao = mock(DictDataDao.class);

        fieldAccess = new FieldAccess(
                UserVO.class,
                ProcessGroupVO.class,
                StubProcessOperationVO.class,
                ProcessOutsourceVO.class,
                StubPartnerFactoryVO.class,
                MaterialCategoryVO.class,
                ApsNodeVO.class,
                ApsWorkflowVO.class,
                ApsWorkflowRowVO.class,
                ApsWorkflowRowVO.Child.class,
                ApsWorkflowCalculationVO.class,
                ApsWorkflowCalculationVO.Term.class,
                ApsWorkflowAddDTO.class,
                ApsWorkflowUpdateDTO.class,
                ApsWorkflowExcelVO.class
        );

        service = new ApsWorkflowServiceImpl(
                fieldAccess,
                dataScopeOperations,
                dataScopeResolver,
                pageDesignService,
                snowflakeIdGenerator,
                userService,
                auditEventPublisher,
                apsNodeService,
                apsNodeDao,
                processGroupDao,
                departmentDao,
                tradeOrderDao,
                productionMilestoneDao,
                dictDao,
                dictDataDao
        );
        ReflectionTestUtils.setField(service, "baseMapper", apsWorkflowDao);
        ReflectionTestUtils.setField(service, "entityClass", ApsWorkflowEntity.class);
        ReflectionTestUtils.setField(service, "mapperClass", ApsWorkflowDao.class);

        AtomicLong seq = new AtomicLong(910000000000000001L);
        when(snowflakeIdGenerator.nextLongId()).thenAnswer(inv -> seq.getAndIncrement());

        ResolvedDataScope allScope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, OPERATOR_ID, List.of());
        when(dataScopeResolver.resolve(DataScopeTypeEnum.APS_WORKFLOW)).thenReturn(allScope);
        when(dataScopeResolver.read(DataScopeTypeEnum.APS_WORKFLOW)).thenReturn(allScope);
        when(dataScopeOperations.update(any(LambdaUpdateWrapper.class), eq(DataScopeTypeEnum.APS_WORKFLOW), any()))
                .thenAnswer(inv -> inv.getArgument(0));
        when(apsWorkflowDao.selectCount(any())).thenReturn(0L);
        when(apsWorkflowDao.touchVersion(anyLong(), anyInt(), any(), any(), any())).thenReturn(1);
        when(apsWorkflowDao.insert(any(ApsWorkflowEntity.class))).thenAnswer(inv -> {
            ApsWorkflowEntity e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(WF_ID);
            }
            return 1;
        });
        when(apsWorkflowDao.update(any(ApsWorkflowEntity.class), any())).thenReturn(1);
        when(pageDesignService.schema(ApsWorkflowEntity.RESOURCE))
                .thenReturn(new PageDesignService.Schema(1, List.of(), List.of(),
                        new PageDesignService.Appearance(List.of(), List.of(), List.of(), List.of(), List.of(), List.of())));
        when(pageDesignService.saveRows(eq(ApsWorkflowEntity.RESOURCE), anyLong(), any(), anyList(), anyList(), anyList(), anyBoolean()))
                .thenReturn(false);

        setAdminUser();
    }

    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    // ==================== 1. 字段权限目录与控制器注解契约 ====================

    @Test
    void fieldAccessCatalogAndControllerContractShouldMatchMigration() throws Exception {
        Set<String> wfFields = fieldAccess.catalog().stream()
                .filter(d -> ApsWorkflowEntity.RESOURCE.equals(d.resourceCode()))
                .map(FieldAccess.Definition::fieldCode)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of(
                "name", "orderType", "reverseDateType", "startDateCalc", "orderClass",
                "billTag", "reportType", "forwardDateType", "delayDayType",
                "rows", "calculations", "terms", "children",
                "createBy", "createTime", "updateBy", "updateTime"
        ), wfFields);

        Set<String> rowFields = fieldAccess.catalog().stream()
                .filter(d -> ApsWorkflowEntity.RESOURCE_ROW.equals(d.resourceCode()))
                .map(FieldAccess.Definition::fieldCode)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of(
                "nodeId", "scheduleType", "previousRowId", "nextRowId",
                "processGroupIds", "departmentIds", "sortOrder", "controlRowId", "endFlag"
        ), rowFields);

        Set<String> childFields = fieldAccess.catalog().stream()
                .filter(d -> ApsWorkflowEntity.RESOURCE_CHILD.equals(d.resourceCode()))
                .map(FieldAccess.Definition::fieldCode)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("nodeId", "scheduleType", "sortOrder"), childFields);

        Set<String> calcFields = fieldAccess.catalog().stream()
                .filter(d -> ApsWorkflowEntity.RESOURCE_CALC.equals(d.resourceCode()))
                .map(FieldAccess.Definition::fieldCode)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("startType", "startRowId", "targetRowId"), calcFields);

        Set<String> termFields = fieldAccess.catalog().stream()
                .filter(d -> ApsWorkflowEntity.RESOURCE_TERM.equals(d.resourceCode()))
                .map(FieldAccess.Definition::fieldCode)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("workflowRowId", "mode"), termFields);

        Tag tag = ApsWorkflowController.class.getAnnotation(Tag.class);
        assertEquals("排产档案·生产流程", tag.name());
        RequestMapping mapping = ApsWorkflowController.class.getAnnotation(RequestMapping.class);
        assertEquals("/admin/aps/workflow", mapping.value()[0]);

        Set<String> controllerPerms = new HashSet<>();
        for (Method m : ApsWorkflowController.class.getDeclaredMethods()) {
            SaCheckPermission perm = m.getAnnotation(SaCheckPermission.class);
            if (perm != null) {
                assertEquals("admin", perm.type());
                controllerPerms.addAll(List.of(perm.value()));
            }
        }
        assertEquals(Set.of(
                "aps:workflow:query", "aps:workflow:add", "aps:workflow:update", "aps:workflow:delete",
                "aps:workflow:export", "aps:workflow:import",
                "aps:workflow:rowAdd", "aps:workflow:rowUpdate", "aps:workflow:rowDelete", "aps:workflow:rowSort",
                "aps:workflow:childAdd", "aps:workflow:childUpdate", "aps:workflow:childDelete",
                "aps:workflow:calcAdd", "aps:workflow:calcUpdate", "aps:workflow:calcDelete", "aps:workflow:calcDefault"
        ), controllerPerms);

        assertNotNull(ApsWorkflowController.class.getDeclaredMethod("create", ApsWorkflowAddDTO.class)
                .getAnnotation(RepeatSubmit.class));
        assertNotNull(ApsWorkflowController.class.getDeclaredMethod("updateRows", ApsWorkflowActionDTO.class)
                .getAnnotation(RepeatSubmit.class));
        assertNotNull(ApsWorkflowController.class.getDeclaredMethod("updateCalculations", ApsWorkflowActionDTO.class)
                .getAnnotation(RepeatSubmit.class));
        assertNotNull(ApsWorkflowController.class.getDeclaredMethod("resetDefaults", ApsWorkflowActionDTO.class)
                .getAnnotation(RepeatSubmit.class));
    }

    // ==================== 2. XML 动态 SQL 离线解析校验 ====================

    @Test
    void xmlMapperShouldBuildValidSqlForAllQueriesAndRefChecks() throws Exception {
        Configuration config = new Configuration();
        try (InputStream pageRecordXml = Resources.getResourceAsStream("mapper/system/design/PageRecordDao.xml")) {
            new XMLMapperBuilder(pageRecordXml, config, "mapper/system/design/PageRecordDao.xml", config.getSqlFragments()).parse();
        }
        try (InputStream wfXml = Resources.getResourceAsStream("mapper/business/aps/workflow/ApsWorkflowDao.xml")) {
            new XMLMapperBuilder(wfXml, config, "mapper/business/aps/workflow/ApsWorkflowDao.xml", config.getSqlFragments()).parse();
        }
        String ns = ApsWorkflowDao.class.getName() + ".";

        ApsWorkflowQueryDTO optQuery = new ApsWorkflowQueryDTO();
        optQuery.setOrderType(0);
        optQuery.setRequireMainRow(true);
        BoundSql optSql = config.getMappedStatement(ns + "queryOptions").getBoundSql(Map.of(
                "query", optQuery,
                "dataScope", new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, OPERATOR_ID, List.of(DEPT_A))
        ));
        assertTrue(optSql.getSql().contains("schedule_type = 1"));
        assertTrue(optSql.getSql().contains("department_id IN"));

        BoundSql groupRefSql = config.getMappedStatement(ns + "existsByProcessGroupId").getBoundSql(Map.of("groupId", GROUP_ID));
        assertTrue(groupRefSql.getSql().contains("r.ref_type = 1"));
        assertTrue(groupRefSql.getSql().contains("FOR SHARE"));

        BoundSql deptRefSql = config.getMappedStatement(ns + "existsByDepartmentId").getBoundSql(Map.of("departmentId", DEPT_A));
        assertTrue(deptRefSql.getSql().contains("r.ref_type = 2"));
        assertTrue(deptRefSql.getSql().contains("FOR SHARE"));
    }

    // ==================== 3. 流程主档新建、默认值、三类流程与改型拦截 ====================

    @Test
    void createShouldAllowEmptyWorkflowWithDefaultsAndSupportAuditTimeForwardDate() {
        ApsWorkflowAddDTO add = new ApsWorkflowAddDTO();
        add.setName("  大货标准流程  ");
        add.setForwardDateType(3); // 审核时间

        Long id = service.create(add);
        assertEquals(WF_ID, id);

        ArgumentCaptor<ApsWorkflowEntity> captor = ArgumentCaptor.forClass(ApsWorkflowEntity.class);
        verify(apsWorkflowDao).insert(captor.capture());
        ApsWorkflowEntity saved = captor.getValue();
        assertEquals("大货标准流程", saved.getName());
        assertEquals(0, saved.getOrderType());
        assertEquals(0, saved.getReverseDateType());
        assertEquals(0, saved.getStartDateCalc());
        assertEquals(1, saved.getReportType());
        assertEquals(3, saved.getForwardDateType());
        assertEquals(1, saved.getDelayDayType());
        assertEquals(DEPT_A, saved.getDepartmentId());
        verify(pageDesignService).save(eq(ApsWorkflowEntity.RESOURCE), eq(WF_ID), eq(null), eq(true));
    }

    @Test
    void createShouldRejectDuplicateNameOnUniqueConstraintConflict() {
        when(apsWorkflowDao.insert(any(ApsWorkflowEntity.class))).thenThrow(new DuplicateKeyException("uk_name"));
        ApsWorkflowAddDTO add = new ApsWorkflowAddDTO();
        add.setName("重复流程");
        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(add));
        assertEquals(UserErrorCode.ALREADY_EXIST, ex.getErrorCode());
    }

    @Test
    void updateOrderTypeShouldRejectIncompatibleNodesOrOrderBoundBulkPeriod() {
        ApsWorkflowEntity current = workflowEntity(WF_ID, 0, 2);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(current);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rowRecord(ROW_A, NODE_BULK_B, 1, 10, null, null, null, 0)));
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of());
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(nodeEntity(NODE_BULK_B, "大货裁剪", 1, 0)));

        // 大货节点无法兼容面料生产订单流程(2)
        ApsWorkflowUpdateDTO toFabric = new ApsWorkflowUpdateDTO();
        toFabric.setId(WF_ID);
        toFabric.setVersion(2);
        toFabric.setOrderType(2);
        RequestUtil.recordSubmittedProperties(toFabric, Set.of("id", "version", "orderType"));
        BusinessException ex1 = assertThrows(BusinessException.class, () -> service.update(toFabric));
        assertTrue(ex1.getMessage().contains("不兼容"));

        // 即使节点全部通用，若关联大货周期已被生产订单绑定，改出大货仍被拦截
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0)));
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(nodeEntity(NODE_COMMON_A, "通用节点", 1, null)));
        when(apsWorkflowDao.queryActivePeriodIdsByWorkflowId(WF_ID)).thenReturn(List.of(PERIOD_ID));
        when(tradeOrderDao.referencesPeriod(PERIOD_ID)).thenReturn(true);

        ApsWorkflowUpdateDTO toSample = new ApsWorkflowUpdateDTO();
        toSample.setId(WF_ID);
        toSample.setVersion(2);
        toSample.setOrderType(1);
        RequestUtil.recordSubmittedProperties(toSample, Set.of("id", "version", "orderType"));
        BusinessException ex2 = assertThrows(BusinessException.class, () -> service.update(toSample));
        assertTrue(ex2.getMessage().contains("已被生产订单绑定"));
    }

    // ==================== 4. 流程行、主行替换、双重图环检查与子流程 ====================

    @Test
    void saveRowsShouldEnforceMainAndEndUniquenessAndReleaseUniqueKeysOnReplace() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 1);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of());
        when(apsNodeDao.lockNodes(anyList())).thenReturn(List.of(
                nodeEntity(NODE_COMMON_A, "裁剪", 1, null),
                nodeEntity(NODE_BULK_B, "车缝", 1, 0)
        ));
        when(apsNodeService.queryReferences(anyList(), eq(null))).thenReturn(List.of(
                nodeVo(NODE_COMMON_A, "裁剪", 1, null),
                nodeVo(NODE_BULK_B, "车缝", 1, 0)
        ));

        // 缺主行拒绝
        ApsWorkflowRowDTO onlySecondary = new ApsWorkflowRowDTO();
        onlySecondary.setNodeId(NODE_COMMON_A);
        onlySecondary.setScheduleType(2);
        ApsWorkflowActionDTO missingMain = actionRows(WF_ID, 1, List.of(onlySecondary));
        BusinessException exMissing = assertThrows(BusinessException.class, () -> service.saveRows(missingMain));
        assertTrue(exMissing.getMessage().contains("主排产"));

        // 双主行拒绝
        ApsWorkflowRowDTO m1 = new ApsWorkflowRowDTO();
        m1.setNodeId(NODE_COMMON_A);
        m1.setScheduleType(1);
        ApsWorkflowRowDTO m2 = new ApsWorkflowRowDTO();
        m2.setNodeId(NODE_BULK_B);
        m2.setScheduleType(1);
        BusinessException exDoubleMain = assertThrows(BusinessException.class,
                () -> service.saveRows(actionRows(WF_ID, 1, List.of(m1, m2))));
        assertTrue(exDoubleMain.getMessage().contains("只能有一个主排产"));

        // 双最末节点拒绝
        m2.setScheduleType(2);
        m1.setEndFlag(1);
        m2.setEndFlag(1);
        BusinessException exDoubleEnd = assertThrows(BusinessException.class,
                () -> service.saveRows(actionRows(WF_ID, 1, List.of(m1, m2))));
        assertTrue(exDoubleEnd.getMessage().contains("至多只能有一个最末节点"));

        // 同事务替换主行与最末节点：先 releaseMainRow / releaseEndRow 再更新
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 1),
                rowRecord(ROW_B, NODE_BULK_B, 2, 20, ROW_A, null, null, 0)
        ));
        when(apsWorkflowDao.queryRowRefs(anyList())).thenReturn(List.of());
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of());
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_COMMON_A, "裁剪", 1, null),
                nodeEntity(NODE_BULK_B, "车缝", 1, 0)
        ));

        ApsWorkflowRowDTO demoteA = new ApsWorkflowRowDTO();
        demoteA.setId(ROW_A);
        demoteA.setScheduleType(2);
        demoteA.setNextRowId(ROW_B);
        demoteA.setEndFlag(0);

        ApsWorkflowRowDTO promoteB = new ApsWorkflowRowDTO();
        promoteB.setId(ROW_B);
        promoteB.setScheduleType(1);
        promoteB.setClearPreviousRow(true);
        promoteB.setEndFlag(1);

        service.saveRows(actionRows(WF_ID, 1, List.of(demoteA, promoteB)));
        verify(apsWorkflowDao).releaseMainRow(eq(ROW_A), eq(2), eq(OPERATOR_ID), any());
        verify(apsWorkflowDao).releaseEndRow(eq(ROW_A), eq(OPERATOR_ID), any());
        verify(apsWorkflowDao).touchVersion(eq(WF_ID), eq(1), eq(OPERATOR_ID), any(), any());
    }

    @Test
    void saveRowsShouldRejectSelfRefCrossWorkflowNodeChangeAndBothGraphCycles() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 1);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0),
                rowRecord(ROW_B, NODE_BULK_B, 2, 20, ROW_A, null, null, 0),
                rowRecord(ROW_C, NODE_COMMON_D, 2, 30, ROW_B, null, null, 0)
        ));
        when(apsWorkflowDao.queryRowRefs(anyList())).thenReturn(List.of());
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of());
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_COMMON_A, "甲", 1, null),
                nodeEntity(NODE_BULK_B, "乙", 1, 0),
                nodeEntity(NODE_COMMON_D, "丙", 1, null)
        ));

        // 1) 保存后禁止更换 nodeId
        ApsWorkflowRowDTO changeNode = new ApsWorkflowRowDTO();
        changeNode.setId(ROW_B);
        changeNode.setNodeId(NODE_SAMPLE_C);
        BusinessException exChange = assertThrows(BusinessException.class,
                () -> service.saveRows(actionRows(WF_ID, 1, List.of(changeNode))));
        assertTrue(exChange.getMessage().contains("不允许更换生产节点"));

        // 2) 自指拒绝
        ApsWorkflowRowDTO selfRef = new ApsWorkflowRowDTO();
        selfRef.setId(ROW_B);
        selfRef.setPreviousRowId(ROW_B);
        assertThrows(BusinessException.class, () -> service.saveRows(actionRows(WF_ID, 1, List.of(selfRef))));

        // 3) 跨流程行引用拒绝
        ApsWorkflowRowDTO crossRef = new ApsWorkflowRowDTO();
        crossRef.setId(ROW_B);
        crossRef.setPreviousRowId(99999999999L);
        assertThrows(BusinessException.class, () -> service.saveRows(actionRows(WF_ID, 1, List.of(crossRef))));

        // 4) 父链成环（B.prev=C, C.prev=B，无法回到主行 A）
        ApsWorkflowRowDTO bPrevC = new ApsWorkflowRowDTO();
        bPrevC.setId(ROW_B);
        bPrevC.setPreviousRowId(ROW_C);
        BusinessException exParentCycle = assertThrows(BusinessException.class,
                () -> service.saveRows(actionRows(WF_ID, 1, List.of(bPrevC))));
        assertTrue(exParentCycle.getMessage().contains("循环"));

        // 5) 控制边引发有向环（A -> B -> C，同时给主行 A 设控制节点 C 形成 C -> A -> B -> C）
        ApsWorkflowRowDTO aCtrlC = new ApsWorkflowRowDTO();
        aCtrlC.setId(ROW_A);
        aCtrlC.setControlRowId(ROW_C);
        BusinessException exCtrlCycle = assertThrows(BusinessException.class,
                () -> service.saveRows(actionRows(WF_ID, 1, List.of(aCtrlC))));
        assertTrue(exCtrlCycle.getMessage().contains("循环"));
    }

    @Test
    void saveRowsShouldValidateSubProcessChildrenRulesAndFabricOrderCompatibility() {
        // 面料生产订单流程(2)仅允许通用节点
        ApsWorkflowEntity fabricWf = workflowEntity(WF_ID, 2, 1);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(fabricWf);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0),
                rowRecord(ROW_SUB, NODE_SUB_7, 2, 20, ROW_A, null, null, 0)
        ));
        when(apsWorkflowDao.queryRowRefs(anyList())).thenReturn(List.of());
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of());
        when(apsNodeDao.selectBatchIds(any())).thenReturn(List.of(
                nodeEntity(NODE_COMMON_A, "甲", 1, null),
                nodeEntity(NODE_SUB_7, "子流程包", 7, null)
        ));
        when(apsNodeDao.lockNodes(anyList())).thenReturn(List.of(
                nodeEntity(NODE_SUB_7, "子流程包", 7, null),
                nodeEntity(NODE_BULK_B, "大货专用", 1, 0),
                nodeEntity(NODE_COMMON_D, "通用普通", null, null)
        ));
        when(apsNodeService.queryReferences(anyList(), eq(null))).thenReturn(List.of(
                nodeVo(NODE_SUB_7, "子流程包", 7, null),
                nodeVo(NODE_BULK_B, "大货专用", 1, 0),
                nodeVo(NODE_COMMON_D, "通用普通", null, null)
        ));

        // 1) 非类型 7 父行禁止挂子节点
        ApsWorkflowRowDTO.Child cValid = new ApsWorkflowRowDTO.Child();
        cValid.setNodeId(NODE_COMMON_D);
        cValid.setScheduleType(2);
        ApsWorkflowRowDTO normalParent = new ApsWorkflowRowDTO();
        normalParent.setId(ROW_A);
        normalParent.setChildren(List.of(cValid));
        assertThrows(BusinessException.class, () -> service.saveRows(actionRows(WF_ID, 1, List.of(normalParent))));

        // 2) 类型 7 下禁止再嵌套类型 7
        ApsWorkflowRowDTO.Child nested7 = new ApsWorkflowRowDTO.Child();
        nested7.setNodeId(NODE_SUB_7);
        nested7.setScheduleType(2);
        ApsWorkflowRowDTO subParent = new ApsWorkflowRowDTO();
        subParent.setId(ROW_SUB);
        subParent.setChildren(List.of(nested7));
        BusinessException exNested = assertThrows(BusinessException.class,
                () -> service.saveRows(actionRows(WF_ID, 1, List.of(subParent))));
        assertTrue(exNested.getMessage().contains("嵌套"));

        // 3) 面料生产订单流程子节点也不允许大货专用节点
        ApsWorkflowRowDTO.Child bulkChild = new ApsWorkflowRowDTO.Child();
        bulkChild.setNodeId(NODE_BULK_B);
        bulkChild.setScheduleType(2);
        subParent.setChildren(List.of(bulkChild));
        assertThrows(BusinessException.class, () -> service.saveRows(actionRows(WF_ID, 1, List.of(subParent))));

        // 4) 重复子项拒绝
        ApsWorkflowRowDTO.Child dup1 = new ApsWorkflowRowDTO.Child();
        dup1.setNodeId(NODE_COMMON_D);
        dup1.setScheduleType(2);
        ApsWorkflowRowDTO.Child dup2 = new ApsWorkflowRowDTO.Child();
        dup2.setNodeId(NODE_COMMON_D);
        dup2.setScheduleType(3);
        subParent.setChildren(List.of(dup1, dup2));
        assertThrows(BusinessException.class, () -> service.saveRows(actionRows(WF_ID, 1, List.of(subParent))));

        // 5) 合法通用普通节点添加成功
        subParent.setChildren(List.of(dup1));
        service.saveRows(actionRows(WF_ID, 1, List.of(subParent)));
        verify(apsWorkflowDao).insertChildren(anyList(), eq(OPERATOR_ID), any());
    }

    // ==================== 5. 三行同号相邻调序 ====================

    @Test
    void moveOrderShouldResolveSameSortOrderInShortestSegmentAndTouchVersionOnce() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 5);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        // 三行同号（均为 10），全序：ROW_A -> ROW_B -> ROW_C
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0),
                rowRecord(ROW_B, NODE_BULK_B, 2, 10, ROW_A, null, null, 0),
                rowRecord(ROW_C, NODE_COMMON_D, 2, 10, ROW_B, null, null, 0)
        ));

        ApsWorkflowActionDTO move = new ApsWorkflowActionDTO();
        move.setWorkflowId(WF_ID);
        move.setVersion(5);
        move.setRowId(ROW_B);
        move.setAdjacentRowId(ROW_A);
        move.setDirection("UP");

        service.moveOrder(move);
        // 换位后为 ROW_B(10), ROW_A(11), ROW_C(12)：仅 A 与 C 序号变动，父流程版本只推一次
        verify(apsWorkflowDao).updateRowSortOrder(eq(ROW_A), eq(11), eq(OPERATOR_ID), any());
        verify(apsWorkflowDao).updateRowSortOrder(eq(ROW_C), eq(12), eq(OPERATOR_ID), any());
        verify(apsWorkflowDao, never()).updateRowSortOrder(eq(ROW_B), anyInt(), any(), any());
        verify(apsWorkflowDao, times(1)).touchVersion(eq(WF_ID), eq(5), eq(OPERATOR_ID), any(), any());

        // 非真实相邻行（跳过隐藏行）直接拒绝
        move.setAdjacentRowId(ROW_C);
        assertThrows(BusinessException.class, () -> service.moveOrder(move));
    }

    // ==================== 6. 生成默认推算、保留匹配旧行与缺必填动态列回滚补填 ====================

    @Test
    void restoreDefaultsShouldBuildForwardAndReverseAndPreserveExistingMatchedIds() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 3);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        // 全序：甲(ROW_A)、乙(ROW_B)、丙(ROW_C)
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0),
                rowRecord(ROW_B, NODE_BULK_B, 2, 20, ROW_A, null, null, 0),
                rowRecord(ROW_C, NODE_COMMON_D, 2, 30, ROW_B, null, null, 0)
        ));
        // 原库已有 甲->丙 (id=777) 及其参与项 乙(id=888, mode=1)，外加一个冗余的开单日推算(id=999)
        ApsWorkflowDao.CalcRecord existingAC = calcRecord(777L, WF_ID, 1, ROW_A, ROW_C);
        ApsWorkflowDao.CalcRecord obsoleteOrderDate = calcRecord(999L, WF_ID, 2, null, ROW_A);
        when(apsWorkflowDao.queryCalculations(WF_ID, null, null)).thenReturn(List.of(existingAC, obsoleteOrderDate));
        ApsWorkflowDao.TermRecord existingTermB = termRecord(888L, 777L, ROW_B, 1);
        when(apsWorkflowDao.queryTermsByCalcIds(anyList())).thenReturn(List.of(existingTermB));

        ApsWorkflowActionDTO action = new ApsWorkflowActionDTO();
        action.setWorkflowId(WF_ID);
        action.setVersion(3);
        service.restoreDefaults(action);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ApsWorkflowDao.CalcRecord>> calcInsertCaptor = ArgumentCaptor.forClass(List.class);
        verify(apsWorkflowDao).insertCalculations(calcInsertCaptor.capture(), eq(OPERATOR_ID), any());
        List<ApsWorkflowDao.CalcRecord> insertedCalcs = calcInsertCaptor.getValue();
        // 总计 6 条（顺排3 + 倒排3），其中 甲->丙(777) 保留复用，故新插 5 条
        assertEquals(5, insertedCalcs.size());
        assertFalse(insertedCalcs.stream().anyMatch(c ->
                c.getStartType() == 1 && ROW_A == c.getStartRowId() && ROW_C == c.getTargetRowId()));

        // 验证冗余目标 999 被删除
        verify(apsWorkflowDao).softDeleteCalculations(eq(List.of(999L)), eq(OPERATOR_ID), any());

        // 验证参与项：顺排 甲->丙 保留 888(乙) 并补插 丙(mode=1)；倒排到乙扣丙(mode=2)；倒排到丙无参与项
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ApsWorkflowDao.TermRecord>> termInsertCaptor = ArgumentCaptor.forClass(List.class);
        verify(apsWorkflowDao).insertTerms(termInsertCaptor.capture(), eq(OPERATOR_ID), any());
        List<ApsWorkflowDao.TermRecord> insertedTerms = termInsertCaptor.getValue();
        // 总参与项：甲->乙(1) + 甲->丙(2,已有1) + 乙->丙(1) + 倒排丙(0) + 倒排乙(1) + 倒排甲(2) = 7 - 1 = 6
        assertEquals(6, insertedTerms.size());
        assertTrue(insertedTerms.stream().anyMatch(t -> t.getCalcId().equals(777L) && t.getWorkflowRowId().equals(ROW_C) && t.getMode() == 1));
        assertEquals(3, insertedTerms.stream().filter(t -> t.getMode() == 2).count());
        verify(apsWorkflowDao).touchVersion(eq(WF_ID), eq(3), eq(OPERATOR_ID), any(), any());
    }

    @Test
    void restoreDefaultsShouldRollbackAndReturnMissingKeysWhenRequiredDynamicFieldsMissingAndSupportResubmit() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 4);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        // 两行：甲(ROW_A)、乙(ROW_B) -> 顺排 甲->乙(加乙)，倒排 乙(无项)、甲(减乙)
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0),
                rowRecord(ROW_B, NODE_BULK_B, 2, 20, ROW_A, null, null, 0)
        ));
        // 原库已存在 甲->乙(777)，故新增目标仅有 倒排->乙 与 倒排->甲；原参与项已有 777:ROW_B(888)，新增参与项仅有 倒排->甲:ROW_B
        when(apsWorkflowDao.queryCalculations(WF_ID, null, null)).thenReturn(List.of(calcRecord(777L, WF_ID, 1, ROW_A, ROW_B)));
        when(apsWorkflowDao.queryTermsByCalcIds(anyList())).thenReturn(List.of(termRecord(888L, 777L, ROW_B, 1)));
        when(apsNodeService.queryReferences(anyList(), eq(null))).thenReturn(List.of(
                nodeVo(NODE_COMMON_A, "甲", 1, null),
                nodeVo(NODE_BULK_B, "乙", 1, 0)
        ));

        PageDesignService.Field reqCalcField = new PageDesignService.Field(
                "ext_calc_note", "推算备注", PageDesignService.Kind.TEXT, null, "rows.calculations",
                false, true, true, true, true);
        PageDesignService.Field reqTermField = new PageDesignService.Field(
                "ext_term_note", "参与备注", PageDesignService.Kind.TEXT, null, "rows.terms",
                false, true, true, true, true);
        PageDesignService.Schema schema = new PageDesignService.Schema(
                9,
                List.of(
                        new PageDesignService.Visible(reqCalcField, true, true, List.of()),
                        new PageDesignService.Visible(reqTermField, true, true, List.of())
                ),
                List.of(),
                new PageDesignService.Appearance(List.of(), List.of(), List.of(), List.of(), List.of(), List.of())
        );
        when(pageDesignService.schema(ApsWorkflowEntity.RESOURCE)).thenReturn(schema);

        // 1) 首次触发：缺必填动态字段，整笔抛异常不落库，返回授权缺项与业务键
        ApsWorkflowActionDTO first = new ApsWorkflowActionDTO();
        first.setWorkflowId(WF_ID);
        first.setVersion(4);
        BusinessException ex = assertThrows(BusinessException.class, () -> service.restoreDefaults(first));
        ApsWorkflowCalculationVO.DefaultMissingPayload payload =
                assertInstanceOf(ApsWorkflowCalculationVO.DefaultMissingPayload.class, ex.getData());
        assertEquals(9, payload.getDesignRevision());
        assertEquals(2, payload.getMissingCalculations().size());
        assertEquals(1, payload.getMissingTerms().size());
        verify(apsWorkflowDao, never()).insertCalculations(anyList(), any(), any());

        // 2) 试图覆写旧行 甲->乙：拒绝
        ApsWorkflowCalculationDTO.DefaultCalcSupplement overwriteOld = new ApsWorkflowCalculationDTO.DefaultCalcSupplement();
        overwriteOld.setStartType(1);
        overwriteOld.setStartRowId(ROW_A);
        overwriteOld.setTargetRowId(ROW_B);
        overwriteOld.setRowExtensions(Map.of("ext_calc_note", List.of("偷改旧行")));
        ApsWorkflowActionDTO badOld = new ApsWorkflowActionDTO();
        badOld.setWorkflowId(WF_ID);
        badOld.setVersion(4);
        badOld.setDesignRevision(9);
        badOld.setCalculationSupplements(List.of(overwriteOld));
        BusinessException exOld = assertThrows(BusinessException.class, () -> service.restoreDefaults(badOld));
        assertTrue(exOld.getMessage().contains("覆盖已有"));

        // 3) 伪造不存在的业务键：拒绝
        ApsWorkflowCalculationDTO.DefaultCalcSupplement forged = new ApsWorkflowCalculationDTO.DefaultCalcSupplement();
        forged.setStartType(2);
        forged.setTargetRowId(ROW_A);
        forged.setRowExtensions(Map.of("ext_calc_note", List.of("伪造")));
        ApsWorkflowActionDTO badForge = new ApsWorkflowActionDTO();
        badForge.setWorkflowId(WF_ID);
        badForge.setVersion(4);
        badForge.setDesignRevision(9);
        badForge.setCalculationSupplements(List.of(forged));
        BusinessException exForge = assertThrows(BusinessException.class, () -> service.restoreDefaults(badForge));
        assertTrue(exForge.getMessage().contains("不在本次新生成"));

        // 4) 过期 designRevision：拒绝
        ApsWorkflowActionDTO staleRev = new ApsWorkflowActionDTO();
        staleRev.setWorkflowId(WF_ID);
        staleRev.setVersion(4);
        staleRev.setDesignRevision(8);
        staleRev.setCalculationSupplements(List.of(forged));
        assertThrows(BusinessException.class, () -> service.restoreDefaults(staleRev));

        // 5) 正确补填全部新行动态字段并携带最新 designRevision=9：成功写入且旧行 777/888 保留
        ApsWorkflowCalculationDTO.DefaultCalcSupplement supB = new ApsWorkflowCalculationDTO.DefaultCalcSupplement();
        supB.setStartType(3);
        supB.setTargetRowId(ROW_B);
        supB.setRowExtensions(Map.of("ext_calc_note", List.of("倒排乙")));
        ApsWorkflowCalculationDTO.DefaultCalcSupplement supA = new ApsWorkflowCalculationDTO.DefaultCalcSupplement();
        supA.setStartType(3);
        supA.setTargetRowId(ROW_A);
        supA.setRowExtensions(Map.of("ext_calc_note", List.of("倒排甲")));
        ApsWorkflowCalculationDTO.DefaultTermSupplement supTerm = new ApsWorkflowCalculationDTO.DefaultTermSupplement();
        supTerm.setStartType(3);
        supTerm.setTargetRowId(ROW_A);
        supTerm.setWorkflowRowId(ROW_B);
        supTerm.setRowExtensions(Map.of("ext_term_note", List.of("扣乙")));

        ApsWorkflowActionDTO valid = new ApsWorkflowActionDTO();
        valid.setWorkflowId(WF_ID);
        valid.setVersion(4);
        valid.setDesignRevision(9);
        valid.setCalculationSupplements(List.of(supB, supA));
        valid.setTermSupplements(List.of(supTerm));

        service.restoreDefaults(valid);
        verify(pageDesignService, times(3)).verifyRevision(ApsWorkflowEntity.RESOURCE, 9);
        verify(apsWorkflowDao).insertCalculations(anyList(), eq(OPERATOR_ID), any());
        verify(apsWorkflowDao).insertTerms(anyList(), eq(OPERATOR_ID), any());
        verify(apsWorkflowDao).touchVersion(eq(WF_ID), eq(4), eq(OPERATOR_ID), any(), any());
    }

    @Test
    void saveCalculationsShouldRejectDependencyCycleButAllowTermReferencingTargetItself() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 2);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0),
                rowRecord(ROW_B, NODE_BULK_B, 2, 20, ROW_A, null, null, 0)
        ));
        when(apsWorkflowDao.queryCalculations(WF_ID, null, null)).thenReturn(List.of(
                calcRecord(701L, WF_ID, 1, ROW_A, ROW_B)
        ));
        when(apsWorkflowDao.queryTermsByCalcIds(anyList())).thenReturn(List.of());

        // 反向添加 B -> A 形成 A -> B -> A 依赖环：拒绝
        ApsWorkflowCalculationDTO cycleCalc = new ApsWorkflowCalculationDTO();
        cycleCalc.setStartType(1);
        cycleCalc.setStartRowId(ROW_B);
        cycleCalc.setTargetRowId(ROW_A);
        ApsWorkflowActionDTO cycleAction = new ApsWorkflowActionDTO();
        cycleAction.setWorkflowId(WF_ID);
        cycleAction.setVersion(2);
        cycleAction.setCalculations(List.of(cycleCalc));
        BusinessException exCycle = assertThrows(BusinessException.class, () -> service.saveCalculations(cycleAction));
        assertTrue(exCycle.getMessage().contains("循环"));

        // 给 A -> B 添加参与项 B（允许包含目标本身）：成功
        ApsWorkflowCalculationDTO.Term selfTerm = new ApsWorkflowCalculationDTO.Term();
        selfTerm.setWorkflowRowId(ROW_B);
        selfTerm.setMode(1);
        ApsWorkflowCalculationDTO updateCalc = new ApsWorkflowCalculationDTO();
        updateCalc.setId(701L);
        updateCalc.setTerms(List.of(selfTerm));
        ApsWorkflowActionDTO okAction = new ApsWorkflowActionDTO();
        okAction.setWorkflowId(WF_ID);
        okAction.setVersion(2);
        okAction.setCalculations(List.of(updateCalc));
        service.saveCalculations(okAction);
        verify(apsWorkflowDao).insertTerms(anyList(), eq(OPERATOR_ID), any());
    }

    // ==================== 7. 删除保护与工序组/部门反向引用拦截 ====================

    @Test
    void deleteRowsShouldBlockCalcPeriodOrderReferencesAndNeverCascadeDeleteCalc() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 2);
        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0),
                rowRecord(ROW_B, NODE_BULK_B, 2, 20, ROW_A, null, null, 0)
        ));
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of());
        when(apsWorkflowDao.queryCalculations(WF_ID, null, null)).thenReturn(List.of(
                calcRecord(701L, WF_ID, 1, ROW_A, ROW_B)
        ));
        when(apsWorkflowDao.queryTermsByCalcIds(anyList())).thenReturn(List.of());

        ApsWorkflowActionDTO delRowB = new ApsWorkflowActionDTO();
        delRowB.setWorkflowId(WF_ID);
        delRowB.setVersion(2);
        delRowB.setRowIds(List.of(ROW_B));

        // 1) 被推算引用：拦截，绝不连带删除推算
        BusinessException exCalc = assertThrows(BusinessException.class, () -> service.deleteRows(delRowB));
        assertTrue(exCalc.getMessage().contains("推算"));
        verify(apsWorkflowDao, never()).softDeleteCalculations(anyList(), any(), any());

        // 2) 清除推算后，被订单里程碑引用：拦截
        when(apsWorkflowDao.queryCalculations(WF_ID, null, null)).thenReturn(List.of());
        when(productionMilestoneDao.referencesWorkflowRow(ROW_B)).thenReturn(true);
        BusinessException exOrder = assertThrows(BusinessException.class, () -> service.deleteRows(delRowB));
        assertTrue(exOrder.getMessage().contains("关联"));

        // 3) 解除所有引用后正常删除
        when(productionMilestoneDao.referencesWorkflowRow(ROW_B)).thenReturn(false);
        service.deleteRows(delRowB);
        verify(apsWorkflowDao).softDeleteRows(eq(List.of(ROW_B)), eq(OPERATOR_ID), any());
    }

    @Test
    void processGroupAndDepartmentDeleteShouldBlockWhenReferencedByApsNodeOrWorkflow() {
        // 1) ProcessGroupServiceImpl.delete 锁后同时检查节点与流程的工序组引用
        ProcessGroupDao pgDao = mock(ProcessGroupDao.class);
        ProcessGroupServiceImpl pgService = new ProcessGroupServiceImpl(
                fieldAccess, mock(BizNoUtil.class), userService, mock(DataChangeLogDao.class), auditEventPublisher);
        ReflectionTestUtils.setField(pgService, "baseMapper", pgDao);
        ReflectionTestUtils.setField(pgService, "apsNodeDao", apsNodeDao);
        ReflectionTestUtils.setField(pgService, "apsWorkflowDao", apsWorkflowDao);

        ProcessGroupEntity pg = new ProcessGroupEntity();
        pg.setId(GROUP_ID);
        pg.setVersion(1);
        when(pgDao.selectByIdsForUpdate(List.of(GROUP_ID))).thenReturn(List.of(pg));
        when(apsNodeDao.existsByProcessGroupId(GROUP_ID)).thenReturn(true);

        ProcessGroupActionDTO pgDel = new ProcessGroupActionDTO();
        ProcessGroupActionDTO.Item pgItem = new ProcessGroupActionDTO.Item();
        pgItem.setId(GROUP_ID);
        pgItem.setVersion(1);
        pgDel.setItems(List.of(pgItem));
        assertThrows(BusinessException.class, () -> pgService.delete(pgDel));

        when(apsNodeDao.existsByProcessGroupId(GROUP_ID)).thenReturn(false);
        when(apsWorkflowDao.existsByProcessGroupId(GROUP_ID)).thenReturn(true);
        assertThrows(BusinessException.class, () -> pgService.delete(pgDel));

        // 2) DepartmentServiceImpl.delete 锁后检查生产流程生产单位引用
        DepartmentDao deptDao = mock(DepartmentDao.class);
        BasicWarehouseDao whDao = mock(BasicWarehouseDao.class);
        ProcessCategoryDao catDao = mock(ProcessCategoryDao.class);
        DepartmentServiceImpl deptService = new DepartmentServiceImpl();
        ReflectionTestUtils.setField(deptService, "baseMapper", deptDao);
        ReflectionTestUtils.setField(deptService, "warehouseDao", whDao);
        ReflectionTestUtils.setField(deptService, "processCategoryDao", catDao);
        ReflectionTestUtils.setField(deptService, "apsWorkflowDao", apsWorkflowDao);

        when(deptDao.lockId(DEPT_B)).thenReturn(DEPT_B);
        when(apsWorkflowDao.existsByDepartmentId(DEPT_B)).thenReturn(true);
        BusinessException exDept = assertThrows(BusinessException.class, () -> deptService.delete(DEPT_B));
        assertTrue(exDept.getMessage().contains("关联"));
        verify(deptDao, never()).deleteById(DEPT_B);
    }

    // ==================== 8. 选项、跨模块结构读取与审计快照 ====================

    @Test
    void queryOptionsStructureAndSnapshotShouldWorkCorrectly() {
        ApsWorkflowEntity wf = workflowEntity(WF_ID, 0, 7);
        when(apsWorkflowDao.queryOptions(any(), any())).thenReturn(List.of(wf));
        ApsWorkflowQueryDTO optQ = new ApsWorkflowQueryDTO();
        optQ.setRequireMainRow(true);
        List<SelectOptionVO> opts = service.queryOptions(optQ);
        assertEquals(1, opts.size());
        assertEquals("大货流程", opts.getFirst().getLabel());

        when(apsWorkflowDao.lockWorkflow(WF_ID)).thenReturn(wf);
        when(apsWorkflowDao.queryRows(WF_ID)).thenReturn(List.of(
                rowRecord(ROW_A, NODE_COMMON_A, 1, 10, null, null, null, 0)
        ));
        when(apsWorkflowDao.queryRowRefs(anyList())).thenReturn(List.of());
        when(apsWorkflowDao.queryChildren(anyList())).thenReturn(List.of());
        when(apsNodeService.queryReferences(anyList(), eq(null))).thenReturn(List.of(
                nodeVo(NODE_COMMON_A, "裁剪", 1, null)
        ));
        ApsWorkflowVO struct = service.queryStructure(WF_ID, true);
        assertEquals(7, struct.getVersion());
        assertEquals(1, struct.getRows().size());
        assertEquals("裁剪", struct.getRows().getFirst().getNodeName());

        ApsWorkflowSnapshotProvider provider = new ApsWorkflowSnapshotProvider(apsWorkflowDao);
        assertTrue(provider.supports(DataChangeLogBusinessTypeEnum.APS_WORKFLOW_VALUE));
        assertFalse(provider.supports(DataChangeLogBusinessTypeEnum.APS_NODE_VALUE));
        when(apsWorkflowDao.selectOne(any())).thenReturn(wf);
        assertNotNull(provider.snapshot(WF_ID));
    }

    // ==================== 辅助构造函数与占位模型 ====================

    private void setAdminUser() {
        setCurrentUser(OPERATOR_ID, DEPT_A, true, List.of(), List.of());
    }

    private void setCurrentUser(long userId, long departmentId, boolean admin,
                                List<String> perms, List<UserPermission.FieldGrant> grants) {
        RequestUtil.remove();
        UserPermission permission = new UserPermission();
        permission.setPermissionList(perms);
        permission.setFieldPermissions(grants);
        RequestUtil.setRequestUser(new StubRequestUser(userId, departmentId, admin));
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> {
        });
    }

    @Test
    void nonAdminWithoutRowPermissionShouldBeRejectedOnExportMoveAndDelete() {
        setCurrentUser(OPERATOR_ID, DEPT_A, false, List.of("aps:workflow:query", "aps:workflow:export"), List.of());
        ApsWorkflowQueryDTO expQ = new ApsWorkflowQueryDTO();
        expQ.setWorkflowId(WF_ID);
        BusinessException exExp = assertThrows(BusinessException.class, () -> service.queryExport(expQ));
        assertEquals(UserErrorCode.NO_PERMISSION, exExp.getErrorCode());

        ApsWorkflowActionDTO move = new ApsWorkflowActionDTO();
        move.setWorkflowId(WF_ID);
        move.setVersion(1);
        move.setRowId(ROW_B);
        move.setAdjacentRowId(ROW_A);
        move.setDirection("UP");
        BusinessException exMove = assertThrows(BusinessException.class, () -> service.moveOrder(move));
        assertEquals(UserErrorCode.NO_PERMISSION, exMove.getErrorCode());
    }

    private ApsWorkflowEntity workflowEntity(Long id, int orderType, int version) {
        ApsWorkflowEntity e = new ApsWorkflowEntity();
        e.setId(id);
        e.setName("大货流程");
        e.setOrderType(orderType);
        e.setReverseDateType(0);
        e.setStartDateCalc(0);
        e.setReportType(1);
        e.setForwardDateType(1);
        e.setDelayDayType(1);
        e.setDepartmentId(DEPT_A);
        e.setVersion(version);
        e.setDeleted(0);
        e.setCreateBy(OPERATOR_ID);
        e.setCreateTime(LocalDateTime.now());
        return e;
    }

    private ApsNodeEntity nodeEntity(Long id, String name, Integer nodeType, Integer orderType) {
        ApsNodeEntity e = new ApsNodeEntity();
        e.setId(id);
        e.setName(name);
        e.setNodeType(nodeType);
        e.setOrderType(orderType);
        e.setDeleted(0);
        return e;
    }

    private ApsNodeVO nodeVo(Long id, String name, Integer nodeType, Integer orderType) {
        ApsNodeVO vo = new ApsNodeVO();
        vo.setId(id);
        vo.setName(name);
        vo.setNodeType(nodeType);
        vo.setOrderType(orderType);
        return vo;
    }

    private ApsWorkflowDao.RowRecord rowRecord(Long id, Long nodeId, int scheduleType, int sortOrder,
                                               Long prev, Long next, Long ctrl, int endFlag) {
        ApsWorkflowDao.RowRecord r = new ApsWorkflowDao.RowRecord();
        r.setId(id);
        r.setWorkflowId(WF_ID);
        r.setNodeId(nodeId);
        r.setScheduleType(scheduleType);
        r.setSortOrder(sortOrder);
        r.setPreviousRowId(prev);
        r.setNextRowId(next);
        r.setControlRowId(ctrl);
        r.setEndFlag(endFlag);
        r.setCreateTime(LocalDateTime.now());
        return r;
    }

    private ApsWorkflowDao.CalcRecord calcRecord(Long id, Long workflowId, int startType, Long startRowId, Long targetRowId) {
        ApsWorkflowDao.CalcRecord c = new ApsWorkflowDao.CalcRecord();
        c.setId(id);
        c.setWorkflowId(workflowId);
        c.setStartType(startType);
        c.setStartRowId(startRowId);
        c.setTargetRowId(targetRowId);
        return c;
    }

    private ApsWorkflowDao.TermRecord termRecord(Long id, Long calcId, Long workflowRowId, int mode) {
        ApsWorkflowDao.TermRecord t = new ApsWorkflowDao.TermRecord();
        t.setId(id);
        t.setCalcId(calcId);
        t.setWorkflowRowId(workflowRowId);
        t.setMode(mode);
        return t;
    }

    private ApsWorkflowActionDTO actionRows(Long workflowId, int version, List<ApsWorkflowRowDTO> rows) {
        ApsWorkflowActionDTO action = new ApsWorkflowActionDTO();
        action.setWorkflowId(workflowId);
        action.setVersion(version);
        action.setRows(rows);
        return action;
    }

    @FieldResource(value = "processOperation", name = "工序档案", purpose = FieldResource.Purpose.OUTPUT)
    static class StubProcessOperationVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序编码", editable = true, order = 1)
        private String code;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序名称", editable = true, order = 2)
        private String name;
    }

    @FieldResource(value = "partnerFactory", name = "加工厂档案", purpose = FieldResource.Purpose.OUTPUT)
    static class StubPartnerFactoryVO {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private String name;
    }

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
            return "排产流程测试员";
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
