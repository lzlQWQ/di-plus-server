package com.diluxue.diplus.boot.module.system.openapi;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.UserPermission.FieldGrant;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingDao;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingTicketDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingTicketEntity;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.dao.DispatchDao;
import com.diluxue.diplus.boot.module.business.dispatch.domain.entity.DispatchEntity;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity.PartnerAccountChangeEntity;
import com.diluxue.diplus.boot.module.business.partner.accountchange.service.impl.PartnerAccountChangeServiceImpl;
import com.diluxue.diplus.boot.module.business.partner.archive.service.impl.PartnerArchiveServiceImpl;
import com.diluxue.diplus.boot.module.business.performance.dao.PerformanceAccountDao;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceAccountEntity;
import com.diluxue.diplus.boot.module.business.performance.service.PerformanceService;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.pieces.service.PieceService;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.product.priceratio.service.ProductPriceRatioService;
import com.diluxue.diplus.boot.module.business.project.dao.ProjectDao;
import com.diluxue.diplus.boot.module.business.project.dao.ProjectLineDao;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectEntity;
import com.diluxue.diplus.boot.module.business.project.domain.entity.ProjectLineEntity;
import com.diluxue.diplus.boot.module.business.project.service.ProjectService;
import com.diluxue.diplus.boot.module.business.quality.workshop.dao.WorkshopDao;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.entity.Workshop;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService;
import com.diluxue.diplus.boot.module.business.srm.relation.service.impl.RelationServiceImpl;
import com.diluxue.diplus.boot.module.business.srm.score.service.impl.SrmScoreServiceImpl;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Endpoint;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.FieldRules;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Scope;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 使用原业务服务、正式字段目录及网关逐路径权限交集。空键只检查来源资格，指定键核对实际查询条件，不连接数据库。
 *
 * @author Codex
 * @since 2026/12/30
 */
class OpenReferencePermissionsTest {
    /** 复用生产注册表，字段不存在时测试必须失败。 */
    private static final FieldAccess FIELDS = MvcConfig.fieldAccess();
    /** 两类往来单位身份的真实字段和查询权判断。 */
    private final PartnerArchiveServiceImpl partners = new PartnerArchiveServiceImpl(null, null, null, null, null, FIELDS, null);
    /** 测试应用的逐接口授权，空白名单与未配置限制含义不同。 */
    private final List<Endpoint> endpoints = new ArrayList<>();
    /** 业务服务实际要求的关联路径及其生效次序。 */
    private final List<String> checks = new ArrayList<>();
    /** 身份原始操作及字段授权，不允许被单次请求扩大或改写。 */
    private final UserPermission rights = new UserPermission();

