package com.diluxue.diplus.boot.module.business.workstation.equipment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationPlanDao;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.workstation.equipment.constant.WorkstationEquipmentStatus;
import com.diluxue.diplus.boot.module.business.workstation.equipment.dao.WorkstationEquipmentDao;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.WorkstationEquipmentAddDTO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.WorkstationEquipmentUpdateDTO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.query.WorkstationEquipmentQueryDTO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.entity.WorkstationEquipmentEntity;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo.WorkstationEquipmentExcelVO;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.vo.WorkstationEquipmentVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 设备组与机台的两级范围校验与版本化维护。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkstationEquipmentService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "workstationEquipment";
    private final WorkstationEquipmentDao dao;
    private final WorkstationPlanDao plans;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;

    /** 上级与明细各取当前操作人自己的部门及本人范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.WORKSTATION_EQUIPMENT;
    /** 统一不可读、缺失和版本冲突提示，不回显目录或部门信息。 */
    private static final String CHANGED = "目录已变化或不在可用范围内，请重新查询";

    /** 判断业务条件 -> 失败仅记录固定原因 -> 抛出业务异常并由调用事务回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 不写名称、用户输入和请求体。
            log.error("设备组与机台校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 权限取交集 -> 任一缺失时阻断查询或变更。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            // 记录当前操作人，拒绝响应不包含业务资料。
            log.error("设备组与机台权限不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对设备档案的操作权、字段与记录范围");
        }
    }

    /** 获取当前用户与有效权限 -> 区分系统管理员身份与普通角色 -> 仅接受精确操作码。 */
    private static boolean allowed(String action) {
        // 开放应用和代办人使用当前受限身份，不按角色名特判。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains("workstation:equipment:" + action));
    }

    /** 复核查询与目标操作 -> 变更前重新校验有效会话。 */
    private static void writable(String action) {
        // 写入不能借新增、删除权限绕过查询。
        require(allowed("query") && allowed(action));
        RequestUtil.verifyCurrentSession();
    }

    /** 校验查看和新增填写的交集 -> 未给值的非必填字段不要求授权。 */
    private void creating(String key, Object value) {
        // 设备组不要求关联字段填写权限，提供了受控值才核验。
        if (value != null) require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
    }

    /** 绑定当前部门和本人范围 -> 保持分页、详情、导出与引用在同一边界。 */
    private LambdaQueryWrapper<WorkstationEquipmentEntity> scoped(LambdaQueryWrapper<WorkstationEquipmentEntity> query) {
        // 禁止以额外人员查看范围扩展设备组可选项。
        return scopes.query(query, SCOPE, WorkstationEquipmentEntity::getDepartmentId, WorkstationEquipmentEntity::getCreateBy);
    }

    /** 复核目录关系、状态及名称 -> 开放应用还须具备原档详情路径。 */
    private void relation() {
        // 设备组名称是关联显示的唯一来源，不能回退为主键或不可见的编码。
        require(fields.canView(RESOURCE, "parentId") && fields.canView(RESOURCE, "status") && fields.canView(RESOURCE, "name"));
        RequestUtil.requireOpenRoute("GET /openapi/workstation/equipment/{id}");
    }

    /**
     * 校验查询条件 -> 按真实主键限定本人或部门 -> 写入口再对该行加排它锁 -> 拒绝失效记录。
     * @param id 目标目录记录
     * @param lock 是否在当前写事务内锁定该记录
     * @return 当前有权操作的记录
     */
    private WorkstationEquipmentEntity record(Long id, boolean lock) {
        // 先交给既有权限包装器再追加锁，避免原始 SQL 侵入权限条件。
        require(allowed("query"));
        var q = scoped(Wrappers.lambdaQuery(WorkstationEquipmentEntity.class).eq(WorkstationEquipmentEntity::getId, id));
        if (lock) q.last("FOR UPDATE");
        // 数据不存在和授权不足给予同一提示，禁止探测范围外的记录。
        var row = dao.selectOne(q);
        check(row != null, CHANGED);
        return row;
    }

    /** 仅机台需要复核父键 -> 限定设备组并核对类型 -> 取实时可见的名称来源。 */
    private WorkstationEquipmentEntity parent(Long id, boolean lock) {
        if (id == null) return null;
        // 上级与子级分别检查范围，禁止用孙级或其他类型冒充父级。
        relation();
        var root = record(id, lock);
        check(root.getParentId() == null, CHANGED);
        return root;
    }

    /** 先核查询权和上级 -> 叠加表头、关键词、动态条件 -> 计数前限制记录范围。 */
    private LambdaQueryWrapper<WorkstationEquipmentEntity> conditions(WorkstationEquipmentQueryDTO input, WorkstationEquipmentEntity root) {
        // 上级已按当前范围读取，机台记录还须确属同一设备组。
        require(allowed("query"));
        var q = input.toWrapper();
        if (root != null) q.eq(WorkstationEquipmentEntity::getParentId, root.getId());
        // 动态筛选同样参与分页总数和整份导出。
        return scoped(design.restrict(q, RESOURCE, input.getExtensionFilter()));
    }

    /** 读取本层上级 -> 执行分页 -> 按当前主键批量回填动态列和审计姓名。 */
    @Transactional(readOnly = true)
    public PageResult<WorkstationEquipmentVO> queryPage(WorkstationEquipmentQueryDTO input) {
        // 当前页只展示同一层的数据，前端切换上级必须重新请求。
        var root = parent(input.getParentId(), false);
        var filter = conditions(input, root);
        Page<WorkstationEquipmentEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filter);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), root, false));
    }

    /** 读取本级 -> 复核关联上级 -> 从同一读视图取得可见资料。 */
    @Transactional(readOnly = true)
    public WorkstationEquipmentVO queryDetail(Long id) {
        // 避免撤权后通过旧详情地址访问子级。
        var row = record(id, false);
        var root = parent(row.getParentId(), false);
        return views(List.of(row), root, true).getFirst();
    }

    /** 映射授权返回模型 -> 实时取得父级名称 -> 按可见主键补齐审计和动态字段。 */
    private List<WorkstationEquipmentVO> views(List<WorkstationEquipmentEntity> rows, WorkstationEquipmentEntity root, boolean detail) {
        // 设备组和机台分别维护扩展，不能复制上级扩展或名称至本级保存值。
        var result = BeanUtil.copyList(rows, WorkstationEquipmentVO.class);
        if (root != null) result.forEach(value -> value.setParentName(root.getName()));
        // 由共用审计和设计服务复核人员、字段及公司布局。
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 复核本层和上级 -> 按完整查询取全部行 -> 转换枚举与姓名 -> 同序追加公司可见动态列。 */
    @Transactional(readOnly = true)
    public WorkstationEquipmentExcelVO.Sheet exportRows(WorkstationEquipmentQueryDTO input) {
        // 导出操作、查询、表头和动态字段四项共同控制返回内容。
        require(allowed("export"));
        var root = parent(input.getParentId(), false);
        // 多取一条识别超限，禁止静默截断或只导出当前页。
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(input, root));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        // 固定字段由 ExcelUtil 依据字段目录再次裁剪，不输出父键和审计账号主键。
        var values = views(source, root, false);
        var rows = values.stream().map(value -> {
            // 原始状态编码仅用于服务端枚举转换。
            var row = BeanUtil.copy(value, WorkstationEquipmentExcelVO.class);
            row.setStatus(WorkstationEquipmentStatus.valueOf(value.getStatus()).getDesc());
            row.setCreateTime(Objects.toString(value.getCreateTime(), null));
            row.setUpdateTime(Objects.toString(value.getUpdateTime(), null));
            return row;
        }).toList();
        // 与列表完全一致的列顺序，统一解析人员与字典文字。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new WorkstationEquipmentExcelVO.Sheet(rows, columns);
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

    /** 清除两端空白 -> 拒绝空编码或空名称 -> 保留规格型号、工位编号和备注的可清空语义。 */
    private static void normalize(WorkstationEquipmentEntity row) {
        // 编码和名称不可被仅含空白的内容覆盖。
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
        check(row.getCode() != null && row.getName() != null, "编码和名称不能为空");
        // 仅操作明确提交后的合并值，不将空格当作新名称。
        row.setSpecification(StringUtils.stripToNull(row.getSpecification()));
        row.setStationNo(StringUtils.stripToNull(row.getStationNo()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 将同级重复编码转换为业务冲突 -> 保留冲突提示但不输出受控编码。 */
    private static BusinessException conflict() {
        // 不写异常中的键值、SQL 或冲突行名称。
        log.error("设备组与机台同级编码冲突");
        return new BusinessException(UserErrorCode.PARAM_ERROR, "同一层级下编码已存在");
    }

    /** 复核新增授权与字段 -> 验证状态和父版本 -> 锁定启用中的设备组 -> 本级与扩展同事务建档。 */
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_EQUIPMENT_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增设备组与机台")
    public String create(WorkstationEquipmentAddDTO input) {
        // 不允许新增角色写入普通查看范围外的列。
        writable("add");
        creating("status", input.getStatus());
        creating("parentId", input.getParentId());
        creating("code", StringUtils.stripToNull(input.getCode()));
        creating("name", input.getName());
        creating("specification", input.getSpecification());
        creating("stationNo", input.getStationNo());
        creating("remark", input.getRemark());
        // 父键与版本必须同时出现，设备组不能携带上级版本。
        check(Arrays.stream(WorkstationEquipmentStatus.values()).anyMatch(k -> k.equalsValue(input.getStatus())), "请选择有效的启用状态");
        check((input.getParentId() == null) == (input.getParentVersion() == null), "请重新选择所属设备组");
        var root = parent(input.getParentId(), true);
        if (root != null) check(root.getVersion().equals(input.getParentVersion())
                && WorkstationEquipmentStatus.ENABLED.equalsValue(root.getStatus()), CHANGED);
        // 由服务端设置部门和持久化版本，主键由系统分配。
        var row = BeanUtil.copy(input, WorkstationEquipmentEntity.class);
        row.setDepartmentId(department());
        row.setVersion(0);
        // 自动取号不要求手填编码权限，旧编码仅去除首尾空白。
        row.setAutoCode(StringUtils.isBlank(input.getCode()));
        if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.WORKSTATION_EQUIPMENT));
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
        log.info("设备组与机台新增，主键 {}", row.getId());
        return row.getId().toString();
    }

    /** 读出不可变归属 -> 先锁设备组再锁子级 -> 复核原版本和父级，避免反序锁冲突。 */
    private WorkstationEquipmentEntity locked(Long id, Integer version) {
        // 先复核原始关联，禁止借传入参数切换上级。
        var first = record(id, false);
        parent(first.getParentId(), true);
        // 使用锁读值判断版本，原归属失效即拒绝。
        var row = record(id, true);
        check(row.getVersion().equals(version) && row.getStatus().equals(first.getStatus())
                && Objects.equals(row.getParentId(), first.getParentId()), CHANGED);
        return row;
    }

    /** 锁定原版本 -> 只合并授权且明确提交的字段 -> 同事务保存动态值 -> 重新约束版本和范围更新。 */
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_EQUIPMENT_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改设备组与机台")
    public void update(WorkstationEquipmentUpdateDTO input) {
        // 校验归属与预期版本后，框架增量合并会拒绝未授权提交。
        writable("update");
        var old = locked(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, WorkstationEquipmentUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, WorkstationEquipmentEntity.class);
        normalize(row);
        // 公司追加规则按原值和合并结果判断，无权或既有空值不强制补录。
        design.validateRequired(RESOURCE, row, old);
        // 逐列仅写明确提交且归一化后有变化的字段，不覆盖隐藏值和原分类。
        var patch = Wrappers.lambdaUpdate(WorkstationEquipmentEntity.class)
                .eq(WorkstationEquipmentEntity::getId, old.getId()).eq(WorkstationEquipmentEntity::getVersion, old.getVersion());
        if (fields.submitted(input, "status")) {
            // 机台和设备组各自具有状态，只有二者都启用才能继续排入方案。
            require(allowed("status") && fields.canView(RESOURCE, "status") && fields.canEdit(RESOURCE, "status"));
            check(Arrays.stream(WorkstationEquipmentStatus.values()).anyMatch(k -> k.equalsValue(row.getStatus())), "请选择启用状态");
            if (!Objects.equals(old.getStatus(), row.getStatus())) {
                check(!plans.equipmentUsed(old.getId(), false), "工位方案正在使用此设备组或机台，请先处理有效方案");
                patch.set(WorkstationEquipmentEntity::getStatus, row.getStatus());
            }
        }
        boolean changingCode = fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode());
        if (changingCode) {
            check(!plans.equipmentUsed(old.getId(), true), "已有工位历史的设备编码不能修改");
            patch.set(WorkstationEquipmentEntity::getAutoCode, false);
        }
        patch.set(changingCode,
                WorkstationEquipmentEntity::getCode, row.getCode());
        patch.set(fields.submitted(input, "name") && !Objects.equals(old.getName(), row.getName()),
                WorkstationEquipmentEntity::getName, row.getName());
        patch.set(fields.submitted(input, "specification") && !Objects.equals(old.getSpecification(), row.getSpecification()),
                WorkstationEquipmentEntity::getSpecification, row.getSpecification());
        patch.set(fields.submitted(input, "stationNo") && !Objects.equals(old.getStationNo(), row.getStationNo()),
                WorkstationEquipmentEntity::getStationNo, row.getStationNo());
        patch.set(fields.submitted(input, "remark") && !Objects.equals(old.getRemark(), row.getRemark()),
                WorkstationEquipmentEntity::getRemark, row.getRemark());
        // 零改动不推进版本，只改动态列时同样参与并发保护。
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        // 原版本和部门范围必须在提交时仍然有效。
        patch.set(WorkstationEquipmentEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.update(new WorkstationEquipmentEntity(), scopes.update(patch, SCOPE,
                    WorkstationEquipmentEntity::getDepartmentId, WorkstationEquipmentEntity::getCreateBy)) == 1, CHANGED);
        } catch (DuplicateKeyException duplicate) {
            throw conflict();
        }
        // 日志只记录目标主键，不含设备内容。
        log.info("设备组与机台修改，主键 {}", old.getId());
    }

    /** 锁原记录 -> 全范围锁读仍在用的子级 -> 确认无引用后按原版本与范围逻辑删除。 */
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.WORKSTATION_EQUIPMENT_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除设备组与机台")
    public void delete(WorkstationEquipmentUpdateDTO.Action input) {
        // 先复核当前操作人，不将上级范围代替子级范围。
        writable("delete");
        var old = locked(input.getId(), input.getVersion());
        check(!plans.equipmentUsed(old.getId(), true), "此设备组或机台已有工位历史，请保留档案");
        if (old.getParentId() == null) {
            // 与创建锁同一父记录，使用当前读避免并发子级提交后旧读视图遗漏。
            var children = Wrappers.lambdaQuery(WorkstationEquipmentEntity.class).select(WorkstationEquipmentEntity::getId)
                    .eq(WorkstationEquipmentEntity::getParentId, old.getId()).last("LIMIT 1 FOR UPDATE");
            check(dao.selectList(children).isEmpty(), "仍有关联明细，不能删除");
        }
        // 保留历史主键，唯一键仅对应仍在用的记录。
        var patch = Wrappers.lambdaUpdate(WorkstationEquipmentEntity.class)
                .eq(WorkstationEquipmentEntity::getId, old.getId()).eq(WorkstationEquipmentEntity::getVersion, old.getVersion())
                .set(WorkstationEquipmentEntity::getDeleted, true).set(WorkstationEquipmentEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new WorkstationEquipmentEntity(), scopes.update(patch, SCOPE,
                WorkstationEquipmentEntity::getDepartmentId, WorkstationEquipmentEntity::getCreateBy)) == 1, CHANGED);
        // 不输出关联或受控名称。
        log.info("设备组与机台删除，主键 {}", old.getId());
    }

    /**
     * 返回本服务负责的独立目录资源 -> 由公共设计服务登记真实来源。
     * @return 仅设备组与机台，声明过程不访问用户状态
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 机台使用真实设备组关联，不以工位文字或同名档案替代。
        return Set.of(PageModule.workstationEquipment);
    }

    /**
     * 检查查询权 -> 批量获取本级可见记录 -> 按父级范围及归属再取交集。
     * @param module 公共服务登记的来源资源
     * @param ids 按业务主键去重的来源，仅空集合时免查数据库
     * @return 可安全回读的精准主键，不包含动态内容
     * @throws BusinessException 来源不符或权限不足时拒绝
     */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 即使空数组仍需核验当前入口。
        require(module == PageModule.workstationEquipment && allowed("query"));
        if (ids.isEmpty()) return List.of();
        // 只读本批主键与不可变的关系字段，最多一次批量回查上级。
        var rows = dao.selectList(scoped(Wrappers.lambdaQuery(WorkstationEquipmentEntity.class)
                .select(WorkstationEquipmentEntity::getId, WorkstationEquipmentEntity::getParentId, WorkstationEquipmentEntity::getStatus)
                .in(WorkstationEquipmentEntity::getId, ids)));
        var parentIds = rows.stream().map(WorkstationEquipmentEntity::getParentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (parentIds.isEmpty()) return rows.stream().map(WorkstationEquipmentEntity::getId).toList();
        // 有明细就须校验真实上级，禁止以另一个部门同名目录代替。
        relation();
        var parents = dao.selectList(scoped(Wrappers.lambdaQuery(WorkstationEquipmentEntity.class)
                .select(WorkstationEquipmentEntity::getId, WorkstationEquipmentEntity::getStatus)
                .isNull(WorkstationEquipmentEntity::getParentId).in(WorkstationEquipmentEntity::getId, parentIds)))
                .stream().collect(Collectors.toMap(WorkstationEquipmentEntity::getId, WorkstationEquipmentEntity::getStatus));
        return rows.stream().filter(r -> r.getParentId() == null || parents.containsKey(r.getParentId()))
                .map(WorkstationEquipmentEntity::getId).toList();
    }
}
