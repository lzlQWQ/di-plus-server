package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeGradeDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeGradeDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeGradeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeGradeExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeGradeVO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.entity.PersonnelGradeEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在员工主档上关联职务等级。变更追加快照，历史按原员工与等级的实时范围交集输出。
 * 不改原等级文字、部门、岗位、工资及计时工单，不做跨域补写。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeGradeService {
    /** 员工主档的动作及字段授权源。 */
    private static final String RESOURCE = "personnelEmployee";
    private static final String PREFIX = "personnel:employee:";
    /** 单员工变更历史导出上限。 */
    private static final int EXPORT_LIMIT = 10000;
    /** 员工、当前关联与来源版本变化时使用同一提示。 */
    private static final String CHANGED = "员工或职务等级已变化，请刷新后重新选择";
    /** 无薪资权限时完全移除金额列。 */
    private static final List<String> NORMAL_COLUMNS = List.of("employeeName", "gradeDate", "action", "gradeCode", "gradeName");
    private final FieldAccess fields;
    private final EmployeeDao employees;
    private final EmployeeGradeDao changes;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PersonnelService personnel;
    private final PersonnelGradeService grades;

    /** 业务输入失败不记录姓名、薪资、档案值和私有字段。 */
    private static void check(boolean ok, String text) {
        if (!ok) {
            log.error("员工职务等级变更 - 校验失败，原因 {}", text);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, text);
        }
    }

    /** 范围、字段和路由不满足时统一拒绝，不泄露员工存在性和薪资。 */
    private static void permit(boolean ok) {
        if (!ok) {
            log.error("员工职务等级变更 - 无法核准授权或范围");
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对员工、职务等级和变更历史权限");
        }
    }

    /** 读取最新登录授权，不以修改员工或薪资权限代替关联动作。 */
    private static boolean granted(String action) {
        var user = RequestUtil.getRequestUser();
        var permission = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permission != null
                && permission.getPermissionList() != null && permission.getPermissionList().contains(PREFIX + action));
    }

    /** 外部调用复核员工和等级的真实来源接口，字段权限按收窄后的结果判定。 */
    private void require(String action) {
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/business/personnel/employees/{id}/grades");
        RequestUtil.requireOpenRoute("GET /openapi/personnel/grade/{id}");
        permit(granted("query") && granted("gradeQuery") && granted(action) && grades.canReference()
                && fields.canView(RESOURCE, "name") && fields.canView(RESOURCE, "gradeAssignments")
                && fields.canView(RESOURCE, "gradeId") && fields.canView(RESOURCE, "gradeDate"));
    }

    /** 双重授权过关后才读取已冻结薪资，不能以员工历史绕过等级档案授权。 */
    private boolean salary() {
        return fields.canView(RESOURCE, "gradeSalary") && grades.canReadSalary()
                && fields.canView(RESOURCE, "gradeSalary");
    }

    /** 员工范围和本人的读写条件都由原人员模块解析。 */
    private EmployeeEntity employee(Long id, boolean lock) {
        if (lock) {
            var records = employees.lock(List.of(id), resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE));
            permit(records.size() == 1);
            return records.getFirst();
        }
        var query = Wrappers.lambdaQuery(EmployeeEntity.class)
                .select(EmployeeEntity::getId, EmployeeEntity::getName, EmployeeEntity::getVersion)
                .eq(EmployeeEntity::getId, id);
        var employee = employees.selectOne(scopes.query(query, DataScopeTypeEnum.PERSONNEL_EMPLOYEE,
                EmployeeEntity::getDepartmentId));
        permit(employee != null);
        return employee;
    }

    /** 按主档版本倒序读取员工自己的变更，未获薪资授权或仅需锁内判断时不读取原金额。 */
    private List<EmployeeGradeEntity> rows(Long id, boolean amount, boolean latest) {
        var query = Wrappers.lambdaQuery(EmployeeGradeEntity.class)
                .eq(EmployeeGradeEntity::getEmployeeId, id)
                .orderByDesc(EmployeeGradeEntity::getEmployeeVersion, EmployeeGradeEntity::getId);
        if (!amount) query.select(EmployeeGradeEntity.class, field -> !"salarySnapshot".equals(field.getProperty()));
        if (latest) return changes.selectList(query.last("LIMIT 1 FOR UPDATE"));
        return changes.selectList(query);
    }

    /** 按主键集合核对全部来源。任一原档失权即拒绝，不跳行或把上一次关联误作当前关联。 */
    private static Set<Long> keys(List<EmployeeGradeEntity> rows) {
        var keys = new HashSet<Long>();
        for (var row : rows) keys.add(row.getGradeId());
        return keys;
    }

    /** 员工范围 -> 关联历史 -> 等级范围 -> 按授权投影。 */
    @Transactional(readOnly = true)
    public EmployeeGradeVO query(Long id) {
        require("gradeQuery");
        boolean amount = salary();
        require("gradeQuery");
        var owner = employee(id, false);
        var records = rows(id, amount, false);
        grades.sources(keys(records), null);
        require("gradeQuery");
        var result = new EmployeeGradeVO();
        result.setId(owner.getId());
        result.setVersion(owner.getVersion());
        result.setEmployeeName(owner.getName());
        boolean visible = amount && salary();
        result.setGradeAssignments(records.stream().map(row -> {
            var entry = BeanUtil.copy(row, EmployeeGradeVO.Entry.class);
            entry.setGradeDate(row.getEffectiveDate());
            if (visible && Boolean.TRUE.equals(row.getAssigned())) entry.setGradeSalary(row.getSalarySnapshot());
            return entry;
        }).toList());
        return result;
    }

    /** 从已通过同一来源校验的历史生成表格，受限薪资不得保留表头。 */
    @Transactional(readOnly = true)
    public EmployeeGradeExcelVO.Sheet export(Long id) {
        require("gradeExport");
        var value = query(id);
        boolean amount = salary();
        require("gradeExport");
        var entries = value.getGradeAssignments();
        check(!entries.isEmpty() && entries.size() <= EXPORT_LIMIT, "没有可导出记录或超过一万条");
        var rows = entries.stream().map(entry -> {
            var row = new EmployeeGradeExcelVO();
            row.setEmployeeName(value.getEmployeeName());
            row.setGradeCode(entry.getGradeCode());
            row.setGradeName(entry.getGradeName());
            row.setGradeDate(entry.getGradeDate().toString());
            row.setAction(Boolean.TRUE.equals(entry.getAssigned()) ? "关联" : "解除");
            if (amount) row.setGradeSalary(entry.getGradeSalary());
            return row;
        }).toList();
        return new EmployeeGradeExcelVO.Sheet(rows, amount ? null : NORMAL_COLUMNS);
    }

    /** 专用关联与解除都要核员工修改、历史分组、等级与生效日的可编辑性。 */
    private void write(String action) {
        require(action);
        permit(granted("update") && fields.canView(RESOURCE, "hireDate") && fields.canView(RESOURCE, "leaveDate"));
        fields.requireEdit(RESOURCE, "gradeAssignments");
        fields.requireEdit(RESOURCE, "gradeId");
        fields.requireEdit(RESOURCE, "gradeDate");
    }

    /**
     * 生效日按业务日历校验，不生成未来待生效计薪任务。离职档案保留历史，允许授权解除。
     * @param owner 已锁员工
     * @param latest 上次已确认的变更
     * @param day 本次生效日期
     * @param assigning 关联时须目前在职，且生效日期在职
     */
    private static void effective(EmployeeEntity owner, EmployeeGradeEntity latest, LocalDate day, boolean assigning) {
        var today = DateUtil.today();
        check(day != null && !day.isAfter(today) && (latest == null || !day.isBefore(latest.getEffectiveDate())),
                "生效日不能晚于今天或早于上一条变更");
        if (assigning) {
            check(owner.getHireDate() != null && !day.isBefore(owner.getHireDate())
                    && (owner.getLeaveDate() == null || today.isBefore(owner.getLeaveDate())),
                    "请核对员工在职状态和生效日期");
        }
    }

    /** 重读并锁定所选档案，冻结编码、名称和薪资。禁止重复关联同一版本。 */
    private static void assign(EmployeeGradeEntity row, EmployeeGradeDTO input, EmployeeGradeEntity latest,
                               PersonnelGradeEntity source) {
        check(source != null && Boolean.TRUE.equals(source.getEnabled())
                && Objects.equals(input.getGradeVersion(), source.getVersion()), CHANGED);
        check(latest == null || !Boolean.TRUE.equals(latest.getAssigned())
                || !source.getId().equals(latest.getGradeId()) || !source.getVersion().equals(latest.getGradeVersion()),
                "当前职务等级与版本没有变化");
        row.setGradeId(source.getId());
        row.setGradeVersion(source.getVersion());
        row.setGradeCode(source.getCode());
        row.setGradeName(source.getName());
        row.setSalarySnapshot(source.getSalary());
    }

    /** 解除仅引用当前关联的快照，用原始主键和版本核验，不要求历史来源仍处于启用状态。 */
    private static void release(EmployeeGradeEntity row, EmployeeGradeDTO input, EmployeeGradeEntity latest) {
        check(latest != null && Boolean.TRUE.equals(latest.getAssigned())
                && Objects.equals(latest.getGradeId(), input.getGradeId())
                && Objects.equals(latest.getGradeVersion(), input.getGradeVersion()), CHANGED);
        row.setGradeId(latest.getGradeId());
        row.setGradeVersion(latest.getGradeVersion());
        row.setGradeCode(latest.getGradeCode());
        row.setGradeName(latest.getGradeName());
    }

    /** 员工排它锁 -> 历史与目标档案核权 -> 锁定关联来源 -> 追加记录并推进原员工版本。 */
    private void change(EmployeeGradeDTO input, boolean assigning) {
        String action = assigning ? "gradeAssign" : "gradeRelease";
        if (assigning) RequestUtil.requireOpenRoute("GET /openapi/personnel/grade/options");
        write(action);
        var owner = employee(input.getEmployeeId(), true);
        check(Objects.equals(owner.getVersion(), input.getVersion()), CHANGED);
        var history = rows(owner.getId(), false, true);
        var latest = history.isEmpty() ? null : history.getFirst();
        effective(owner, latest, input.getGradeDate(), assigning);
        var ids = keys(rows(owner.getId(), false, false));
        ids.add(input.getGradeId());
        var sources = grades.sources(ids, assigning ? input.getGradeId() : null);
        write(action);
        var row = new EmployeeGradeEntity();
        row.setEmployeeId(owner.getId());
        row.setEmployeeVersion(owner.getVersion() + 1);
        row.setAssigned(assigning);
        row.setEffectiveDate(input.getGradeDate());
        if (assigning) assign(row, input, latest, sources.get(input.getGradeId()));
        else release(row, input, latest);
        RequestUtil.verifyCurrentSession();
        check(changes.insert(row) == 1, CHANGED);
        personnel.commitGrade(owner);
    }

    /** 已授权关联。业务参数只取动作输入，原始资料由服务重新读取。 */
    @Transactional(rollbackFor = Exception.class)
    public void assign(EmployeeGradeDTO input) {
        change(input, true);
    }

    /** 已授权解除。不篡改既有快照，不改变当期或历史工资。 */
    @Transactional(rollbackFor = Exception.class)
    public void release(EmployeeGradeDTO input) {
        change(input, false);
    }
}
