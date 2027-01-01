package com.diluxue.diplus.boot.module.business.process.incoming.service;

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
import com.diluxue.diplus.boot.module.business.process.incoming.dao.ProcessIncomingDao;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingAddDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.ProcessIncomingUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.dto.query.ProcessIncomingQueryDTO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.entity.ProcessIncomingEntity;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingExcelVO;
import com.diluxue.diplus.boot.module.business.process.incoming.domain.vo.ProcessIncomingVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.stock.incoming.dao.IncomingProcessLinkDao;
import org.springframework.transaction.annotation.Isolation;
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
 * 来料加工工序的独立范围校验与版本化维护。
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProcessIncomingService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "processIncoming";
    private final ProcessIncomingDao dao;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final IncomingProcessLinkDao links;

    /** 工序档案取当前操作人自己的部门及本人范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.PROCESS_INCOMING;
    /** 统一不可读、缺失和版本冲突提示，不回显工序或部门信息。 */
    private static final String CHANGED = "工序已变化或不在可用范围内，请重新查询";

    /** 判断业务条件 -> 失败仅记录固定原因 -> 抛出业务异常并由调用事务回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 不写名称、用户输入和请求体。
            log.error("来料加工工序校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 权限取交集 -> 任一缺失时阻断查询或变更。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            // 记录当前操作人，拒绝响应不包含业务资料。
            log.error("来料加工工序权限不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对来料加工工序的操作权、字段与记录范围");
        }
    }

    /** 获取当前用户与有效权限 -> 区分系统管理员身份与普通角色 -> 仅接受精确操作码。 */
    private static boolean allowed(String action) {
        // 开放应用和代办人使用当前受限身份，不按角色名特判。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains("process:incoming:" + action));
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
    private LambdaQueryWrapper<ProcessIncomingEntity> scoped(LambdaQueryWrapper<ProcessIncomingEntity> query) {
        // 禁止以额外人员查看范围扩展工序可选项。
        return scopes.query(query, SCOPE, ProcessIncomingEntity::getDepartmentId, ProcessIncomingEntity::getCreateBy);
    }

    /**
     * 校验查询条件 -> 按真实主键限定本人或部门 -> 写入口再对该行加排它锁 -> 拒绝失效记录。
     * @param id 目标工序记录
     * @param lock 是否在当前写事务内锁定该记录
     * @return 当前有权操作的记录
     */
    private ProcessIncomingEntity record(Long id, boolean lock) {
        // 先交给既有权限包装器再追加锁，避免原始 SQL 侵入权限条件。
        require(allowed("query"));
        var q = scoped(Wrappers.lambdaQuery(ProcessIncomingEntity.class).eq(ProcessIncomingEntity::getId, id));
        if (lock) q.last("FOR UPDATE");
        // 数据不存在和授权不足给予同一提示，禁止探测范围外的记录。
        var row = dao.selectOne(q);
        check(row != null, CHANGED);
        return row;
    }


    /** 复核查询操作、编码、名称与启用状态 -> 仅在三个字段都可见时允许选用及回显。 */
    public boolean canReference() {
        // 不能以客供来料页面权限替代工序档案原授权。
        return allowed("query") && fields.canView(RESOURCE, "code") && fields.canView(RESOURCE, "name")
                && fields.canView(RESOURCE, "enabled");
    }

    /** 校验档案权限 -> 有效状态与关键词同时过滤 -> 限定部门和本人后按编码、主键取选项。 */
    @Transactional(readOnly = true)
    public List<SelectOptionVO> options(String keyword) {
        // 启停状态也是选项过滤依据。
        require(canReference());
        check(keyword == null || keyword.length() <= 100, "工序关键词过长");
        // 同名不合并，原键作为选项值。
        var query = Wrappers.lambdaQuery(ProcessIncomingEntity.class)
                .select(ProcessIncomingEntity::getId, ProcessIncomingEntity::getCode, ProcessIncomingEntity::getName)
                .eq(ProcessIncomingEntity::getEnabled, true);
        if (StringUtils.isNotBlank(keyword)) {
            // 主组合只在授权编码和名称上匹配。
            query.and(q -> q.like(ProcessIncomingEntity::getCode, keyword.strip())
                    .or().like(ProcessIncomingEntity::getName, keyword.strip()));
        }
        // 搜索词变化重新取数，停用项只从单据历史回显。
        var ordered = scoped(query).orderByAsc(ProcessIncomingEntity::getCode, ProcessIncomingEntity::getId);
        return dao.selectList(new Page<>(1, 100, false), ordered).stream().map(row ->
                new SelectOptionVO(row.getId(), row.getCode() + " · " + row.getName())).toList();
    }

    /**
     * 按本批档案主键核查询和字段 -> 叠加档案自身范围 -> 需要建关联时锁读原行并核对全部命中。
     * @param ids 来源工序主键，单次最多五百个
     * @param lock 来料写事务为真，锁定只读档案直至来料事务结束
     * @return 实际授权的原档，以主键区分同名工序
     */
    public Map<Long, ProcessIncomingEntity> sources(Set<Long> ids, boolean lock) {
        // 空集合不得退化为无条件扫描。
        if (ids.isEmpty()) return Map.of();
        require(ids.size() <= 500);
        if (lock) {
            // 外部写入须另有工序详情路径，不能仅凭来料单的写操作选用。
            RequestUtil.requireOpenRoute("GET /openapi/process/incoming/{id}");
        }
        // 开放应用可能在复核来源路由时收窄字段授权，必须按收窄后的权限判断。
        require(canReference());
        // 按相同顺序锁定全部工序，禁止按名称反查或从前端标签恢复标识。
        var query = scoped(Wrappers.lambdaQuery(ProcessIncomingEntity.class)
                .select(ProcessIncomingEntity::getId, ProcessIncomingEntity::getCode, ProcessIncomingEntity::getName,
                        ProcessIncomingEntity::getEnabled, ProcessIncomingEntity::getVersion)
                .in(ProcessIncomingEntity::getId, ids)).orderByAsc(ProcessIncomingEntity::getId);
        if (lock) query.last("FOR SHARE");
        // 读取时只投影授权部分，写入时不允许默默跳过越权工序。
        var found = dao.selectList(query).stream().collect(Collectors.toMap(ProcessIncomingEntity::getId, row -> row));
        if (lock) require(found.keySet().equals(ids));
        return found;
    }

    /** 查询操作权 -> 授权表头与关键词 -> 动态筛选及部门范围在计数之前生效。 */
    private LambdaQueryWrapper<ProcessIncomingEntity> conditions(ProcessIncomingQueryDTO input) {
        // 分页与导出采用同一判定。
        require(allowed("query"));
        return scoped(design.restrict(input.toWrapper(), RESOURCE, input.getExtensionFilter()));
    }

    /** 复核分页入参 -> 提交受限查询 -> 批量回填动态列与人员名称。 */
    @Transactional(readOnly = true)
    public PageResult<ProcessIncomingVO> queryPage(ProcessIncomingQueryDTO input) {
        // 仅按当前身份和公司范围取数。
        Page<ProcessIncomingEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), conditions(input));
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 按原档主键校验范围 -> 读取当前版本与授权动态值。 */
    @Transactional(readOnly = true)
    public ProcessIncomingVO queryDetail(Long id) {
        // 停用项仍能在有权档案中查看，并可单独重新启用。
        return views(List.of(record(id, false)), true).getFirst();
    }

    /** 复制授权输出模型 -> 批量补齐审计姓名与当前公司动态字段。 */
    private List<ProcessIncomingVO> views(List<ProcessIncomingEntity> rows, boolean detail) {
        // 列表和详情复用同一份字段资源。
        var result = BeanUtil.copyList(rows, ProcessIncomingVO.class);
        // 由共用审计和设计服务复核人员、字段及公司布局。
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 复核导出与查询授权 -> 按完整查询取全部行 -> 转换状态与姓名 -> 同序追加公司可见动态列。 */
    @Transactional(readOnly = true)
    public ProcessIncomingExcelVO.Sheet exportRows(ProcessIncomingQueryDTO input) {
        // 导出操作、查询、表头和动态字段四项共同控制返回内容。
        require(allowed("export"));
        // 多取一条识别超限，禁止静默截断或只导出当前页。
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(input));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        // 固定字段由 ExcelUtil 依据字段目录再次裁剪，不输出归属和审计账号主键。
        var values = views(source, false);
        var rows = values.stream().map(value -> {
            // 启停只按授权的档案字段转为文字。
            var row = BeanUtil.copy(value, ProcessIncomingExcelVO.class);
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
        return new ProcessIncomingExcelVO.Sheet(rows, columns);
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
    private static void normalize(ProcessIncomingEntity row) {
        // 编码和名称不可被仅含空白的内容覆盖。
        row.setCode(StringUtils.stripToNull(row.getCode()));
        row.setName(StringUtils.stripToNull(row.getName()));
        check(row.getCode() != null && row.getName() != null, "编码和名称不能为空");
        // 仅操作明确提交后的合并值，不将空格当作新名称。
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 将重复工序编码转换为业务冲突 -> 保留冲突提示但不输出受控编码。 */
    private static BusinessException conflict() {
        // 不写异常中的键值、SQL 或冲突行名称。
        log.error("来料加工工序编码冲突");
        return new BusinessException(UserErrorCode.PARAM_ERROR, "工序编码已存在");
    }

    /** 复核新增授权和填写权 -> 以实际建档部门初始启用 -> 主档与动态值同事务保存。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PROCESS_INCOMING_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增来料加工工序")
    public String create(ProcessIncomingAddDTO input) {
        // 不允许新增角色写入普通查看范围外的列。
        writable("add");
        creating("code", input.getCode());
        creating("name", input.getName());
        creating("remark", input.getRemark());
        // 由服务端设置部门和持久化版本，主键由系统分配。
        var row = BeanUtil.copy(input, ProcessIncomingEntity.class);
        row.setDepartmentId(department());
        row.setVersion(0);
        // 初始启用不接受请求覆盖，后续由独立启停操作维护。
        row.setEnabled(true);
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
        log.info("来料加工工序新增，主键 {}", row.getId());
        return row.getId().toString();
    }

    /** 先按真实范围加排它锁 -> 核对调用方最后读到的版本 -> 返回锁内原记录。 */
    private ProcessIncomingEntity locked(Long id, Integer version) {
        // 启停、普通编辑和删除复用同一版本规则。
        var row = record(id, true);
        check(row.getVersion().equals(version), CHANGED);
        return row;
    }

    /** 锁定原版本 -> 只合并授权且明确提交的字段 -> 同事务保存动态值 -> 重新约束版本和范围更新。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PROCESS_INCOMING_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改来料加工工序")
    public void update(ProcessIncomingUpdateDTO input) {
        // 校验归属与预期版本后，框架增量合并会拒绝未授权提交。
        writable("update");
        var old = locked(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, ProcessIncomingUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, ProcessIncomingEntity.class);
        normalize(row);
        // 公司追加规则按原值和合并结果判断，无权或既有空值不强制补录。
        design.validateRequired(RESOURCE, row, old);
        // 逐列仅写明确提交且归一化后有变化的字段，不覆盖隐藏值和原状态。
        var patch = Wrappers.lambdaUpdate(ProcessIncomingEntity.class)
                .eq(ProcessIncomingEntity::getId, old.getId()).eq(ProcessIncomingEntity::getVersion, old.getVersion());
        patch.set(fields.submitted(input, "code") && !Objects.equals(old.getCode(), row.getCode()),
                ProcessIncomingEntity::getCode, row.getCode());
        patch.set(fields.submitted(input, "name") && !Objects.equals(old.getName(), row.getName()),
                ProcessIncomingEntity::getName, row.getName());
        patch.set(fields.submitted(input, "remark") && !Objects.equals(old.getRemark(), row.getRemark()),
                ProcessIncomingEntity::getRemark, row.getRemark());
        // 零改动不推进版本，只改动态列时同样参与并发保护。
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        // 原版本和部门范围必须在提交时仍然有效。
        patch.set(ProcessIncomingEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        try {
            check(dao.update(new ProcessIncomingEntity(), scopes.update(patch, SCOPE,
                    ProcessIncomingEntity::getDepartmentId, ProcessIncomingEntity::getCreateBy)) == 1, CHANGED);
        } catch (DuplicateKeyException duplicate) {
            throw conflict();
        }
        // 日志只记录目标主键，不含编码、名称和备注。
        log.info("来料加工工序修改，主键 {}", old.getId());
    }

    /** 独立启停验权 -> 核原状态和版本 -> 写入预期状态并推进版本，保留已有关联。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PROCESS_INCOMING_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停来料加工工序")
    public void availability(ProcessIncomingUpdateDTO.Availability input) {
        // 普通资料编辑权不能更改状态。
        writable("availability");
        require(fields.canView(RESOURCE, "enabled"));
        // 启停按显式目标值执行，旧请求不能反向切换。
        var old = locked(input.getId(), input.getVersion());
        check(input.getEnabled() != null && !input.getEnabled().equals(old.getEnabled()), CHANGED);
        // 同时限定主键、版本和原状态，范围由系统统一追加。
        var patch = Wrappers.lambdaUpdate(ProcessIncomingEntity.class)
                .eq(ProcessIncomingEntity::getId, old.getId()).eq(ProcessIncomingEntity::getVersion, old.getVersion())
                .eq(ProcessIncomingEntity::getEnabled, old.getEnabled())
                .set(ProcessIncomingEntity::getEnabled, input.getEnabled()).set(ProcessIncomingEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new ProcessIncomingEntity(), scopes.update(patch, SCOPE,
                ProcessIncomingEntity::getDepartmentId, ProcessIncomingEntity::getCreateBy)) == 1, CHANGED);
        log.info("来料加工工序启停，主键 {}", old.getId());
    }

    /** 锁原档 -> 核所有在用来料关联，不暴露其他部门单号 -> 按版本和范围逻辑删除。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.PROCESS_INCOMING_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除来料加工工序")
    public void delete(ProcessIncomingUpdateDTO.Action input) {
        // 先复核当前操作人及档案记录范围。
        writable("delete");
        var old = locked(input.getId(), input.getVersion());
        // 新关联持有同一原档共享锁。获取排它锁后按读已提交复核，已确认的有效引用不可遗漏。
        check(links.inUse(old.getId()) == null, "工序仍被有效来料单引用，请改用停用");
        // 保留历史主键，唯一键仅对应仍在用的记录。
        var patch = Wrappers.lambdaUpdate(ProcessIncomingEntity.class)
                .eq(ProcessIncomingEntity::getId, old.getId()).eq(ProcessIncomingEntity::getVersion, old.getVersion())
                .set(ProcessIncomingEntity::getDeleted, true).set(ProcessIncomingEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new ProcessIncomingEntity(), scopes.update(patch, SCOPE,
                ProcessIncomingEntity::getDepartmentId, ProcessIncomingEntity::getCreateBy)) == 1, CHANGED);
        // 不输出关联或受控名称。
        log.info("来料加工工序删除，主键 {}", old.getId());
    }

    /**
     * 返回本服务负责的独立档案资源 -> 由公共设计服务登记真实来源。
     * @return 仅来料加工工序，声明过程不访问用户状态
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 不用外发工序或客户工艺说明替代来料加工工序。
        return Set.of(PageModule.processIncoming);
    }

    /**
     * 复核资源与查询权限 -> 以真实主键及范围筛选 -> 仅返回当前用户可读的主键。
     * @param module 档案资源
     * @param ids 待核主键
     * @return 独立工序档案中仍有权查看的原键
     */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 只授权工序本身，避免从客供单号或外发工序键扩张查询。
        require(module == PageModule.processIncoming && allowed("query"));
        if (ids.isEmpty()) return List.of();
        // 按原键批量复核记录范围，禁止按名称或工艺说明匹配。
        return dao.selectList(scoped(Wrappers.lambdaQuery(ProcessIncomingEntity.class)
                        .select(ProcessIncomingEntity::getId).in(ProcessIncomingEntity::getId, ids)))
                .stream().map(ProcessIncomingEntity::getId).toList();
    }
}
