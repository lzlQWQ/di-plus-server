package com.diluxue.diplus.boot.module.business.quality.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.dao.QualityCriterionDao;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.dto.QualityCriterionQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionExcelVO;
import com.diluxue.diplus.boot.module.business.quality.domain.vo.QualityCriterionVO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.diluxue.diplus.boot.module.business.quality.constant.CriterionKind;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;

/**
 * 共享参数通过上级主键组成两条三层关系。创建、移动和重启均与上级停用互斥。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualityCriterionService {
    private static final String RESOURCE = "qualityCriterion";
    private static final String QUERY = "quality:criterion:query";
    private static final String EXPIRED = "检验参数已变化，请刷新后重试";
    private final QualityCriterionDao dao;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final DataChangeLogDao logs;

    /** 公司共享参数，先验证筛选权限，再筛选、计数和分页。 */
    @Transactional(readOnly = true)
    public PageResult<QualityCriterionVO> page(QualityCriterionQueryDTO input) {
        Page<QualityCriterionEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filtered(input));
        return PageUtil.convert2PageResult(page, views(page.getRecords()));
    }

    /** 历史上级即使停用也按权限返回。 */
    @Transactional(readOnly = true)
    public QualityCriterionVO detail(Long id) {
        require(granted(QUERY));
        var row = dao.selectById(id);
        check(row != null, "检验参数不存在");
        return views(List.of(row)).getFirst();
    }

    /** 成品检验只引用项目名称。一次按主键排序锁定全部项目，避免逐行查询值域、人员和动态列。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<Long, String> verifyItems(Map<Long, Integer> versions) {
        require(granted(QUERY) && view("parentId") && view("disabledFlag") && view("accepted"));
        check(versions != null && !versions.isEmpty() && versions.size() <= 2000
                && versions.entrySet().stream().allMatch(e -> e.getKey() != null && e.getValue() != null), EXPIRED);
        var items = dao.selectList(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .select(QualityCriterionEntity::getId, QualityCriterionEntity::getName, QualityCriterionEntity::getVersion)
                .in(QualityCriterionEntity::getId, versions.keySet())
                .eq(QualityCriterionEntity::getKind, CriterionKind.ITEM.getValue())
                .eq(QualityCriterionEntity::getDisabledFlag, false)
                .orderByAsc(QualityCriterionEntity::getId).last("FOR SHARE"));
        check(items.size() == versions.size()
                && items.stream().allMatch(item -> Objects.equals(item.getVersion(), versions.get(item.getId()))), EXPIRED);
        return items.stream().collect(Collectors.toMap(QualityCriterionEntity::getId, QualityCriterionEntity::getName));
    }

    /** 选用时在同一读视图复核主记录版本与启用值域，顺序遵循项目定义。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<QualityCriterionVO> selection(Long id, Integer version) {
        require(granted(QUERY) && view("parentId") && view("disabledFlag"));
        check(id != null && version != null, EXPIRED);
        var row = dao.selectById(id);
        check(row != null && Objects.equals(row.getVersion(), version)
                && Boolean.FALSE.equals(row.getDisabledFlag()), EXPIRED);
        var type = kind(row.getKind());
        check(type == CriterionKind.ITEM || type == CriterionKind.BAD, "只能选用检验项目或不良定义");
        var selected = new ArrayList<QualityCriterionEntity>();
        selected.add(row);
        if (type == CriterionKind.ITEM) {
            require(view("accepted"));
            var levels = children(id).eq(QualityCriterionEntity::getKind, CriterionKind.LEVEL.getValue());
            if (view("sortOrder")) levels.orderByAsc(QualityCriterionEntity::getSortOrder);
            selected.addAll(dao.selectList(levels.orderByAsc(QualityCriterionEntity::getId)));
        }
        return views(selected);
    }

    /** 名称、上级反查、状态和表头均与导出共用。 */
    private LambdaQueryWrapper<QualityCriterionEntity> filtered(QualityCriterionQueryDTO input) {
        require(granted(QUERY));
        var q = Wrappers.lambdaQuery(QualityCriterionEntity.class);
        if (StringUtils.isNotBlank(input.getKeyword())) {
            require(view("name"));
            q.like(QualityCriterionEntity::getName, input.getKeyword().strip());
        }
        if (input.getKind() != null) {
            require(view("kind"));
            q.eq(QualityCriterionEntity::getKind, input.getKind());
        }
        if (input.getDisabledFlag() != null) {
            require(view("disabledFlag"));
            q.eq(QualityCriterionEntity::getDisabledFlag, input.getDisabledFlag());
        }
        if (input.getParentId() != null) {
            require(view("parentId"));
            q.eq(QualityCriterionEntity::getParentId, input.getParentId());
        }
        var columns = Map.<String, SFunction<QualityCriterionEntity, ?>>of(
                "kind", QualityCriterionEntity::getKind, "name", QualityCriterionEntity::getName,
                "nameEn", QualityCriterionEntity::getNameEn, "remark", QualityCriterionEntity::getRemark,
                "accepted", QualityCriterionEntity::getAccepted, "disabledFlag", QualityCriterionEntity::getDisabledFlag,
                "sortOrder", QualityCriterionEntity::getSortOrder);
        PageUtil.applyHeaders(input, q, columns);
        if (view("sortOrder")) q.orderByAsc(QualityCriterionEntity::getSortOrder);
        q.orderByAsc(QualityCriterionEntity::getId);
        return design.restrict(q, RESOURCE, input.getExtensionFilter());
    }

    /** 上级名称和上级标识成对输出，避免借用关联字段恢复已撤销的名称。 */
    private boolean view(String key) {
        return fields.canView(RESOURCE, key) && (!"parentId".equals(key)
                || fields.canView(RESOURCE, "name") && fields.canView(RESOURCE, "kind"));
    }

    /** 在交给导出或跨域调用前先投影，批量补上级和人员名称。 */
    private List<QualityCriterionVO> views(List<QualityCriterionEntity> rows) {
        if (rows.isEmpty()) return List.of();
        var values = rows.stream().map(row -> {
            var value = new QualityCriterionVO();
            BeanUtils.copyProperties(row, value);
            if (!view("kind")) value.setKind(null);
            if (!view("parentId")) value.setParentId(null);
            if (!view("name")) value.setName(null);
            if (!view("nameEn")) value.setNameEn(null);
            if (!view("sortOrder")) value.setSortOrder(null);
            if (!view("accepted")) value.setAccepted(null);
            if (!view("remark")) value.setRemark(null);
            if (!view("disabledFlag")) value.setDisabledFlag(null);
            if (!view("createBy")) value.setCreateBy(null);
            if (!view("createTime")) value.setCreateTime(null);
            if (!view("updateBy")) value.setUpdateBy(null);
            if (!view("updateTime")) value.setUpdateTime(null);
            return value;
        }).toList();
        var parents = values.stream().map(QualityCriterionVO::getParentId).filter(Objects::nonNull).distinct().toList();
        if (!parents.isEmpty()) {
            var names = dao.selectList(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                    .select(QualityCriterionEntity::getId, QualityCriterionEntity::getName)
                    .in(QualityCriterionEntity::getId, parents)).stream()
                    .collect(Collectors.toMap(QualityCriterionEntity::getId, QualityCriterionEntity::getName));
            for (var value : values) value.setParentName(names.get(value.getParentId()));
        }
        design.fill(RESOURCE, values);
        users.fillAuditNames(values, RESOURCE, false);
        return values;
    }

    /** 固定列和动态列按同一顺序投影。 */
    public record ExportData(List<QualityCriterionExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 复用列表筛选并转换为业务中文名。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(QualityCriterionQueryDTO input) {
        require(granted("quality:criterion:export"));
        var rows = views(dao.selectList(filtered(input)));
        check(!rows.isEmpty(), "当前筛选没有可导出的记录");
        var fixed = rows.stream().map(row -> {
            var value = new QualityCriterionExcelVO();
            BeanUtils.copyProperties(row, value);
            if (row.getKind() != null) value.setKind(CriterionKind.valueOf(row.getKind()).getDesc());
            if (row.getDisabledFlag() != null) value.setDisabledFlag(row.getDisabledFlag() ? "停用" : "启用");
            if (row.getAccepted() != null) value.setAccepted(row.getAccepted() ? "是" : "否");
            return value;
        }).toList();
        // 检验参数按公司列表布局裁剪授权列，保留以井号开头的原始文本。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream()
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 原始差异不直接外发，仅返回有权查看的操作与时间。 */
    @Transactional(readOnly = true)
    public List<QualityCriterionVO.History> changes(Long id) {
        require(granted(QUERY) && granted("quality:criterion:history") && view("disabledFlag"));
        check(dao.selectById(id) != null, "检验参数不存在");
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new QualityCriterionVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 新增时核对权限与上级，唯一索引拒绝同级重名和重复建档。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增检验参数")
    public Long create(QualityCriterionDTO input) {
        writable("add");
        check(input.getId() == null && input.getVersion() == null, "新参数不能指定主键或版本");
        return save(input, null);
    }

    /** 位置调整和字段编辑共用版本、来源和整单事务。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改检验参数")
    public Long update(QualityCriterionDTO input) {
        writable("update");
        return save(input, lock(input.getId(), input.getVersion(), true));
    }

    /** 仅合并显式提交字段，拒绝更换种类与无变化补丁。 */
    private Long save(QualityCriterionDTO input, QualityCriterionEntity old) {
        boolean create = old == null;
        require(view("kind"));
        var keys = input.supplied();
        if (create) {
            require(edit("kind", true) && edit("name", true));
            check(keys.containsAll(List.of("kind", "name")), "请选择类型并填写名称");
        } else check(!keys.contains("kind"), "不能变更检验参数类型");
        for (var key : keys) require(edit(key, create));
        var row = merge(input, old);
        var kind = kind(row.getKind());
        if (create && kind.getParent() != null) require(edit("parentId", true));
        validate(row, kind);
        verifyParent(row, kind);
        design.validateRequired(RESOURCE, row, old);
        if (create) {
            write(row, true);
            design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        } else {
            boolean dynamic = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
            check(dynamic || !row.equals(old), "请提交实际变更");
            write(row, false);
        }
        return row.getId();
    }

    /** 新增与修改的可写字段分别授权。 */
    private boolean edit(String key, boolean create) {
        return view(key) && fields.canEdit(create ? "qualityCriterionCreate" : RESOURCE, key);
    }

    /** 规范化自由文本，保留显式清空、零与否。 */
    static QualityCriterionEntity merge(QualityCriterionDTO input, QualityCriterionEntity old) {
        var row = new QualityCriterionEntity();
        if (old != null) BeanUtils.copyProperties(old, row);
        else {
            row.setDisabledFlag(false);
            row.setSortOrder(0);
        }
        for (String key : input.supplied()) {
            switch (key) {
                case "name" -> row.setName(StringUtils.stripToNull(input.getName()));
                case "kind" -> row.setKind(input.getKind());
                case "nameEn" -> row.setNameEn(StringUtils.stripToNull(input.getNameEn()));
                case "parentId" -> row.setParentId(input.getParentId());
                case "remark" -> row.setRemark(StringUtils.stripToNull(input.getRemark()));
                case "accepted" -> row.setAccepted(input.getAccepted());
                case "sortOrder" -> row.setSortOrder(input.getSortOrder());
                default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "存在不可写字段");
            }
        }
        if (old == null && CriterionKind.LEVEL.equalsValue(row.getKind()) && !input.supplied().contains("accepted")) {
            row.setAccepted(false);
        }
        return row;
    }

    /** 严格限定可选类型。 */
    private static CriterionKind kind(String value) {
        for (var type : CriterionKind.values()) if (type.equalsValue(value)) return type;
        throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择有效类型");
    }

    /** 级别值域与理化实测行共用单值长度和分隔符口径。 */
    static void validate(QualityCriterionEntity row, CriterionKind kind) {
        check(StringUtils.isNotBlank(row.getName()) && row.getName().length() <= 64, "名称不能为空或超过 64 字");
        check(row.getSortOrder() != null && row.getSortOrder() >= 0 && row.getSortOrder() <= 999999, "顺序须为 0 至 999999 的整数");
        check((kind.getParent() == null) == (row.getParentId() == null), "请按类型选择所属上级，顶级无需指定");
        check((kind == CriterionKind.LEVEL) == (row.getAccepted() != null), "仅级别值域可以设置且必须指定合格标识");
        if (kind == CriterionKind.LEVEL) {
            check(row.getName().length() <= 32 && !StringUtils.containsAny(row.getName(), ',', '，'),
                    "级别最多 32 字且不能含逗号");
        }
    }

    /** 锁定上级后重验，避免与停用、移动或同项目并发新增级别发生竞态。 */
    private void verifyParent(QualityCriterionEntity row, CriterionKind kind) {
        if (kind.getParent() == null) return;
        require(view("parentId") && view("disabledFlag"));
        var parent = dao.selectOne(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .eq(QualityCriterionEntity::getId, row.getParentId()).last("FOR UPDATE"));
        check(parent != null && kind.getParent().equalsValue(parent.getKind()) && Boolean.FALSE.equals(parent.getDisabledFlag()),
                "上级不存在、已停用或类型不符");
        if (kind != CriterionKind.LEVEL) return;
        // 同一上级已串行化。读取最新启用值域，以 20 项、合并 300 字为上限。
        var others = dao.selectList(children(parent.getId()).select(QualityCriterionEntity::getName)
                .ne(row.getId() != null, QualityCriterionEntity::getId, row.getId()));
        check(others.size() < 20 && others.stream().mapToInt(v -> v.getName().length() + 1).sum()
                + row.getName().length() <= 300, "一个项目最多 20 个启用级别，含分隔符总长不得超过 300 字");
    }

    /** 反查直接下级，依赖只能在启用上级下生效。 */
    private LambdaQueryWrapper<QualityCriterionEntity> children(Long id) {
        return Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .eq(QualityCriterionEntity::getParentId, id).eq(QualityCriterionEntity::getDisabledFlag, false);
    }

    /** 停用拒绝仍有启用下级的记录，重启时重新验证上级和容量。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "启停检验参数")
    public Long status(QualityCriterionDTO.Status input) {
        writable("status");
        require(edit("disabledFlag", false) && view("kind") && view("parentId"));
        var row = lock(input.id(), input.version(), false);
        check(!Objects.equals(row.getDisabledFlag(), input.disabledFlag()), EXPIRED);
        if (input.disabledFlag()) check(!dao.exists(children(row.getId())), "仍有启用的下级，请先移动或停用下级");
        else verifyParent(row, kind(row.getKind()));
        row.setDisabledFlag(input.disabledFlag());
        write(row, false);
        return row.getId();
    }

    /** 按原版本加锁，停用后仅允许启用。 */
    private QualityCriterionEntity lock(Long id, Integer version, boolean active) {
        require(view("disabledFlag"));
        check(id != null && version != null, EXPIRED);
        var row = dao.selectOne(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .eq(QualityCriterionEntity::getId, id).last("FOR UPDATE"));
        check(row != null && Objects.equals(version, row.getVersion()), EXPIRED);
        if (active) check(Boolean.FALSE.equals(row.getDisabledFlag()), "已停用，请先启用");
        return row;
    }

    /** 框架负责递增版本，失败时回滚已保存的动态字段。 */
    private void write(QualityCriterionEntity row, boolean create) {
        RequestUtil.verifyCurrentSession();
        row.setUpdateBy(null);
        row.setUpdateTime(null);
        try {
            check((create ? dao.insert(row) : dao.updateById(row)) == 1, EXPIRED);
        } catch (DuplicateKeyException duplicate) {
            log.error("检验参数 - 同级名称冲突，主键 {}", row.getId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "同级存在重名记录，请核对已停用项目");
        }
        log.info("检验参数 - 保存，主键 {}，新增 {}", row.getId(), create);
    }

    /** 写入前复核当前登录会话与操作权限。 */
    private static void writable(String action) {
        require(granted(QUERY) && granted("quality:criterion:" + action));
        RequestUtil.verifyCurrentSession();
    }

    /** 业务与开放平台使用同一个权限上下文。 */
    private static boolean granted(String permission) {
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || permissions != null && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains(permission);
    }

    /** 权限错误不返回受控的客户或参数。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("检验参数 - 无操作权限, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对检验参数、关联档案和字段权限");
        }
    }

    /** 业务错误统一转换为可操作提示。 */
    private static void check(boolean condition, String reason) {
        if (!condition) {
            log.error("检验参数 - 校验失败, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }
}
