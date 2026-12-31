package com.diluxue.diplus.boot.module.business.performance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus;
import com.diluxue.diplus.boot.module.business.performance.dao.*;
import com.diluxue.diplus.boot.module.business.performance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.*;
import com.diluxue.diplus.boot.module.business.performance.domain.vo.*;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderTaskEntity;
import com.diluxue.diplus.boot.module.business.task.domain.vo.OrderTaskVO;
import com.diluxue.diplus.boot.module.business.task.service.OrderTaskService;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind.*;
import static com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus.*;

/**
 * 绩效结算。一个已完成节点至多占用一次，一个员工每月每期只有一张有效奖扣单。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
public class PerformanceService {
    /** 工资核算单字段键。 */
    private static final String ACCOUNT = "performanceAccount";
    /** 公司共享的规则字段键。 */
    private static final String RULE = "performanceRule";
    /** 业务员工详情是所有工资相关动作的授权来源。 */
    private static final String EMPLOYEE_ROUTE = "GET /openapi/business/personnel/employees/{id}";
    /** 工资月结使用绩效汇总时也需独立的应用授权。 */
    private static final String ACCOUNT_ROUTE = "GET /openapi/performance/account/page";
    /** 默认调整比例，百分制。 */
    private static final BigDecimal FULL = BigDecimal.valueOf(100);
    /** 兼容未指定期次的旧客户端及升级前每月唯一的奖励。 */
    private static final int FIRST_TERM = 1;
    /** 单次授权导出的最大行数。 */
    private static final int EXPORT_LIMIT = 1000;
    /** 不在报错中区分越权、失效及版本变动。 */
    private static final String EXPIRED = "记录已变更或不可用，请刷新后核对";
    /** 额外奖励可以写入的列，防止借用该接口填写节点字段。 */
    private static final Set<String> BONUS_FIELDS = Set.of("includeTenure", "trainingBonusDays", "nightSubsidyDays",
            "mealOrders", "mealUses", "technicalAward", "responsibilityBonus", "performanceBonus", "waterElec",
            "otherAddPrice", "otherAddDesc", "otherReducePrice", "otherReduceDesc", "socialSecurity", "remark");
    private final PerformanceRuleDao rules;
    private final PerformanceAccountDao accounts;
    private final OrderTaskService tasks;
    private final OrderTaskDao taskDao;
    private final OrderLineDao lines;
    private final PersonnelService staff;
    private final UserService users;
    private final ObjectProvider<WorkpayService> wages;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 检查业务前置条件 -> 拒绝时仅记录固定消息。 */
    private static void check(boolean valid, String message) {
        if (!valid) {
            // 不把受控人员、金额和补贴说明写进异常。
            log.error("绩效核算 - 业务校验失败, 原因: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 授权不满足 -> 统一拒绝。 */
    private static void permit(boolean allowed) {
        if (!allowed) {
            // 不能据此判断隐藏来源是否存在。
            log.error("绩效核算 - 授权校验失败, 范围: {}", "操作或字段");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对绩效、员工、来源及字段授权");
        }
    }

    /** 读取已认证的会话权限 -> 检查指定动作。 */
    private boolean granted(String key) {
        // 当前调用身份由管理端或开放平台网关解析。
        var user = RequestUtil.getRequestUser();
        var permission = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || permission != null && permission.getPermissionList() != null && permission.getPermissionList().contains(key));
    }

    /** 网关检查应用对来源入口的许可 -> 缺少许可仅隐藏关联来源，其他异常继续抛出。 */
    private boolean sourceGranted(String permission, String route) {
        // 先检查当前身份，再检查应用级白名单。
        if (!granted(permission)) return false;
        try {
            RequestUtil.requireOpenRoute(route);
            return true;
        } catch (BusinessException denied) {
            if (denied.getErrorCode() == UserErrorCode.NO_PERMISSION) return false;
            log.error("绩效核算 - 来源校验失败, 路由: {}", route, denied);
            throw denied;
        }
    }

    /** 检查业务查询 -> 操作独立授权 -> 所有动作均要求可见状态。 */
    private void require(String resource, String action) {
        // 固定前缀由域内调用点指定。
        String prefix = ACCOUNT.equals(resource) ? "performance:account:" : "performance:rule:";
        permit(granted(prefix + "query") && granted(prefix + action));
        if (!"query".equals(action)) permit(fields.canView(resource, "status"));
    }

    /** 逐列检查输出查看及当前写入权限 -> 只合并本次提交的列。 */
    private void merge(String resource, Object input, Object target, Set<String> keys, boolean create) {
        // 只使用 DTO setter 登记的白名单。
        var source = PropertyAccessorFactory.forBeanPropertyAccess(input);
        var destination = PropertyAccessorFactory.forBeanPropertyAccess(target);
        for (String key : keys) {
            // 不能借新增字段往还未获得查看权的字段写值。
            permit(fields.canView(resource, key) && fields.canEdit(create ? resource + "Create" : resource, key));
            destination.setPropertyValue(key, source.getPropertyValue(key));
        }
    }

    /** 取原单范围 -> 查询本次指定类型和主键的最近操作，丢弃原始快照。 */
    private List<PerformanceHistoryVO> history(Long id, int type) {
        // 仅返回最近一百条受控操作摘要。
        var query = new DataChangeLogQueryDTO();
        query.setTargetDataId(id);
        query.setBusinessType(type);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new PerformanceHistoryVO(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 捕获网关身份和状态版本 -> 提交后记录，整单失败不投递。 */
    private void audit(int type, Long id, Integer version, String state, String action) {
        // 不记录员工、来源、金额、备注或动态字段明文。
        var change = version == 0 ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var changes = List.of(AuditFieldChange.builder().field("version").label("版本")
                .before(version == 0 ? null : Integer.toString(version - 1)).after(version.toString()).build(),
                AuditFieldChange.builder().field("status").label("当前状态").after(state).build());
        // 使用请求链绑定的不可变审计上下文。
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), id, type, change.getValue(), source.getValue(),
                null, action, null, null, null, null, action, changes);
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    /** 仅成功提交 -> 发布一次变更。 */
                    @Override
                    public void afterCommit() {
                        // 异步发布，不在业务层直接写日志表。
                        publisher.publish(event);
                    }
                });
        log.info("绩效核算 - 注册提交后变更日志, 单据: {}", id);
    }

    /** 导出固定授权列和动态列保持相同的记录顺序。 */
    public record ExportData<T>(List<T> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 只接受逐字段授权的表头排序，阻止旧排序协议绕过字段白名单。 */
    static <T> Page<T> page(PageParam input) {
        // 页码与页长必须为正数，否则部分分页插件会返回未经分页的数据。
        check(input.getPageNum() > 0 && input.getPageNum() <= 1000000 && input.getPageSize() > 0, "分页范围无效");
        check(input.getSortItemList() == null || input.getSortItemList().isEmpty(), "请使用已授权表头排序");
        return PageUtil.convert2PageQuery(input);
    }

    /** 已核范围的记录 -> 按可见字段设计生成工作簿扩展列。 */
    private List<ExcelUtil.DynamicColumn> columns(String resource, List<Map<String,List<String>>> extensions) {
        // 表头名称和格式均由公司设计确定。
        return PageWorkbook.reportColumns(design.schema(resource)).stream()
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        extensions.stream().<Object>map(row -> PageWorkbook.reportText(f, row == null ? null
                                : row.get(f.field().code()))).toList())).toList();
    }



    /** 构造固定来源表达式 -> 把创建人和部门绑定为独立参数，未知授权一律拒绝。 */
    private String scopeCondition(DataScopeTypeEnum type, String alias, List<Long> params) {
        // alias 只由本类固定调用点传入，不接受请求值。
        var scope = resolver.resolve(type);
        if (scope == null || scope.kind() == null) return "0 = 1";
        // 全部门仅免除归属限制，款号仍按当前可查阶段过滤。其他来源继续使用各自的范围。
        boolean product = type == DataScopeTypeEnum.PRODUCT_ITEM;
        String stage = product ? switch (scope.productStage()) {
            case FORMAL -> alias + ".design_flag = 0";
            case DESIGN -> alias + ".design_flag = 1";
            case BOTH -> alias + ".design_flag IN (0, 1)";
            default -> "0 = 1";
        } : "1 = 1";
        if (scope.kind() == ResolvedDataScope.Kind.ALL) return stage;
        // 本人及授权部门为并集。
        var terms = new ArrayList<String>();
        if ((scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS)
                && scope.userId() != null) {
            terms.add(alias + ".create_by={" + params.size() + "}");
            params.add(scope.userId());
        }
        if ((scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS)
                && scope.departmentIds() != null && !scope.departmentIds().isEmpty()) {
            // 不把部门主键值拼入 SQL。
            var placeholders = new StringJoiner(",");
            for (Long department : scope.departmentIds()) {
                placeholders.add("{" + params.size() + "}");
                params.add(department);
            }
            terms.add(alias + ".department_id IN (" + placeholders + ")");
        }
        if (terms.isEmpty()) return "0 = 1";
        // 先合并本人和部门，再与阶段取交集，防止任一归属分支绕过阶段校验。
        String owners = "(" + String.join(" OR ", terms) + ")";
        return product ? owners + " AND " + stage : owners;
    }

    /** 订单原始范围 -> 给任务和结算单两种读取路径构造生产订单来源条件。 */
    private String taskCondition(List<Long> params, boolean pending) {
        // 关联任务的个人查看例外不能用于结算或金额查询。
        String sql = "SELECT 1 FROM trade_order o WHERE o.deleted=0 AND o.kind='PRODUCTION_ORDER' AND "
                + scopeCondition(DataScopeTypeEnum.PRODUCTION_ORDER, "o", params);
        if (pending) return sql + " AND o.id=trade_order_task.production_id AND o.status IN ('APPROVED','FINANCED')"
                + " AND (o.adjustment_status IS NULL OR o.adjustment_status<>'PENDING')";
        return "SELECT 1 FROM trade_order_task t WHERE t.id=performance_account.task_id AND t.deleted=0 AND "
                + scopeCondition(DataScopeTypeEnum.ORDER_TASK, "t", params)
                + " AND EXISTS (" + sql + " AND o.id=t.production_id)";
    }

    /**
     * 仅投影公司共享绩效规则的真实主键，沿用现有规则查询权。
     * @param ids 规则候选主键
     * @return 同一批候选中可读取的主键
     */
    @Transactional(readOnly = true)
    public List<Long> referenceRuleIds(List<Long> ids) {
        require(RULE, "query");
        if (ids.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(PerformanceRuleEntity.class).select(PerformanceRuleEntity::getId)
                .in(PerformanceRuleEntity::getId, ids);
        return rules.selectList(query).stream().map(PerformanceRuleEntity::getId).toList();
    }

    /**
     * 复用普通核算详情的来源约束和记录范围，作废核算只能通过单独授权的删除日志读取。
     * @param ids 核算单候选主键
     * @return 当前身份可见的有效主键
     */
    @Transactional(readOnly = true)
    public List<Long> referenceAccountIds(List<Long> ids) {
        require(ACCOUNT, "query");
        if (ids.isEmpty()) return List.of();
        // 由原有 visible 处理可能缺失的员工、节点、生产单、款号和冻结规则来源。
        var query = Wrappers.lambdaQuery(PerformanceAccountEntity.class).select(PerformanceAccountEntity::getId)
                .in(PerformanceAccountEntity::getId, ids).ne(PerformanceAccountEntity::getStatus, VOID.name());
        return accounts.selectList(visible(query)).stream().map(PerformanceAccountEntity::getId).toList();
    }

    /**
     * 按原有调用顺序求交各来源路由 -> 使用最终字段权限生成过滤条件 -> 附加核算单本人及部门范围。
     * @param query 已限定本次核算单条件的查询
     * @return 仅保留各项来源均可读取的核算单，无权来源只能匹配未绑定该项的记录
     */
    private LambdaQueryWrapper<PerformanceAccountEntity> visible(LambdaQueryWrapper<PerformanceAccountEntity> query) {
        // 后置接口可以同时收窄已通过的来源字段，先确定入口，再构造各分支的字段条件。
        boolean task = taskRoutes();
        // 员工详情只需核验一次，姓名、岗位及入职日按最后交集分别处理。
        boolean employee = sourceGranted("personnel:employee:query", EMPLOYEE_ROUTE);
        // 没有入职日时不因工龄主动读取规则入口。
        boolean tenure = fields.canView("personnelEmployee", "hireDate");
        // 工龄与岗位使用同一规则路由，固定入口结果，稍后分别验证两套字段。
        boolean tenureRules = tenure && ruleRoute();
        // 款号接口还可能撤回任务、生产单、员工及先前的规则字段。
        boolean hours = canHours();
        // 仅在工龄分支未核验且工时可见时按需补验规则接口，最后一次授权仍可能收窄工时字段。
        boolean positionRules = hours && (tenure ? tenureRules : ruleRoute());
        // 关单记录不要求绑定员工，额外奖励没有任务。
        var taskArgs = new ArrayList<Long>();
        // 仅对具备任务与生产单全部来源字段的记录开放关联任务。
        query.and(g -> {
            g.isNull(PerformanceAccountEntity::getTaskId);
            if (task && taskFields()) g.or().exists(taskCondition(taskArgs, false), taskArgs.toArray());
        });
        // 在分页之前对业务人员范围做原表关联，避免全量枚举员工。
        var employeeArgs = new ArrayList<Long>();
        // 最终姓名授权不能被前置的路由通过结果代替。
        query.and(g -> {
            g.isNull(PerformanceAccountEntity::getEmployeeId);
            if (employee && fields.canView("personnelEmployee", "name")) {
                g.or().exists("SELECT 1 FROM personnel_employee e WHERE e.id=performance_account.employee_id"
                        + " AND e.deleted=0 AND " + scopeCondition(DataScopeTypeEnum.PERSONNEL_EMPLOYEE, "e", employeeArgs),
                        employeeArgs.toArray());
            }
        });
        // 已冻结岗位、工时、规则及工龄金额仍受来源授权约束。
        if (!fields.canView("personnelEmployee", "positionName")) query.isNull(PerformanceAccountEntity::getPosition);
        // 工龄需同时具备入职日和工龄金额的有效授权。
        if (!tenureRules || !fields.canView("personnelEmployee", "hireDate") || !ruleFields(TENURE)) {
            query.isNull(PerformanceAccountEntity::getTenureYears);
        }
        // 款号仅按本人及已授权部门匹配，不沿用任务关联的例外范围。
        var itemArgs = new ArrayList<Long>();
        // 岗位规则也可收窄订单行及款号工时，按最终交集复核。
        query.and(g -> {
            g.isNull(PerformanceAccountEntity::getItemId);
            if (positionRules && hourFields() && ruleFields(POSITION)) {
                g.or().exists("SELECT 1 FROM product_item i WHERE i.id=performance_account.item_id AND i.deleted=0 AND "
                        + scopeCondition(DataScopeTypeEnum.PRODUCT_ITEM, "i", itemArgs), itemArgs.toArray());
            }
        });
        // 来源条件与核算单范围取交集，交给调用方直接执行。
        return scopes.query(query, DataScopeTypeEnum.PERFORMANCE_ACCOUNT, PerformanceAccountEntity::getDepartmentId);
    }

    /** 任务和生产单查询授权 -> 检查与绩效相关的任务字段。 */
    private boolean canTask() {
        // 单一任务入口按同一条件核验路由和字段。
        return taskRoutes() && taskFields();
    }

    /** 先核验任务再核验生产单，两项操作及开放路由均获授权时返回真。 */
    private boolean taskRoutes() {
        // 后一项只在前一项获权时查询。
        return sourceGranted("order:task:query", "GET /openapi/order/task/{id}")
                && sourceGranted("order:productionorder:query", "GET /openapi/order/production-order/{id}");
    }

    /** 复核核算单关联字段 -> 核对任务和生产单字段，任一失权均不匹配任务。 */
    private boolean taskFields() {
        // 只读取当前字段交集，不在最终复核时重新查询路由。
        return fields.canView(ACCOUNT, "taskId") && fields.canView(ACCOUNT, "productionNo")
                && List.of("number", "productionId", "completedAt", "status").stream()
                .allMatch(key -> fields.canView("orderTask", key))
                && List.of("orderNo", "status", "adjustmentStatus").stream()
                .allMatch(key -> fields.canView("productionOrder", key));
    }

    /** 核算工时 -> 复核订单明细和款号工时查看权。 */
    private boolean canHours() {
        // 不允许从不可见的款号工时反推岗位等级。
        return sourceGranted("product:item:query", "GET /openapi/product/item/{id}") && hourFields();
    }

    /** 复核款号工时及订单行归属，任一失权时不匹配款号。 */
    private boolean hourFields() {
        // 只核对当前身份的字段交集。
        return fields.canView("productItem", "productionMinutes")
                && fields.canView("productionOrder", "lines") && fields.canView("productionOrderLine", "itemId");
    }

    /** 查看规则基本信息 -> 核验当前类型的金额与匹配列。 */
    private boolean canReadRule(PerformanceKind kind) {
        // 规则详情仍须同时核验入口及该类型金额字段。
        return ruleRoute() && ruleFields(kind);
    }

    /** 核验公司规则操作和开放入口，任一未授权时返回假。 */
    private boolean ruleRoute() {
        // 同一路由供工龄和岗位两类规则共用。
        return sourceGranted("performance:rule:query", "GET /openapi/performance/rule/{id}");
    }

    /** 按规则类型核验金额字段 -> 复核共用状态及岗位字段，缺少任一字段时拒绝使用该规则。 */
    private boolean ruleFields(PerformanceKind kind) {
        // 公司规则也有字段授权，不可通过核算反查隐藏列。
        var keys = kind == POSITION ? List.of("minHours", "maxHours", "baseAmount", "grade")
                : List.of("firstMoney", "nextMoney");
        // 不依赖此前接口返回的字段快照。
        return keys.stream().allMatch(k -> fields.canView(RULE, k))
                && List.of("position", "enabled", "kind", "status").stream().allMatch(k -> fields.canView(RULE, k));
    }

    /** 只查已完成且未占用的节点 -> 按可见字段返回待结任务。 */
    @Transactional(readOnly = true)
    public PageResult<OrderTaskVO> queryPendingAccount(PerformancePendingQueryDTO input) {
        // 能力由来源和目标共同收敛。
        require(ACCOUNT, "pending");
        permit(canTask() && fields.canView("orderTask", "title"));
        var args = new ArrayList<Long>();
        var query = Wrappers.lambdaQuery(OrderTaskEntity.class)
                .select(OrderTaskEntity::getId, OrderTaskEntity::getVersion, OrderTaskEntity::getProductionNo,
                        OrderTaskEntity::getCompletedAt, OrderTaskEntity::getNumber, OrderTaskEntity::getTitle)
                .eq(OrderTaskEntity::getStatus, "COMPLETED").isNotNull(OrderTaskEntity::getCompletedAt)
                .isNotNull(OrderTaskEntity::getMilestoneId)
                .exists(taskCondition(args, true), args.toArray())
                .notExists("SELECT 1 FROM performance_account a WHERE a.occupied_task=trade_order_task.id");
        if (input.getKeyword() != null && !input.getKeyword().isBlank()) query.like(OrderTaskEntity::getNumber, input.getKeyword().strip());
        // 待结筛选、排序和计数使用同一来源范围。
        PageUtil.applyHeaders(input, query, Map.of("number", OrderTaskEntity::getNumber, "productionNo", OrderTaskEntity::getProductionNo,
                        "completedAt", OrderTaskEntity::getCompletedAt, "title", OrderTaskEntity::getTitle))
                .orderByDesc(OrderTaskEntity::getCreateTime, OrderTaskEntity::getId);
        var page = taskDao.selectPage(page(input),
                scopes.query(query, DataScopeTypeEnum.ORDER_TASK, OrderTaskEntity::getDepartmentId));
        return PageUtil.convert2PageResult(page, page.getRecords().stream().map(row -> {
            // 禁止附带任务正文、责任人或其他原单字段。
            var vo = new OrderTaskVO();
            BeanUtils.copyProperties(row, vo);
            return vo;
        }).toList());
    }

    /** 独立授权 -> 仅查询已删除记录。 */
    @Transactional(readOnly = true)
    public PageResult<PerformanceAccountVO> queryDeletedAccount(PerformanceAccountQueryDTO input) {
        // 删除不销毁核算依据，行仍保留原始员工和任务范围。
        require(ACCOUNT, "deleted");
        var page = accounts.selectPage(page(input), filtered(input, true));
        return PageUtil.convert2PageResult(page, projectAccount(page.getRecords(), false));
    }

    /** 岗位绩效与工龄奖筛选 -> 逐列核权并下推计数、排序与分页。 */
    private LambdaQueryWrapper<PerformanceRuleEntity> filtered(PerformanceRuleQueryDTO input) {
        // 业务操作和条件权限独立复核。
        require(RULE, "query");
        var query = Wrappers.lambdaQuery(PerformanceRuleEntity.class);
        if (input.getKeyword() != null && !input.getKeyword().isBlank()) {
            // 关键字仅模糊匹配已授权的岗位。
            permit(fields.canView(RULE, "position"));
            query.like(PerformanceRuleEntity::getPosition, input.getKeyword().strip());
        }
        if (input.getKind() != null && !input.getKind().isBlank()) {
            // 类型筛选不能透露无权分类。
            permit(fields.canView(RULE, "kind"));
            query.eq(PerformanceRuleEntity::getKind, input.getKind());
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            // 受控状态筛选。
            permit(fields.canView(RULE, "status"));
            query.eq(PerformanceRuleEntity::getStatus, input.getStatus());
        }

        // 动态条件与固定列条件必须在分页前求交集。
        design.restrict(query, RULE, input.getExtensionFilter());
        PageUtil.applyHeaders(input, query, Map.ofEntries(
                Map.entry("kind", PerformanceRuleEntity::getKind),
                Map.entry("position", PerformanceRuleEntity::getPosition),
                Map.entry("grade", PerformanceRuleEntity::getGrade),
                Map.entry("minHours", PerformanceRuleEntity::getMinHours),
                Map.entry("maxHours", PerformanceRuleEntity::getMaxHours),
                Map.entry("baseAmount", PerformanceRuleEntity::getBaseAmount),
                Map.entry("firstMoney", PerformanceRuleEntity::getFirstMoney),
                Map.entry("nextMoney", PerformanceRuleEntity::getNextMoney),
                Map.entry("status", PerformanceRuleEntity::getStatus),
                Map.entry("remark", PerformanceRuleEntity::getRemark),
                Map.entry("createTime", PerformanceRuleEntity::getCreateTime),
                Map.entry("enabled", PerformanceRuleEntity::getEnabled)),
                Map.of("status", "CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核' WHEN 'CLOSED' THEN '已关单' WHEN 'RELEASED' THEN '已恢复' WHEN 'VOID' THEN '已删除' END",
                        "kind", "CASE kind WHEN 'POSITION' THEN '岗位绩效' WHEN 'TENURE' THEN '工龄奖' WHEN 'TASK' THEN '节点绩效' WHEN 'BONUS' THEN '额外奖励' END"))
                .orderByDesc(PerformanceRuleEntity::getCreateTime, PerformanceRuleEntity::getId);
        // 最后注入范围。
        return query;
    }

    /** 先组装当前页 -> 批量回显人员及动态字段。 */
    private List<PerformanceRuleVO> projectRule(List<PerformanceRuleEntity> rows, boolean detail) {
        // 空页没有需要回查的人员和任务。
        if (rows.isEmpty()) return List.of();

        // 对外模型与持久层实体分离，原始字段另经 FieldAccess 输出过滤。
        var result = rows.stream().map(row -> {
            var vo = new PerformanceRuleVO();
            BeanUtils.copyProperties(row, vo);

            return vo;
        }).toList();
        // 使用公共审计姓名和动态列投影，禁止向列表返回人员主键。
        users.fillAuditNames(result, RULE, detail);
        design.fill(RULE, result);
        return result;
    }

    /** 复核岗位绩效与工龄奖查询 -> 返回受控分页。 */
    @Transactional(readOnly = true)
    public PageResult<PerformanceRuleVO> queryPageRule(PerformanceRuleQueryDTO input) {
        // 业务筛选和列排序均在数据库执行。
        var page = rules.selectPage(page(input), filtered(input));
        return PageUtil.convert2PageResult(page, projectRule(page.getRecords(), false));
    }

    /** 核验原单 -> 返回有权查看的单条记录。 */
    @Transactional(readOnly = true)
    public PerformanceRuleVO queryDetailRule(Long id) {
        // 不通过主键快捷查询绕过范围。
        require(RULE, "query");
        var query = Wrappers.lambdaQuery(PerformanceRuleEntity.class).eq(PerformanceRuleEntity::getId, id);
        var row = rules.selectOne(query);
        check(row != null, EXPIRED);
        return projectRule(List.of(row), true).getFirst();
    }

    /** 验证原单和独立操作 -> 仅返回操作时间和动作。 */
    @Transactional(readOnly = true)
    public List<PerformanceHistoryVO> queryHistoryRule(Long id) {
        // 原单不可读时不查询日志。
        require(RULE, "history");
        queryDetailRule(id);
        return history(id, DataChangeLogBusinessTypeEnum.PERFORMANCE_RULE.getValue());
    }

    /** 岗位绩效与工龄奖全筛选结果 -> 检查上限 -> 翻译枚举并附加可见动态列。 */
    @Transactional(readOnly = true)
    public ExportData<PerformanceRuleExcelVO> exportRule(PerformanceRuleQueryDTO input) {
        // 仅导出可见业务记录。
        require(RULE, "export");
        var page = rules.selectPage(new Page<>(1, EXPORT_LIMIT + 1), filtered(input));
        check(page.getTotal() > 0 && page.getTotal() <= EXPORT_LIMIT && page.getTotal() == page.getRecords().size(),
                "请将导出范围限定在 1 至 1000 行");
        // 转换中文枚举并用姓名替代人员键。
        var visible = projectRule(page.getRecords(), false);
        var fixed = visible.stream().map(row -> {
            var cell = new PerformanceRuleExcelVO();
            BeanUtils.copyProperties(row, cell);
            cell.setStatus(PerformanceStatus.valueOf(row.getStatus()).getDesc());
            cell.setKind(PerformanceKind.valueOf(row.getKind()).getDesc());
            cell.setEnabled(row.getEnabled() ? "是" : "否");
            return cell;
        }).toList();
        // 扩展数据按固定列的记录顺序输出。
        return new ExportData<>(fixed, columns(RULE, visible.stream().map(PerformanceRuleVO::getExtensions).toList()));
    }

    /** 绩效与额外奖励筛选 -> 逐列核权并下推计数、排序与分页。 */
    private LambdaQueryWrapper<PerformanceAccountEntity> filtered(PerformanceAccountQueryDTO input, boolean deleted) {
        // 业务操作和条件权限独立复核。
        require(ACCOUNT, "query");
        var query = Wrappers.lambdaQuery(PerformanceAccountEntity.class);
        if (input.getKeyword() != null && !input.getKeyword().isBlank()) {
            // 关键字仅模糊匹配已授权的核算单号。
            permit(fields.canView(ACCOUNT, "number"));
            query.like(PerformanceAccountEntity::getNumber, input.getKeyword().strip());
        }
        if (input.getKind() != null && !input.getKind().isBlank()) {
            // 类型筛选不能透露无权分类。
            permit(fields.canView(ACCOUNT, "kind"));
            query.eq(PerformanceAccountEntity::getKind, input.getKind());
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            // 受控状态筛选。
            permit(fields.canView(ACCOUNT, "status"));
            query.eq(PerformanceAccountEntity::getStatus, input.getStatus());
        }

        if (input.getPeriod() != null && !input.getPeriod().isBlank()) {
            // 只按授权月份查询。
            permit(fields.canView(ACCOUNT, "period"));
            query.eq(PerformanceAccountEntity::getPeriod, input.getPeriod());
        }
        if (input.getBonusTerm() != null) {
            // 节点单无期次，查询期次时仅返回对应的额外奖励。
            permit(fields.canView(ACCOUNT, "bonusTerm"));
            query.eq(PerformanceAccountEntity::getBonusTerm, input.getBonusTerm());
        }
        // 删除日志与普通查询、导出不能互通。
        if (deleted) query.eq(PerformanceAccountEntity::getStatus, VOID.name());
        else query.ne(PerformanceAccountEntity::getStatus, VOID.name());

        // 动态条件与固定列条件必须在分页前求交集。
        design.restrict(query, ACCOUNT, input.getExtensionFilter());
        PageUtil.applyHeaders(input, query, Map.ofEntries(
                Map.entry("number", PerformanceAccountEntity::getNumber),
                Map.entry("kind", PerformanceAccountEntity::getKind),
                Map.entry("period", PerformanceAccountEntity::getPeriod),
                Map.entry("bonusTerm", PerformanceAccountEntity::getBonusTerm),
                Map.entry("actualAmount", PerformanceAccountEntity::getActualAmount),
                Map.entry("status", PerformanceAccountEntity::getStatus),
                Map.entry("remark", PerformanceAccountEntity::getRemark),
                Map.entry("createTime", PerformanceAccountEntity::getCreateTime),
                Map.entry("productionNo", PerformanceAccountEntity::getProductionNo),
                Map.entry("adjustRate", PerformanceAccountEntity::getAdjustRate),
                Map.entry("completedAt", PerformanceAccountEntity::getCompletedAt)),
                Map.of("status", "CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核' WHEN 'CLOSED' THEN '已关单' WHEN 'RELEASED' THEN '已恢复' WHEN 'VOID' THEN '已删除' END",
                        "kind", "CASE kind WHEN 'POSITION' THEN '岗位绩效' WHEN 'TENURE' THEN '工龄奖' WHEN 'TASK' THEN '节点绩效' WHEN 'BONUS' THEN '额外奖励' END"))
                .orderByDesc(PerformanceAccountEntity::getCreateTime, PerformanceAccountEntity::getId);
        // 最后注入范围。
        return visible(query);
    }

    /** 先组装当前页 -> 批量回显人员及动态字段。 */
    private List<PerformanceAccountVO> projectAccount(List<PerformanceAccountEntity> rows, boolean detail) {
        // 空页没有需要回查的人员和任务。
        if (rows.isEmpty()) return List.of();

        // 员工姓名不使用系统用户标识。
        var ids = rows.stream().map(PerformanceAccountEntity::getEmployeeId).filter(Objects::nonNull).distinct().toList();
        var names = ids.isEmpty() ? Map.<Long,String>of() : staff.employeeNames(ids, false);
        // 任务号仅按本页已授权来源批量回查。
        var taskIds = rows.stream().map(PerformanceAccountEntity::getTaskId).filter(Objects::nonNull).toList();
        var taskNumbers = taskIds.isEmpty() ? Map.<Long,String>of() : taskDao.selectList(Wrappers.lambdaQuery(OrderTaskEntity.class)
                .select(OrderTaskEntity::getId, OrderTaskEntity::getNumber).in(OrderTaskEntity::getId, taskIds))
                .stream().collect(Collectors.toMap(OrderTaskEntity::getId, OrderTaskEntity::getNumber));

        // 对外模型与持久层实体分离，原始字段另经 FieldAccess 输出过滤。
        var result = rows.stream().map(row -> {
            var vo = new PerformanceAccountVO();
            BeanUtils.copyProperties(row, vo);

            // 审批前保留来源员工、任务，展示仅使用可见名称。
            if (row.getEmployeeId() != null) vo.setEmployeeName(names.get(row.getEmployeeId()));
            if (row.getTaskId() != null) vo.setTaskNumber(taskNumbers.get(row.getTaskId()));

            return vo;
        }).toList();
        // 使用公共审计姓名和动态列投影，禁止向列表返回人员主键。
        users.fillAuditNames(result, ACCOUNT, detail);
        design.fill(ACCOUNT, result);
        return result;
    }

    /** 复核绩效与额外奖励查询 -> 返回受控分页。 */
    @Transactional(readOnly = true)
    public PageResult<PerformanceAccountVO> queryPageAccount(PerformanceAccountQueryDTO input) {
        // 业务筛选和列排序均在数据库执行。
        var page = accounts.selectPage(page(input), filtered(input, false));
        return PageUtil.convert2PageResult(page, projectAccount(page.getRecords(), false));
    }

    /** 核验原单 -> 返回有权查看的单条记录。 */
    @Transactional(readOnly = true)
    public PerformanceAccountVO queryDetailAccount(Long id) {
        // 不通过主键快捷查询绕过范围。
        require(ACCOUNT, "query");
        var query = Wrappers.lambdaQuery(PerformanceAccountEntity.class).eq(PerformanceAccountEntity::getId, id);
        query.ne(PerformanceAccountEntity::getStatus, VOID.name());
        var row = accounts.selectOne(visible(query));
        check(row != null, EXPIRED);
        return projectAccount(List.of(row), true).getFirst();
    }

    /** 验证原单和独立操作 -> 仅返回操作时间和动作。 */
    @Transactional(readOnly = true)
    public List<PerformanceHistoryVO> queryHistoryAccount(Long id) {
        // 原单不可读时不查询日志。
        require(ACCOUNT, "history");
        queryDetailAccount(id);
        return history(id, DataChangeLogBusinessTypeEnum.PERFORMANCE_ACCOUNT.getValue());
    }

    /** 绩效与额外奖励全筛选结果 -> 检查上限 -> 翻译枚举并附加可见动态列。 */
    @Transactional(readOnly = true)
    public ExportData<PerformanceAccountExcelVO> exportAccount(PerformanceAccountQueryDTO input) {
        // 仅导出可见业务记录。
        require(ACCOUNT, "export");
        var page = accounts.selectPage(new Page<>(1, EXPORT_LIMIT + 1), filtered(input, false));
        check(page.getTotal() > 0 && page.getTotal() <= EXPORT_LIMIT && page.getTotal() == page.getRecords().size(),
                "请将导出范围限定在 1 至 1000 行");
        // 转换中文枚举并用姓名替代人员键。
        var visible = projectAccount(page.getRecords(), false);
        var fixed = visible.stream().map(row -> {
            var cell = new PerformanceAccountExcelVO();
            BeanUtils.copyProperties(row, cell);
            cell.setStatus(PerformanceStatus.valueOf(row.getStatus()).getDesc());
            cell.setKind(PerformanceKind.valueOf(row.getKind()).getDesc());
            if (row.getIncludeTenure() != null) cell.setIncludeTenure(row.getIncludeTenure() ? "是" : "否");
            return cell;
        }).toList();
        // 扩展数据按固定列的记录顺序输出。
        return new ExportData<>(fixed, columns(ACCOUNT, visible.stream().map(PerformanceAccountVO::getExtensions).toList()));
    }

    /** 按原版本检查草稿 -> 合并规则写入列 -> 校验金额和区间。 */
    static void validateRule(PerformanceRuleEntity row) {
        // 工龄与岗位的参数不得混填。
        check(row.getPosition() != null && !row.getPosition().isBlank() && row.getEnabled() != null, "请填写岗位并指定启用状态");
        row.setPosition(row.getPosition().strip());
        if (POSITION.equalsValue(row.getKind())) {
            check(row.getGrade() != null && !row.getGrade().isBlank() && row.getMinHours() != null
                    && row.getMaxHours() != null && row.getBaseAmount() != null, "请填写等级、工时上下限和绩效基数");
            check(row.getFirstMoney() == null && row.getNextMoney() == null
                    && row.getMinHours().compareTo(row.getMaxHours()) <= 0, "岗位绩效须按工时从低到高填写，不能同时设置工龄奖");
            row.setGrade(row.getGrade().strip());
        } else {
            check(TENURE.equalsValue(row.getKind()) && row.getFirstMoney() != null && row.getNextMoney() != null,
                    "请填写工龄奖首年金额与逐年增量");
            check(row.getGrade() == null && row.getMinHours() == null && row.getMaxHours() == null && row.getBaseAmount() == null,
                    "工龄奖不能同时设置绩效等级、工时或基数");
        }
    }

    /** 读当前规则 -> 对照版本与前置状态，已变更或不存在均拒绝。 */
    private PerformanceRuleEntity currentRule(Long id, Integer version, PerformanceStatus state) {
        // 规则公司共享，无个人或部门范围。
        check(id != null && version != null, EXPIRED);
        var row = rules.selectOne(Wrappers.lambdaQuery(PerformanceRuleEntity.class)
                .eq(PerformanceRuleEntity::getId, id).last("FOR UPDATE"));
        check(row != null && version.equals(row.getVersion()) && state.equalsValue(row.getStatus()), EXPIRED);
        return row;
    }

    /** 创建未审核规则 -> 动态字段同事务校验并保存。 */
    public Long createRule(PerformanceRuleDTO input) {
        // 禁止通过新增覆盖已有规则。
        require(RULE, "add");
        check(input.getId() == null && input.getVersion() == null, "新建不能传入旧记录主键或版本");
        return saveRule(input, null);
    }

    /** 锁定草稿并校验修改权 -> 合并授权字段。 */
    public Long updateRule(PerformanceRuleDTO input) {
        // 原规则类型不可改变。
        require(RULE, "update");
        check(!input.supplied().contains("kind"), "规则类型创建后不能更换");
        return saveRule(input, currentRule(input.getId(), input.getVersion(), DRAFT));
    }

    /** 合并授权字段 -> 校验公司必填 -> 写规则、扩展及审计事件。 */
    private Long saveRule(PerformanceRuleDTO input, PerformanceRuleEntity old) {
        // 在独立对象上应用增量，避免污染审计和原值比较。
        var row = new PerformanceRuleEntity();
        if (old == null) {
            row.setVersion(0);
            row.setStatus(DRAFT.name());
        } else BeanUtils.copyProperties(old, row);
        merge(RULE, input, row, input.supplied(), old == null);
        validateRule(row);
        design.validateRequired(RULE, row, old);
        RequestUtil.verifyCurrentSession();
        if (old == null) {
            // 主键由框架分配。
            check(rules.insert(row) == 1, EXPIRED);
            design.save(RULE, row.getId(), input.getExtensions(), true);
            audit(DataChangeLogBusinessTypeEnum.PERFORMANCE_RULE_VALUE, row.getId(), row.getVersion(), row.getStatus(), "新增绩效规则");
        } else {
            // 无变化不增加版本。
            boolean dynamic = design.save(RULE, row.getId(), input.getExtensions(), false);
            check(dynamic || !row.equals(old), "请提交实际变更");
            writeRule(row, DRAFT, "修改绩效规则");
        }
        return row.getId();
    }

    /** 定位旧状态 -> 框架乐观锁成功后记录规则版本。 */
    private Long writeRule(PerformanceRuleEntity row, PerformanceStatus previous, String action) {
        // 修改前重新检查登录会话。
        RequestUtil.verifyCurrentSession();
        check(rules.update(row, Wrappers.lambdaUpdate(PerformanceRuleEntity.class)
                .eq(PerformanceRuleEntity::getId, row.getId()).eq(PerformanceRuleEntity::getStatus, previous.name())) == 1, EXPIRED);
        audit(DataChangeLogBusinessTypeEnum.PERFORMANCE_RULE_VALUE, row.getId(), row.getVersion(), row.getStatus(), action);
        return row.getId();
    }

    /** 复核草稿 -> 校验规则 -> 冻结审核版。匹配顺序与旧端相同。 */
    public Long approveRule(PerformanceActionDTO input) {
        // 审核必须能读到本类型的全部计算字段。
        require(RULE, "approve");
        var row = currentRule(input.id(), input.version(), DRAFT);
        permit(canReadRule(PerformanceKind.valueOf(row.getKind())));
        validateRule(row);
        row.setStatus(APPROVED.name());
        row.setApprovedBy(RequestUtil.getRequestUserId());
        row.setApprovedAt(DateUtil.now());
        return writeRule(row, DRAFT, "审核绩效规则");
    }

    /** 撤审 -> 清空当前审核标记。已核算历史保留当时版本及金额。 */
    public Long unapproveRule(PerformanceActionDTO input) {
        // 草稿重新申请审核时将检查本规则版本。
        require(RULE, "unapprove");
        var row = currentRule(input.id(), input.version(), APPROVED);
        permit(canReadRule(PerformanceKind.valueOf(row.getKind())));
        row.setStatus(DRAFT.name());
        row.setApprovedAt(null);
        row.setApprovedBy(null);
        return writeRule(row, APPROVED, "撤审绩效规则");
    }

    /** 按岗位和类型 -> 筛选已审核启用规则 -> 按旧系统最小起点、最低基数、最早主键匹配。 */
    private PerformanceRuleEntity match(String position, BigDecimal hours) {
        // 工龄规则不使用工时。
        var kind = hours == null ? TENURE : POSITION;
        permit(canReadRule(kind));
        var query = Wrappers.lambdaQuery(PerformanceRuleEntity.class).eq(PerformanceRuleEntity::getPosition, position)
                .eq(PerformanceRuleEntity::getKind, kind.name()).eq(PerformanceRuleEntity::getStatus, APPROVED.name())
                .eq(PerformanceRuleEntity::getEnabled, true);
        if (hours != null) query.le(PerformanceRuleEntity::getMinHours, hours).ge(PerformanceRuleEntity::getMaxHours, hours)
                .orderByAsc(PerformanceRuleEntity::getMinHours, PerformanceRuleEntity::getBaseAmount);
        // 锁住命中的版本，避免计算中途撤审。
        var rule = rules.selectOne(query.orderByAsc(PerformanceRuleEntity::getId).last("LIMIT 1 FOR SHARE"));
        check(rule != null, "未匹配已审核启用的岗位规则，请核对岗位与工时");
        return rule;
    }

    /** 岗位基数乘订单比例保留六位 -> 乘调整比例后按分四舍五入。 */
    static BigDecimal actual(BigDecimal amount, BigDecimal classRate, BigDecimal adjustRate) {
        // 避免一次性合并舍入导致与旧端末位不一致。
        return amount.multiply(classRate).divide(FULL, 6, RoundingMode.HALF_UP)
                .multiply(adjustRate).divide(FULL, 2, RoundingMode.HALF_UP);
    }

    /** 按核算月末和入职日算完整年数 -> 满一年才计首年金额，以后每年递增。 */
    static BigDecimal tenure(PerformanceRuleEntity rule, int years) {
        // 未满一年按零处理。
        return years < 1 ? BigDecimal.ZERO : rule.getFirstMoney().add(rule.getNextMoney().multiply(BigDecimal.valueOf(years - 1L)));
    }

    /** 仅累加已设置金额 -> 空值不贡献金额。 */
    private static BigDecimal sum(BigDecimal... values) {
        // 全程使用十进制。
        return Arrays.stream(values).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 计算明确金额的奖金合计 -> 扣除社保、水电、减款。天数和餐次不推算金额。 */
    static BigDecimal bonus(PerformanceAccountEntity row) {
        // 有扣款时净额可以为负。
        return sum(row.getTenureAmount(), row.getTechnicalAward(), row.getResponsibilityBonus(),
                row.getPerformanceBonus(), row.getOtherAddPrice())
                .subtract(sum(row.getWaterElec(), row.getOtherReducePrice(), row.getSocialSecurity()));
    }

    /** 复核任务原始管理范围 -> 复核生产单和当前完成状态 -> 返回已授权节点。 */
    private OrderTaskEntity source(Long taskId, Integer version, boolean active) {
        // 来源查询权不能由个人承办例外替代。
        permit(canTask());
        check(taskId != null && tasks.extensionIds(List.of(taskId)).contains(taskId), EXPIRED);
        var task = taskDao.selectOne(scopes.query(Wrappers.lambdaQuery(OrderTaskEntity.class)
                        .eq(OrderTaskEntity::getId, taskId).eq(OrderTaskEntity::getStatus, "COMPLETED")
                        .isNotNull(OrderTaskEntity::getMilestoneId).isNotNull(OrderTaskEntity::getCompletedAt)
                        .eq(version != null, OrderTaskEntity::getVersion, version),
                DataScopeTypeEnum.ORDER_TASK, OrderTaskEntity::getDepartmentId));
        check(task != null, EXPIRED);
        // 仅新占用与审核要求生产单还处于可核算状态。撤审、释放可处理已结束订单。
        // 以生产单为转单锁，避免撤审与生成同时发生。
        var order = accounts.lockOrder(task.getProductionId(), active, resolver.resolve(DataScopeTypeEnum.PRODUCTION_ORDER));
        check(order != null, "生产单已变化，请刷新后核对");
        return task;
    }

    /** 查订单实际用款 -> 限定唯一款号 -> 按授权与启用状态读取生产工时。 */
    private void bindItem(Long orderId, PerformanceAccountEntity row) {
        // 多款订单无法无歧义地按一个节点匹配一个岗位工时。
        permit(canHours());
        var ids = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class).select(OrderLineEntity::getItemId)
                        .eq(OrderLineEntity::getOrderId, orderId))
                .stream().map(OrderLineEntity::getItemId).distinct().toList();
        check(ids.size() == 1 && ids.getFirst() != null, "节点绩效需要生产订单明确关联唯一款号");
        // 原始款号范围和状态由服务器复核。
        var minutes = accounts.lockMinutes(ids.getFirst(), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM));
        check(minutes != null && minutes.signum() > 0, "款号不可用或生产工时缺失");
        // 规则以小时定义，来源按分钟记录，以四位小数匹配闭区间。
        row.setItemId(ids.getFirst());
        row.setHours(minutes.divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP));
    }

    /** 工龄奖或节点绩效 -> 查在职员工岗位；普通额外奖励不要求岗位。 */
    private String position(Long employeeId) {
        // 按员工主键查岗位，不猜测系统账号的关联。
        var value = staff.employeePositions(List.of(employeeId), true).get(employeeId);
        check(value != null && !value.isBlank(), "请确认员工岗位及其查看权限");
        return value.strip();
    }

    /** 计算岗位或工龄 -> 记录来源规则与版本 -> 写入实得金额。 */
    private void calculate(PerformanceAccountEntity row, OrderTaskEntity task) {
        // 只计算授权来源，历史草稿的金额变化须在编辑时显式保存。
        var employee = row.getEmployeeId();
        check(employee != null && row.getPeriod() != null, "请选择员工和核算月份");
        permit(sourceGranted("personnel:employee:query", EMPLOYEE_ROUTE)
                && fields.canView(ACCOUNT, "employeeId") && fields.canView(ACCOUNT, "period"));
        check(staff.employeeNames(List.of(employee), true).containsKey(employee), "员工已失效或不在授权范围");
        PerformanceRuleEntity rule = null;
        if (task != null) {
            // 订单比例需明确填写，调整比例生成默认 100%。
            check(row.getClassRate() != null && row.getAdjustRate() != null, "请核对订单类别比例和调整比例");
            bindItem(task.getProductionId(), row);
            row.setPosition(position(employee));
            rule = match(row.getPosition(), row.getHours());
            row.setGrade(rule.getGrade());
            row.setBaseAmount(rule.getBaseAmount());
            row.setActualAmount(actual(rule.getBaseAmount(), row.getClassRate(), row.getAdjustRate()));
        } else {
            // 每次先清除可选工龄项，避免取消勾选后保留上次的金额。
            row.setTenureYears(null);
            row.setTenureAmount(null);
            row.setPosition(null);
            if (Boolean.TRUE.equals(row.getIncludeTenure())) {
                // 以工资月最后一日为工龄截止日，禁止预支入职前的工龄奖。
                var hire = staff.employeeHireDates(List.of(employee), true).get(employee);
                var end = YearMonth.parse(row.getPeriod()).atEndOfMonth();
                check(hire != null && !hire.isAfter(end), "请检查员工入职日期和核算月份");
                row.setPosition(position(employee));
                rule = match(row.getPosition(), null);
                row.setTenureYears(Math.toIntExact(ChronoUnit.YEARS.between(hire, end)));
                row.setTenureAmount(tenure(rule, row.getTenureYears()));
            }
            row.setActualAmount(bonus(row));
        }
        // 两类来源都保存命中版本，不追改已审核的工资。
        row.setRuleId(rule == null ? null : rule.getId());
        row.setRuleVersion(rule == null ? null : rule.getVersion());
    }

    /** 取当前建档部门 -> 数据范围不允许时禁止生成。 */
    private Long department() {
        // 自建记录的创建人由框架填充，不能自选部门。
        var department = RequestUtil.getRequestUser().getDepartmentId();
        check(department != null, "请先设置建档部门");
        var scope = resolver.resolve(DataScopeTypeEnum.PERFORMANCE_ACCOUNT);
        permit(switch (scope.kind()) {
            case SELF, ALL, SELF_OR_DEPARTMENTS -> true;
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            default -> false;
        });
        return department;
    }

    /**
     * 对同一批的员工、来源任务或核算单按稳定主键顺序加锁，降低反向选择产生的锁冲突。
     * 执行流程：检查定位 -> 排序后逐行调用原动作，异常交外层事务回滚 -> 按请求顺序还原主键。
     */
    static <T> List<String> submitBatch(List<T> rows, Function<T, Long> key, Function<T, Long> submit) {
        // 缺少员工或来源任务时禁止访问本批中其他数据。
        check(rows.stream().allMatch(row -> key.apply(row) != null), "请补全每行的员工或来源任务");
        // 行对象只用于还原响应顺序，不能使用可能相同的员工编号替代。
        var result = new IdentityHashMap<T, Long>();
        for (var row : rows.stream().sorted(Comparator.comparing(key)).toList()) {
            // 审计回调在整批提交后才生效。任意业务异常不得吞掉或跳过。
            result.put(row, submit.apply(row));
        }
        // 只记数量，不输出核算金额或员工身份。
        log.info("绩效核算 - 批量核对通过, 条数: {}", rows.size());
        // 各端约定主键均为字符串，小主键和大主键不能根据数值范围改变返回类型。
        return rows.stream().map(result::get).map(Object::toString).toList();
    }

    /** 校验批量登记权 -> 按员工顺序逐单核算，整批只建奖励草稿。 */
    public List<String> createBonusBatch(PerformanceAccountDTO.Batch input) {
        // 批量能力和原单笔授权缺一不可。
        require(ACCOUNT, "batchAdd");
        RequestUtil.requireOpenRoute("POST /openapi/performance/account");
        return submitBatch(input.rows(), PerformanceAccountDTO::getEmployeeId, this::createAccount);
    }

    /** 校验批量生成权 -> 逐单复核任务、员工、工时与规则版本 -> 建立节点占用。 */
    public List<String> generateBatch(PerformanceAccountDTO.Batch input) {
        // 外部应用还要有单笔生成、待核算及各业务来源授权。
        require(ACCOUNT, "batchGenerate");
        RequestUtil.requireOpenRoute("POST /openapi/performance/account/generations");
        return submitBatch(input.rows(), PerformanceAccountDTO::getTaskId, this::generateAccount);
    }

    /** 校验批量审核权 -> 逐单复核原状态、版本与工资月结占用 -> 只更新内部审批状态。 */
    public List<String> approveBatch(PerformanceActionDTO.Batch input) {
        // 单笔审核会重新检查来源、金额与规则更新，失败则整批回滚。
        require(ACCOUNT, "batchApprove");
        RequestUtil.requireOpenRoute("PUT /openapi/performance/account/approvals");
        return submitBatch(input.rows(), PerformanceActionDTO::id, this::approveAccount);
    }

    /** 新增额外奖励 -> 校验支持的列 -> 计算本期净额。 */
    public Long createAccount(PerformanceAccountDTO input) {
        // 仅额外奖励可自选月份。
        require(ACCOUNT, "add");
        check(input.getTaskVersion() == null && input.supplied().stream().allMatch(key -> BONUS_FIELDS.contains(key)
                || Set.of("employeeId", "period", "bonusTerm").contains(key)), "额外奖励不能填写节点字段");
        // 省略保留旧客户端行为，显式清空无效。
        check(!input.supplied().contains("bonusTerm") || input.getBonusTerm() != null, "奖励期次必须为正整数");
        return create(input, false, null);
    }

    /** 加锁待结任务 -> 计算岗位绩效 -> 占用该节点。 */
    public Long generateAccount(PerformanceAccountDTO input) {
        // 不接受客户端计算金额或额外补贴。
        require(ACCOUNT, "generate");
        require(ACCOUNT, "pending");
        RequestUtil.requireOpenRoute("GET /openapi/performance/account/pending");
        check(input.getTaskVersion() != null && Set.of("taskId", "employeeId", "classRate", "adjustRate", "remark")
                .containsAll(input.supplied()), "请指定待结任务和版本，不能夹带其他奖励");
        return create(input, false, source(input.getTaskId(), input.getTaskVersion(), true));
    }

    /** 仅对待结任务关单 -> 保留原因和版本，不产生工资。 */
    public Long closeAccount(PerformanceAccountDTO input) {
        // 关单不需要选择员工和岗位。
        require(ACCOUNT, "close");
        require(ACCOUNT, "pending");
        RequestUtil.requireOpenRoute("GET /openapi/performance/account/pending");
        check(input.getTaskVersion() != null && input.getCloseReason() != null && !input.getCloseReason().isBlank()
                && Set.of("taskId", "closeReason").containsAll(input.supplied()), "请指定待结任务、版本及关单原因");
        return create(input, true, source(input.getTaskId(), input.getTaskVersion(), true));
    }

    /** 根据入口设置类型及状态 -> 计算并校验动态字段 -> 新记录入库 -> 记录操作。 */
    private Long create(PerformanceAccountDTO input, boolean close, OrderTaskEntity task) {
        // 不允许指定旧单主键和版本。
        check(input.getId() == null && input.getVersion() == null, "新建不能指定已有核算单");
        var row = new PerformanceAccountEntity();
        merge(ACCOUNT, input, row, input.supplied(), true);
        row.setKind(task == null ? BONUS.name() : TASK.name());
        row.setDepartmentId(department());
        row.setVersion(0);
        row.setStatus(close ? CLOSED.name() : DRAFT.name());
        if (task != null) {
            // 任务主键由受控来源复核，月份取完成日。
            row.setProductionNo(task.getProductionNo());
            row.setCompletedAt(task.getCompletedAt());
            row.setPeriod(YearMonth.from(task.getCompletedAt()).toString());
            if (!close && !input.supplied().contains("adjustRate")) row.setAdjustRate(FULL);
            check(!accounts.exists(Wrappers.lambdaQuery(PerformanceAccountEntity.class)
                    .eq(PerformanceAccountEntity::getTaskId, task.getId())
                    .notIn(PerformanceAccountEntity::getStatus, VOID.name(), RELEASED.name())), "该任务当前不可核算，请刷新待结列表");
        }
        // 奖励单兼容旧客户端。任务单的月份来自任务，不分奖励期次。
        if (task == null && row.getBonusTerm() == null) row.setBonusTerm(FIRST_TERM);
        // 关单记录没有员工，不能参与月结。
        if (!close) calculate(row, task);
        if (task == null) {
            // 计算已锁定有权员工。按全部占用检查，不能靠记录范围之外的单据重复登记，不暴露原记录。
            check(!accounts.exists(Wrappers.lambdaQuery(PerformanceAccountEntity.class)
                    .eq(PerformanceAccountEntity::getEmployeeId, row.getEmployeeId())
                    .eq(PerformanceAccountEntity::getPeriod, row.getPeriod())
                    .eq(PerformanceAccountEntity::getBonusTerm, row.getBonusTerm())
                    .eq(PerformanceAccountEntity::getKind, BONUS.name())
                    .ne(PerformanceAccountEntity::getStatus, VOID.name())), "该员工本月本期已有奖励，请核对月份与期次");
        }
        design.validateRequired(ACCOUNT, row, null);
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.PERFORMANCE_ACCOUNT));
        check(accounts.insert(row) == 1, EXPIRED);
        design.save(ACCOUNT, row.getId(), input.getExtensions(), true);
        audit(DataChangeLogBusinessTypeEnum.PERFORMANCE_ACCOUNT_VALUE, row.getId(), row.getVersion(), row.getStatus(),
                close ? "关闭待结节点" : task == null ? "新增额外奖励" : "生成节点绩效");
        return row.getId();
    }

    /** 原范围和前置状态 -> 核验版本，不允许依靠原始主键更新。 */
    private PerformanceAccountEntity current(Long id, Integer version, PerformanceStatus expected) {
        // 之后由带状态和版本的条件更新兜底，避免按相反顺序持有月结锁。
        check(id != null && version != null, EXPIRED);
        var row = accounts.selectOne(visible(Wrappers.lambdaQuery(PerformanceAccountEntity.class)
                .eq(PerformanceAccountEntity::getId, id).eq(PerformanceAccountEntity::getStatus, expected.name())
                .eq(PerformanceAccountEntity::getVersion, version)));
        check(row != null, EXPIRED);
        return row;
    }

    /** 复核部门权限 -> 按旧版本和旧状态条件更新 -> 注册事务审计。 */
    private Long persist(PerformanceAccountEntity row, PerformanceStatus previous, String action) {
        // 插件管理版本条件与递增，禁止重复增量。
        RequestUtil.verifyCurrentSession();
        var wrapper = Wrappers.lambdaUpdate(PerformanceAccountEntity.class).eq(PerformanceAccountEntity::getId, row.getId())
                .eq(PerformanceAccountEntity::getStatus, previous.name());
        check(accounts.update(row, scopes.update(wrapper, DataScopeTypeEnum.PERFORMANCE_ACCOUNT,
                PerformanceAccountEntity::getDepartmentId)) == 1, EXPIRED);
        audit(DataChangeLogBusinessTypeEnum.PERFORMANCE_ACCOUNT_VALUE, row.getId(), row.getVersion(), row.getStatus(), action);
        return row.getId();
    }

    /** 仅草稿可改 -> 校验当前类型的写入列 -> 重算和保存扩展。 */
    public Long updateAccount(PerformanceAccountDTO input) {
        // 原始人员、月份和来源不能更换。
        require(ACCOUNT, "update");
        var old = current(input.getId(), input.getVersion(), DRAFT);
        var allowed = TASK.equalsValue(old.getKind()) ? Set.of("adjustRate", "remark") : BONUS_FIELDS;
        check(input.getTaskVersion() == null && allowed.containsAll(input.supplied()), "所选字段不能在本单修改");
        var row = new PerformanceAccountEntity();
        BeanUtils.copyProperties(old, row);
        merge(ACCOUNT, input, row, input.supplied(), false);
        // 只改动态字段仍遵守版本和业务状态。
        calculate(row, row.getTaskId() == null ? null : source(row.getTaskId(), null, true));
        design.validateRequired(ACCOUNT, row, old);
        boolean dynamic = design.save(ACCOUNT, row.getId(), input.getExtensions(), false);
        check(dynamic || !row.equals(old), "请提交实际变更");
        return persist(row, DRAFT, "修改核算草稿");
    }

    /** 来源、锁月和金额复查 -> 审核。 */
    public Long approveAccount(PerformanceActionDTO input) {
        // 重新计算后有差异必须回到草稿确认。
        require(ACCOUNT, "approve");
        permit(fields.canView(ACCOUNT, "actualAmount"));
        var row = current(input.id(), input.version(), DRAFT);
        var test = new PerformanceAccountEntity();
        BeanUtils.copyProperties(row, test);
        calculate(test, row.getTaskId() == null ? null : source(row.getTaskId(), null, true));
        check(sameCalculation(row, test), "核算来源或规则已变化，请先更新草稿");
        wages.getObject().requireOpen(row.getEmployeeId(), row.getPeriod());
        if (Boolean.TRUE.equals(row.getIncludeTenure())) {
            // 月结与审核共用员工锁，同月多期不能把月度工龄奖重复计入工资。
            check(!accounts.exists(Wrappers.lambdaQuery(PerformanceAccountEntity.class)
                    .eq(PerformanceAccountEntity::getEmployeeId, row.getEmployeeId())
                    .eq(PerformanceAccountEntity::getPeriod, row.getPeriod())
                    .eq(PerformanceAccountEntity::getIncludeTenure, true)
                    .eq(PerformanceAccountEntity::getStatus, APPROVED.name())), "本月工龄奖已计入其他期次，请取消重复计入");
        }
        // 只更新核算单，付款及工资过账仍由各自流程处理。
        row.setStatus(APPROVED.name());
        row.setApprovedAt(DateUtil.now());
        row.setApprovedBy(RequestUtil.getRequestUserId());
        return persist(row, DRAFT, "审核绩效与奖励");
    }

    /** 检查规则、款号、工龄与计算结果 -> 忽略无意义的小数末尾零。 */
    static boolean sameCalculation(PerformanceAccountEntity row, PerformanceAccountEntity test) {
        // 金额相同但来源版本不同仍应重新确认。
        return Objects.equals(row.getRuleId(), test.getRuleId()) && Objects.equals(row.getRuleVersion(), test.getRuleVersion())
                && Objects.equals(row.getItemId(), test.getItemId()) && Objects.equals(row.getTenureYears(), test.getTenureYears())
                && Objects.equals(row.getHours(), test.getHours()) && row.getActualAmount().compareTo(test.getActualAmount()) == 0;
    }

    /** 先核对月结占用 -> 已审核记录回草稿，移出工资候选。 */
    public Long unapproveAccount(PerformanceActionDTO input) {
        // 只作反向释放，不用当前规则覆盖历史核算值。
        require(ACCOUNT, "unapprove");
        permit(fields.canView(ACCOUNT, "actualAmount"));
        var row = current(input.id(), input.version(), APPROVED);
        if (row.getTaskId() != null) source(row.getTaskId(), null, false);
        wages.getObject().requireOpen(row.getEmployeeId(), row.getPeriod());
        row.setStatus(DRAFT.name());
        row.setApprovedBy(null);
        row.setApprovedAt(null);
        return persist(row, APPROVED, "撤审绩效与奖励");
    }

    /** 关闭的来源重新进入待结池 -> 保留旧关单记录以便核验。 */
    public Long reopenAccount(PerformanceActionDTO input) {
        // 不删除历史或修改生产域任务。
        require(ACCOUNT, "reopen");
        var row = current(input.id(), input.version(), CLOSED);
        source(row.getTaskId(), null, false);
        row.setStatus(RELEASED.name());
        return persist(row, CLOSED, "恢复待结节点");
    }

    /** 删除未审核核算单 -> 保留审计记录并释放任务或当月本期奖励唯一键。 */
    public Long removeAccount(PerformanceActionDTO input) {
        // 作废后的旧行只允许通过独立删除日志查询。
        require(ACCOUNT, "remove");
        var row = current(input.id(), input.version(), DRAFT);
        if (row.getTaskId() != null) source(row.getTaskId(), null, false);
        row.setStatus(VOID.name());
        return persist(row, DRAFT, "删除核算草稿");
    }

    /**
     * 仅工资结算调用。员工锁 -> 校验所有已审来源都在授权范围 -> 汇总净额。部分可见时拒绝而不少发。
     * @param employeeId 业务员工主键
     * @param month 工资月份
     * @param lock 结算时锁员工原档，离职不影响历史核对，试算时只读
     * @return 当前月份已审核绩效及额外奖励
     */
    public BigDecimal rewardTotal(Long employeeId, String month, boolean lock) {
        // 取数不能扩大月结操作者的原权限。
        require(ACCOUNT, "query");
        RequestUtil.requireOpenRoute(ACCOUNT_ROUTE);
        RequestUtil.requireOpenRoute(EMPLOYEE_ROUTE);
        permit(List.of("status", "employeeId", "period", "actualAmount").stream().allMatch(key -> fields.canView(ACCOUNT, key)));
        check((lock ? staff.lockHistoricalEmployeeNames(List.of(employeeId)) : staff.employeeNames(List.of(employeeId), false)).containsKey(employeeId), EXPIRED);
        // 范围外仅内部计数校验，不返回任何行或金额。
        var base = Wrappers.lambdaQuery(PerformanceAccountEntity.class).eq(PerformanceAccountEntity::getEmployeeId, employeeId)
                .eq(PerformanceAccountEntity::getPeriod, month).eq(PerformanceAccountEntity::getStatus, APPROVED.name());
        var total = accounts.selectCount(base.clone());
        var authorized = visible(base.orderByDesc(PerformanceAccountEntity::getCreateTime, PerformanceAccountEntity::getId));
        // 审核与撤审均先锁员工，已持有同一把锁，不再反向锁定所有历史绩效。
        var rows = accounts.selectList(authorized);
        permit(total == rows.size());
        return rows.stream().map(PerformanceAccountEntity::getActualAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * 工资列表批量复核 -> 按月比较完整已审记录与有权记录 -> 排除不可核对的员工。
     * @param employeeIds 工资页需复核的业务员工
     * @param month 工资月份
     * @return 没有来源越界且当前可见的员工主键
     */
    @Transactional(readOnly = true)
    public Set<Long> rewardVisible(Collection<Long> employeeIds, String month) {
        // 来源不可见时不区分空金额和未授权金额。
        if (employeeIds.isEmpty() || month == null) return Set.of();
        return visiblePeriods(Map.of(month, new HashSet<>(employeeIds))).getOrDefault(month, Set.of());
    }

    /**
     * 管理端成本列表复核绩效。执行流程：排除非管理入口及代办 -> 按原单月份、员工联合复核。
     * @param periods 按工资月份去重的员工键
     * @return 已审绩效记录均在范围内的员工，按原月份分组
     */
    @Transactional(readOnly = true)
    public Map<String, Set<Long>> visibleRewardPeriods(Map<String, Set<Long>> periods) {
        // 不为开放应用提供批量核算入口。
        if (RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null) return Map.of();
        return visiblePeriods(periods);
    }

    /**
     * 核对工资引用的绩效记录。执行流程：限制真实员工范围 -> 比较完整已审记录与有权子集 ->
     * 仅剔除存在越界来源的员工与期间组合，其他组合保留。
     * @param periods 工资单月份及归属员工键
     * @return 已审绩效均可见的员工与月份，缺少必要权限时为空
     */
    private Map<String, Set<Long>> visiblePeriods(Map<String, Set<Long>> periods) {
        // 基于当前查询权限和开放授权交集复核，不能从工资推导无权的绩效资料。
        if (periods.isEmpty() || !sourceGranted("performance:account:query", ACCOUNT_ROUTE)
                || !sourceGranted("personnel:employee:query", EMPLOYEE_ROUTE)
                || !List.of("status", "employeeId", "period", "actualAmount").stream().allMatch(k -> fields.canView(ACCOUNT, k))) {
            return Map.of();
        }
        // 按员工、月份成对限定，避免越过工资页读取员工其他期间的核算记录。
        var visibleIds = staff.employeeNames(periods.values().stream().flatMap(Set::stream).distinct().toList(), false).keySet();
        // 使用本次核验的独立集合，避免修改调用方的工资归属分组。
        var result = new HashMap<String, Set<Long>>();
        periods.forEach((month, ids) -> {
            // 每月与真实可见员工求交，无权员工另一个月份的结果不能用于本月。
            var selected = new HashSet<>(ids);
            selected.retainAll(visibleIds);
            if (!selected.isEmpty()) result.put(month, selected);
        });
        if (result.isEmpty()) return Map.of();
        // 月份和对应员工放在同一组内，禁止跨月笛卡尔组合。
        var query = Wrappers.lambdaQuery(PerformanceAccountEntity.class)
                .select(PerformanceAccountEntity::getId, PerformanceAccountEntity::getEmployeeId, PerformanceAccountEntity::getPeriod)
                .eq(PerformanceAccountEntity::getStatus, APPROVED.name())
                .and(group -> result.forEach((month, ids) -> group.or(part -> part.eq(PerformanceAccountEntity::getPeriod, month)
                        .in(PerformanceAccountEntity::getEmployeeId, ids))));
        // 第一遍只查主键及归属，不读取任何奖励金额。
        var full = accounts.selectList(query.clone());
        // 第二次查询叠加任务、生产来源及正式数据范围。两次均不读取实际金额。
        var permitted = accounts.selectList(visible(query)).stream().map(PerformanceAccountEntity::getId).collect(Collectors.toSet());
        for (var row : full) {
            if (!permitted.contains(row.getId())) {
                // 对于多期奖励，只要一个期次不可读，当月该员工的绩效即不可核对。
                result.get(row.getPeriod()).remove(row.getEmployeeId());
            }
        }
        return result;
    }

}
