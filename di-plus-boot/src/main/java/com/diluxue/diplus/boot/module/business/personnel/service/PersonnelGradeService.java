package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeGradeDao;
import com.diluxue.diplus.boot.module.business.personnel.grade.dao.PersonnelGradeDao;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.PersonnelGradeAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.PersonnelGradeUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.dto.query.PersonnelGradeQueryDTO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.entity.PersonnelGradeEntity;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.vo.PersonnelGradeExcelVO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.vo.PersonnelGradeVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 职务等级的独立范围校验与版本化维护。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PersonnelGradeService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "personnelGrade";
    /** 无薪资查看许可时从导出模型中彻底去掉金额列。 */
    private static final List<String> NON_SALARY_COLUMNS = List.of("code", "name", "enabled", "complement",
            "sortOrder", "remark", "createTime", "updateTime", "createByName", "updateByName");
    /** 查询和历史投影都通过专属路由再核对薪资授权。 */
    private static final String SALARY_ROUTE = "GET /openapi/personnel/grade/{id}/salary";
    private final PersonnelGradeDao dao;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final EmployeeGradeDao history;

    /** 职务等级取当前操作人自己的部门及本人范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.PERSONNEL_GRADE;
    /** 统一不可读、缺失和版本冲突提示，不回显等级或部门信息。 */
    private static final String CHANGED = "等级已变化或不在可用范围内，请重新查询";

    /** 判断业务条件 -> 失败仅记录固定原因 -> 抛出业务异常并由调用事务回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 不写名称、用户输入和请求体。
            log.error("职务等级校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 权限取交集 -> 任一缺失时阻断查询或变更。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            // 记录当前操作人，拒绝响应不包含业务资料。
            log.error("职务等级权限不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对职务等级的操作权、字段与记录范围");
        }
    }

    /** 获取当前用户与有效权限 -> 区分系统管理员身份与普通角色 -> 仅接受精确操作码。 */
    private static boolean allowed(String action) {
        // 开放应用和代办人使用当前受限身份，不按角色名特判。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains("personnel:grade:" + action));
    }

    /** 复核薪资操作及字段 -> 核对外部应用独立授权 -> 再按收窄后的字段检查。 */
    public boolean canReadSalary() {
        if (!allowed("query") || !allowed("salary") || !fields.canView(RESOURCE, "salary")) return false;
        try {
            RequestUtil.requireOpenRoute(SALARY_ROUTE);
            return allowed("query") && allowed("salary") && fields.canView(RESOURCE, "salary");
        } catch (BusinessException denied) {
            // 同一档案允许仅看编码与编制，不能通过列表或导出试探薪资。
            return false;
        }
    }

    /** 查询人员薪资时单独校验档案范围，仅返回有权查看的档案最低薪资。 */
    @Transactional(readOnly = true)
    public PersonnelGradeVO.Salary querySalary(Long id) {
        require(canReadSalary());
        var query = scoped(Wrappers.lambdaQuery(PersonnelGradeEntity.class)
                .select(PersonnelGradeEntity::getSalary, PersonnelGradeEntity::getId).eq(PersonnelGradeEntity::getId, id));
        var row = dao.selectOne(query);
        check(row != null, CHANGED);
        var result = new PersonnelGradeVO.Salary();
        result.setSalary(row.getSalary());
        return result;
    }

    /** 只读查询从数据库投影排除无权金额。变更事务取锁内原值后只持久化实际改动。 */
    private static void project(LambdaQueryWrapper<PersonnelGradeEntity> query, boolean salary) {
        if (!salary) query.select(PersonnelGradeEntity.class, column -> !"salary".equals(column.getProperty()));
    }

    /** 复核查询与目标操作 -> 变更前重新校验有效会话。 */
    private static void writable(String action) {
        // 写入不能借新增、删除权限绕过查询。
        require(allowed("query") && allowed(action));
        RequestUtil.verifyCurrentSession();
    }

    /** 校验查看和新增填写的交集 -> 未给值的非必填字段不要求授权。 */
    private void creating(String key, Object value) {
        // 提供了受控值才核验。
        if (value != null) require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
    }

    /** 绑定当前部门和本人范围 -> 保持分页、详情、导出与引用在同一边界。 */
    private LambdaQueryWrapper<PersonnelGradeEntity> scoped(LambdaQueryWrapper<PersonnelGradeEntity> query) {
        // 禁止以额外人员查看范围扩展等级可选项。
        return scopes.query(query, SCOPE, PersonnelGradeEntity::getDepartmentId, PersonnelGradeEntity::getCreateBy);
    }

    /**
     * 校验查询条件 -> 按真实主键限定本人或部门 -> 写入口再对该行加排它锁 -> 拒绝失效记录。
     * @param id 目标等级记录
     * @param lock 是否在当前写事务内锁定该记录
     * @return 当前有权操作的记录
     */
    private PersonnelGradeEntity record(Long id, boolean lock) {
        // 先交给既有权限包装器再追加锁，避免原始 SQL 侵入权限条件。
        require(allowed("query"));
        var q = scoped(Wrappers.lambdaQuery(PersonnelGradeEntity.class).eq(PersonnelGradeEntity::getId, id));
        if (lock) q.last("FOR UPDATE");
        else project(q, canReadSalary());
        // 数据不存在和授权不足给予同一提示，禁止探测范围外的记录。
        var row = dao.selectOne(q);
        check(row != null, CHANGED);
        return row;
    }


    /** 复核查询操作、编码、名称与启用状态 -> 仅在三个字段都可见时允许选用及回显。 */
    public boolean canReference() {
        // 不能以业务员工查询权替代职务等级权限。
        return allowed("query") && fields.canView(RESOURCE, "code") && fields.canView(RESOURCE, "name")
                && fields.canView(RESOURCE, "enabled");
    }

    /** 校验档案权限 -> 有效状态与关键词同时过滤 -> 限定部门和本人后按编码、主键取选项。 */
    @Transactional(readOnly = true)
    public List<SelectOptionVO> options(String keyword) {
        // 启停状态也是选项过滤依据。
        require(canReference());
        check(keyword == null || keyword.length() <= 100, "等级关键词过长");
        // 同名不合并，原键作为选项值。
        var query = Wrappers.lambdaQuery(PersonnelGradeEntity.class)
                .select(PersonnelGradeEntity::getId, PersonnelGradeEntity::getCode, PersonnelGradeEntity::getName)
                .eq(PersonnelGradeEntity::getEnabled, true);
        if (StringUtils.isNotBlank(keyword)) {
            // 主组合只在授权编码和名称上匹配。
            query.and(q -> q.like(PersonnelGradeEntity::getCode, keyword.strip())
                    .or().like(PersonnelGradeEntity::getName, keyword.strip()));
        }
        // 搜索词变化重新取数，停用项只从单据历史回显。
        var ordered = scoped(query)
                .orderByAsc(fields.canView(RESOURCE, "sortOrder"), PersonnelGradeEntity::getSortOrder)
                .orderByAsc(PersonnelGradeEntity::getCode, PersonnelGradeEntity::getId);
        return dao.selectList(new Page<>(1, 100, false), ordered).stream().map(row ->
                new SelectOptionVO(row.getId(), row.getCode() + " · " + row.getName())).toList();
    }

    /**
     * 核对关联来源的菜单、开放路由与字段 -> 按部门和本人范围读取 -> 写入时稳定排序加共享锁。
     * @param ids 需要核实的档案主键，来自员工已存历史或本次真实选择
     * @param snapshotId 非空时仅该项允许在写事务内冻结档案原值，不把原始对象传给控制器
     * @return 有权访问的来源。部分失权时整个历史不返回，避免用缺行或顺序反推
     */
    Map<Long, PersonnelGradeEntity> sources(Set<Long> ids, Long snapshotId) {
        if (ids.isEmpty()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/personnel/grade/{id}");
        require(canReference() && (snapshotId == null || ids.contains(snapshotId)));
        var query = scoped(Wrappers.lambdaQuery(PersonnelGradeEntity.class)
                .select(PersonnelGradeEntity::getId, PersonnelGradeEntity::getCode, PersonnelGradeEntity::getName,
                        PersonnelGradeEntity::getEnabled, PersonnelGradeEntity::getVersion)
                .in(PersonnelGradeEntity::getId, ids)).orderByAsc(PersonnelGradeEntity::getId);
        if (snapshotId != null) query.last("FOR SHARE");
        var found = dao.selectList(query).stream().collect(Collectors.toMap(PersonnelGradeEntity::getId, item -> item));
        require(found.keySet().equals(ids));
        if (snapshotId != null) {
            // 已持有等级共享锁，仅读取当前选择的金额，供服务内部留存系统快照。
            var snapshot = dao.selectOne(scoped(Wrappers.lambdaQuery(PersonnelGradeEntity.class)
                    .select(PersonnelGradeEntity::getId, PersonnelGradeEntity::getSalary)
                    .eq(PersonnelGradeEntity::getId, snapshotId)).last("FOR SHARE"));
            require(snapshot != null);
            found.get(snapshotId).setSalary(snapshot.getSalary());
        }
        return found;
    }

    /** 查询操作权 -> 授权表头与关键词 -> 动态筛选及部门范围在计数之前生效。 */
    private LambdaQueryWrapper<PersonnelGradeEntity> conditions(PersonnelGradeQueryDTO input) {
        // 分页与导出采用同一判定。
        require(allowed("query"));
        boolean salary = canReadSalary();
        // 隐藏金额后，表头过滤和排序同样不能用于推算金额。
        if (input.getHeaderSort() != null && "salary".equals(input.getHeaderSort().getField())
                || input.getHeaderFilters() != null && input.getHeaderFilters().stream()
                .anyMatch(item -> item != null && "salary".equals(item.getField()))) require(salary);
        var query = scoped(design.restrict(input.toWrapper(), RESOURCE, input.getExtensionFilter()));
        project(query, salary);
        return query;
    }

    /** 复核分页入参 -> 提交受限查询 -> 批量回填动态列与人员名称。 */
    @Transactional(readOnly = true)
    public PageResult<PersonnelGradeVO> queryPage(PersonnelGradeQueryDTO input) {
        // 仅按当前身份和公司范围取数。
        Page<PersonnelGradeEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), conditions(input));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 按原档主键校验范围 -> 读取当前版本与授权动态值。 */
    @Transactional(readOnly = true)
    public PersonnelGradeVO queryDetail(Long id) {
        // 停用项仍能在有权档案中查看，并可单独重新启用。
        return views(List.of(record(id, false)), true).getFirst();
    }

    /** 复制授权输出模型 -> 批量补齐审计姓名与当前公司动态字段。 */
    private List<PersonnelGradeVO> views(List<PersonnelGradeEntity> rows, boolean detail) {
        // 列表和详情复用同一份字段资源。
        var result = BeanUtil.copyList(rows, PersonnelGradeVO.class);
        // 由共用审计和设计服务复核人员、字段及公司布局。
        users.fillAuditNames(result, RESOURCE, detail);
        if (!canReadSalary()) result.forEach(item -> item.setSalary(null));
        design.fill(RESOURCE, result);
        return result;
    }

    /** 复核导出与查询授权 -> 按完整查询取全部行 -> 转换状态与姓名 -> 同序追加公司可见动态列。 */
    @Transactional(readOnly = true)
    public PersonnelGradeExcelVO.Sheet exportRows(PersonnelGradeQueryDTO input) {
        // 导出操作、查询、表头和动态字段四项共同控制返回内容。
        require(allowed("export"));
        // 多取一条识别超限，禁止静默截断或只导出当前页。
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(input));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        // 固定字段由 ExcelUtil 依据字段目录再次裁剪，不输出归属和审计账号主键。
        var values = views(source, false);
        var rows = values.stream().map(value -> {
            // 启停只按授权的档案字段转为文字。
            var row = BeanUtil.copy(value, PersonnelGradeExcelVO.class);
            row.setEnabled(Boolean.TRUE.equals(value.getEnabled()) ? "启用" : "停用");
            row.setCreateTime(Objects.toString(value.getCreateTime(), null));
            row.setUpdateTime(Objects.toString(value.getUpdateTime(), null));
            return row;
        }).toList();
        // 与列表完全一致的列顺序，统一解析人员与字典文字。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new PersonnelGradeExcelVO.Sheet(rows, canReadSalary() ? null : NON_SALARY_COLUMNS, columns);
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

    /** 清除两端空白 -> 拒绝空编码或空名称 -> 保留备注的可清空语义。 */
    private static void normalize(PersonnelGradeEntity row) {
        // 编码和名称不可被仅含空白的内容覆盖。
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
        check(row.getCode() != null && row.getName() != null, "编码和名称不能为空");
        // 仅操作明确提交后的合并值，不将空格当作新名称。
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        check(row.getSortOrder() != null && row.getSortOrder() >= 0
                && (row.getComplement() == null || row.getComplement() >= 0), "排序号和编制人数必须是非负整数");
        var salary = row.getSalary();
        check(salary == null || salary.signum() >= 0 && salary.scale() <= 2
                && salary.precision() - salary.scale() <= 14, "最低薪资最多十四位整数和两位小数，不能为负");
    }

    /** 金额按数值比较，尾随零不触发审计或版本变化。 */
    private static boolean salaryChanged(BigDecimal original, BigDecimal next) {
        return original == null ? next != null : next == null || original.compareTo(next) != 0;
    }

    /** 将重复等级编码转换为业务冲突 -> 保留冲突提示但不输出受控编码。 */
    private static BusinessException conflict() {
        // 不写异常中的键值、SQL 或冲突行名称。
        log.error("职务等级编码冲突");
        return new BusinessException(UserErrorCode.PARAM_ERROR, "等级编码已存在");
    }

    /** 复核新增授权和填写权 -> 以实际建档部门初始启用 -> 主档与动态值同事务保存。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PERSONNEL_GRADE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增职务等级")
    public String create(PersonnelGradeAddDTO input) {
        // 不允许新增角色写入普通查看范围外的列。
        writable("add");
        if (input.getSalary() != null) require(canReadSalary());
        creating("salary", input.getSalary());
        creating("complement", input.getComplement());
        creating("sortOrder", input.getSortOrder());
        creating("code", input.getCode());
        creating("name", input.getName());
        creating("remark", input.getRemark());
        // 由服务端设置部门和持久化版本，主键由系统分配。
        var row = BeanUtil.copy(input, PersonnelGradeEntity.class);
        row.setDepartmentId(department());
        row.setVersion(0);
        // 初始启用不接受请求覆盖，后续由独立启停操作维护。
        row.setEnabled(true);
        if (row.getSortOrder() == null) row.setSortOrder(0);
        normalize(row);
        // 校验本次新增实际可填写的公司必填及值规则。
        design.validateRequired(RESOURCE, row, null);
        // 冲突由生成列唯一索引最终兜底。
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.insert(row) == 1, CHANGED);
        } catch (DuplicateKeyException duplicate) {
            throw conflict();
        }
        // 扩展失败会回滚主档，成功才提供真实主键。
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        log.info("职务等级新增，主键 {}", row.getId());
        return row.getId().toString();
    }

    /** 先按真实范围加排它锁 -> 核对调用方最后读到的版本 -> 返回锁内原记录。 */
    private PersonnelGradeEntity locked(Long id, Integer version) {
        // 启停、普通编辑和删除复用同一版本规则。
        var row = record(id, true);
        check(row.getVersion().equals(version), CHANGED);
        return row;
    }

    /** 锁定原版本 -> 只合并授权且明确提交的字段 -> 同事务保存动态值 -> 重新约束版本和范围更新。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PERSONNEL_GRADE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改职务等级")
    public void update(PersonnelGradeUpdateDTO input) {
        // 校验归属与预期版本后，框架增量合并会拒绝未授权提交。
        writable("update");
        if (fields.submitted(input, "salary")) require(canReadSalary());
        var old = locked(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, PersonnelGradeUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, PersonnelGradeEntity.class);
        normalize(row);
        // 公司追加规则按原值和合并结果判断，无权或既有空值不强制补录。
        design.validateRequired(RESOURCE, row, old);
        // 逐列仅写明确提交且归一化后有变化的字段，不覆盖隐藏值和原状态。
        var patch = Wrappers.lambdaUpdate(PersonnelGradeEntity.class)
                .eq(PersonnelGradeEntity::getId, old.getId()).eq(PersonnelGradeEntity::getVersion, old.getVersion());
        patch.set(fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode()),
                PersonnelGradeEntity::getCode, row.getCode());
        patch.set(fields.submitted(input, "name") && !Objects.equals(old.getName(), row.getName()),
                PersonnelGradeEntity::getName, row.getName());
        patch.set(fields.submitted(input, "salary") && salaryChanged(old.getSalary(), row.getSalary()),
                PersonnelGradeEntity::getSalary, row.getSalary());
        patch.set(fields.submitted(input, "complement") && !Objects.equals(old.getComplement(), row.getComplement()),
                PersonnelGradeEntity::getComplement, row.getComplement());
        patch.set(fields.submitted(input, "sortOrder") && !Objects.equals(old.getSortOrder(), row.getSortOrder()),
                PersonnelGradeEntity::getSortOrder, row.getSortOrder());
        patch.set(fields.submitted(input, "remark") && !Objects.equals(old.getRemark(), row.getRemark()),
                PersonnelGradeEntity::getRemark, row.getRemark());
        // 零改动不推进版本，只改动态列时同样参与并发保护。
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        // 原版本和部门范围必须在提交时仍然有效。
        patch.set(PersonnelGradeEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.update(new PersonnelGradeEntity(), scopes.update(patch, SCOPE,
                    PersonnelGradeEntity::getDepartmentId, PersonnelGradeEntity::getCreateBy)) == 1, CHANGED);
        } catch (DuplicateKeyException duplicate) {
            throw conflict();
        }
        // 日志只记录目标主键，不含编码、名称和备注。
        log.info("职务等级修改，主键 {}", old.getId());
    }

    /** 独立启停验权 -> 核原状态和版本 -> 写入预期状态并推进版本，保留已有关联。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PERSONNEL_GRADE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停职务等级")
    public void availability(PersonnelGradeUpdateDTO.Availability input) {
        // 普通资料编辑权不能更改状态。
        writable("availability");
        require(fields.canView(RESOURCE, "enabled"));
        fields.requireEdit(RESOURCE, "enabled");
        // 启停按显式目标值执行，旧请求不能反向切换。
        var old = locked(input.getId(), input.getVersion());
        check(input.getEnabled() != null && !input.getEnabled().equals(old.getEnabled()), CHANGED);
        // 同时限定主键、版本和原状态，范围由系统统一追加。
        var patch = Wrappers.lambdaUpdate(PersonnelGradeEntity.class)
                .eq(PersonnelGradeEntity::getId, old.getId()).eq(PersonnelGradeEntity::getVersion, old.getVersion())
                .eq(PersonnelGradeEntity::getEnabled, old.getEnabled())
                .set(PersonnelGradeEntity::getEnabled, input.getEnabled()).set(PersonnelGradeEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new PersonnelGradeEntity(), scopes.update(patch, SCOPE,
                PersonnelGradeEntity::getDepartmentId, PersonnelGradeEntity::getCreateBy)) == 1, CHANGED);
        log.info("职务等级启停，主键 {}", old.getId());
    }

    /** 锁原档 -> 核员工变更历史，不输出员工资料 -> 按版本和范围逻辑删除。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PERSONNEL_GRADE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除职务等级")
    public void delete(PersonnelGradeUpdateDTO.Action input) {
        // 先复核当前操作人及档案记录范围。
        writable("delete");
        var old = locked(input.getId(), input.getVersion());
        // 新关联持有同一原档共享锁。获取排它锁后按读已提交复核，历史关联和解除都要保留。
        check(!history.hasGrade(old.getId()), "该职务等级已有员工变更历史，请保留档案或改用停用");
        // 保留历史主键，唯一键仅对应仍在用的记录。
        var patch = Wrappers.lambdaUpdate(PersonnelGradeEntity.class)
                .eq(PersonnelGradeEntity::getId, old.getId()).eq(PersonnelGradeEntity::getVersion, old.getVersion())
                .set(PersonnelGradeEntity::getDeleted, true).set(PersonnelGradeEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new PersonnelGradeEntity(), scopes.update(patch, SCOPE,
                PersonnelGradeEntity::getDepartmentId, PersonnelGradeEntity::getCreateBy)) == 1, CHANGED);
        // 不输出关联或受控名称。
        log.info("职务等级删除，主键 {}", old.getId());
    }

    /**
     * 返回本服务负责的独立档案资源 -> 由公共设计服务登记真实来源。
     * @return 仅职务等级，声明过程不访问用户状态
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 只返回职务等级，员工历史沿员工权限读取。
        return Set.of(PageModule.personnelGrade);
    }

    /**
     * 复核资源与查询权限 -> 以真实主键及范围筛选 -> 仅返回当前用户可读的主键。
     * @param module 档案资源
     * @param ids 待核主键
     * @return 独立职务等级中仍有权查看的原键
     */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 只授权本档案，不借用员工等级文字或员工主键。
        require(module == PageModule.personnelGrade && canReference());
        if (ids.isEmpty()) return List.of();
        // 按原键批量复核记录范围，禁止按名称或工艺说明匹配。
        return dao.selectList(scoped(Wrappers.lambdaQuery(PersonnelGradeEntity.class)
                        .select(PersonnelGradeEntity::getId).in(PersonnelGradeEntity::getId, ids)))
                .stream().map(PersonnelGradeEntity::getId).toList();
    }
}
