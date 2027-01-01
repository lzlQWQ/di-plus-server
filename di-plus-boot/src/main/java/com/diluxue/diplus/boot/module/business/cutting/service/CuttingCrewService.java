package com.diluxue.diplus.boot.module.business.cutting.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingCrewDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingDTO;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingCrewEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.cutting.service.CuttingService.allowed;
import static com.diluxue.diplus.boot.module.business.cutting.service.CuttingService.check;
import static com.diluxue.diplus.boot.module.business.cutting.service.CuttingService.require;

/**
 * 实际松布、拉布、裁剪、绑菲责任人。主单先判权再读写，按岗位完整隐藏或保留。
 * 此处不登记工序工资，不会从系统账号或当前班组推定人员。
 * @author DiPlus
 * @since 2027/01/01
 */
@Service
@RequiredArgsConstructor
class CuttingCrewService {
    /** 原主单作为唯一业务授权资源。 */
    private static final String PLAN = "cuttingPlan";
    /** 沿用业务员工选择器，不接受系统账号。 */
    private static final String SOURCE = "GET /openapi/business/personnel/employees/options";
    /** 缺失、无权、非在职等情形统一拒绝，不提示范围外员工。 */
    private static final String INVALID = "请核对责任人、员工权限及计划裁剪日的在职状态";
    /** 分段读取，不能把一批 SQL 的参数上限当作整单人员数量。 */
    private static final int CHUNK = 500;
    private final CuttingCrewDao crew;
    private final EmployeeDao employees;
    private final PersonnelService people;
    private final FieldAccess fields;
    private final DataScopeResolver resolver;

    /** 固定岗位映射，输入不决定列名。 */
    @RequiredArgsConstructor
    enum Duty {
        /** 松布责任人。 */
        LOOSEN("loosenEmployeeIds", CuttingDTO::loosenEmployeeIds, CuttingEntity::setLoosenEmployeeIds,
                CuttingVO::setLoosenEmployeeIds, CuttingVO::setLoosenEmployeeNames),
        /** 拉布责任人。 */
        SPREAD("spreadEmployeeIds", CuttingDTO::spreadEmployeeIds, CuttingEntity::setSpreadEmployeeIds,
                CuttingVO::setSpreadEmployeeIds, CuttingVO::setSpreadEmployeeNames),
        /** 裁剪责任人。 */
        CUT("cutEmployeeIds", CuttingDTO::cutEmployeeIds, CuttingEntity::setCutEmployeeIds,
                CuttingVO::setCutEmployeeIds, CuttingVO::setCutEmployeeNames),
        /** 绑菲责任人。 */
        BIND("bindEmployeeIds", CuttingDTO::bindEmployeeIds, CuttingEntity::setBindEmployeeIds,
                CuttingVO::setBindEmployeeIds, CuttingVO::setBindEmployeeNames);

        final String key;
        final Function<CuttingDTO, List<String>> input;
        final BiConsumer<CuttingEntity, List<String>> validation;
        final BiConsumer<CuttingVO, List<String>> ids;
        final BiConsumer<CuttingVO, List<String>> names;
    }

    /** 只记录实际修改的岗位。未提交的岗位不能被整单覆盖。 */
    record Change(Duty duty, int originalSize, List<Long> desired) {}

    /** 管理端按原始可见范围展示，开放应用显式申请员工来源后再读取。 */
    static boolean projection(boolean requested) {
        // 非管理端不隐式附带员工资料。
        if (CuttingService.localReference()) return true;
        if (!requested) return false;
        RequestUtil.requireOpenRoute(SOURCE);
        return true;
    }

    /** 只在请求实际携带岗位时提前核验开放来源。普通无岗位计划无此依赖。 */
    static void checkSource(CuttingDTO input) {
        for (var duty : Duty.values()) {
            if (duty.input.apply(input) != null) {
                RequestUtil.requireOpenRoute(SOURCE);
                return;
            }
        }
    }

    /** 关联人员业务查询和姓名字段分别控制，不能用主单权限扩大人员范围。 */
    private boolean readable() {
        return allowed("personnel:employee:query") && fields.canView("personnelEmployee", "name");
    }

    /** 校验本岗输入主键和顺序，禁止科学计数、零、溢出以及重复人员。 */
    static List<Long> parse(List<String> values) {
        var ids = new LinkedHashSet<Long>();
        for (String value : values) {
            // 同时限制正整数形式及 Long 上界，禁止不同形式落到同一员工。
            check(value != null && value.matches("[1-9][0-9]{0,18}")
                    && (value.length() < 19 || value.compareTo(Long.toString(Long.MAX_VALUE)) <= 0), INVALID);
            check(ids.add(Long.valueOf(value)), "同一岗位的责任人不能重复");
        }
        return List.copyOf(ids);
    }

