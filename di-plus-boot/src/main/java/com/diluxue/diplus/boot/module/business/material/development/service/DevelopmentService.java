package com.diluxue.diplus.boot.module.business.material.development.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import com.diluxue.diplus.boot.module.business.material.development.dao.DevelopmentDao;
import com.diluxue.diplus.boot.module.business.material.development.domain.dto.*;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentEntity;
import com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentStatus;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentExcelVO;
import com.diluxue.diplus.boot.module.business.material.development.domain.vo.DevelopmentVO;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.business.material.development.domain.entity.DevelopmentStatus.*;
import static com.diluxue.diplus.boot.module.business.material.item.MaterialArchive.FABRIC;

/**
 * 对面料开发单、来源及独立授权执行统一范围检查。
 * @author Codex
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DevelopmentService {
    /** 审计类型与菜单范围分别登记。 */
    private static final int TYPE = DataChangeLogBusinessTypeEnum.MATERIAL_DEVELOPMENT_VALUE;
    /** 开发单数据范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.MATERIAL_DEVELOPMENT;
    /** 主记录、扩展及筛选的权限资源。 */
    private static final String RESOURCE = "materialDevelopment";
    /** 普通账号和开放平台均须具备查询和本次动作授权。 */
    private static final String PREFIX = "material:development:";
    /** 限制批量反查档案时的参数个数。 */
    private static final int CHUNK = 500;
    private final DevelopmentDao dao;
    private final MaterialItemDao materials;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final UserService users;
    private final DataChangeLogService logs;

    /** 读取当前请求绑定的身份 -> 按操作授权交集判断。 */
    private boolean allowed(String permission) {
        // 开放平台按本次有效执行身份检查。
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /** 校验来源和操作权，不返回不可见单号、档案名称或状态。 */
    private static void require(boolean permitted) {
        if (!permitted) {
            // 拒绝路径仅记录操作者。
            log.error("面料开发单 - 权限或范围不符, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对开发单、关联面料及字段权限");
        }
    }

    /** 校验业务不变量 -> 失败时回滚整单。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 原因来自固定业务文案。
            log.error("面料开发单 - 校验未通过, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 仅关联面料来源，排除辅料、未授来源及不可展示编码名称。 */
    private boolean canSource() {
        // 主单字段和来源展示权同时满足才能定位。
        return fields.canView(RESOURCE, "materialId") && allowed(FABRIC.permission + "query")
                && fields.canView(FABRIC.resource, "code") && fields.canView(FABRIC.resource, "name");
    }

    /** 开发单可见性 -> 无关联直接保留，有关联时在分页、计数前叠加档案原范围。 */
    private LambdaQueryWrapper<DevelopmentEntity> visible() {
        // 未授权来源不可通过总数或筛选侧推。
        require(allowed(PREFIX + "query"));
        var query = Wrappers.lambdaQuery(DevelopmentEntity.class);
        if (!canSource()) return query.isNull(DevelopmentEntity::getMaterialId);
        // 来源只按本人和部门范围，参数全部绑定。
        var source = resolver.resolve(FABRIC.scope);
        var args = new ArrayList<Object>();
        String sql = "EXISTS (SELECT 1 FROM material_item m WHERE m.id=material_development.material_id "
                + "AND m.deleted=0 AND m.accessory_flag=0";
        switch (source.kind()) {
            case ALL -> { }
            case SELF -> {
                // 仅本人建档。
                args.add(source.userId());
                sql += " AND m.create_by={0}";
            }
            case DEPARTMENTS, SELF_OR_DEPARTMENTS -> {
                // 部门授权和本人授权按范围并集。
                var marks = new StringJoiner(",");
                for (var department : source.departmentIds()) {
                    // 占位符索引来自本地参数列表。
                    marks.add("{" + args.size() + "}");
                    args.add(department);
                }
                sql += " AND (m.department_id IN (" + marks + ")";
                if (source.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS) {
                    sql += " OR m.create_by={" + args.size() + "}";
                    args.add(source.userId());
                }
                sql += ")";
            }
            default -> { return query.isNull(DevelopmentEntity::getMaterialId); }
        }
        // 未引用档案的开发品种可独立办理。
        final String exists = sql + ")";
        return query.and(w -> w.isNull(DevelopmentEntity::getMaterialId).or().apply(exists, args.toArray()));
    }

    /** 普通筛选 -> 表头白名单 -> 动态字段交集 -> 排序及单据范围。 */
    private LambdaQueryWrapper<DevelopmentEntity> filter(DevelopmentQueryDTO input) {
        // 所有显式条件均须有查看权。
        var query = visible();
        if (input.getMaterialId() != null) {
            require(canSource());
            query.eq(DevelopmentEntity::getMaterialId, input.getMaterialId());
        }
        if (StringUtils.isNotBlank(input.getName())) {
            require(fields.canView(RESOURCE, "name"));
            query.like(DevelopmentEntity::getName, input.getName().strip());
        }
        if (StringUtils.isNotBlank(input.getStatus())) {
            require(fields.canView(RESOURCE, "status"));
            query.eq(DevelopmentEntity::getStatus, input.getStatus());
        }
        // 受控表头映射，不接受前端拼接列名。
        Map<String,SFunction<DevelopmentEntity,?>> columns = Map.ofEntries(
                Map.entry("name", DevelopmentEntity::getName),
                Map.entry("fillDate", DevelopmentEntity::getFillDate),
                Map.entry("composition", DevelopmentEntity::getComposition),
                Map.entry("spec", DevelopmentEntity::getSpec),
                Map.entry("yarnCount", DevelopmentEntity::getYarnCount),
                Map.entry("density", DevelopmentEntity::getDensity),
                Map.entry("weight", DevelopmentEntity::getWeight),
                Map.entry("technique", DevelopmentEntity::getTechnique),
                Map.entry("demand", DevelopmentEntity::getDemand),
                Map.entry("remark", DevelopmentEntity::getRemark),
                Map.entry("number", DevelopmentEntity::getNumber),
                Map.entry("createTime", DevelopmentEntity::getCreateTime),
                Map.entry("updateTime", DevelopmentEntity::getUpdateTime));
        PageUtil.applyHeaders(input, query, columns);
        // 计数与导出沿用同一查询。
        design.restrict(query, RESOURCE, input.getExtensionFilter())
                .orderByDesc(DevelopmentEntity::getCreateTime, DevelopmentEntity::getId);
        return scopes.query(query, SCOPE, DevelopmentEntity::getDepartmentId);
    }

    /** 按已授权的主记录分批读取档案 -> 补齐动态列和可见姓名。 */
    private List<DevelopmentVO> project(List<DevelopmentEntity> rows, boolean detail) {
        if (rows.isEmpty()) return List.of();
        // 只读取面料编码、名称及反查主键。
        var result = BeanUtil.copyList(rows, DevelopmentVO.class);
        for (int offset = 0; offset < rows.size(); offset += CHUNK) {
            // 导出场景分块，防止过长 IN 参数。
            var part = result.subList(offset, Math.min(result.size(), offset + CHUNK));
            var ids = part.stream().map(DevelopmentVO::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (ids.isEmpty()) continue;
            // 档案独立复核，无权时整批失败。
            require(canSource());
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, false)
                    .orderByDesc(MaterialItemEntity::getCreateTime, MaterialItemEntity::getId);
            var found = materials.selectList(scopes.query(query, FABRIC.scope, MaterialItemEntity::getDepartmentId))
                    .stream().collect(Collectors.toMap(MaterialItemEntity::getId, row -> row));
            require(found.size() == ids.size());
            for (var row : part) {
                if (row.getMaterialId() == null) continue;
                // 当前编码和名称来自同一档案。
                var source = found.get(row.getMaterialId());
                row.setMaterialCode(source.getCode());
                row.setMaterialName(source.getName());
            }
        }
        // 以已授权业务主键填充扩展值和姓名。
        design.fill(RESOURCE, result);
        users.fillAuditNames(result, RESOURCE, detail);
        return result;
    }

    /** 分页查询 -> 在授权后的页内组装实际面料。 */
    @Transactional(readOnly = true)
    public PageResult<DevelopmentVO> queryPage(DevelopmentQueryDTO input) {
        // 筛选在数据库分页之前完成。
        Page<DevelopmentEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filter(input));
        return PageUtil.convert2PageResult(page, project(page.getRecords(), false));
    }

    /** 主键查询 -> 复核来源 -> 裁剪详情。 */
    @Transactional(readOnly = true)
    public DevelopmentVO queryDetail(Long id) {
        // 隐藏记录与不存在使用相同反馈。
        var query = visible().eq(DevelopmentEntity::getId, id);
        var row = dao.selectOne(scopes.query(query, SCOPE, DevelopmentEntity::getDepartmentId));
        require(row != null);
        return project(List.of(row), true).getFirst();
    }

    /** 先复核原单和独立历史权限 -> 仅返回最近一百次动作及时间。 */
    @Transactional(readOnly = true)
    public List<DevelopmentVO.History> history(Long id) {
        // 先限制原单以免借历史接口判定存在性。
        require(allowed(PREFIX + "history"));
        queryDetail(id);
        // 不查询快照内容和人员信息。
        var query = Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getOperation)
                .eq(DataChangeLogEntity::getBusinessType, TYPE).eq(DataChangeLogEntity::getTargetDataId, id)
                .eq(DataChangeLogEntity::getDeleted, 0)
                .orderByDesc(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getId).last("LIMIT 100");
        return logs.list(query).stream().map(row -> new DevelopmentVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 已授权固定列和动态列交给通用导出器一次生成。 */
    public record ExportData(List<DevelopmentExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 使用原筛选 -> 批量投影 -> 状态和动态值转换为可读文本。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(DevelopmentQueryDTO input) {
        // 导出权限独立于查询。
        require(allowed(PREFIX + "export"));
        var rows = project(dao.selectList(filter(input)), false);
        check(!rows.isEmpty(), "没有符合条件的面料开发单");
        // 状态统一使用业务枚举的中文说明。
        var fixed = rows.stream().map(row -> {
            var value = BeanUtil.copy(row, DevelopmentExcelVO.class);
            value.setStatus(DevelopmentStatus.valueOf(row.getStatus()).getDesc());
            return value;
        }).toList();
        // 动态列按可见字段和批量回读值构造。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream()
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 已选面料按真实档案锁定 -> 校验类别、可见范围和启用状态。 */
    private void lockSource(Long id, boolean active) {
        if (id == null) return;
        // 先校验编码名称和原记录锁，再按类别复核；逆向允许停用档案。
        require(canSource() && materials.lockVersion(id, resolver.resolve(FABRIC.scope)) != null);
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getId, id)
                .eq(MaterialItemEntity::getAccessoryFlag, false).eq(active, MaterialItemEntity::getDisabledFlag, false);
        require(materials.exists(scopes.query(query, FABRIC.scope, MaterialItemEntity::getDepartmentId)));
    }

    /** 先校验操作和状态可见性 -> 锁定原单 -> 核验并发版本与来源。 */
    private DevelopmentEntity lock(Long id, Integer version, String operation, DevelopmentStatus expected) {
        // 操作点不能替代单据范围。
        require(allowed(PREFIX + "query") && allowed(PREFIX + operation) && fields.canView(RESOURCE, "status"));
        var row = dao.lock(id, resolver.resolve(SCOPE));
        require(row != null);
        lockSource(row.getMaterialId(), false);
        verify(row, version, expected);
        return row;
    }

    /** 旧版本和非法状态均需重新读取原单。 */
    static void verify(DevelopmentEntity row, Integer version, DevelopmentStatus expected) {
        // 检查请求版本和当前状态，最终写入还会以条件更新兜底。
        check(version.equals(row.getVersion()) && expected.name().equals(row.getStatus()), "开发单版本或状态已变化，请刷新核对");
    }

    /** 按开发单独立建档 -> 校验可选面料 -> 发号并同事务保存扩展资料。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.INSERT,
            targetDataId = "#result", operation = "新增面料开发单")
    public String create(DevelopmentAddDTO input) {
        // 新增填写权和查看权均满足时可写。
        require(allowed(PREFIX + "query") && allowed(PREFIX + "add"));
        var values = new BeanWrapperImpl(input);
        for (var key : List.of("name", "fillDate", "materialId", "composition", "spec", "yarnCount", "density", "weight", "technique", "demand", "remark")) {
            if (values.getPropertyValue(key) != null) {
                require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
            }
        }
        // 归属按当前执行身份取得，禁止由请求体指定。
        var row = BeanUtil.copy(input, DevelopmentEntity.class);
        row.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        check(row.getDepartmentId() != null, "建单人缺少所属部门");
        lockSource(row.getMaterialId(), true);
        row.setStatus(DRAFT.name());
        row.setVersion(0);
        row.setName(row.getName().strip());
        design.validateRequired(RESOURCE, row, null);
        // 发号和会话复核后保存，任一扩展验证失败将回滚主单。
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_DEVELOPMENT));
        RequestUtil.verifyCurrentSession();
        check(dao.insert(row) == 1, "创建面料开发单失败");
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        log.info("面料开发单 - 创建, id: {}", row.getId());
        return row.getId().toString();
    }

    /** 受控合并 -> 对比新旧值 -> 仅实际变化时递增版本。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "修改面料开发单")
    public void update(DevelopmentUpdateDTO input) {
        // 查询并锁定最新记录，以未裁剪原值合并本次提交。
        var old = lock(input.getId(), input.getVersion(), "update", DRAFT);
        var patch = fields.merge(BeanUtil.copy(old, DevelopmentUpdateDTO.class), input);
        var row = BeanUtil.copy(old, DevelopmentEntity.class);
        BeanUtil.copyProperties(patch, row);
        row.setName(row.getName().strip());
        // 新增引用须核实原档启用；已停用旧档允许移除。
        if (!Objects.equals(old.getMaterialId(), row.getMaterialId())) lockSource(row.getMaterialId(), true);
        design.validateRequired(RESOURCE, row, old);
        RequestUtil.verifyCurrentSession();
        boolean changed = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        if (changed || !row.equals(old)) persist(row, DRAFT);
    }

    /** 状态和范围条件与版本检查一并写入，冲突时撤销整个事务。 */
    private void persist(DevelopmentEntity row, DevelopmentStatus expected) {
        // 乐观锁由实体 version 生效，清除旧修改人以触发统一填充。
        var filter = Wrappers.lambdaUpdate(DevelopmentEntity.class).eq(DevelopmentEntity::getId, row.getId())
                .eq(DevelopmentEntity::getStatus, expected.name());
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        RequestUtil.verifyCurrentSession();
        check(dao.update(row, scopes.update(filter, SCOPE, DevelopmentEntity::getDepartmentId)) == 1, "开发单已变化，请刷新");
        log.info("面料开发单 - 更新, id: {}", row.getId());
    }

    /** 锁定审核原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "审核面料开发单")
    public void approve(DevelopmentActionDTO input) {
        // 仅允许从 DRAFT 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "approve", DRAFT);
        // 审核时再次确认面料处于启用状态和字段规则有效。
        lockSource(row.getMaterialId(), true);
        design.validateRequired(RESOURCE, row, null);
        row.setStatus(APPROVED.name());
        persist(row, DRAFT);
    }

    /** 锁定撤审原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "撤审面料开发单")
    public void revoke(DevelopmentActionDTO input) {
        // 仅允许从 APPROVED 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "revoke", APPROVED);
        row.setStatus(DRAFT.name());
        persist(row, APPROVED);
    }

    /** 锁定结案原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "结案面料开发单")
    public void close(DevelopmentActionDTO input) {
        // 仅允许从 APPROVED 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "close", APPROVED);
        row.setStatus(CLOSED.name());
        persist(row, APPROVED);
    }

    /** 锁定重开原单 -> 核对状态及版本 -> 同事务写入目标状态。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = TYPE, action = DataChangeLogActionEnum.UPDATE,
            targetDataId = "#input.id", operation = "重开面料开发单")
    public void reopen(DevelopmentActionDTO input) {
        // 仅允许从 CLOSED 办理本动作。
        var row = lock(input.getId(), input.getVersion(), "reopen", CLOSED);
        row.setStatus(APPROVED.name());
        persist(row, CLOSED);
    }
}
