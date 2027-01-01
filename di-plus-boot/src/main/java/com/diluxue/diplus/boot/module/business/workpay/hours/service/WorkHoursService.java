package com.diluxue.diplus.boot.module.business.workpay.hours.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayItemDao;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.workpay.hours.constant.WorkHoursStatus;
import com.diluxue.diplus.boot.module.business.workpay.hours.dao.WorkHoursDao;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.WorkHoursAddDTO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.WorkHoursUpdateDTO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.query.WorkHoursQueryDTO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo.WorkHoursExcelVO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo.WorkHoursVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.YearMonth;
import java.util.Collection;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.transaction.annotation.Isolation;
import static com.diluxue.diplus.boot.module.business.workpay.hours.service.WorkHoursSources.granted;
import static com.diluxue.diplus.boot.module.business.workpay.hours.service.WorkHoursSources.require;
import static com.diluxue.diplus.boot.module.business.workpay.hours.service.WorkHoursRules.check;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 独立计时工单、审批状态及工资来源核对。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkHoursService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "workHours";
    private final WorkHoursDao dao;
    private final WorkHoursSources sources;
    private final WorkpayItemDao items;
    private final PersonnelService employees;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;

    /** 按建档部门和当前操作人确定本域范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.WORK_HOURS;
    /** 统一不可读、缺失和版本冲突提示，不回显工单或部门信息。 */
    private static final String CHANGED = "工单已变化或不在可用范围内，请重新查询";

    /** 业务入口只取当前真实身份拥有的动作。 */
    private static boolean allowed(String action) {
        return granted("workpay:hours:" + action);
    }

    /** 校验写权限及会话，锁等待后还会再次复核。 */
    private static void writable(String action) {
        require(allowed("query") && allowed(action));
        RequestUtil.verifyCurrentSession();
    }

    /** 建档时既要能填也要能读，未提交的可选值不会强制授权。 */
    private void creating(String key, Object value) {
        if (value != null) require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
    }

    /** 先约束上游，再按本域建档部门和创建人取交集。 */
    private LambdaQueryWrapper<WorkHoursEntity> scoped(LambdaQueryWrapper<WorkHoursEntity> query) {
        require(allowed("query"));
        var filtered = sources.limit(query);
        require(allowed("query") && fields.canView(RESOURCE, "employeeId"));
        return scopes.query(filtered, SCOPE, WorkHoursEntity::getDepartmentId, WorkHoursEntity::getCreateBy);
    }

    /** 受控单据的精确读取，主键不能跳过员工及上游范围。 */
    private WorkHoursEntity record(Long id, boolean lock) {
        var q = scoped(Wrappers.lambdaQuery(WorkHoursEntity.class).eq(WorkHoursEntity::getId, id));
        var row = dao.selectOne(q.last(lock, "FOR UPDATE"));
        check(row != null, CHANGED);
        return row;
    }

    /** 列表和导出使用同一筛选，先应用上游路由和权限再校验表头字段。 */
    private LambdaQueryWrapper<WorkHoursEntity> conditions(WorkHoursQueryDTO input) {
        var q = scoped(Wrappers.lambdaQuery(WorkHoursEntity.class));
        // 已有范围和动态列与固定查询在 SQL 层共同筛选。
        return design.restrict(input.toWrapper(q), RESOURCE, input.getExtensionFilter());
    }

    /** 返回本页的授权工单。 */
    @Transactional(readOnly = true)
    public PageResult<WorkHoursVO> queryPage(WorkHoursQueryDTO input) {
        var filter = conditions(input);
        Page<WorkHoursEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filter);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 详情与列表按相同范围解析员工，不能通过旧入口继续查看已撤权单据。 */
    @Transactional(readOnly = true)
    public WorkHoursVO queryDetail(Long id) {
        return views(List.of(record(id, false)), true).getFirst();
    }

    /** 合并人员显示名、审计人员和授权扩展，隐藏工时后起止时间和手填小时也须隐藏。 */
    private List<WorkHoursVO> views(List<WorkHoursEntity> rows, boolean detail) {
        var ids = rows.stream().map(WorkHoursEntity::getEmployeeId).distinct().toList();
        var names = ids.isEmpty() ? Map.<Long, String>of() : employees.employeeNames(ids, false);
        require(names.keySet().containsAll(ids));
        var result = BeanUtil.copyList(rows, WorkHoursVO.class);
        for (var value : result) {
            value.setEmployeeName(names.get(value.getEmployeeId()));
            if (value.getOperationId() != null) value.setOperationName(value.getTaskName());
            // 关闭工时后原始时段同样不可见，关闭单价或工时后金额不可反推。
            if (!fields.canView(RESOURCE, "hours")) {
                value.setManualHours(null);
                value.setStartTime(null);
                value.setEndTime(null);
            }
            // 合计和任一分项能推得另一分项，因此三项齐备授权后才可投影分项。
            if (!splitVisible()) {
                value.setRegularHours(null);
                value.setOvertimeHours(null);
            }
            if (!sources.sees(RESOURCE, "hours", "price")) value.setAmount(null);
        }
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 导出当前全量筛选并明确限制最大行数。 */
    @Transactional(readOnly = true)
    public WorkHoursExcelVO.Sheet exportRows(WorkHoursQueryDTO input) {
        // 导出操作、查询、表头和动态字段四项共同控制返回内容。
        require(allowed("export"));
        // 多取一条识别超限，禁止静默截断或只导出当前页。
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(input));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        // 固定字段由 ExcelUtil 依据字段目录再次裁剪，不输出来源主键和审计账号主键。
        var values = views(source, false);
        var rows = values.stream().map(value -> {
            // 原始状态编码仅用于服务端枚举转换。
            var row = BeanUtil.copy(value, WorkHoursExcelVO.class);
            row.setStatus(WorkHoursStatus.valueOf(value.getStatus()).getDesc());
            row.setWorkDate(Objects.toString(value.getWorkDate(), null));
            row.setQuantity(Objects.toString(value.getQuantity(), null));
            row.setManualHours(Objects.toString(value.getManualHours(), null));
            row.setRegularHours(Objects.toString(value.getRegularHours(), null));
            row.setOvertimeHours(Objects.toString(value.getOvertimeHours(), null));
            row.setHours(Objects.toString(value.getHours(), null));
            row.setPrice(Objects.toString(value.getPrice(), null));
            row.setAmount(Objects.toString(value.getAmount(), null));
            row.setCreateTime(Objects.toString(value.getCreateTime(), null));
            row.setUpdateTime(Objects.toString(value.getUpdateTime(), null));
            return row;
        }).toList();
        // 与列表完全一致的列顺序，统一解析人员与字典文字。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new WorkHoursExcelVO.Sheet(rows, columns);
    }

    /** 读取执行人的实际部门 -> 校验新增记录能在本人或部门范围内回读。 */
    private Long department() {
        // 新建归属只从当前可信身份取得。
        var id = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(SCOPE);
        require(id != null && id > 0 && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                || scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && scope.departmentIds().contains(id)));
        return id;
    }

    /** 计时分项须成对读取，查看合计仍可单独授权。 */
    private boolean splitVisible() {
        return sources.sees(RESOURCE, "hours", "regularHours", "overtimeHours");
    }

    /** 按实际出现的字段核对权限。省略分项保持原值，仅显式双空才清除。 */
    private void checkSplitEdit(WorkHoursUpdateDTO input, WorkHoursEntity old) {
        boolean regular = fields.submitted(input, "regularHours");
        boolean overtime = fields.submitted(input, "overtimeHours");
        if (regular || overtime) {
            require(splitVisible() && fields.canEdit(RESOURCE, "regularHours") && fields.canEdit(RESOURCE, "overtimeHours"));
            check(regular && overtime, "请同时提交正班小时和加班小时");
        }
        // 不能通过更改受限分项对应的总时长试探原值。普通备注更新不需要分项权。
        if (old.getRegularHours() != null && (fields.submitted(input, "manualHours")
                || fields.submitted(input, "startTime") || fields.submitted(input, "endTime"))) {
            require(splitVisible());
        }
    }

    /** 不允许隐藏核定工时后通过修改时段重算工资，也不允许撤销权限后继续按旧表单提交。 */
    private void evaluate(WorkHoursEntity row, boolean create) {
        sources.production(row, create);
        require(sources.sees(RESOURCE, "hours", "workDate", "employeeId", "taskName"));
        WorkHoursRules.calculate(row);
        sources.attendance(row);
    }

    /** 检查新增输入 -> 锁归属及生产来源 -> 保存工单、设计值和审计快照。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORK_HOURS_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增计时工单")
    public String create(WorkHoursAddDTO input) {
        writable("add");
        creating("employeeId", input.getEmployeeId());
        creating("workDate", input.getWorkDate());
        creating("dispatchId", input.getDispatchId());
        creating("planId", input.getPlanId());
        creating("operationId", input.getOperationId());
        creating("taskName", input.getTaskName());
        creating("quantity", input.getQuantity());
        creating("startTime", input.getStartTime());
        creating("endTime", input.getEndTime());
        creating("manualHours", input.getManualHours());
        creating("regularHours", input.getRegularHours());
        creating("overtimeHours", input.getOvertimeHours());
        creating("price", input.getPrice());
        creating("remark", input.getRemark());
        // 先固定归属与员工，号段按实际提交时生成。
        var row = BeanUtil.copy(input, WorkHoursEntity.class);
        row.setDepartmentId(department());
        row.setVersion(0);
        row.setDeleted(false);
        row.setStatus(WorkHoursStatus.DRAFT.name());
        sources.lockEmployee(row, false);
        evaluate(row, true);
        require(sources.sees(RESOURCE, "price", "amount"));
        if (input.getRegularHours() != null || input.getOvertimeHours() != null) {
            require(splitVisible() && fields.canEdit(RESOURCE + "Create", "regularHours")
                    && fields.canEdit(RESOURCE + "Create", "overtimeHours"));
        }
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.WORK_HOURS));
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        check(dao.insert(row) == 1, CHANGED);
        // 主档和扩展使用同一事务，任何校验失败均回滚。
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        log.info("新增计时工单，主键 {}", row.getId());
        return row.getId().toString();
    }

    /** 先查原范围和固定归属，再按员工、工单锁定并比对实际版本。 */
    private WorkHoursEntity locked(Long id, Integer version, boolean reverse) {
        var first = record(id, false);
        sources.lockEmployee(first, reverse);
        var row = record(id, true);
        check(row.getVersion().equals(version) && row.getEmployeeId().equals(first.getEmployeeId())
                && row.getWorkDate().equals(first.getWorkDate()), CHANGED);
        return row;
    }

    /** 校验原工单范围和状态 -> 增量合并 -> 仅更新显式变更与服务端计算结果。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORK_HOURS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改计时工单")
    public void update(WorkHoursUpdateDTO input) {
        writable("update");
        var old = locked(input.getId(), input.getVersion(), false);
        require(fields.canView(RESOURCE, "status"));
        check(WorkHoursStatus.DRAFT.equalsValue(old.getStatus()), "仅可修改计时工单草稿");
        checkSplitEdit(input, old);
        var merged = fields.merge(BeanUtil.copy(old, WorkHoursUpdateDTO.class), input);
        var row = BeanUtil.copy(old, WorkHoursEntity.class);
        // 防止手填改写派工、生产工序或用空件数取消关联。
        if (old.getPlanId() != null) check(!fields.submitted(input, "taskName"), "关联工序名称不可修改");
        else check(!fields.submitted(input, "quantity"), "独立计时不填写完成件数");
        if (fields.submitted(input, "price")) require(sources.sees(RESOURCE, "price", "amount"));
        row.setTaskName(merged.getTaskName());
        row.setQuantity(merged.getQuantity());
        row.setStartTime(merged.getStartTime());
        row.setEndTime(merged.getEndTime());
        row.setManualHours(merged.getManualHours());
        row.setRegularHours(merged.getRegularHours());
        row.setOvertimeHours(merged.getOvertimeHours());
        row.setPrice(merged.getPrice());
        row.setRemark(merged.getRemark());
        evaluate(row, false);
        // 生产来源核对可能收窄开放应用的可见范围，落库前再次复核。
        checkSplitEdit(input, old);
        design.validateRequired(RESOURCE, row, old);
        var patch = Wrappers.lambdaUpdate(WorkHoursEntity.class)
                .eq(WorkHoursEntity::getId, old.getId()).eq(WorkHoursEntity::getVersion, old.getVersion())
                .eq(WorkHoursEntity::getStatus, old.getStatus());
        patch.set(!Objects.equals(old.getTaskName(), row.getTaskName()),
                WorkHoursEntity::getTaskName, row.getTaskName());
        patch.set(!Objects.equals(old.getQuantity(), row.getQuantity()),
                WorkHoursEntity::getQuantity, row.getQuantity());
        patch.set(!Objects.equals(old.getStartTime(), row.getStartTime()),
                WorkHoursEntity::getStartTime, row.getStartTime());
        patch.set(!Objects.equals(old.getEndTime(), row.getEndTime()),
                WorkHoursEntity::getEndTime, row.getEndTime());
        patch.set(!same(old.getManualHours(), row.getManualHours()),
                WorkHoursEntity::getManualHours, row.getManualHours());
        patch.set(!same(old.getRegularHours(), row.getRegularHours()),
                WorkHoursEntity::getRegularHours, row.getRegularHours());
        patch.set(!same(old.getOvertimeHours(), row.getOvertimeHours()),
                WorkHoursEntity::getOvertimeHours, row.getOvertimeHours());
        patch.set(!same(old.getHours(), row.getHours()),
                WorkHoursEntity::getHours, row.getHours());
        patch.set(!same(old.getPrice(), row.getPrice()),
                WorkHoursEntity::getPrice, row.getPrice());
        patch.set(!same(old.getAmount(), row.getAmount()),
                WorkHoursEntity::getAmount, row.getAmount());
        patch.set(!Objects.equals(old.getRemark(), row.getRemark()),
                WorkHoursEntity::getRemark, row.getRemark());
        // 仅改动态值也占用版本，空更新不推进版本。
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        patch.set(WorkHoursEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new WorkHoursEntity(), scopes.update(patch, SCOPE,
                WorkHoursEntity::getDepartmentId, WorkHoursEntity::getCreateBy)) == 1, CHANGED);
        log.info("修改计时工单，主键 {}", old.getId());
    }

    /** 比较源值与重算值，数据库尾零不构成业务差异。 */
    private static boolean same(java.math.BigDecimal left, java.math.BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    /** 审核和财核复核真实生产来源，反向不可越过已占用工资，作废后保留历史记录。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORK_HOURS_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "计时工单状态变更")
    public void transition(WorkHoursUpdateDTO.Action input, String action) {
        writable(action);
        boolean reverse = Set.of("revoke", "unfinance", "void").contains(action);
        var row = locked(input.getId(), input.getVersion(), reverse);
        require(sources.sees(RESOURCE, "status", "number", "taskName", "hours"));
        if ("finance".equals(action) || "unfinance".equals(action)) require(sources.sees(RESOURCE, "price", "amount"));
        var next = WorkHoursRules.next(WorkHoursStatus.valueOf(row.getStatus()), action);
        if (reverse) {
            // 作废工资已释放 active_source_id，历史工单仍保留来源编号。
            check(items.occupied("TIMED", row.getId()) == null, "工单已有有效工资占用，请先处理工资单");
        } else {
            var value = BeanUtil.copy(row, WorkHoursEntity.class);
            evaluate(value, false);
            check(same(row.getHours(), value.getHours()) && same(row.getAmount(), value.getAmount()), CHANGED);
            design.validateRequired(RESOURCE, row, row);
        }
        var patch = Wrappers.lambdaUpdate(WorkHoursEntity.class).eq(WorkHoursEntity::getId, row.getId())
                .eq(WorkHoursEntity::getVersion, row.getVersion()).eq(WorkHoursEntity::getStatus, row.getStatus())
                .set(WorkHoursEntity::getStatus, next.name()).set(WorkHoursEntity::getVersion, row.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new WorkHoursEntity(), scopes.update(patch, SCOPE,
                WorkHoursEntity::getDepartmentId, WorkHoursEntity::getCreateBy)) == 1, CHANGED);
        log.info("计时工单状态变更，主键 {}，动作 {}", row.getId(), action);
    }

    /** 凭证查看要求同时可读实际工时、计时单价和核定金额，不能从工资推知受限字段。 */
    private boolean payAccess() {
        return allowed("query") && sources.sees(RESOURCE, "employeeId", "workDate", "number", "status",
                "taskName", "hours", "price", "amount");
    }

    /** 工资建单确认转入时检查独立授权。已经存在的工资不要求重授转入权限。 */
    public void requireTransfer() {
        require(granted("workpay:sheet:query") && allowed("pay") && payAccess());
    }

    /** 员工和自然月必填，仅返回与选单、工价核对有关的投影，分页避免固定条数截断。 */
    @Transactional(readOnly = true)
    public PageResult<WorkHoursVO> payable(WorkHoursQueryDTO input) {
        requireTransfer();
        require(sources.sees("workpaySheet", "employeeId", "month", "items", "kind", "sourceId", "processName", "quantity", "price"));
        check(input.getEmployeeId() != null && input.getMonth() != null && input.getStatus() == null,
                "请先选择工资归属和月份，计时工单须已财核");
        var q = conditions(input).eq(WorkHoursEntity::getStatus, WorkHoursStatus.FINANCED.name())
                .notExists("SELECT 1 FROM workpay_item i WHERE i.kind='TIMED' AND i.active_source_id=workpay_hours.id AND i.deleted=0")
                .select(WorkHoursEntity::getId, WorkHoursEntity::getNumber, WorkHoursEntity::getWorkDate, WorkHoursEntity::getTaskName,
                        WorkHoursEntity::getHours, WorkHoursEntity::getPrice, WorkHoursEntity::getAmount, WorkHoursEntity::getVersion);
        requireTransfer();
        Page<WorkHoursEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), q);
        return PageUtil.convert2PageResult(page, BeanUtil.copyList(page.getRecords(), WorkHoursVO.class));
    }

    /** 按本次实际工资来源取当前权限交集，不返回未授权或失效的工单。 */
    public Map<Long, WorkHoursEntity> paySources(Collection<Long> ids, boolean financed) {
        if (ids.isEmpty() || !payAccess()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/workpay/hours/{id}");
        var q = scoped(Wrappers.lambdaQuery(WorkHoursEntity.class)
                .in(WorkHoursEntity::getId, ids).eq(financed, WorkHoursEntity::getStatus, WorkHoursStatus.FINANCED.name())
                .select(WorkHoursEntity::getId));
        if (financed) {
            // 工资来源有唯一占用键。就在数据库内核对工价和金额，成本引用无需读出工资单价。
            q.select(WorkHoursEntity::getId, WorkHoursEntity::getEmployeeId, WorkHoursEntity::getWorkDate,
                    WorkHoursEntity::getNumber, WorkHoursEntity::getTaskName, WorkHoursEntity::getHours)
                    .exists("SELECT 1 FROM workpay_item i WHERE i.kind='TIMED' AND i.active_source_id=workpay_hours.id "
                            + "AND i.source_id=workpay_hours.id AND i.deleted=0 AND i.price=workpay_hours.price "
                            + "AND i.item_amount=workpay_hours.amount AND i.quantity=workpay_hours.hours");
        }
        if (!payAccess()) return Map.of();
        return dao.selectList(q).stream().collect(Collectors.toMap(WorkHoursEntity::getId, row -> row));
    }

    /** 以来源主键、真实工资归属和自然月锁定财核工单，不从旧工资行反推。 */
    public WorkHoursEntity paySource(Long id, Long employeeId, String month, boolean lock) {
        RequestUtil.requireOpenRoute("GET /openapi/workpay/hours/{id}");
        require(payAccess());
        var row = record(id, lock);
        require(payAccess());
        check(employeeId.equals(row.getEmployeeId()) && month.equals(YearMonth.from(row.getWorkDate()).toString())
                && WorkHoursStatus.FINANCED.equalsValue(row.getStatus()), "请选择该员工当月已财核的计时工单");
        return row;
    }

    /** 同员工同月手填 HOURS 与本域真实工单不能并行计薪。只校验占用，不输出工单信息。 */
    public void requireManualFree(Long employee, String month) {
        var period = YearMonth.parse(month);
        check(!dao.exists(Wrappers.lambdaQuery(WorkHoursEntity.class)
                .eq(WorkHoursEntity::getEmployeeId, employee).ne(WorkHoursEntity::getStatus, WorkHoursStatus.VOID.name())
                .between(WorkHoursEntity::getWorkDate, period.atDay(1), period.atEndOfMonth())),
                "该员工当月已有计时工单，请直接选取已财核工单");
    }

    /** 月结不能遗漏未确认、未转入或失去占用的有效工单。调用方已持有员工锁。 */
    public void requireSettled(Long employee, String month, Long sheet) {
        var period = YearMonth.parse(month);
        check(!dao.unsettled(employee, period.atDay(1), period.atEndOfMonth(), sheet),
                "该员工本月仍有未处理的计时工单，请核对财核和转入情况");
    }

    /** 工资按派工或质检计件前验证本员工同计划工序没有活动计时。 */
    public void requirePieceFree(Long id, boolean quality) {
        check(!dao.timed(id, quality), "该计划工序已有计时占用，请核对生产来源");
    }

    /** 上游逆向处理只核实际占用，不沿用查看范围过滤其他部门。 */
    public void requireProductionFree(Long id, boolean plan) {
        var q = Wrappers.lambdaQuery(WorkHoursEntity.class)
                .eq(plan, WorkHoursEntity::getPlanId, id).eq(!plan, WorkHoursEntity::getDispatchId, id)
                .ne(WorkHoursEntity::getStatus, WorkHoursStatus.VOID.name());
        check(!dao.exists(q), "已有有效计时工单，请先处理关联工单");
    }

    /** 动态文件、审批和引用会回到相同的工单可见范围。 */
    @Override
    public Set<PageModule> referenceModules() {
        return Set.of(PageModule.workHours);
    }

    /** 仅返回本次真实引用请求内的可见工单。 */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        require(module == PageModule.workHours && allowed("query"));
        employees.requireEmployeeReference();
        if (ids.isEmpty()) return List.of();
        return dao.selectList(scoped(Wrappers.lambdaQuery(WorkHoursEntity.class)
                        .select(WorkHoursEntity::getId).in(WorkHoursEntity::getId, ids)))
                .stream().map(WorkHoursEntity::getId).toList();
    }
}