    /** 只从已核准的计划及岗位取当前登记，按主键和原录入次序稳定装配。 */
    private Map<Long, Map<Duty, List<Long>>> load(Collection<Long> plans, Set<Duty> duties) {
        if (plans.isEmpty() || duties.isEmpty()) return Map.of();
        var query = Wrappers.lambdaQuery(CuttingCrewEntity.class)
                .in(CuttingCrewEntity::getPlanId, plans)
                .in(CuttingCrewEntity::getDuty, duties.stream().map(Duty::name).toList())
                .orderByAsc(CuttingCrewEntity::getPlanId, CuttingCrewEntity::getDuty, CuttingCrewEntity::getSeq);
        var output = new HashMap<Long, Map<Duty, List<Long>>>();
        for (var line : crew.selectList(query)) {
            var role = Duty.valueOf(line.getDuty());
            var byRole = output.computeIfAbsent(line.getPlanId(), key -> new EnumMap<>(Duty.class));
            var selected = byRole.computeIfAbsent(role, key -> new ArrayList<>());
            // 主键和次序受双唯一索引约束。异常记录不得继续覆盖。
            check(line.getEmployeeId() != null && Objects.equals(line.getSeq(), selected.size() + 1), INVALID);
            selected.add(line.getEmployeeId());
        }
        return output;
    }

    /** 原档只查一次或按整批分段，组内缺任意一人时不返回该组的主键、数量和姓名。 */
    void attach(List<CuttingVO> rows) {
        if (rows.isEmpty() || !readable()) return;
        // 对应权限决定本次读取的岗位集合。
        var fieldsAllowed = EnumSet.noneOf(Duty.class);
        for (var duty : Duty.values()) {
            if (fields.canView(PLAN, duty.key)) fieldsAllowed.add(duty);
        }
        if (fieldsAllowed.isEmpty()) return;
        var byPlan = load(rows.stream().map(CuttingVO::getId).distinct().toList(), fieldsAllowed);
        var ids = byPlan.values().stream().flatMap(item -> item.values().stream())
                .flatMap(Collection::stream).distinct().sorted().toList();
        var labels = new HashMap<Long, String>();
        for (int start = 0; start < ids.size(); start += CHUNK) {
            // 历史人员已离职也按原档当前可读范围显示。
            labels.putAll(people.employeeNames(ids.subList(start, Math.min(start + CHUNK, ids.size())), false));
        }
        for (var row : rows) {
            var slots = byPlan.getOrDefault(row.getId(), Map.of());
            for (var role : fieldsAllowed) {
                // 空数组表示已核实该岗为空。省略代表不可完整读取，不能当作空值编辑。
                var members = slots.getOrDefault(role, List.of());
                if (members.stream().anyMatch(id -> labels.get(id) == null || labels.get(id).isBlank())) continue;
                role.ids.accept(row, strings(members));
                role.names.accept(row, members.stream().map(labels::get).toList());
            }
        }
    }

    /** 业务主键按十进制字符串提供给页面，禁止转为前端数字。 */
    private static List<String> strings(List<Long> values) {
        return values.stream().map(String::valueOf).toList();
    }