    /** 执行流程：检查本地实体映射 -> 补全独立运行本类需要的列定义，不创建数据源。 */
    @BeforeAll
    static void initColumns() {
        // 既有映射不替换，各实体只取本地列定义。
        for (var type : List.of(PartnerAccountChangeEntity.class, PerformanceAccountEntity.class, ProjectEntity.class,
                ProjectLineEntity.class, MaterialItemEntity.class, Workshop.class, DispatchEntity.class,
                CuttingEntity.class, CuttingTicketEntity.class, ProcessOperationEntity.class, SupplyRecord.class)) {
            if (TableInfoHelper.getTableInfo(type) != null) continue;
            // 独立的 MyBatis 映射容器仅供构造并检查查询表达式。
            var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "open-reference");
            assistant.setCurrentNamespace(type.getName());
            TableInfoHelper.initTableInfo(assistant, type);
        }
    }

    /** 执行流程：绑定非管理员身份 -> 设置必要字段及操作 -> 启用真实的逐接口收窄逻辑。 */
    @BeforeEach
    void bind() {
        // 执行人和专用账号分开，不能通过超级管理员直接放行。
        var user = new AdminRequestUser();
        user.setId(12L);
        user.setAdministratorFlag(false);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        RequestUtil.setOpenAccount(9L);
        // 默认只有供应商身份，双身份情形在对应用例中补齐。
        rights.setPermissionList(List.of("dispatch:job:query", "cutting:plan:query", "personnel:employee:query",
                "process:operation:query", "pieces:stock:query", "basic:warehouse:query", "product:priceRatio:query",
                "product:category:query", "partner:supplier:query", "partner:supplier:accountQuery",
                "partner:accountChange:query", "srm:score:query", "srm:relation:query"));
        // 只授业务服务所需字段，保留加工厂基础字段以区分操作缺失与字段缺失。
        rights.setFieldPermissions(List.of(new FieldGrant("basicWarehouse", "code", true, false),
                new FieldGrant("basicWarehouse", "name", true, false), new FieldGrant("basicWarehouse", "type", true, false),
                new FieldGrant("personnelEmployee", "name", true, false), new FieldGrant("cuttingPlan", "ticketNo", true, false),
                new FieldGrant("processOperation", "name", true, false), new FieldGrant("productCategory", "name", true, false),
                new FieldGrant("partnerSupplier", "name", true, false), new FieldGrant("partnerFactory", "name", true, false),
                new FieldGrant("partnerFactory", "code", true, false)));
        // 身份权限与每条依赖路由依次求交。
        RequestUtil.setPermissionSource(() -> rights);
        RequestUtil.setOpenRouteVerifier(key -> {
            // 收集业务服务实际访问的路由，禁止以未授权路径继续读取。
            checks.add(key);
            OpenIdentity.restrict(key, endpoints);
        });
    }

    /** 执行流程：清除本请求的应用、代办和字段快照 -> 恢复其他测试的独立线程上下文。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /**
     * 执行流程：定位固定测试路径 -> 有显式规则时写入逐资源上限，否则沿用账号字段。
     * @param key 当前请求的完整路径模板
     * @param restrictions 白名单，指定资源的空集合代表完全隐藏该资源
     * @return 当前接口授权
     */
    private static Endpoint endpoint(String key, Scope... restrictions) {
        // 仅构造测试用的授权载体，不访问应用表。
        var row = new Endpoint();
        row.setRoute(key);
        if (restrictions.length > 0) {
            // 显式白名单与不限制两种状态分开。
            row.setConfigured(true);
            row.setFieldRules(new FieldRules(List.of(restrictions)));
        }
        return row;
    }

    /**
     * 执行流程：按模块选择真实来源实现 -> 只提供空键鉴权所需的协作对象。
     * @param module 被测的来源资源
     * @return 对应业务实现
     * @throws IllegalArgumentException 传入未配置的测试资源
     */
    private PageRecords.ReferenceSource source(PageModule module) {
        // 空键不得触发 DAO 查询，未提供持久层依赖。
        return switch (module) {
            case dispatchJob -> new DispatchService(FIELDS, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null);
            case pieceStock -> new PieceService(null, null, null, null, null, null, null, partners, null,
                    null, FIELDS, null, null, null, null);
            case productPriceRatio -> new ProductPriceRatioService(null, null, null, FIELDS, null,
                    null, null, null, null, null, null);
            case srmRelation, srmRelationChange -> new RelationServiceImpl(null, null, null, partners, null,
                    null, null, FIELDS, null, null, null, null, null);
            case srmScore -> new SrmScoreServiceImpl(null, null, null, null, null, null, null,
                    null, null, partners, FIELDS, null, null);
            case partnerAccountChange -> new PartnerAccountChangeServiceImpl(FIELDS, null, null, null, null,
                    null, partners, null, null, null);
            default -> throw new IllegalArgumentException(module.name());
        };
    }

    /**
     * 执行流程：登记依赖接口 -> 验证列查询可用 -> 仅在最后一条接口撤去一个必要字段 -> 引用必须拒绝。
     * @param module 原业务来源
     * @param resource 被最后一个关联路径限制的实际字段资源
     * @param code 撤销查看的字段
     */
    @ParameterizedTest
    @CsvSource({"dispatchJob, cuttingPlan, ticketNo", "dispatchJob, personnelEmployee, name",
            "pieceStock, basicWarehouse, type", "productPriceRatio, basicWarehouse, name",
            "srmRelation, partnerSupplier, name", "srmRelationChange, partnerSupplier, name",
            "srmScore, partnerSupplier, name", "partnerAccountChange, partnerSupplier, name"})
    void rejectsFieldHiddenByLastRoute(PageModule module, String resource, String code) {
        // 路径顺序与业务读取顺序逐一对照，不能用工作簿或另一身份代替。
        var expected = switch (module) {
            case dispatchJob -> List.of("GET /openapi/cutting/plan/tickets", "GET /openapi/process/operation/options",
                    "GET /openapi/business/personnel/employees/options");
            case pieceStock -> List.of("GET /openapi/basic/warehouse/tree", "GET /openapi/cutting/plan/tickets");
            case productPriceRatio -> List.of("GET /openapi/basic/warehouse/tree", "GET /openapi/product/category/list");
            case partnerAccountChange -> List.of("GET /openapi/partner/supplier/page", "GET /openapi/partner/supplier/{id}/accounts");
            default -> List.of("GET /openapi/partner/supplier/page");
        };
        // 首次只缺最后一条路径，校验确实命中该路径才失败。
        var source = source(module);
        expected.stream().limit(expected.size() - 1L).map(OpenReferencePermissionsTest::endpoint).forEach(endpoints::add);
        assertThrows(BusinessException.class, () -> source.referenceIds(module, List.of()));
        assertEquals(expected, checks);
        // 授权路径后允许读取列，不得无条件拒绝。
        checks.clear();
        endpoints.add(endpoint(expected.getLast()));
        assertTrue(source.referenceIds(module, List.of()).isEmpty());
        assertEquals(expected, checks);
        assertTrue(FIELDS.canView(resource, code));
        // 其余字段不变，仅在最后一条路径收窄一项查看权。
        var retained = rights.getFieldPermissions().stream().filter(item -> resource.equals(item.getResourceCode()))
                .map(FieldGrant::getFieldCode).filter(field -> !code.equals(field)).toList();
        checks.clear();
        endpoints.set(endpoints.size() - 1, endpoint(expected.getLast(), new Scope(resource, retained, List.of())));
        assertThrows(BusinessException.class, () -> source.referenceIds(module, List.of()));
        assertEquals(expected, checks);
        assertFalse(FIELDS.canView(resource, code));
    }

    /**
     * 执行流程：授予两类往来单位读权 -> 加工厂接口同时收回前一身份和当前身份的必要字段 -> 两类均不可见。
     * @param module 按往来单位身份收窄的来源
     */
    @ParameterizedTest
    @EnumSource(value = PageModule.class, names = {"srmRelation", "srmRelationChange", "srmScore", "partnerAccountChange"})
    void finalRouteCanNarrowBothIdentities(PageModule module) {
        // 保留原有供应商授权，另授加工厂操作。
        var permissions = new ArrayList<>(rights.getPermissionList());
        permissions.addAll(List.of("partner:factory:query", "partner:factory:accountQuery"));
        rights.setPermissionList(permissions);
        // 账户变更还要求分别核验收款账户列表。
        var paths = module == PageModule.partnerAccountChange
                ? List.of("GET /openapi/partner/supplier/page", "GET /openapi/partner/supplier/{id}/accounts",
                        "GET /openapi/partner/factory/page", "GET /openapi/partner/factory/{id}/accounts")
                : List.of("GET /openapi/partner/supplier/page", "GET /openapi/partner/factory/page");
        // 最后一项只隐藏两种身份各一个必要字段，其余操作和字段不变。
        paths.stream().limit(paths.size() - 1L).map(OpenReferencePermissionsTest::endpoint).forEach(endpoints::add);
        endpoints.add(endpoint(paths.getLast(), new Scope("partnerSupplier", List.of(), List.of()),
                new Scope("partnerFactory", List.of("name"), List.of())));
        assertThrows(BusinessException.class, () -> source(module).referenceIds(module, List.of()));
        assertEquals(paths, checks);
        assertFalse(FIELDS.canView("partnerSupplier", "name"));
        assertFalse(FIELDS.canView("partnerFactory", "code"));
        assertTrue(FIELDS.canView("partnerFactory", "name"));
    }

    /**
     * 按正式字段目录赋予只读权限 -> 最后一条路由只撤去一项字段 -> 用相同的正常数据范围隔离字段测试。
     * @param paths 按业务实际发生顺序排列的关联路由
     * @param resources 本次测试涉及的原档资源
     * @param resource 被撤回的资源
     * @param field 仅在最后一个接口上被收回的字段
     * @return 固定数据范围供原查询包装器使用，不替换实际业务条件
     */
    private DataScopeResolver restrictLast(List<String> paths, Set<String> resources, String resource, String field) {
        // 只授本次测试涉及的资源，避免伪造没有注册的字段。
        rights.setFieldPermissions(FIELDS.catalog().stream().filter(item -> resources.contains(item.resourceCode()))
                .map(item -> new FieldGrant(item.resourceCode(), item.fieldCode(), true, false)).toList());
        assertTrue(FIELDS.canView(resource, field), resource + "." + field);
        // 从白名单中仅剔除一个字段，所有其他字段和路径保持原状。
        var retained = rights.getFieldPermissions().stream().filter(item -> resource.equals(item.getResourceCode()))
                .map(FieldGrant::getFieldCode).filter(key -> !field.equals(key)).toList();
        paths.stream().limit(paths.size() - 1L).map(OpenReferencePermissionsTest::endpoint).forEach(endpoints::add);
        endpoints.add(endpoint(paths.getLast(), new Scope(resource, retained, List.of())));
        // 简化部门范围条件，保留授权后的实际 MyBatis 查询条件。
        var resolver = mock(DataScopeResolver.class);
        // 两类来源均采用同一条已授权的全范围规则。
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 12L, List.of());
        when(resolver.resolve(any(DataScopeTypeEnum.class))).thenReturn(all);
        when(resolver.read(any(DataScopeTypeEnum.class))).thenReturn(all);
        return resolver;
    }

    /**
     * 核验任务、员工、工龄和款号 -> 末条接口撤回一项 -> 检查最终过滤条件，其他独立来源仍可读取。
     * @param resource 被收窄的实际资源
     * @param field 被收窄的真实字段
     * @param denied 该字段对应的受限来源，late 表示工龄不启用、岗位规则最后核验
     */
    @ParameterizedTest
    @CsvSource({"performanceAccount,taskId,task", "orderTask,productionId,task", "productionOrder,status,task",
            "personnelEmployee,name,employee", "personnelEmployee,positionName,position", "personnelEmployee,hireDate,tenure",
            "performanceRule,firstMoney,tenure", "performanceRule,baseAmount,hours", "performanceRule,enabled,both",
            "productItem,productionMinutes,late", "productionOrderLine,itemId,late", "productionOrder,lines,late"})
    void accountFiltersUseFinalRouteFields(String resource, String field, String denied) {
        // 任务、生产单和员工始终独立核验。
        rights.setPermissionList(List.of("performance:account:query", "order:task:query", "order:productionorder:query",
                "personnel:employee:query", "performance:rule:query", "product:item:query"));
        // 缺少入职日时先查工时，再按需查岗位规则。
        boolean lateRule = "late".equals(denied);
        // 两条可交换的路由分别覆盖最后一次收窄的情形。
        String rule = "GET /openapi/performance/rule/{id}";
        // 工时由款号详情授权。
        String item = "GET /openapi/product/item/{id}";
        // 先后次序必须与业务一致，禁止事后补查路由或对每个主键重复授权。
        var paths = List.of("GET /openapi/order/task/{id}", "GET /openapi/order/production-order/{id}",
                "GET /openapi/business/personnel/employees/{id}", lateRule ? item : rule, lateRule ? rule : item);
        // 绑定真实字段目录与末条路由限制。
        var resolver = restrictLast(paths, Set.of("performanceAccount", "orderTask", "productionOrder", "personnelEmployee",
                "performanceRule", "productItem", "productionOrderLine"), resource, field);
        if (lateRule) {
            // 不授入职日，不能因工龄提前加载岗位规则。
            rights.setFieldPermissions(rights.getFieldPermissions().stream()
                    .filter(key -> !"personnelEmployee".equals(key.getResourceCode()) || !"hireDate".equals(key.getFieldCode())).toList());
        }
        // 取得业务实际交给 DAO 的批量条件，不需要数据库。
        var accounts = mock(PerformanceAccountDao.class);
        when(accounts.selectList(any())).thenAnswer(call -> {
            // 核对每一个分支的关联资格，含无权时只能查询空关联的限制。
            LambdaQueryWrapper<PerformanceAccountEntity> query = call.getArgument(0);
            // 固定表达式中各授权来源分别出现，不依赖 SQL 中的参数名称。
            String sql = query.getSqlSegment();
            assertEquals(!"task".equals(denied), sql.contains("trade_order_task t"), sql);
            assertEquals(!"employee".equals(denied), sql.contains("personnel_employee e"), sql);
            assertEquals("position".equals(denied), sql.contains("position IS NULL"), sql);
            assertEquals(Set.of("tenure", "both", "late").contains(denied), sql.contains("tenure_years IS NULL"), sql);
            assertEquals(!Set.of("hours", "both", "late").contains(denied), sql.contains("product_item i"), sql);
            assertTrue(sql.contains("task_id IS NULL") && sql.contains("employee_id IS NULL") && sql.contains("item_id IS NULL"), sql);
            return List.of();
        });
        // 每次执行两个候选主键，确保来源授权及 DAO 均按批次完成。
        var service = new PerformanceService(null, accounts, null, null, null, null, null, null,
                new DataScopeOperations(resolver), resolver, FIELDS, null, null, null, null);
        service.referenceAccountIds(List.of(41L, 42L));
        verify(accounts).selectList(any());
        assertEquals(paths, checks);
        assertFalse(FIELDS.canView(resource, field));
    }

    /**
     * 只模拟两个分支的持久记录。正式派工、工票和排产权限须在查询中生效。
     * @param resolver 用例共用的正式数据范围解析桩
     * @param scopes 实际过滤器
     * @param mps 原制单范围和字段授权
     * @return 只包含两笔已授权派工的业务服务
     */
    private DispatchService inspectionJobs(DataScopeResolver resolver, DataScopeOperations scopes, MpsService mps) {
        // 计划 201 无排产，计划 202 只能通过已授权的排产 501 读取。
        var schedules = mock(SupplyDao.class);
        var schedule = new SupplyRecord();
        schedule.id = 501L;
        when(schedules.selectList(any())).thenReturn(List.of(schedule));
        var unbound = new CuttingEntity();
        unbound.setId(201L);
        var bound = new CuttingEntity();
        bound.setId(202L);
        bound.setScheduleId(501L);
        var plans = mock(CuttingDao.class);
        when(plans.selectList(any())).thenAnswer(call -> {
            // 原 SQL 必须同时约束制单和排产。没有排产权时只匹配未绑定记录。
            LambdaQueryWrapper<?> q = call.getArgument(0);
            String sql = q.getSqlSegment();
            assertTrue(sql.contains("schedule_id IS NULL") && sql.contains("mps_id"), sql);
            var keys = q.getParamNameValuePairs().values();
            assertTrue(keys.contains(91L));
            return keys.contains(501L) ? List.of(unbound, bound) : List.of(unbound);
        });
        // 工票行键 301、302 与计划、派工分别建模，按真实查询绑定返回子集。
        var first = new CuttingTicketEntity();
        first.setId(301L);
        first.setPlanId(201L);
        var second = new CuttingTicketEntity();
        second.setId(302L);
        second.setPlanId(202L);
        var tickets = mock(CuttingTicketDao.class);
        when(tickets.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<?> q = call.getArgument(0);
            assertTrue(q.getSqlSegment().contains("plan_id"));
            var ids = q.getParamNameValuePairs().values();
            assertTrue(ids.contains(201L));
            return ids.contains(202L) ? List.of(first, second) : List.of(first);
        });
        var cutting = new CuttingService(plans, tickets, mps, null, null, schedules, FIELDS,
                scopes, resolver, null, null, null, null, null, null, null, null, null);
        // 固定一个业务员工和一道工序，不读取姓名或单价。
        var employees = mock(PersonnelService.class);
        when(employees.visibleEmployeeIds()).thenReturn(List.of(601L));
        var processes = mock(ProcessOperationDao.class);
        var operation = new ProcessOperationEntity();
        operation.setId(701L);
        when(processes.selectList(any())).thenReturn(List.of(operation));
        var direct = new DispatchEntity();
        direct.setId(81L);
        direct.setTicketId(301L);
        var linked = new DispatchEntity();
        linked.setId(82L);
        linked.setTicketId(302L);
        var jobs = mock(DispatchDao.class);
        when(jobs.selectList(any())).thenAnswer(call -> {
            // 末路由复核只能继续缩小原集合。无工票条件时必须以不可能的主键拒绝全部派工。
            LambdaQueryWrapper<?> q = call.getArgument(0);
            var sql = q.getSqlSegment();
            var ids = q.getParamNameValuePairs().values();
            if (checks.contains("GET /openapi/project/bid/{id}")) assertTrue(ids.containsAll(List.of(81L, 82L)), sql);
            if (ids.contains(0L)) return List.of();
            assertTrue(sql.contains("ticket_id") && ids.containsAll(List.of(301L, 601L, 701L)), sql);
            return ids.contains(302L) ? List.of(direct, linked) : List.of(direct);
        });
        var dispatch = new DispatchService(FIELDS, scopes, resolver, null, null, cutting, processes,
                employees, null, null, null, null, null, mps, null, null, null);
        ReflectionTestUtils.setField(dispatch, "baseMapper", jobs);
        return dispatch;
    }

    /**
     * 同批准备派工、投标面料及辅料 -> 只在末条应用接口收窄字段 -> 检查查询对各来源行的取舍。
     * @param resource 被收窄的真实资源
     * @param field 被收窄的字段
     * @param denied 受限分支，bid 表示在中标单路由立即收窄，project 表示后续物料接口收窄
     */
    @ParameterizedTest
    @CsvSource({"bidProject,number,bid", "bidProject,quantity,project", "bidProject,passed,project",
            "materialItem,code,fabric", "materialAccessory,name,accessory", "dispatchJob,number,dispatch",
            "personnelEmployee,name,dispatch", "processOperation,name,dispatch", "cuttingPlan,ticketNo,dispatch",
            "mpsOrder,productionId,dispatch", "mpsOrder,lines,dispatch",
            "cuttingPlan,ticketStatus,tickets", "mpsOrder,quantity,tickets",
            "cuttingPlan,scheduleId,schedule", "supplySchedule,bizDate,schedule", "cuttingPlan,remark,keep"})
    void workshopIntersectsDispatchProjectAndMaterials(String resource, String field, String denied) {
        // 质检两条业务链均具备独立操作权限。
        rights.setPermissionList(List.of("quality:workshop:query", "project:bid:query", "material:item:query",
                "material:accessory:query", "dispatch:job:query", "mps:order:query", "cutting:plan:query",
                "personnel:employee:query", "process:operation:query", "supply:schedule:query",
                "order:productionorder:query", "product:item:query"));
        // 项目接口直接拒绝读字段时应停止该分支，禁止读取后续物料。
        boolean early = "bid".equals(denied);
        // 派工、工票、工序和员工权限必须在项目及材料接口前生效。
        var paths = List.of("GET /openapi/mps/order/{id}", "GET /openapi/dispatch/jobs/{id}",
                "GET /openapi/cutting/plan/tickets", "GET /openapi/process/operation/options",
                "GET /openapi/business/personnel/employees/options", "GET /openapi/project/bid/{id}",
                "GET /openapi/material/item/{id}", "GET /openapi/material/accessory/{id}").subList(0, early ? 6 : 8);
        // 收回一项字段并保留所有其他来源授权。
        var resolver = restrictLast(paths, Set.of("bidProject", "materialItem", "materialAccessory", "dispatchJob",
                "mpsOrder", "cuttingPlan", "processOperation", "personnelEmployee", "supplySchedule",
                "productionOrder", "productionOrderLine", "productItem"), resource, field);
        // 原查询包装器用同一数据范围裁剪项目和质检单。
        var scopes = new DataScopeOperations(resolver);
        // 模拟中标项目已归档，两条物料各一行。
        var projects = mock(ProjectDao.class);
        // 原项目服务只读取可信父键。
        var project = new ProjectEntity();
        project.setId(51L);
        when(projects.selectList(any())).thenReturn(List.of(project));
        // 项目明细键必须和物料档案主键区分。
        var lines = mock(ProjectLineDao.class);
        // 第一行关联面料。
        var fabric = new ProjectLineEntity();
        fabric.setId(61L);
        fabric.setMaterialId(71L);
        // 第二行关联辅料。
        var accessory = new ProjectLineEntity();
        accessory.setId(62L);
        accessory.setMaterialId(72L);
        when(lines.selectList(any())).thenReturn(List.of(fabric, accessory));
        // 两种类别的 DAO 按实际查询次序各返回一项。
        var materials = mock(MaterialItemDao.class);
        // 面料先通过，仍可能被辅料路径收回查看权。
        var first = new MaterialItemEntity();
        first.setId(71L);
        // 辅料最后通过，仍须核对自身编码和名称。
        var second = new MaterialItemEntity();
        second.setId(72L);
        when(materials.selectList(any())).thenReturn(List.of(first)).thenReturn(List.of(second));
        // 项目来源使用真实权限判断及批量关联。
        var service = new ProjectService(projects, lines, null, scopes, resolver, FIELDS, null, null,
                null, null, null, materials, null, null, null, null, null, null);
        // 延迟加载的项目来源只提供单一实现。
        @SuppressWarnings("unchecked")
        ObjectProvider<ProjectService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(service);
        // 仅模拟本人可见制单键。授权仍走真实制单字段、生产单及款号链。
        var mps = mock(MpsService.class);
        ReflectionTestUtils.setField(mps, "fields", FIELDS);
        when(mps.authorized(anyString())).thenCallRealMethod();
        when(mps.visibleOrderIds(anyBoolean())).thenReturn(List.of(91L));
        var dispatch = inspectionJobs(resolver, scopes, mps);
        // 按实际生成的绑定参数核对分支间相互独立，禁止整批放行或整批拒绝。
        var dao = mock(WorkshopDao.class);
        when(dao.selectList(any())).thenAnswer(call -> {
            // 生成 MyBatis 参数，依据实际来源主键识别剩余分支。
            LambdaQueryWrapper<Workshop> query = call.getArgument(0);
            query.getSqlSegment();
            // 仅项目本身失权时同时去除两类材料行，失去单一类别时另一行保留。
            var ids = query.getParamNameValuePairs().values();
            assertEquals(!Set.of("bid", "project", "fabric").contains(denied), ids.contains(61L));
            assertEquals(!Set.of("bid", "project", "accessory").contains(denied), ids.contains(62L));
            // 撤排产只影响绑定计划，撤两笔工票的共同条件才同时去掉两个派工。
            boolean factory = !Set.of("dispatch", "tickets").contains(denied);
            assertEquals(factory, ids.contains(81L));
            assertEquals(factory && !"schedule".equals(denied), ids.contains(82L));
            assertEquals(factory, ids.contains(91L));
            return List.of();
        });
        // 共用一批来源检查，不随候选主键数量叠加读取。
        var workshop = new WorkshopService(dao, dispatch, provider, null, null, mps, FIELDS, null, scopes, resolver,
                null, null, null, null, null);
        workshop.referenceIds(PageModule.qualityWorkshop, List.of(41L, 42L));
        verify(dao).selectList(any());
        verify(materials, times(early ? 0 : 2)).selectList(any());
        // 撤去派工必需列时不再读取。其他末路由收窄按原派工子集执行一次来源复核。
        var expected = new ArrayList<>(paths);
        if (!"dispatch".equals(denied)) expected.addAll(paths.subList(2, 5));
        assertEquals(expected, checks);
        assertFalse(FIELDS.canView(resource, field));
    }

    /** 真实代办交集和入口白名单均须保留归属操作与字段。使用空列请求隔离业务数据与账号持久层。 */
    @ParameterizedTest
    @CsvSource({"partnerSupplierAddress,permitted", "partnerSupplierAddress,appAction", "partnerSupplierAddress,actorAction",
            "partnerSupplierAddress,appName", "partnerSupplierAddress,actorOwner", "partnerSupplierAddress,routeName",
            "partnerSupplierAddress,routeOwner", "basicLocation,permitted", "basicLocation,appAction", "basicLocation,actorAction"})
    void relatedRecordAccessIntersectsAppActorAndRoute(PageModule module, String scenario) {
        RequestUtil.remove();
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        var users = mock(UserService.class);
        var manager = mock(LoginManager.class);
        var redis = mock(RedisService.class);
        var scopes = new DataScopeResolver(users, null);
        var identity = new OpenIdentity(users, manager, redis, scopes);
        var linked = module == PageModule.basicLocation ? "basic:warehouse:query" : "partner:supplier:query";
        var actions = List.of(module.queryPermission(), linked);
        String key = "GET /openapi/pageFields/" + module.name() + "/references";
        var route = new OpenRoutes.Route(key, module.group(), "读取引用", actions, false);
        var actor = new AdminRequestUser();
        actor.setId(12L);
        actor.setAdministratorFlag(false);
        when(manager.getRequestAdminUser(12L, "DEMO")).thenReturn(actor);
        when(redis.getOrInitLoginGeneration(anyLong())).thenReturn("DEMO");
        // 双方都有重合仓库，但仓库数据范围无法补足仓库查询动作。
        for (long id : List.of(9L, 12L)) {
            boolean app = id == 9L;
            var user = UserEntity.builder().id(id).userUid(app ? "open:DEMO" : "DEMO")
                    .administratorFlag(false).disabledFlag(false).deleted(0).build();
            when(users.getById(id)).thenReturn(user);
            var grants = new UserPermission();
            grants.setMenuIdList(List.of());
            grants.setRoleList(List.of());
            grants.setPermissionList(scenario.equals(app ? "appAction" : "actorAction") ? List.of(module.queryPermission()) : actions);
            grants.setDataScopeItemList(List.of(new UserPermission.ScopeRule(DataScopeTypeEnum.WAREHOUSE_QUERY.getValue(),
                    4, List.of(), app ? List.of(31L, 32L) : List.of(32L, 33L))));
            var fields = new ArrayList<FieldGrant>();
            if (module == PageModule.partnerSupplierAddress) {
                if (!app || !scenario.equals("appName")) fields.add(new FieldGrant("partnerSupplier", "name", true, false));
                if (app || !scenario.equals("actorOwner")) fields.add(new FieldGrant("partnerSupplierAddress", "supplierId", true, false));
            }
            grants.setFieldPermissions(fields);
            when(manager.getUserPermission(id, "DEMO")).thenReturn(grants);
        }
        if (scenario.endsWith("Action")) {
            assertThrows(BusinessException.class, () -> identity.bind(9L, 12L, route, () -> {}));
            return;
        }
        identity.bind(9L, 12L, route, () -> {});
        var authorization = switch (scenario) {
            case "routeName" -> endpoint(key, new Scope("partnerSupplier", List.of(), List.of()));
            case "routeOwner" -> endpoint(key, new Scope("partnerSupplierAddress", List.of(), List.of()));
            default -> endpoint(key);
        };
        OpenIdentity.restrict(key, List.of(authorization));
        var layouts = mock(PageDesignDao.class);
        var records = new PageRecords(new PageDesignService(layouts, FIELDS, null, null), layouts, null, FIELDS, scopes,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        if (!scenario.equals("permitted")) {
            assertThrows(BusinessException.class, () -> records.references(module, null, PageRecords.ReferenceView.list));
            verifyNoInteractions(layouts);
            return;
        }
        // 合法最少授权无需仓库编码、仓库名称或供应商编码，也不要求新增、修改和导出。
        when(layouts.pages()).thenReturn(List.of(new PageDesignDao.Page(module.source, 1, "{\"fields\":[],\"actions\":[]}")));
        var result = records.references(module, null, PageRecords.ReferenceView.list);
        assertTrue(result.columns().isEmpty() && result.rows().isEmpty());
        verify(layouts).pages();
    }

    /** 执行流程：逐来源拒绝扩展定义路径代替引用路径 -> 按原档字段收窄 -> 确认应用不能补授账号缺失的字段。 */
    @Test
    void onlyExplicitReferenceRouteAndOwnerFieldsAreApplied() {
        // 投影入口的字段白名单也应指向实际原档。
        for (var module : PageModule.values()) {
            if (!module.references()) continue;
            // 同一模块的定义路径不能用来读取值，旧应用不会自动得到新路径。
            String path = "GET /openapi/pageFields/" + module.name();
            String key = path + "/references";
            assertThrows(BusinessException.class, () -> OpenIdentity.restrict(key, List.of(endpoint(path + "/extensions"))), key);
            // 各模块独立建立原始授权，不继承上一个入口的收窄结果。
            rights.setFieldPermissions(List.of(new FieldGrant(module.source, "ext_visible", true, true),
                    new FieldGrant(module.source, "ext_other", true, false)));
            RequestUtil.setPermissionSource(() -> rights);
            // 指定只读字段，同时故意多配一个账号从未获得的字段。
            var allowed = new Scope(module.source, List.of("ext_visible", "ext_ungranted"), List.of());
            OpenIdentity.restrict(key, List.of(endpoint(key, allowed)));
            // 仅保留已授予且接口允许的原档列，不能沿用账号原始的可编辑标记。
            var result = RequestUtil.getUserPermission().getFieldPermissions();
            assertEquals(1, result.size(), key);
            assertEquals(module.source, result.getFirst().getResourceCode(), key);
            assertEquals("ext_visible", result.getFirst().getFieldCode(), key);
            assertFalse(result.getFirst().getCanEdit(), key);
            // 空名单必须隐藏整个来源，不可解释为沿用账号的完整授权。
            OpenIdentity.restrict(key, List.of(endpoint(key, new Scope(module.source, List.of(), List.of()))));
            assertTrue(RequestUtil.getUserPermission().getFieldPermissions().isEmpty(), key);
            assertEquals(2, rights.getFieldPermissions().size(), key);
        }
    }
}
