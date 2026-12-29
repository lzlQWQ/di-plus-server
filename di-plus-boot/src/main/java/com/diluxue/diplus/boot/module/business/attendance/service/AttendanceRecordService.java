package com.diluxue.diplus.boot.module.business.attendance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.attendance.constant.*;
import com.diluxue.diplus.boot.module.business.attendance.dao.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.vo.*;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.DayOfWeek;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;

/** 考勤与人事业务规则与事务边界。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttendanceRecordService extends ServiceImpl<AttendanceRecordDao, AttendanceRecordEntity> {
    /** 统一列表、详情及字段校验的授权资源。 */
    private static final String RESOURCE = "attendanceRecord";

    private final PageDesignService design;
    private final FieldAccess fields;
    private final UserService users;
    private final DataChangeLogService logs;

    /** 仅在已核对原单范围和日志查询权的详情读取最近二十次操作摘要。 */
    private List<String> history(Long id) {
        // 不读取操作人、原始快照及任何敏感业务值。
        var grants = RequestUtil.getUserPermission();
        if (!fields.canView(RESOURCE, "history") || !(Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains("support:dataChangeLog:query"))) return null;
        // 按原单类型和稳定主键限定，避免跨模块同号串查。
        var query = Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getOperation)
                .eq(DataChangeLogEntity::getBusinessType, DataChangeLogBusinessTypeEnum.ATTENDANCE_RECORD_VALUE)
                .eq(DataChangeLogEntity::getTargetDataId, id).eq(DataChangeLogEntity::getDeleted, 0)
                .orderByDesc(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getId);
        return logs.page(new Page<DataChangeLogEntity>(1, 20, false), query).getRecords().stream()
                .map(change -> change.getOccurTime() + " · " + change.getOperation()).toList();
    }

    /** 对外统一业务错误 -> 敏感值不拼入日志或错误提示。 */
    static void check(boolean valid, String message) {
        if (!valid) {
            // 仅记录固定的规则提示。
            log.error("考勤管理 - 业务校验失败, rule: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 按实际提交字段检查查看及新增填写权 -> 受限字段不允许盲写。 */
    private void checkCreate(String... keys) {
        for (String key : keys) {
            // 输入裁剪后的有效属性仍须具备原字段查看权。
            check(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key), "缺少新增字段权限");
        }
    }

    /** 依据单据创建部门和创建人授权，明细来源另行复核。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.ATTENDANCE_RECORD;
    private final PersonnelService personnel;
    private final AttendanceRuleService rules;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final BizNoUtil numbers;
    private final ObjectProvider<AttendanceRecordService> self;

    /** 校验筛选字段 -> 附加记录范围并分页 -> 批量投影关联与扩展。 */
    public PageResult<AttendanceRecordVO> queryPage(AttendanceRecordQueryDTO query) {
        // 禁止请求端自由 SQL 排序。
        log.info("考勤与人事 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请指定有效分页");
        query.setSortItemList(null);
        check(query.getKind() == null || fields.canView(RESOURCE, "kind"), "筛选字段不可见");
        check(query.getEmployeeId() == null || fields.canView(RESOURCE, "employeeId"), "筛选字段不可见");
        check(query.getDay() == null || fields.canView(RESOURCE, "day"), "筛选字段不可见");
        check(query.getNumber() == null || fields.canView(RESOURCE, "number"), "筛选字段不可见");
        check(query.getStatus() == null || fields.canView(RESOURCE, "status"), "筛选字段不可见");
        // 动态条件在分页与计数之前进入数据库。
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        // 无员工来源时强制空结果，避免空集合导致条件丢失。
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}");
        var visible = personnel.visibleEmployeeIds();
        wrapper.in(AttendanceRecordEntity::getEmployeeId, visible.isEmpty() ? List.of(-1L) : visible);
        // 只在最终范围内执行分页。
        Page<AttendanceRecordEntity> page = super.page(PageUtil.convert2PageQuery(query),
                scopes.query(wrapper, SCOPE, AttendanceRecordEntity::getDepartmentId));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 按键复核范围 -> 返回同列表口径的详情。 */
    public AttendanceRecordVO queryDetail(Long id) {
        // 主键不替代数据范围。
        log.info("考勤与人事 - 查询详情, id: {}", id);
        var row = read(id);
        check(row != null, "记录不存在或无权查看");
        var detail = views(List.of(row), true).getFirst();
        detail.setHistory(history(id));
        return detail;
    }

    /** 提取明确登记的展示模型 -> 按页填充姓名及动态字段。 */
    private List<AttendanceRecordVO> views(List<AttendanceRecordEntity> rows, boolean detail) {
        // 不复制未登记的内部属性。
        var result = BeanUtil.copyList(rows, AttendanceRecordVO.class);
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);

        // 名称和关联键同时裁剪，禁止把不可见的源键回显为文字。
        var ids = rows.stream().map(AttendanceRecordEntity::getEmployeeId).distinct().toList();
        var names = ids.isEmpty() ? Map.<Long,String>of() : personnel.employeeNames(ids, false);
        var ruleNames = rules.names(rows.stream().map(AttendanceRecordEntity::getRuleId)
                .filter(Objects::nonNull).distinct().toList());
        for (var row : result) {
            check(names.containsKey(row.getEmployeeId()), "员工不存在或无权查看");
            row.setEmployeeName(names.get(row.getEmployeeId()));
            row.setRuleName(ruleNames.get(row.getRuleId() == null ? -1L : row.getRuleId()));
            if (row.getRuleName() == null) row.setRuleId(null);
        }
        return result;
    }

    /** 校验字段和范围 -> 按版本保存主记录及扩展 -> 审计以原单主键归属。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ATTENDANCE_RECORD_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增考勤与人事")
    public Long create(AttendanceRecordAddDTO input) {
        // 仅记录执行身份，不记录考勤、工资或申请原文。
        log.info("考勤与人事 - 新增, userId: {}", RequestUtil.getRequestUserId());
        if (input.getKind() != null) checkCreate("kind");
        if (input.getEmployeeId() != null) checkCreate("employeeId");
        if (input.getDay() != null) checkCreate("day");
        if (input.getRuleId() != null) checkCreate("ruleId");
        if (input.getWeekMask() != null) checkCreate("weekMask");
        if (input.getStartMinute() != null) checkCreate("startMinute");
        if (input.getEndMinute() != null) checkCreate("endMinute");
        if (input.getPresent() != null) checkCreate("present");
        if (input.getPosition() != null) checkCreate("position");
        if (input.getHeadcount() != null) checkCreate("headcount");
        if (input.getAmount() != null) checkCreate("amount");
        if (input.getRemark() != null) checkCreate("remark");
        // 从已裁剪的请求生成新记录。
        var row = BeanUtil.copy(input, AttendanceRecordEntity.class);
        row.setVersion(0);

        // 归属以当前操作人部门为准，用户不可指定。
        row.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        // 新增不经过查询包装器，显式拒绝无范围或部门越界。
        check(canCreate(resolver.resolve(SCOPE), row.getDepartmentId()), "缺少建单部门或部门不在授权范围内");
        row.setStatus(RecordStatus.PENDING);
        validateSource(row, true);
        // 同一事务内校验公司规则、发号并登记动态值。
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.ATTENDANCE_RECORD));
        check(super.save(row), "新增失败");
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row.getId();
    }

    /** 校验字段和范围 -> 按版本保存主记录及扩展 -> 审计以原单主键归属。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ATTENDANCE_RECORD_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改考勤与人事")
    public Long update(AttendanceRecordUpdateDTO input) {
        // 仅记录执行身份，不记录考勤、工资或申请原文。
        log.info("考勤与人事 - 修改, userId: {}", RequestUtil.getRequestUserId());
        // 只合并通过字段授权、确实提交的属性。
        var old = read(input.getId());
        check(old != null && old.getVersion().equals(input.getVersion()), "记录已变化，请刷新");
        var original = BeanUtil.copy(old, AttendanceRecordUpdateDTO.class);
        var merged = fields.merge(original, input);
        var row = BeanUtil.copy(merged, AttendanceRecordEntity.class);
        row.setKind(old.getKind());

        // 已审核及已作废的记录不能直接覆盖。
        check(editable(old.getStatus()), "仅待审或驳回记录允许修改");
        row.setStatus(old.getStatus());
        row.setEmployeeId(old.getEmployeeId());
        // 换班或换假别时，原规则和新规则分别复核。旧规则停用仍可替换。
        if (old.getRuleId() != null && !Objects.equals(old.getRuleId(), row.getRuleId())) {
            validateSource(old, false);
        }
        validateSource(row, true);
        // 仅动态值变化也推进单据版本，任一失败整体回滚。
        design.validateRequired(RESOURCE, row, old);
        RequestUtil.verifyCurrentSession();
        boolean changed = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        if (original.equals(merged) && !changed) return old.getId();
        // 明确置空已提交的可空字段，不影响未提交属性。
        var patch = new AttendanceRecordEntity();
        patch.setVersion(old.getVersion());
        var update = Wrappers.lambdaUpdate(AttendanceRecordEntity.class).eq(AttendanceRecordEntity::getId, old.getId());
        update.set(!Objects.equals(old.getDay(), row.getDay()), AttendanceRecordEntity::getDay, row.getDay());
        update.set(!Objects.equals(old.getRuleId(), row.getRuleId()), AttendanceRecordEntity::getRuleId, row.getRuleId());
        update.set(!Objects.equals(old.getWeekMask(), row.getWeekMask()), AttendanceRecordEntity::getWeekMask, row.getWeekMask());
        update.set(!Objects.equals(old.getStartMinute(), row.getStartMinute()), AttendanceRecordEntity::getStartMinute, row.getStartMinute());
        update.set(!Objects.equals(old.getEndMinute(), row.getEndMinute()), AttendanceRecordEntity::getEndMinute, row.getEndMinute());
        update.set(!Objects.equals(old.getPresent(), row.getPresent()), AttendanceRecordEntity::getPresent, row.getPresent());
        update.set(!Objects.equals(old.getPosition(), row.getPosition()), AttendanceRecordEntity::getPosition, row.getPosition());
        update.set(!Objects.equals(old.getHeadcount(), row.getHeadcount()), AttendanceRecordEntity::getHeadcount, row.getHeadcount());
        update.set(!Objects.equals(old.getAmount(), row.getAmount()), AttendanceRecordEntity::getAmount, row.getAmount());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), AttendanceRecordEntity::getRemark, row.getRemark());
        update.eq(AttendanceRecordEntity::getStatus, old.getStatus());
        check(super.update(patch, scopes.update(update, SCOPE, AttendanceRecordEntity::getDepartmentId)), "记录已变化，请刷新");
        return old.getId();
    }

    /** 当前操作人必为创建人，纯部门授权时还须包含建单部门。 */
    static boolean canCreate(ResolvedDataScope scope, Long dept) {
        return dept != null && switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || scope.departmentId().equals(dept);
            case DEPARTMENTS -> scope.departmentIds().contains(dept);
            default -> false;
        };
    }

    /** 取权限内单据 -> 检查员工范围；无权与不存在同样拒绝。 */
    private AttendanceRecordEntity read(Long id) {
        // 按归属使用原始可写范围。
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}");
        var row = scopes.query(super.lambdaQuery().eq(AttendanceRecordEntity::getId, id),
                SCOPE, AttendanceRecordEntity::getDepartmentId).one();
        check(row != null && personnel.employeeNames(List.of(row.getEmployeeId()), false)
                .containsKey(row.getEmployeeId()), "记录不存在或无权查看");
        return row;
    }

    /** 核对员工、考勤来源和输入字段 -> 按业务类型校验。 */
    private void validateSource(AttendanceRecordEntity row, boolean active) {
        // 必须先核验来源路由，避免由失败分支推知他人的在职状态。
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}");
        check(fields.canView(RESOURCE, "employeeId") && fields.canView(RESOURCE, "day")
                && fields.canView(RESOURCE, "kind"), "请核对员工、日期和业务类别权限");
        validate(row);
        // 周一是排班锚点。仅检查实际勾选范围的首、尾日，不限制周中入职。
        boolean weekly = row.getKind() == RecordKind.SCHEDULE;
        var first = weekly ? row.getDay().plusDays(Integer.numberOfTrailingZeros(row.getWeekMask())) : row.getDay();
        var last = weekly ? row.getDay().plusDays(31 - Integer.numberOfLeadingZeros(row.getWeekMask())) : first;
        var ids = List.of(row.getEmployeeId());
        if (active) {
            check(personnel.lockEmployeeNamesOn(ids, first).containsKey(row.getEmployeeId())
                    && (last.equals(first) || personnel.lockEmployeeNamesOn(ids, last).containsKey(row.getEmployeeId())),
                    "员工不可见或所选日期不在任职期间内");
        } else {
            // 撤审、作废等反向操作不因员工离职而失效。
            check(personnel.lockHistoricalEmployeeNames(ids).containsKey(row.getEmployeeId()), "员工不存在或无权访问");
        }
        // 及时复核规则授权，历史撤审允许规则已停用。
        if (row.getRuleId() != null) {
            check(fields.canView(RESOURCE, "ruleId"), "缺少考勤规则查看权限");
            rules.verify(row.getRuleId(), switch (row.getKind()) {
                case LEAVE -> RuleKind.LEAVE;
                case ROLL_CALL -> RuleKind.ROLL_CALL;
                default -> RuleKind.SHIFT;
            }, active);
        }
    }

    /** 按类别排除无关数据 -> 班次按周一定位，起止按当日零点起算。 */
    static void validate(AttendanceRecordEntity row) {
        // 类别确定后不允许更换或夹带其他类别字段。
        var kind = row.getKind();
        boolean rule = switch (kind) {
            case SCHEDULE, ADJUST, LEAVE, ROLL_CALL -> true;
            default -> false;
        };
        boolean timed = switch (kind) {
            case CLOCK, CORRECTION, LEAVE, OVERTIME -> true;
            default -> false;
        };
        check(rule == (row.getRuleId() != null), "请核对相应班次、假别或点名计划");
        if (timed) {
            // 每条打卡为一对起止，单段不可超过一天。
            check(row.getStartMinute() != null && row.getEndMinute() != null
                    && row.getEndMinute() > row.getStartMinute()
                    && row.getEndMinute() - row.getStartMinute() <= 1440, "请填写有效起止时间，单段不超过一天");
        } else {
            check(row.getStartMinute() == null && row.getEndMinute() == null, "该业务不接受时间段");
        }
        check((kind == RecordKind.SCHEDULE) == (row.getWeekMask() != null), "周排班须勾选上班日");
        check(kind != RecordKind.SCHEDULE || row.getDay().getDayOfWeek() == DayOfWeek.MONDAY, "周排班起始日请选择周一");
        check((kind == RecordKind.ROLL_CALL) == (row.getPresent() != null), "点名须填写到场结果");
        check((kind == RecordKind.INSURANCE) == (row.getAmount() != null), "参保记录须填写参保基数");
        check((kind == RecordKind.APPLY) == (row.getHeadcount() != null), "用工申请须填写人数");
        check((kind == RecordKind.APPLY || kind == RecordKind.OUTSIDE)
                ? row.getPosition() != null && !row.getPosition().isBlank() : row.getPosition() == null,
                "请核对申请岗位或外出类别");
        if (kind == RecordKind.CORRECTION || kind == RecordKind.OUTSIDE || kind == RecordKind.LEAVE) {
            check(row.getRemark() != null && !row.getRemark().isBlank(), "补卡、外出及请假须填写事由");
        }
    }

    /** 批量校验版本 -> 固定顺序经代理逐笔审计，任一失败整批回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public int change(AttendanceBatchDTO input, RecordStatus target) {
        // 一张单据在同一批次中不能出现两次。
        check(input.items().stream().map(AttendanceBatchDTO.Item::id).distinct().count() == input.items().size(),
                "请勿重复选择单据");
        log.info("考勤与人事 - 批量变更, count: {}", input.items().size());
        // 固定取锁顺序，避免逆序选择引发相互等待。
        input.items().stream().sorted(Comparator.comparing(AttendanceBatchDTO.Item::id))
                .forEach(item -> self.getObject().transition(item, target));
        return input.items().size();
    }

    /** 重读范围与来源 -> 校验前态和冲突 -> 版本及状态同一条更新。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ATTENDANCE_RECORD_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#item.id", operation = "考勤状态变更")
    public Long transition(AttendanceBatchDTO.Item item, RecordStatus target) {
        // 无状态查看权时不能利用动作推断当前审核结果。
        check(fields.canView(RESOURCE, "status"), "缺少审批状态查看权");
        var row = read(item.id());
        check(row.getVersion().equals(item.version()), "单据已变化，请刷新");
        check(allowed(row, target), "当前单据不可执行该操作");
        validateSource(row, target == RecordStatus.APPROVED);
        if (target == RecordStatus.APPROVED) {
            // 员工锁定后再做当前读，全局排重不能被部门范围分隔。
            check(super.baseMapper.occupied(row).stream().noneMatch(other -> conflict(row, other)),
                    "该员工已有冲突的有效考勤记录");
        }
        // 仅在通过来源、权限与前态校验时写状态。
        var patch = new AttendanceRecordEntity();
        patch.setVersion(row.getVersion());
        patch.setStatus(target == RecordStatus.RESTORED && row.getStatus() != RecordStatus.APPROVED
                ? RecordStatus.PENDING : target);
        var wrapper = Wrappers.lambdaUpdate(AttendanceRecordEntity.class).eq(AttendanceRecordEntity::getId, row.getId())
                .eq(AttendanceRecordEntity::getStatus, row.getStatus());
        RequestUtil.verifyCurrentSession();
        check(super.update(patch, scopes.update(wrapper, SCOPE, AttendanceRecordEntity::getDepartmentId)),
                "记录已变化，请刷新");
        return row.getId();
    }

    /** 同一员工的有效记录 -> 逐日覆盖、同类区间重叠、重复点名分别判断。 */
    static boolean conflict(AttendanceRecordEntity row, AttendanceRecordEntity other) {
        // 周班与单日调班可并存，汇总以调班为准。
        if (row.getStartMinute() == null) {
            if (row.getKind() != other.getKind() || !row.getDay().equals(other.getDay())) return false;
            return switch (row.getKind()) {
                case SCHEDULE -> (row.getWeekMask() & other.getWeekMask()) != 0;
                case ADJUST, OUTSIDE, INSURANCE -> true;
                case ROLL_CALL -> row.getRuleId().equals(other.getRuleId());
                default -> false;
            };
        }
        if (other.getStartMinute() == null) return false;
        // 加班与实际打卡应允许交集，同类打卡及补卡不能重叠，请假不可重叠出勤。
        if ((row.getKind() == RecordKind.OVERTIME && isClock(other))
                || (other.getKind() == RecordKind.OVERTIME && isClock(row))) return false;
        long shift = (other.getDay().toEpochDay() - row.getDay().toEpochDay()) * 1440;
        return row.getStartMinute() < other.getEndMinute() + shift && row.getEndMinute() > other.getStartMinute() + shift;
    }

    /** 打卡与已核补卡使用同一出勤区间。 */
    private static boolean isClock(AttendanceRecordEntity row) {
        return row.getKind() == RecordKind.CLOCK || row.getKind() == RecordKind.CORRECTION;
    }

    /** 待审核及驳回单可编辑或作废。 */
    static boolean editable(RecordStatus status) {
        return status == RecordStatus.PENDING || status == RecordStatus.REJECTED;
    }

    /** 识别审批前态 -> 外出恢复保留已归岗状态，普通作废恢复回待审。 */
    static boolean allowed(AttendanceRecordEntity row, RecordStatus next) {
        var status = row.getStatus();
        return switch (next) {
            case APPROVED -> status == RecordStatus.PENDING;
            case REJECTED -> status == RecordStatus.PENDING;
            case PENDING -> status == RecordStatus.APPROVED;
            case CANCELLED -> editable(status);
            case RESTORED -> status == RecordStatus.CANCELLED || status == RecordStatus.REJECTED
                    || status == RecordStatus.APPROVED && row.getKind() == RecordKind.OUTSIDE;
        };
    }

    /** 复核员工、规则和字段 -> 查询本月及前一周排班 -> 逐日和整月汇总。 */
    @Transactional(readOnly = true)
    public List<AttendanceSummaryVO> summary(AttendanceSummaryQueryDTO query, boolean salary) {
        // 统计仅限来源列全部可读的执行人，试算需另授金额字段。
        log.info("考勤与人事 - 日月汇总, salary: {}", salary);
        check(List.of("kind","status","employeeId","day","weekMask","ruleId","startMinute","endMinute","present")
                .stream().allMatch(key -> fields.canView(RESOURCE, key)), "缺少考勤来源查看权");
        check(!salary || fields.canView("attendanceSummary","salary") && query.getHourlyRate() != null
                && query.getOvertimeRate() != null, "请核对试算权限及两种时薪");
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/attendance/record/page");
        RequestUtil.requireOpenRoute("GET /openapi/attendance/rule/page");
        check(personnel.employeeNames(List.of(query.getEmployeeId()), false).containsKey(query.getEmployeeId()),
                "员工不存在或无权访问");
        // 前月最后一周的排班可覆盖到本月第一周。
        var month = YearMonth.parse(query.getMonth());
        var wrapper = super.lambdaQuery().select(AttendanceRecordEntity::getDay, AttendanceRecordEntity::getKind,
                        AttendanceRecordEntity::getRuleId, AttendanceRecordEntity::getWeekMask,
                        AttendanceRecordEntity::getStartMinute, AttendanceRecordEntity::getEndMinute,
                        AttendanceRecordEntity::getPresent)
                .eq(AttendanceRecordEntity::getEmployeeId, query.getEmployeeId())
                .eq(AttendanceRecordEntity::getStatus, RecordStatus.APPROVED)
                .between(AttendanceRecordEntity::getDay, month.atDay(1).minusDays(6), month.atEndOfMonth())
                .orderByDesc(AttendanceRecordEntity::getCreateTime, AttendanceRecordEntity::getId);
        // 范围在查询时生效，避免由结果回推越权来源。
        var rows = scopes.query(wrapper, SCOPE, AttendanceRecordEntity::getDepartmentId).list();
        var sources = rules.referenced(rows.stream().map(AttendanceRecordEntity::getRuleId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        return summarize(month, rows, sources, salary ? query : null);
    }

    /** 展开批准的周班 -> 同日调班覆盖 -> 合计有效出勤与单次月末金额。 */
    static List<AttendanceSummaryVO> summarize(YearMonth month, List<AttendanceRecordEntity> rows,
            Map<Long,AttendanceRuleEntity> sources, AttendanceSummaryQueryDTO rates) {
        // 当日有效记录按实际考勤日归类，跨夜不截断到第二天。
        var result = new ArrayList<AttendanceSummaryVO>();
        var total = blank(month.toString());
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            var date = month.atDay(day);
            var today = rows.stream().filter(r -> covers(date, r)).toList();
            if (today.isEmpty()) continue;
            var item = daily(date, today, sources);
            result.add(item);
            // 工资仅按整月总分钟结算一次，避免日舍入误差。
            total.setScheduled(total.getScheduled() + item.getScheduled());
            total.setWorked(total.getWorked() + item.getWorked());
            total.setLeaveMinutes(total.getLeaveMinutes() + item.getLeaveMinutes());
            total.setPaidMinutes(total.getPaidMinutes() + item.getPaidMinutes());
            total.setOvertime(total.getOvertime() + item.getOvertime());
            total.setLate(total.getLate() + item.getLate());
            total.setEarly(total.getEarly() + item.getEarly());
            total.setMissing(total.getMissing() + item.getMissing());
            total.setRollCalls(total.getRollCalls() + item.getRollCalls());
        }
        if (rates != null) {
            // 仅已核实的班内出勤、带薪假和获批且有打卡的班外分钟计价。
            var regular = BigDecimal.valueOf(total.getWorked() + total.getPaidMinutes()).multiply(rates.getHourlyRate());
            var extra = BigDecimal.valueOf(total.getOvertime()).multiply(rates.getOvertimeRate());
            total.setSalary(regular.add(extra).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        }
        result.addFirst(total);
        return result;
    }

    /** 排班按周一往后七位展开，其他考勤按发生日匹配。 */
    private static boolean covers(LocalDate date, AttendanceRecordEntity row) {
        if (row.getKind() != RecordKind.SCHEDULE) {
            return row.getDay().equals(date) && switch (row.getKind()) {
                case APPLY, INSURANCE, OUTSIDE -> false;
                default -> true;
            };
        }
        // 周掩码的最低位固定对应周一。
        long offset = date.toEpochDay() - row.getDay().toEpochDay();
        return offset >= 0 && offset < 7 && (row.getWeekMask() & (1 << offset)) != 0;
    }

    /** 生成零统计行，区分已计算的零与未经授权的缺失字段。 */
    private static AttendanceSummaryVO blank(String period) {
        var item = new AttendanceSummaryVO();
        item.setPeriod(period);
        item.setScheduled(0);
        item.setWorked(0);
        item.setLeaveMinutes(0);
        item.setPaidMinutes(0);
        item.setOvertime(0);
        item.setLate(0);
        item.setEarly(0);
        item.setMissing(0);
        item.setRollCalls(0);
        return item;
    }

    /** 分钟区间求交集 -> 区分班内出勤、请假、已核班外加班和点名结果。 */
    private static AttendanceSummaryVO daily(LocalDate date, List<AttendanceRecordEntity> rows,
            Map<Long,AttendanceRuleEntity> sources) {
        var item = blank(date.toString());
        // 以考勤日零点为原点，跨夜记录沿用起班日的分钟序号。
        var clock = new BitSet();
        var overtime = new BitSet();
        var leave = new BitSet();
        var paid = new BitSet();
        AttendanceRuleEntity shift = null;
        for (var row : rows) {
            switch (row.getKind()) {
                case SCHEDULE -> {
                    if (shift == null) shift = sources.get(row.getRuleId());
                }
                case ADJUST -> shift = sources.get(row.getRuleId());
                case CLOCK, CORRECTION -> clock.set(row.getStartMinute(), row.getEndMinute());
                case OVERTIME -> overtime.set(row.getStartMinute(), row.getEndMinute());
                case LEAVE -> {
                    leave.set(row.getStartMinute(), row.getEndMinute());
                    if (Boolean.TRUE.equals(sources.get(row.getRuleId()).getPaid())) {
                        paid.set(row.getStartMinute(), row.getEndMinute());
                    }
                }
                case ROLL_CALL -> {
                    if (Boolean.TRUE.equals(row.getPresent())) item.setRollCalls(item.getRollCalls() + 1);
                }
                default -> { }
            }
        }
        // 无排班只计算已核实的加班，不产生正常工时。
        overtime.and(clock);
        if (shift != null) {
            int from = shift.getStartMinute();
            int until = shift.getEndMinute();
            // 休息分钟未指定固定起止时，以净工时封顶；批准假别优先占用额度。
            int capacity = until - from - Objects.requireNonNullElse(shift.getBreakMinutes(), 0);
            item.setScheduled(capacity);
            item.setLeaveMinutes(Math.min(capacity, leave.get(from, until).cardinality()));
            item.setPaidMinutes(Math.min(item.getLeaveMinutes(), paid.get(from, until).cardinality()));
            item.setWorked(Math.min(capacity - item.getLeaveMinutes(), clock.get(from, until).cardinality()));
            overtime.clear(from, until);
            // 请假视为在场以免重复计迟到和早退。全天未到且未请足计缺卡。
            clock.or(leave);
            var covered = clock.get(from, until);
            if (item.getWorked() == 0 && item.getLeaveMinutes() < capacity) {
                item.setMissing(1);
            } else if (!covered.isEmpty() && item.getWorked() + item.getLeaveMinutes() < capacity) {
                item.setLate(Math.max(0, covered.nextSetBit(0) - Objects.requireNonNullElse(shift.getTolerance(), 0)));
                item.setEarly(until - from - covered.length());
            }
        }
        item.setOvertime(overtime.cardinality());
        return item;
    }
}