    /** 所有新旧员工统一在事务内按主键顺序保留共享锁，防止编辑与离职调整穿透。 */
    private Map<Long, EmployeeEntity> lock(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        // 已有角色范围和员工姓名权仍须在当前会话内生效。
        var scope = resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE);
        var keys = List.copyOf(ids);
        var selected = new HashMap<Long, EmployeeEntity>();
        for (int start = 0; start < keys.size(); start += CHUNK) {
            var batch = keys.subList(start, Math.min(start + CHUNK, keys.size()));
            for (var person : employees.shareForCutting(batch, scope)) {
                selected.put(person.getId(), person);
            }
        }
        // 不可见旧成员不能在没有完整权限时被局部替换或清空。
        check(selected.keySet().equals(ids), INVALID);
        return selected;
    }

    /**
     * 传入锁定的主单、旧值和按岗提交的人员，合并完整的必填校验值。
     * 新建无旧单，审核无输入。改期和审核检查所有已登记岗位，其余仅核本次明确提交的岗位。
     */
    List<Change> prepare(CuttingEntity plan, CuttingEntity previous, CuttingDTO input) {
        boolean creating = previous == null;
        boolean inspectAll = input == null || !creating && !Objects.equals(plan.getCutDate(), previous.getCutDate());
        var requested = new EnumMap<Duty, List<Long>>(Duty.class);
        if (input != null) {
            for (var duty : Duty.values()) {
                var values = duty.input.apply(input);
                if (values != null) requested.put(duty, parse(values));
            }
        }
        if (!inspectAll && requested.isEmpty()) return List.of();
        // 主单已锁定。未提交的岗位保持不动，不允许从其他计划借用成员。
        require(TransactionSynchronizationManager.isActualTransactionActive());
        Map<Duty, List<Long>> initial = creating ? Map.of() :
                load(List.of(plan.getId()), inspectAll ? EnumSet.allOf(Duty.class) : requested.keySet())
                        .getOrDefault(plan.getId(), Map.of());
        if (initial.isEmpty() && requested.isEmpty()) return List.of();
        // 无登记和无输入均不要求人员路径。改期或审核已有登记时也必须核对来源。
        RequestUtil.requireOpenRoute(SOURCE);
        require(readable() && fields.canView(PLAN, "cutDate"));
        var affected = EnumSet.noneOf(Duty.class);
        affected.addAll(requested.keySet());
        affected.addAll(initial.keySet());
        var ids = new TreeSet<Long>();
        for (var duty : affected) {
            // 同岗整体核权。改期和审核不借录入权，新增和修改分别复核可写字段。
            require(fields.canView(PLAN, duty.key));
            if (requested.containsKey(duty)) {
                require(fields.canEdit(creating ? PLAN + "Create" : PLAN, duty.key));
                ids.addAll(requested.get(duty));
            }
            ids.addAll(initial.getOrDefault(duty, List.of()));
        }
        var locked = lock(ids);
        var changes = new ArrayList<Change>();
        var today = DateUtil.today();
        for (var duty : affected) {
            var old = initial.getOrDefault(duty, List.of());
            var desired = requested.getOrDefault(duty, old);
            // 原岗在当前范围内可清除失效人员。新分配须同时符合在用条件和计划裁剪日。
            checkActive(old, desired, locked, plan.getCutDate(), today);
            if (previous != null) duty.validation.accept(previous, strings(old));
            duty.validation.accept(plan, strings(desired));
            if (!old.equals(desired)) changes.add(new Change(duty, old.size(), desired));
        }
        // 锁等待后复核有效会话，直到主单提交前仍保留人员锁。
        RequestUtil.verifyCurrentSession();
        return List.copyOf(changes);
    }

    /** 历史回读和撤销不校验今日在职，变更新增人员不得绕过原在职选择器。 */
    private static void checkActive(List<Long> old, List<Long> desired, Map<Long, EmployeeEntity> locked,
                                    LocalDate cutDate, LocalDate today) {
        var known = new HashSet<>(old);
        for (var id : desired) {
            // 与人员来源共用入职日和离职日边界，离职当日已不在职。
            var employee = locked.get(id);
            check(cutDate != null && employee != null && employee.getHireDate() != null
                    && PersonnelService.active(employee, cutDate)
                    && (known.contains(id) || PersonnelService.active(employee, today)), INVALID);
        }
    }

    /** 主单添加或版本更新成功后按岗保存，原登记数量不符或任一写入失败则整笔回滚。 */
    void save(Long planId, List<Change> changes) {
        if (changes.isEmpty()) return;
        require(planId != null && TransactionSynchronizationManager.isActualTransactionActive());
        RequestUtil.verifyCurrentSession();
        for (var change : changes) {
            // 仅替换显式变化的岗位。更新必须匹配本单、本岗和原行数。
            if (change.originalSize() > 0) {
                var match = Wrappers.lambdaQuery(CuttingCrewEntity.class)
                        .eq(CuttingCrewEntity::getPlanId, planId)
                        .eq(CuttingCrewEntity::getDuty, change.duty().name());
                check(crew.delete(match) == change.originalSize(), "裁剪责任人已变化，请刷新核对");
            }
            int seq = 0;
            for (var employeeId : change.desired()) {
                var entry = new CuttingCrewEntity();
                entry.setPlanId(planId);
                entry.setDuty(change.duty().name());
                entry.setEmployeeId(employeeId);
                entry.setSeq(++seq);
                check(crew.insert(entry) == 1, "登记裁剪责任人失败");
            }
        }
    }
}