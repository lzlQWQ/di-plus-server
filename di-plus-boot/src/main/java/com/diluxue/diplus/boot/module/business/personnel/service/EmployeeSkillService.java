package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeOperationDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeSkillDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeOperationEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.personnel.service.EmployeeSkillAccess.CONFLICT;
import static com.diluxue.diplus.boot.module.business.personnel.service.EmployeeSkillAccess.GROUP;
import static com.diluxue.diplus.boot.module.business.personnel.service.EmployeeSkillAccess.RESOURCE;
import static com.diluxue.diplus.boot.module.business.personnel.service.EmployeeSkillAccess.check;

/**
 * 业务员工的工序技能明细。员工版本与行版本一起校验，明细及扩展值同事务保存。
 * 工序来源不允许换绑，先移除旧行再新建时必须重新取得授权和版本。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeSkillService {

    /** 与明细工作簿共用上限，所有查询和写入限定单名员工。 */
    private static final int MAX_ROWS = 1000;
    /** 保留原工序评定的六档，不参与业务员工综合分计算。 */
    private static final Map<Integer, String> LEVELS = Map.of(
            100, "A+ 100", 88, "A 88", 63, "B 63", 38, "C 38", 13, "D 13", 0, "E 0");

    private final EmployeeSkillAccess access;
    private final EmployeeOperationDao skills;
    private final PageDesignService design;
    private final PersonnelService personnel;

    /** 候选按员工已有关系排除，保存时不信任下拉缓存。 */
    public List<SelectOptionVO> options(Long employeeId, String keyword) {
        return access.options(employeeId, keyword);
    }

    /**
     * 取得一名员工的全部已保存评定。查询与导出保留停用来源，不能把缺失来源替换为同名工序。
     * @param id 所属业务员工主键
     * @return 带员工和页面版本的可见明细
     */
    @Transactional(readOnly = true)
    public EmployeeSkillVO query(Long id) {
        // 对员工使用现有部门和本人权限，不从技能关联反查员工。
        var owner = access.employee(id, false, false);
        // 按明细主键排序，行序和工作簿保持一致。
        var rows = access.rows(owner, false);
        // 所有标签来自当前公司工序，不回显浏览器保存的旧称。
        var sources = access.sources(rows.stream().map(EmployeeOperationEntity::getOperationId).toList(), false, false);
        // 仅返回技能面板所需的员工信息。
        var result = new EmployeeSkillVO();
        result.setId(id);
        result.setEmployeeName(owner.getName());
        result.setVersion(owner.getVersion());
        result.setRevision(design.schema(RESOURCE).revision());
        result.setOperationSkills(rows.stream().map(row -> {
            // 行主键与当前工序主键分开传输。
            var line = new EmployeeSkillVO.Line();
            line.setId(row.getId());
            line.setVersion(row.getVersion());
            line.setSkillOperationId(row.getOperationId());
            line.setOperationName(access.label(sources.get(row.getOperationId())));
            line.setOperationLevel(row.getOperationLevel());
            return line;
        }).toList());
        design.fillRows(RESOURCE, id, GROUP, result.getOperationSkills(), EmployeeSkillVO.Line::getId);
        return result;
    }

    /**
     * 生成动态明细的工作簿依据。导入只产生草稿，实际改动仍走修改权限。
     * @param section 唯一允许的工序技能分组
     * @param preview 是否预览导入
     */
    @Transactional(readOnly = true)
    public EmployeeSkillVO workbook(Long id, String section, boolean preview) {
        check(GROUP.equals(section), "请核对员工工序技能分组");
        access.require(preview ? "import" : "export");
        if (preview) {
            access.write("skillUpdate");
            // 失去员工在职条件后仍允许查看历史，不能生成可编辑草稿。
            access.employee(id, false, true);
        }
        return query(id);
    }

    /** 不要求事先配置动态列，普通导出包含全部已核准明细。 */
    @Transactional(readOnly = true)
    public EmployeeSkillExcelVO.Sheet export(Long id) {
        access.require("export");
        // 静态与动态导出使用同一批可见行。
        var doc = query(id);
        check(!doc.getOperationSkills().isEmpty() && doc.getOperationSkills().size() <= MAX_ROWS, "请核对已保存的工序技能行数");
        // 不导出员工登录账号、工资、其他评分或内部主键。
        var rows = doc.getOperationSkills().stream().map(line -> {
            // 工序及评定均转成当前可读文字。
            var out = new EmployeeSkillExcelVO();
            out.setEmployeeName(doc.getEmployeeName());
            out.setOperationName(line.getOperationName());
            out.setLevel(LEVELS.get(line.getOperationLevel()));
            return out;
        }).toList();
        // 只附加本分组的可见公司列。
        var schema = design.schema(RESOURCE);
        // 已隐藏列不通过普通导出重新显示。
        var hidden = schema.appearance() == null ? null : schema.appearance().hidden();
        // 与明细行以相同顺序展开，人员和字典按通用报表规则转换。
        var columns = schema.fields().stream().filter(c -> c.field().active()
                        && ("rows." + GROUP).equals(c.field().anchor()) && (hidden == null || !hidden.contains(c.field().code())))
                .map(c -> new ExcelUtil.DynamicColumn(c.field().name(), doc.getOperationSkills().stream()
                        .<Object>map(row -> PageWorkbook.reportText(c, row.getRowExtensions() == null ? null
                                : row.getRowExtensions().get(c.field().code()))).toList())).toList();
        return new EmployeeSkillExcelVO.Sheet(rows, columns);
    }

    /**
     * 验证新增或更新集合，拒绝混用、重复、换绑、跨员工以及非六档评定。
     * @param existing 当前员工的未删除行
     * @param submitted 本次提交行
     * @param creating 仅新增时为真
     * @return 按原行键索引的已核准关系
     */
    static Map<Long, EmployeeOperationEntity> validate(List<EmployeeOperationEntity> existing,
                                                        List<EmployeeSkillDTO.Line> submitted, boolean creating) {
        check(submitted != null && !submitted.isEmpty() && submitted.size() <= MAX_ROWS,
                "一次请提交 1 至 1000 行工序技能");
        check(!creating || existing.size() + submitted.size() <= MAX_ROWS, "每名员工最多登记 1000 道工序");
        // 原始行键只允许从当前员工的未删除集合中取值。
        var original = existing.stream().collect(Collectors.toMap(EmployeeOperationEntity::getId, Function.identity()));
        // 每名员工同一工序只允许一项有效评定。
        var operations = new HashSet<Long>();
        if (creating) existing.forEach(row -> operations.add(row.getOperationId()));
        // 编辑时还要拒绝同一行被二次提交。
        var ids = new HashSet<Long>();
        for (var line : submitted) {
            check(line != null && line.getSkillOperationId() != null && line.getSkillOperationId() > 0,
                    "请选择评定工序");
            check(line.getOperationLevel() != null && LEVELS.containsKey(line.getOperationLevel()),
                    "请选择 A+、A、B、C、D 或 E 对应的等级");
            check(operations.add(line.getSkillOperationId()), "该员工的评定工序重复");
            if (creating) {
                check(line.getId() == null && line.getVersion() == null, "新增工序技能不能指定行主键和版本");
            } else {
                // 固定工序主键，禁止通过行键或名称把已有动态值移给另一道工序。
                var old = original.get(line.getId());
                check(old != null && ids.add(line.getId()) && Objects.equals(line.getVersion(), old.getVersion())
                        && Objects.equals(line.getSkillOperationId(), old.getOperationId()), CONFLICT);
            }
        }
        return original;
    }

    /** 锁顺序为所属员工、来源工序、员工技能，以便与工序删除的引用检查互斥。 */
    private EmployeeEntity owner(Long id, Integer version, Integer revision, String action) {
        access.write(action);
        // 员工所有写路径均通过同一范围锁，禁用员工的旧关系可显式清除。
        var employee = access.employee(id, true, !"skillDelete".equals(action));
        check(Objects.equals(employee.getVersion(), version), CONFLICT);
        design.verifyRevision(RESOURCE, revision);
        return employee;
    }

    /** 新增或更新本次选择的技能行，未提交行及其动态字段保持不变。 */
    @Transactional(rollbackFor = Exception.class)
    public void save(Long id, EmployeeSkillDTO input, boolean creating) {
        // 先校验独立的新增或修改权限，不能借用员工普通保存动作。
        check(Objects.equals(id, input.getEmployeeId()), CONFLICT);
        var employee = owner(id, input.getVersion(), input.getRevision(), creating ? "skillAdd" : "skillUpdate");
        // 在锁定工序前排除伪造行键和跨员工行。
        var submitted = input.getOperationSkills();
        validate(access.rows(employee, false), submitted, creating);
        access.sources(submitted.stream().map(EmployeeSkillDTO.Line::getSkillOperationId).toList(), true, true);
        // 加锁后重核当前行版本和业务唯一键。
        var existing = validate(access.rows(employee, true), submitted, creating);
        if (!creating && submitted.stream().anyMatch(line ->
                !Objects.equals(existing.get(line.getId()).getOperationLevel(), line.getOperationLevel()))) {
            access.grade();
        }
        RequestUtil.verifyCurrentSession();
        // 新增行的旧键为 null。明细动态字段由页面服务区分新增与编辑。
        var oldKeys = submitted.stream().map(EmployeeSkillDTO.Line::getId).toList();
        // 新行主键使用持久层分配值，禁止使用客户端临时键。
        var newKeys = new ArrayList<Long>(submitted.size());
        for (var line : submitted) newKeys.add(creating ? insert(id, line) : line.getId());
        // 清除某一列需显式传空数组，遗漏键及遗漏行沿用旧值。
        boolean extra = design.saveRowChanges(RESOURCE, id, GROUP, submitted, oldKeys, newKeys, Set.of());
        // 没有实际变化时不产生新员工版本或审计记录。
        boolean changed = creating;
        if (!creating) {
            for (var line : submitted) {
                // 普通评分与动态字段均在所属员工事务内落盘。
                var old = existing.get(line.getId());
                if (!Objects.equals(old.getOperationLevel(), line.getOperationLevel())
                        || extra && line.getRowExtensions() != null && !line.getRowExtensions().isEmpty()) {
                    update(old, line.getOperationLevel(), false);
                    changed = true;
                }
            }
        }
        if (changed) personnel.commitSkills(employee);
    }

    /** 仅插入本员工和当前核准的工序，不读取外部传入的名称。 */
    private Long insert(Long employeeId, EmployeeSkillDTO.Line line) {
        // 数据库唯一键在并发或异常重试时兜底。
        var row = new EmployeeOperationEntity();
        row.setEmployeeId(employeeId);
        row.setOperationId(line.getSkillOperationId());
        row.setOperationLevel(line.getOperationLevel());
        row.setVersion(1);
        row.setDeleted(0);
        try {
            check(skills.insert(row) == 1 && row.getId() != null, CONFLICT);
        } catch (DuplicateKeyException duplicate) {
            log.error("员工工序技能 - 有效工序重复");
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请刷新后核对该员工已登记的工序");
        }
        return row.getId();
    }

    /** 修改等级或显式移除，保持原员工、工序和记录主键不变。 */
    private void update(EmployeeOperationEntity old, Integer level, boolean remove) {
        // 更新条件固定当前员工和原始版本，不因同名或列表位置变更而改变目标。
        var where = Wrappers.lambdaUpdate(EmployeeOperationEntity.class)
                .eq(EmployeeOperationEntity::getId, old.getId())
                .eq(EmployeeOperationEntity::getEmployeeId, old.getEmployeeId())
                .eq(EmployeeOperationEntity::getOperationId, old.getOperationId())
                .eq(EmployeeOperationEntity::getVersion, old.getVersion())
                .set(remove, EmployeeOperationEntity::getDeleted, 1)
                .set(!remove && !Objects.equals(old.getOperationLevel(), level), EmployeeOperationEntity::getOperationLevel, level)
                .set(EmployeeOperationEntity::getVersion, old.getVersion() + 1);
        check(skills.update(new EmployeeOperationEntity(), where) == 1, CONFLICT);
    }

    /** 删除单条已保存的评定，动态列删除权限不足时整笔拒绝。 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long rowId, EmployeeSkillDTO.Removal input) {
        // 离职员工仍需按原范围核准，不能以其他员工的行来解除引用。
        check(Objects.equals(id, input.getEmployeeId()) && Objects.equals(rowId, input.getRowId()), CONFLICT);
        var employee = owner(id, input.getVersion(), input.getRevision(), "skillDelete");
        // 先核对行归属，再按固定顺序锁来源和对应行。
        var original = find(access.rows(employee, false), rowId, input.getRowVersion());
        access.sources(List.of(original.getOperationId()), true, false);
        // 仅移除这条稳定行键的扩展，其他明细不变化。
        var current = find(access.rows(employee, true), rowId, input.getRowVersion());
        check(Objects.equals(current.getOperationId(), original.getOperationId()), CONFLICT);
        RequestUtil.verifyCurrentSession();
        design.saveRowChanges(RESOURCE, id, GROUP, List.of(), List.of(), List.of(), Set.of(rowId));
        update(current, null, true);
        personnel.commitSkills(employee);
    }

    /** 列表为空、行不在本员工下或版本变化均不披露其他员工的行状态。 */
    static EmployeeOperationEntity find(List<EmployeeOperationEntity> rows, Long id, Integer version) {
        // 只按原主键和版本定位，不用其他字段探测未知来源。
        var row = rows.stream().filter(item -> Objects.equals(item.getId(), id)
                && Objects.equals(item.getVersion(), version)).findFirst();
        check(row.isPresent(), CONFLICT);
        return row.orElseThrow();
    }
}
