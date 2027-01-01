package com.diluxue.diplus.boot.module.business.material.technique.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.diluxue.diplus.boot.module.business.material.technique.constant.MaterialTechniqueKind;
import com.diluxue.diplus.boot.module.business.material.technique.dao.MaterialTechniqueDao;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueAddDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.MaterialTechniqueUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.dto.query.MaterialTechniqueQueryDTO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.entity.MaterialTechniqueEntity;
import com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueExcelVO;
import com.diluxue.diplus.boot.module.business.material.technique.domain.vo.MaterialTechniqueVO;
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
 * 面料工艺目录的两级范围校验与版本化维护。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MaterialTechniqueService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "materialTechnique";
    private final MaterialTechniqueDao dao;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;

    /** 上级与明细各取当前操作人自己的部门及本人范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.MATERIAL_TECHNIQUE;
    /** 统一不可读、缺失和版本冲突提示，不回显目录或部门信息。 */
    private static final String CHANGED = "目录已变化或不在可用范围内，请重新查询";

    /** 判断业务条件 -> 失败仅记录固定原因 -> 抛出业务异常并由调用事务回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 不写名称、用户输入和请求体。
            log.error("面料工艺目录校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 权限取交集 -> 任一缺失时阻断查询或变更。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            // 记录当前操作人，拒绝响应不包含业务资料。
            log.error("面料工艺目录权限不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对工艺目录的操作权、字段与记录范围");
        }
    }

    /** 获取当前用户与有效权限 -> 区分系统管理员身份与普通角色 -> 仅接受精确操作码。 */
    private static boolean allowed(String action) {
        // 开放应用和代办人使用当前受限身份，不按角色名特判。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains("material:technique:" + action));
    }

    /** 复核查询与目标操作 -> 变更前重新校验有效会话。 */
    private static void writable(String action) {
        // 写入不能借新增、删除权限绕过查询。
        require(allowed("query") && allowed(action));
        RequestUtil.verifyCurrentSession();
    }

    /** 校验查看和新增填写的交集 -> 未给值的非必填字段不要求授权。 */
    private void creating(String key, Object value) {
        // 主级不要求关联字段填写权限，提供了受控值才核验。
        if (value != null) require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
    }

    /** 绑定当前部门和本人范围 -> 保持分页、详情、导出与引用在同一边界。 */
    private LambdaQueryWrapper<MaterialTechniqueEntity> scoped(LambdaQueryWrapper<MaterialTechniqueEntity> query) {
        // 禁止以额外人员查看范围扩展主级可选项。
        return scopes.query(query, SCOPE, MaterialTechniqueEntity::getDepartmentId, MaterialTechniqueEntity::getCreateBy);
    }

    /** 复核目录关系、类别及名称 -> 开放应用还须具备原档详情路径。 */
    private void relation() {
        // 主级名称是关联显示的唯一来源，不能回退为主键或不可见的编码。
        require(fields.canView(RESOURCE, "parentId") && fields.canView(RESOURCE, "kind") && fields.canView(RESOURCE, "name"));
        RequestUtil.requireOpenRoute("GET /openapi/material/technique/{id}");
    }

    /**
     * 校验查询条件 -> 按真实主键限定本人或部门 -> 写入口再对该行加排它锁 -> 拒绝失效记录。
     * @param id 目标目录记录
     * @param lock 是否在当前写事务内锁定该记录
     * @return 当前有权操作的记录
     */
    private MaterialTechniqueEntity record(Long id, boolean lock) {
        // 先交给既有权限包装器再追加锁，避免原始 SQL 侵入权限条件。
        require(allowed("query"));
        var q = scoped(Wrappers.lambdaQuery(MaterialTechniqueEntity.class).eq(MaterialTechniqueEntity::getId, id));
        if (lock) q.last("FOR UPDATE");
        // 数据不存在和授权不足给予同一提示，禁止探测范围外的记录。
        var row = dao.selectOne(q);
        check(row != null, CHANGED);
        return row;
    }

    /** 仅二级需要复核父键 -> 限定主级并核对类型 -> 取实时可见的名称来源。 */
    private MaterialTechniqueEntity parent(Long id, String kind, boolean lock) {
        if (id == null) return null;
        // 上级与子级分别检查范围，禁止用孙级或其他类型冒充父级。
        relation();
        var root = record(id, lock);
        check(root.getParentId() == null && (kind == null || kind.equals(root.getKind())), CHANGED);
        return root;
    }

    /** 先核查询权和上级 -> 叠加表头、关键词、动态条件 -> 计数前限制记录范围。 */
    private LambdaQueryWrapper<MaterialTechniqueEntity> conditions(MaterialTechniqueQueryDTO input, MaterialTechniqueEntity root) {
        // 上级已按当前范围读取，二级记录还须确属相同类型。
        require(allowed("query"));
        var q = input.toWrapper();
        if (root != null) q.eq(MaterialTechniqueEntity::getKind, root.getKind());
        // 动态筛选同样参与分页总数和整份导出。
        return scoped(design.restrict(q, RESOURCE, input.getExtensionFilter()));
    }

    /** 读取本层上级 -> 执行分页 -> 按当前主键批量回填动态列和审计姓名。 */
    @Transactional(readOnly = true)
    public PageResult<MaterialTechniqueVO> queryPage(MaterialTechniqueQueryDTO input) {
        // 当前页只展示同一层的数据，前端切换上级必须重新请求。
        var root = parent(input.getParentId(), input.getKind(), false);
        var filter = conditions(input, root);
        Page<MaterialTechniqueEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filter);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), root, false));
    }

    /** 读取本级 -> 复核关联上级 -> 从同一读视图取得可见资料。 */
    @Transactional(readOnly = true)
    public MaterialTechniqueVO queryDetail(Long id) {
        // 避免撤权后通过旧详情地址访问子级。
        var row = record(id, false);
        var root = parent(row.getParentId(), row.getKind(), false);
        return views(List.of(row), root, true).getFirst();
    }

    /** 映射授权返回模型 -> 实时取得父级名称 -> 按可见主键补齐审计和动态字段。 */
    private List<MaterialTechniqueVO> views(List<MaterialTechniqueEntity> rows, MaterialTechniqueEntity root, boolean detail) {
        // 主级和二级分别维护扩展，不能复制上级扩展或名称至本级保存值。
        var result = BeanUtil.copyList(rows, MaterialTechniqueVO.class);
        if (root != null) result.forEach(value -> value.setParentName(root.getName()));
        // 由共用审计和设计服务复核人员、字段及公司布局。
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 复核本层和上级 -> 按完整查询取全部行 -> 转换枚举与姓名 -> 同序追加公司可见动态列。 */
    @Transactional(readOnly = true)
    public MaterialTechniqueExcelVO.Sheet exportRows(MaterialTechniqueQueryDTO input) {
        // 导出操作、查询、表头和动态字段四项共同控制返回内容。
        require(allowed("export"));
        var root = parent(input.getParentId(), input.getKind(), false);
        // 多取一条识别超限，禁止静默截断或只导出当前页。
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(input, root));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        // 固定字段由 ExcelUtil 依据字段目录再次裁剪，不输出父键和审计账号主键。
        var values = views(source, root, false);
        var rows = values.stream().map(value -> {
            // 原始类型编码仅用于服务端枚举转换。
            var row = BeanUtil.copy(value, MaterialTechniqueExcelVO.class);
            row.setKind(MaterialTechniqueKind.valueOf(value.getKind()).getDesc());
            row.setCreateTime(Objects.toString(value.getCreateTime(), null));
            row.setUpdateTime(Objects.toString(value.getUpdateTime(), null));
            return row;
        }).toList();
        // 与列表完全一致的列顺序，统一解析人员与字典文字。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new MaterialTechniqueExcelVO.Sheet(rows, columns);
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

    /** 清除两端空白 -> 拒绝空编码或空名称 -> 保留英文名、通用名和备注的可清空语义。 */
    private static void normalize(MaterialTechniqueEntity row) {
        // 编码和名称不可被仅含空白的内容覆盖。
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
        check(row.getCode() != null && row.getName() != null, "编码和名称不能为空");
        // 仅操作明确提交后的合并值，不将空格当作新名称。
        row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        row.setCommonName(StringUtils.stripToNull(row.getCommonName()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 将同级重复编码转换为业务冲突 -> 保留冲突提示但不输出受控编码。 */
    private static BusinessException conflict() {
        // 不写异常中的键值、SQL 或冲突行名称。
        log.error("面料工艺目录同级编码冲突");
        return new BusinessException(UserErrorCode.PARAM_ERROR, "同类型、同上级下编码已存在");
    }

    /** 复核新增授权与字段 -> 验证类别和父版本 -> 锁定可用上级 -> 本级与扩展同事务建档。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_TECHNIQUE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增面料工艺目录")
    public String create(MaterialTechniqueAddDTO input) {
        // 不允许新增角色写入普通查看范围外的列。
        writable("add");
        creating("kind", input.getKind());
        creating("parentId", input.getParentId());
        creating("code", input.getCode());
        creating("name", input.getName());
        creating("nameEn", input.getNameEn());
        creating("commonName", input.getCommonName());
        creating("remark", input.getRemark());
        // 父键与版本必须同时出现，主级不能携带上级版本。
        check(Arrays.stream(MaterialTechniqueKind.values()).anyMatch(k -> k.equalsValue(input.getKind())), "请选择有效的工艺类别");
        check((input.getParentId() == null) == (input.getParentVersion() == null), "请重新选择上级目录");
        var root = parent(input.getParentId(), input.getKind(), true);
        if (root != null) check(root.getVersion().equals(input.getParentVersion()), CHANGED);
        // 由服务端设置部门和持久化版本，主键由系统分配。
        var row = BeanUtil.copy(input, MaterialTechniqueEntity.class);
        row.setDepartmentId(department());
        row.setVersion(0);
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
        log.info("面料工艺目录新增，主键 {}", row.getId());
        return row.getId().toString();
    }

    /** 读出不可变归属 -> 先锁主级再锁子级 -> 复核原版本和父级，避免反序锁冲突。 */
    private MaterialTechniqueEntity locked(Long id, Integer version) {
        // 先复核原始关联，禁止借传入参数切换上级。
        var first = record(id, false);
        parent(first.getParentId(), first.getKind(), true);
        // 使用锁读值判断版本，原归属失效即拒绝。
        var row = record(id, true);
        check(row.getVersion().equals(version) && row.getKind().equals(first.getKind())
                && Objects.equals(row.getParentId(), first.getParentId()), CHANGED);
        return row;
    }

    /** 锁定原版本 -> 只合并授权且明确提交的字段 -> 同事务保存动态值 -> 重新约束版本和范围更新。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_TECHNIQUE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改面料工艺目录")
    public void update(MaterialTechniqueUpdateDTO input) {
        // 校验归属与预期版本后，框架增量合并会拒绝未授权提交。
        writable("update");
        var old = locked(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, MaterialTechniqueUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, MaterialTechniqueEntity.class);
        normalize(row);
        // 公司追加规则按原值和合并结果判断，无权或既有空值不强制补录。
        design.validateRequired(RESOURCE, row, old);
        // 逐列仅写明确提交且归一化后有变化的字段，不覆盖隐藏值和原分类。
        var patch = Wrappers.lambdaUpdate(MaterialTechniqueEntity.class)
                .eq(MaterialTechniqueEntity::getId, old.getId()).eq(MaterialTechniqueEntity::getVersion, old.getVersion());
        patch.set(fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode()),
                MaterialTechniqueEntity::getCode, row.getCode());
        patch.set(fields.submitted(input, "name") && !Objects.equals(old.getName(), row.getName()),
                MaterialTechniqueEntity::getName, row.getName());
        patch.set(fields.submitted(input, "nameEn") && !Objects.equals(old.getNameEn(), row.getNameEn()),
                MaterialTechniqueEntity::getNameEn, row.getNameEn());
        patch.set(fields.submitted(input, "commonName") && !Objects.equals(old.getCommonName(), row.getCommonName()),
                MaterialTechniqueEntity::getCommonName, row.getCommonName());
        patch.set(fields.submitted(input, "remark") && !Objects.equals(old.getRemark(), row.getRemark()),
                MaterialTechniqueEntity::getRemark, row.getRemark());
        // 零改动不推进版本，只改动态列时同样参与并发保护。
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        // 原版本和部门范围必须在提交时仍然有效。
        patch.set(MaterialTechniqueEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.update(new MaterialTechniqueEntity(), scopes.update(patch, SCOPE,
                    MaterialTechniqueEntity::getDepartmentId, MaterialTechniqueEntity::getCreateBy)) == 1, CHANGED);
        } catch (DuplicateKeyException duplicate) {
            throw conflict();
        }
        // 日志只记录目标主键，不含多语言内容。
        log.info("面料工艺目录修改，主键 {}", old.getId());
    }

    /** 锁原记录 -> 全范围锁读仍在用的子级 -> 确认无引用后按原版本与范围逻辑删除。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_TECHNIQUE_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除面料工艺目录")
    public void delete(MaterialTechniqueUpdateDTO.Action input) {
        // 先复核当前操作人，不将上级范围代替子级范围。
        writable("delete");
        var old = locked(input.getId(), input.getVersion());
        if (old.getParentId() == null) {
            // 与创建锁同一父记录，使用当前读避免并发子级提交后旧读视图遗漏。
            var children = Wrappers.lambdaQuery(MaterialTechniqueEntity.class).select(MaterialTechniqueEntity::getId)
                    .eq(MaterialTechniqueEntity::getParentId, old.getId()).last("LIMIT 1 FOR UPDATE");
            check(dao.selectList(children).isEmpty(), "仍有关联明细，不能删除");
        }
        // 保留历史主键，唯一键仅对应仍在用的记录。
        var patch = Wrappers.lambdaUpdate(MaterialTechniqueEntity.class)
                .eq(MaterialTechniqueEntity::getId, old.getId()).eq(MaterialTechniqueEntity::getVersion, old.getVersion())
                .set(MaterialTechniqueEntity::getDeleted, true).set(MaterialTechniqueEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new MaterialTechniqueEntity(), scopes.update(patch, SCOPE,
                MaterialTechniqueEntity::getDepartmentId, MaterialTechniqueEntity::getCreateBy)) == 1, CHANGED);
        // 不输出关联或受控名称。
        log.info("面料工艺目录删除，主键 {}", old.getId());
    }

    /**
     * 返回本服务负责的独立目录资源 -> 由公共设计服务登记真实来源。
     * @return 仅面料工艺目录，声明过程不访问用户状态
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 不用款式工艺、成分文本或开发单替代工艺目录。
        return Set.of(PageModule.materialTechnique);
    }

    /**
     * 检查查询权 -> 批量获取本级可见记录 -> 按父级范围及类型再取交集。
     * @param module 公共服务登记的来源资源
     * @param ids 按业务主键去重的来源，仅空集合时免查数据库
     * @return 可安全回读的精准主键，不包含动态内容
     * @throws BusinessException 来源不符或权限不足时拒绝
     */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 即使空数组仍需核验当前入口。
        require(module == PageModule.materialTechnique && allowed("query"));
        if (ids.isEmpty()) return List.of();
        // 只读本批主键与不可变的关系字段，最多一次批量回查上级。
        var rows = dao.selectList(scoped(Wrappers.lambdaQuery(MaterialTechniqueEntity.class)
                .select(MaterialTechniqueEntity::getId, MaterialTechniqueEntity::getParentId, MaterialTechniqueEntity::getKind)
                .in(MaterialTechniqueEntity::getId, ids)));
        var parentIds = rows.stream().map(MaterialTechniqueEntity::getParentId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (parentIds.isEmpty()) return rows.stream().map(MaterialTechniqueEntity::getId).toList();
        // 有明细就须校验真实上级，禁止以另一个部门同名目录代替。
        relation();
        var parents = dao.selectList(scoped(Wrappers.lambdaQuery(MaterialTechniqueEntity.class)
                .select(MaterialTechniqueEntity::getId, MaterialTechniqueEntity::getKind)
                .isNull(MaterialTechniqueEntity::getParentId).in(MaterialTechniqueEntity::getId, parentIds)))
                .stream().collect(Collectors.toMap(MaterialTechniqueEntity::getId, MaterialTechniqueEntity::getKind));
        return rows.stream().filter(r -> r.getParentId() == null || r.getKind().equals(parents.get(r.getParentId())))
                .map(MaterialTechniqueEntity::getId).toList();
    }
}
