package com.diluxue.diplus.boot.module.system.design;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.dao.DispatchDao;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentDao;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentEntity;
import com.diluxue.diplus.boot.module.business.material.development.service.DevelopmentService;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.custom.dao.CustomOrderDao;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.CustomOrder;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.project.dao.ProjectDao;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectEntity;
import com.diluxue.diplus.boot.module.business.project.service.ProjectService;
import com.diluxue.diplus.boot.module.business.quality.dao.QualityCriterionDao;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.business.quality.physical.dao.PhysicalDao;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity;
import com.diluxue.diplus.boot.module.business.quality.physical.service.PhysicalService;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
import com.diluxue.diplus.boot.module.business.quality.workshop.dao.WorkshopDao;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.entity.Workshop;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import com.diluxue.diplus.boot.module.business.sales.packaging.dao.PackagingDao;
import com.diluxue.diplus.boot.module.business.sales.packaging.domain.entity.PackagingEntity;
import com.diluxue.diplus.boot.module.business.sales.packaging.service.PackagingService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.system.design.PageModule.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 主档跨业务只读引用的授权回归。验证真实范围组件和 MyBatis 条件，不依赖用户数据库。
 * @author Codex
 * @since 2026/12/30
 */
class BusinessReferenceScopesTest {
    /** 模拟同批包含两个不同来源主键。 */
    private static final List<Long> IDS = List.of(41L, 42L);
    /** 固定登录员工，防止管理员查询掩盖范围条件丢失。 */
    private final RequestUser actor = mock(RequestUser.class);
    /** 允许按测试单独撤销跨档字段。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 当前已解析的本人范围。 */
    private final ResolvedDataScope self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of());
    /** 每次查询和操作都必须调用各自的范围解析。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 使用真实包装器增强器校验 WHERE 条件。 */
    private final DataScopeOperations scopes = new DataScopeOperations(resolver);

    /** 注册本组实际用到的持久化类 -> 支持 Lambda 列名和逻辑删除校验。 */
    @BeforeAll
    static void metadata() {
        // 同一批复用元数据配置，独立命名避免不同主档覆盖。
        var config = new MybatisConfiguration();
        // 为每种被查询的主记录解析列名和真实主键。
        for (var entity : List.of(DevelopmentEntity.class, CustomOrder.class, PackagingEntity.class, ProjectEntity.class,
                DispatchEntity.class, ProcessOperationEntity.class, CuttingEntity.class, QualityCriterionEntity.class,
                PhysicalEntity.class, Workshop.class, MaterialItemEntity.class, SupplyRecord.class)) {
            // 以独立命名空间建立实体映射并复用项目注解。
            var mapping = new MapperBuilderAssistant(config, entity.getName());
            mapping.setCurrentNamespace(entity.getName());
            TableInfoHelper.initTableInfo(mapping, entity);
        }
    }

    /** 提供默认操作权限 -> 让业务范围始终明确收敛到本人。 */
    @BeforeEach
    void login() {
        // 各用例可继续撤销具体来源权限，测试数据不依赖任何实际账号。
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        // 所有受控字段默认可见，再逐项模拟缺权。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 本人查看和普通访问走各自接口，不使用真实授权缓存。
        when(resolver.resolve(any())).thenReturn(self);
        when(resolver.read(any())).thenReturn(self);
    }

    /** 移除请求关联 -> 防止授权串入其他用例。 */
    @AfterEach
    void close() {
        // 移除当前线程里的模拟身份和权限来源。
        RequestUtil.remove();
    }

    /**
     * 验证只投影主档键 -> 确认 WHERE 包含主键及本用例特有条件。
     * @param candidate 领域服务交给持久层的查询对象
     * @param columns 必须出现在 WHERE 中的范围或来源约束
     * @return 已绑定的值，用于断言类别、关联键与人员值互不混用
     */
    private static Collection<Object> query(Object candidate, String... columns) {
        // 先触发 Lambda 条件绑定，再检查参数。
        var query = (LambdaQueryWrapper<?>) candidate;
        // 不查询其他原值或明细。
        assertEquals("id", query.getSqlSelect());
        // 只读投影应始终将主档缩小到请求集合。
        var sql = query.getSqlSegment();
        assertTrue(sql.contains("id IN"), sql);
        // 对每项预期条件逐项判断，便于定位漏掉的某一个来源。
        for (String column : columns) assertTrue(sql.contains(column), sql);
        // 原始绑定值只检查预定的测试常量，不读取任何真实资料。
        var values = query.getParamNameValuePairs().values();
        assertTrue(values.containsAll(IDS));
        return values;
    }

    /** 验证独立来源恰好登记一次 -> 报表无可见备注键时拒绝引用 -> 无来源操作权连空查询也拒绝。 */
    @Test
    void modulesRejectWrongEntrypointsAndReportAliases() {
        // 切换到无操作授权的普通用户。
        when(actor.getAdministratorFlag()).thenReturn(false);
        // 只调用现有服务的只读契约，不触发持久化写入、审批或外部请求。
        var sources = List.<PageRecords.ReferenceSource>of(mock(DevelopmentService.class, CALLS_REAL_METHODS),
                mock(CustomOrderService.class, CALLS_REAL_METHODS), mock(PackagingService.class, CALLS_REAL_METHODS),
                mock(ProjectService.class, CALLS_REAL_METHODS), mock(DispatchService.class, CALLS_REAL_METHODS),
                mock(CuttingService.class, CALLS_REAL_METHODS), mock(QualityCriterionService.class, CALLS_REAL_METHODS),
                mock(PhysicalService.class, CALLS_REAL_METHODS), mock(WorkshopService.class, CALLS_REAL_METHODS));
        // 逐项断言固定资源，禁止按同名或共表自由切换来源。
        var expected = Set.of(materialDevelopment, orderCustom, salesPackaging, bidProject, designTask,
                dispatchJob, cuttingPlan, qualityCriterion, qualityPhysical, qualityWorkshop);
        // 不能从报表行推断扩展备注的主键。
        for (var note : List.of(cooperationOutsideNote, mpsCostNote, orderTrackNote, purchaseProgressNote)) {
            // 独立代理键一律在公共入口排除。
            assertFalse(note.references());
        }
        // 对应资源唯一归属，并验证无授权时连列头请求也拒绝。
        var modules = sources.stream().flatMap(source -> source.referenceModules().stream()).toList();
        assertEquals(expected.size(), modules.size());
        assertEquals(expected, Set.copyOf(modules));
        for (var source : sources) {
            // 所有真实入口均受其原操作权约束。
            for (var module : source.referenceModules()) {
                // 未经授权不可用空数组探测字段定义。
                assertTrue(module.references());
                assertThrows(BusinessException.class, () -> source.referenceIds(module, List.of()));
            }
            // 管理员也不能借错来源绕过绑定。
            when(actor.getAdministratorFlag()).thenReturn(true);
            assertThrows(BusinessException.class, () -> source.referenceIds(orderTrackNote, IDS));
            when(actor.getAdministratorFlag()).thenReturn(false);
        }
    }

    /** 精确裁剪面料开发单 -> 无正式面料与明细权时仍能查询独立建单 -> 有权限后使用两类来源实际范围。 */
    @Test
    void developmentNeverReadsTemporaryOrMaterialKeysAsOwners() {
        // 只准备开发单主表，任何试图逐条加载其余档案的路径都会失败。
        var dao = mock(DevelopmentDao.class);
        var source = mock(DevelopmentService.class, CALLS_REAL_METHODS);
        // 注入真实范围增强器和当前字段策略。
        ReflectionTestUtils.setField(source, "dao", dao);
        ReflectionTestUtils.setField(source, "fields", fields);
        ReflectionTestUtils.setField(source, "scopes", scopes);
        ReflectionTestUtils.setField(source, "resolver", resolver);
        // 一次可见旧独立单，另一次仍核实所有临时行和正式料。
        var row = new DevelopmentEntity();
        row.setId(41L);
        // 分别核对两种业务分支的 SQL 条件。
        when(dao.selectList(any())).thenAnswer(call -> {
            // 缺少来源和明细查看权时只允许独立单。
            query(call.getArgument(0), "material_id IS NULL", "NOT EXISTS", "material_development_line", "create_by");
            return List.of(row);
        }).thenAnswer(call -> {
            // 完整权限下也不允许跨部门、访问已删除档案或把辅料当作面料。
            query(call.getArgument(0), "material_development_temporary", "m.deleted=0", "accessory_flag=0", "create_by");
            return List.of(row);
        });
        // 空引用不调用业务查询。
        assertTrue(source.referenceIds(materialDevelopment, List.of()).isEmpty());
        verifyNoInteractions(dao);
        // 关闭关联权限不影响独立开单。
        when(fields.canView("materialDevelopment", "materialId")).thenReturn(false, true);
        when(fields.canView("materialDevelopment", "lines")).thenReturn(false, true);
        assertEquals(List.of(41L), source.referenceIds(materialDevelopment, IDS));
        assertEquals(List.of(41L), source.referenceIds(materialDevelopment, IDS));
        // 一个请求一次主档查询，拒绝按输入主键逐行查详情。
        verify(dao, times(2)).selectList(any());
    }

    /** 同表项目按入口复核 kind 与范围 -> 仅授投标入口时拒绝设计任务 -> 补授权后分别取值。 */
    @Test
    void projectKindsKeepSeparateGrantsAndScopes() {
        // 普通授权只含投标查询。
        when(actor.getAdministratorFlag()).thenReturn(false);
        var grants = new UserPermission();
        grants.setPermissionList(List.of("project:bid:query"));
        RequestUtil.setPermissionSource(() -> grants);
        // 筛选条件由真实领域服务构造。
        var dao = mock(ProjectDao.class);
        var source = mock(ProjectService.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(source, "projects", dao);
        ReflectionTestUtils.setField(source, "scopes", scopes);
        // 不允许查询另一业务类型，即使两者在同一张表。
        assertThrows(BusinessException.class, () -> source.referenceIds(designTask, IDS));
        verifyNoInteractions(dao);
        // 首次应使用 bid，第二次新授权后显式限定 design。
        when(dao.selectList(any())).thenAnswer(call -> {
            // 使用查阅权限对应的本人范围。
            assertTrue(query(call.getArgument(0), "kind =", "create_by").contains("bid"));
            return List.of();
        }).thenAnswer(call -> {
            // 设计主档与投标主档内容不能因共表而混用。
            assertTrue(query(call.getArgument(0), "kind =", "create_by").contains("design"));
            return List.of();
        });
        assertTrue(source.referenceIds(bidProject, IDS).isEmpty());
        // 补齐操作权后应使用另一份授权范围。
        grants.setPermissionList(List.of("project:design:query"));
        assertTrue(source.referenceIds(designTask, IDS).isEmpty());
        verify(resolver).resolve(DataScopeTypeEnum.BID_PROJECT);
        verify(resolver).resolve(DataScopeTypeEnum.DESIGN_TASK);
    }

    /** 仅读当前主档 -> 分别检查定制单、客户包装、检验参数均投影自己的主键 -> 不访问父级及历史表。 */
    @Test
    void currentDocumentKeysNeverUseSnapshots() {
        // 定制单只读已授权的单头，不挪用来源销售单的键。
        var orders = mock(CustomOrderDao.class);
        var custom = mock(CustomOrderService.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(custom, "orders", orders);
        ReflectionTestUtils.setField(custom, "scopes", scopes);
        // 核对本人范围和该批请求键。
        when(orders.selectList(any())).thenAnswer(call -> {
            // 不查询客户、技术资料或明细。
            query(call.getArgument(0), "create_by");
            return List.of();
        });
        assertTrue(custom.referenceIds(orderCustom, IDS).isEmpty());
        verify(resolver).read(DataScopeTypeEnum.ORDER_CUSTOM);
        // 客户包装可有多个历史版本，只允许从主表投影。
        var packaging = mock(PackagingService.class, CALLS_REAL_METHODS);
        var current = mock(PackagingDao.class);
        ReflectionTestUtils.setField(packaging, "baseMapper", current);
        // 一个已删除或只有快照的键不进入结果。
        var packing = new PackagingEntity();
        packing.setId(42L);
        when(current.selectList(any())).thenAnswer(call -> {
            // 只允许查询方案主档。
            query(call.getArgument(0));
            return List.of(packing);
        });
        assertEquals(List.of(42L), packaging.referenceIds(salesPackaging, IDS));
        // 工艺不良、检验参数均无独立业务部门范围，原模块操作仍单独验证。
        var criteria = mock(QualityCriterionService.class, CALLS_REAL_METHODS);
        var dao = mock(QualityCriterionDao.class);
        ReflectionTestUtils.setField(criteria, "dao", dao);
        // 只读原始参数，无需父节点或历史版本。
        var criterion = new QualityCriterionEntity();
        criterion.setId(41L);
        when(dao.selectList(any())).thenAnswer(call -> {
            // 只允许查询检验参数档案。
            query(call.getArgument(0));
            return List.of(criterion);
        });
        assertEquals(List.of(41L), criteria.referenceIds(qualityCriterion, IDS));
        // 各业务只执行一次批量主键查询。
        verify(orders).selectList(any());
        verify(current).selectList(any());
        verify(dao).selectList(any());
    }

    /** 缺字段时拒绝空列头请求 -> 复核制单和排程可见性 -> 授权计划才参与引用。 */
    @Test
    void cuttingChecksMpsAndRemovesHiddenSchedules() {
        // 裁剪计划受源制单授权制约。
        var cuts = mock(CuttingService.class, CALLS_REAL_METHODS);
        var plans = mock(CuttingDao.class);
        var mps = mock(MpsService.class);
        ReflectionTestUtils.setField(cuts, "plans", plans);
        ReflectionTestUtils.setField(cuts, "fields", fields);
        ReflectionTestUtils.setField(cuts, "scopes", scopes);
        ReflectionTestUtils.setField(cuts, "mps", mps);
        // 未获制单必需字段授权时，连列头不得读取。
        assertThrows(BusinessException.class, () -> cuts.referenceIds(cuttingPlan, List.of()));
        // 排程资料失权时只保留未关联排程的档案。
        when(mps.authorized(anyString())).thenReturn(true);
        when(fields.canView("cuttingPlan", "scheduleId")).thenReturn(false);
        when(mps.visibleOrderIds(false)).thenReturn(List.of(85L));
        assertTrue(cuts.referenceIds(cuttingPlan, List.of()).isEmpty());
        verifyNoInteractions(plans);
        // 批量条件必须含有制单、排程与裁剪本人范围。
        when(plans.selectList(any())).thenAnswer(call -> {
            // 来源键不等于裁剪计划键。
            assertTrue(query(call.getArgument(0), "mps_id", "schedule_id IS NULL", "create_by").contains(85L));
            return List.of();
        });
        assertTrue(cuts.referenceIds(cuttingPlan, IDS).isEmpty());
        verify(mps).visibleOrderIds(false);
        verify(plans).selectList(any());
    }

    /** 去掉工序名权限禁止加载 -> 构造实际工票、工序和员工子集 -> 复核委派及接收两名员工。 */
    @Test
    void dispatchChecksAllVisibleSources() {
        // 与派工列表共用工票和人员查询。
        var service = mock(DispatchService.class, CALLS_REAL_METHODS);
        var dao = mock(DispatchDao.class);
        var cutting = mock(CuttingService.class);
        var personnel = mock(PersonnelService.class);
        var operations = mock(ProcessOperationDao.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "fields", fields);
        ReflectionTestUtils.setField(service, "cutting", cutting);
        ReflectionTestUtils.setField(service, "employees", personnel);
        ReflectionTestUtils.setField(service, "processes", operations);
        ReflectionTestUtils.setField(service, "scopes", scopes);
        // 先移除工序字段查看权，空集合和正常查询都必须拒绝。
        when(fields.canView("processOperation", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.referenceIds(dispatchJob, List.of()));
        assertThrows(BusinessException.class, () -> service.referenceIds(dispatchJob, IDS));
        verifyNoInteractions(dao, cutting, personnel, operations);
        // 恢复授权后仅列头时不查档案。
        when(fields.canView("processOperation", "name")).thenReturn(true);
        assertTrue(service.referenceIds(dispatchJob, List.of()).isEmpty());
        verifyNoInteractions(dao, cutting, personnel, operations);
        // 每项来源独立赋予一个有效主键，用于捕捉查询误用其他来源的情况。
        when(cutting.ticketIds(null)).thenReturn(List.of(64L));
        when(personnel.visibleEmployeeIds()).thenReturn(List.of(65L));
        var operation = new ProcessOperationEntity();
        operation.setId(66L);
        when(operations.selectList(any())).thenReturn(List.of(operation));
        // 复核本人的派工范围及四个业务引用键。
        when(dao.selectList(any())).thenAnswer(call -> {
            // 工票、工序和人员都必须确实出现在条件里。
            assertTrue(query(call.getArgument(0), "ticket_id", "employee_id", "process_id", "receiver_id", "create_by")
                    .containsAll(List.of(64L, 65L, 66L)));
            return List.of();
        });
        assertTrue(service.referenceIds(dispatchJob, IDS).isEmpty());
        verify(dao).selectList(any());
        verify(cutting).ticketIds(null);
        verify(personnel).visibleEmployeeIds();
    }

    /** 只授予派工链 -> 不读取中标质检明细 -> 保留制单和派工的共同可见范围。 */
    @Test
    void workshopKeepsDispatchAndMpsTogether() {
        // 使用已知的派工和制单范围，排除中标项目权。
        var source = mock(WorkshopService.class, CALLS_REAL_METHODS);
        var dao = mock(WorkshopDao.class);
        var jobs = mock(DispatchService.class);
        var mps = mock(MpsService.class);
        ReflectionTestUtils.setField(source, "dao", dao);
        ReflectionTestUtils.setField(source, "dispatch", jobs);
        ReflectionTestUtils.setField(source, "mps", mps);
        ReflectionTestUtils.setField(source, "fields", fields);
        ReflectionTestUtils.setField(source, "scopes", scopes);
        // 缺少投标明细权限，不得枚举项目单。
        when(fields.canView("bidProject", "lines")).thenReturn(false);
        when(jobs.visibleQualityIds()).thenReturn(List.of(31L));
        when(mps.visibleOrderIds(true)).thenReturn(List.of(32L));
        // 当前用户只能查到真实派工和制单共同符合范围的任务。
        when(dao.selectList(any())).thenAnswer(call -> {
            // 查询须采用授权交集的两项来源和任务范围。
            assertTrue(query(call.getArgument(0), "dispatch_id", "mps_id", "create_by").containsAll(List.of(31L, 32L)));
            return List.of();
        });
        assertTrue(source.referenceIds(qualityWorkshop, IDS).isEmpty());
        verify(dao).selectList(any());
        verify(jobs).visibleQualityIds();
        verify(mps).visibleOrderIds(true);
    }

    /** 先验证来源必要字段 -> 批查可见物测单的来源 -> 保留类型、仓库和真实批次交集。 */
    @Test
    void physicalChecksScopedHeaderAndSourceInTwoBoundedQueries() {
        // 只有两个物测单属于本次引用，其中一个入库批次已经不可见。
        var source = mock(PhysicalService.class, CALLS_REAL_METHODS);
        var dao = mock(PhysicalDao.class);
        var supplies = mock(SupplyDao.class);
        var supply = mock(SupplyService.class);
        ReflectionTestUtils.setField(source, "dao", dao);
        ReflectionTestUtils.setField(source, "scopes", scopes);
        ReflectionTestUtils.setField(source, "fields", fields);
        ReflectionTestUtils.setField(source, "resolver", resolver);
        ReflectionTestUtils.setField(source, "design", mock(PageDesignService.class));
        ReflectionTestUtils.setField(source, "supply", supply);
        ReflectionTestUtils.setField(source, "supplies", supplies);
        // 入口必须有来源键查看权。
        when(fields.canView("qualityPhysical", "sourceId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> source.referenceIds(qualityPhysical, List.of()));
        verifyNoInteractions(dao, supply, supplies);
        // 有来源字段权限才加载归属范围内已提交的入库单。
        when(fields.canView("qualityPhysical", "sourceId")).thenReturn(true);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(6L)));
        when(supply.canReadLots()).thenReturn(true);
        // 使用不同的物测单和入库主键，避免混淆动态值归属。
        var first = new PhysicalEntity();
        first.setSourceType(PhysicalEntity.Source.Inbound.name());
        first.setSourceId(51L);
        first.setId(41L);
        var second = new PhysicalEntity();
        second.setSourceType(PhysicalEntity.Source.Inbound.name());
        second.setSourceId(52L);
        second.setId(42L);
        // 即使有入库来源查询权，只有其中一条实际入库批次有效。
        var inbound = new SupplyRecord();
        inbound.id = 51L;
        when(supplies.selectList(any())).thenAnswer(call -> {
            // 先按真实入库单、本人范围和查询仓库裁剪。
            var filter = (LambdaQueryWrapper<?>) call.getArgument(0);
            var where = filter.getSqlSegment();
            assertTrue(where.contains("warehouse_id") && where.contains("create_by") && where.contains("kind"), where);
            assertTrue(filter.getParamNameValuePairs().values().containsAll(List.of(51L, 52L, 6L)));
            return List.of(inbound);
        });
        when(supply.physicalLotIds(List.of(inbound))).thenReturn(Set.of(51L));
        // 第一次只查输入键对应真实来源，第二次只对通过整条来源链的物测单查主键。
        when(dao.selectList(any())).thenAnswer(call -> {
            // 不允许从整个物测表中加载越界或无关的来源。
            var filter = (LambdaQueryWrapper<?>) call.getArgument(0);
            var where = filter.getSqlSegment();
            assertTrue(where.contains("id IN") && where.contains("create_by"), where);
            assertTrue(filter.getParamNameValuePairs().values().containsAll(IDS));
            return List.of(first, second);
        }).thenAnswer(call -> {
            // 防止同数值但不同来源类型的单据被引入。
            var values = query(call.getArgument(0), "create_by", "source_type", "source_id");
            assertTrue(values.containsAll(List.of(51L, PhysicalEntity.Source.Inbound.name())));
            assertFalse(values.contains(52L));
            return List.of(first);
        });
        assertEquals(List.of(41L), source.referenceIds(qualityPhysical, IDS));
        verify(dao, times(2)).selectList(any());
        verify(supply).physicalLotIds(List.of(inbound));
        verify(supply, never()).canUseLot(any(), any(), anyBoolean());
    }

    /** 构造连续入库记录 -> 剔除错仓、非自有批次和未过账单 -> 按不同类别归并物料查询。 */
    @Test
    void inboundLotChecksRemainBatchedAndRejectWrongWarehouse() {
        // 同一物料被多条真实入库单重复引用。
        var service = mock(SupplyService.class, CALLS_REAL_METHODS);
        var items = mock(MaterialItemDao.class);
        ReflectionTestUtils.setField(service, "items", items);
        ReflectionTestUtils.setField(service, "fields", fields);
        ReflectionTestUtils.setField(service, "scopes", scopes);
        ReflectionTestUtils.setField(service, "resolver", resolver);
        // 当前账号只授权一个仓。
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(6L)));
        // 只有一个物料属于本人且启用。
        var material = new MaterialItemEntity();
        material.setId(17L);
        when(items.selectList(any())).thenAnswer(call -> {
            // 有效物料查询必须复核物料分类、停用及本人范围。
            var filter = (LambdaQueryWrapper<?>) call.getArgument(0);
            var where = filter.getSqlSegment();
            assertTrue(where.contains("accessory_flag") && where.contains("disabled_flag") && where.contains("create_by"), where);
            return List.of(material);
        });
        // 一百个批次，分别制造过账、批次身份、仓库、内部批次和空识别号异常。
        var rows = IDS.stream().map(id -> lot(id, 17L)).toList();
        var list = new ArrayList<>(rows);
        for (long i = 43; i <= 140; i++) {
            // 额外档案重用同一个物料，不能触发更多物料查询。
            list.add(lot(i, 17L));
        }
        list.get(0).warehouseId = 10L;
        list.get(1).lotId = 1L;
        list.get(2).status = "DRAFT";
        list.get(3).kind = SupplyRecord.STOCK_LOT;
        list.get(4).batch = " ";
        // 仅五条失效，入库单扩展引用和库存候选保持同一真实批次边界。
        var granted = service.physicalLotIds(list);
        assertEquals(95, granted.size());
        assertTrue(granted.stream().allMatch(id -> id >= 46L && id <= 140L));
        verify(items).selectList(any());
        // 撤销仓库名称权限后不再触发档案查询。
        when(fields.canView("basicWarehouse", "name")).thenReturn(false);
        assertTrue(service.physicalLotIds(list).isEmpty());
        verifyNoMoreInteractions(items);
    }

    /**
     * 生成有效测试批次 -> 将单据和批次身份设为同一记录。
     * @param id 已过账入库记录
     * @param material 已授权物料
     * @return 用于分支修改的内存对象
     */
    private static SupplyRecord lot(long id, long material) {
        // 仅拟造最小必要列，不触发库存写入。
        var row = new SupplyRecord();
        row.id = id;
        row.lotId = id;
        row.materialId = material;
        row.kind = PhysicalEntity.Source.Inbound.name();
        row.status = "POSTED";
        row.warehouseId = 6L;
        row.batch = "batch";
        return row;
    }

    /** 按权限核验采购仓 -> 使用实际 XML 确认先全体判重再做范围求交，空集合不得查询全表。 */
    @Test
    void purchaseWarehouseRequiresUniqueGlobalMatchBeforeScope() throws IOException {
        // 未授权仓库编码时，不得使用采购单标签获得仓库范围。
        var service = mock(SupplyService.class, CALLS_REAL_METHODS);
        var dao = mock(SupplyDao.class);
        ReflectionTestUtils.setField(service, "dao", dao);
        ReflectionTestUtils.setField(service, "fields", fields);
        ReflectionTestUtils.setField(service, "resolver", resolver);
        // 无基础档案授权及错误入口均不得调用映射。
        when(fields.canView("basicWarehouse", "code")).thenReturn(false);
        assertTrue(service.physicalWarehouseOrders(OrderKind.FABRIC_PURCHASE, Set.of(41L)).isEmpty());
        assertTrue(service.physicalWarehouseOrders(OrderKind.PRODUCTION_ORDER, Set.of(41L)).isEmpty());
        verifyNoInteractions(dao);
        // 同一批订单只查询一次，仓库和采购范围独立。
        when(fields.canView("basicWarehouse", "code")).thenReturn(true);
        var restricted = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(6L));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(restricted);
        when(dao.physicalWarehouseOrders(false, Set.copyOf(IDS), self, restricted)).thenReturn(List.of(41L));
        assertEquals(Set.of(41L), service.physicalWarehouseOrders(OrderKind.FABRIC_PURCHASE, Set.copyOf(IDS)));
        verify(dao).physicalWarehouseOrders(false, Set.copyOf(IDS), self, restricted);
        // 加载实际 SQL，验证分组判重和仓库权限之间的顺序。
        var config = new Configuration();
        for (var path : List.of("mapper/business/notice/NoticeClaimDao.xml", "mapper/business/supply/SupplyDao.xml")) {
            // 解析使用到的静态片段。
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        // 单头本人、仓库指定时不得过滤掉可能产生名称歧义的其他仓。
        var statement = config.getMappedStatement(SupplyDao.class.getName() + ".physicalWarehouseOrders");
        var args = new HashMap<String, Object>();
        args.put("ids", Set.copyOf(IDS));
        args.put("warehouse", restricted);
        args.put("purchase", self);
        args.put("accessory", false);
        // 重点检查实际采购入口、逻辑删除及历史三种标签格式。
        var sql = statement.getBoundSql(args).getSql();
        for (String part : List.of("p.deleted=0", "p.kind=", "'FABRIC_PURCHASE'", "w.deleted=0",
                "w.parent_id IS NOT NULL", "p.create_by = ?", "p.id IN", "w.code, w.name, CONCAT", "HAVING COUNT(*)=1")) {
            // 每一项均须出现在真实映射。
            assertTrue(sql.contains(part), sql);
        }
        assertTrue(sql.indexOf("MAX(w.id) IN") > sql.indexOf("HAVING COUNT(*)=1"), sql);
        // 辅料保持入口隔离，空集合和无仓权限都必须失败关闭。
        args.put("accessory", true);
        args.put("ids", Set.of());
        var empty = statement.getBoundSql(args).getSql();
        assertTrue(empty.contains("'ACCESSORY_PURCHASE'") && empty.contains("AND 1=0"));
        args.put("ids", Set.copyOf(IDS));
        args.put("warehouse", new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 7L, List.of()));
        assertTrue(statement.getBoundSql(args).getSql().contains("AND 1=0"));
    }
}
