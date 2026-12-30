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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.diluxue.diplus.boot.module.business.quality.constant.CriterionKind;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;

/**
 * 共享参数通过上级主键组成两条三层关系。创建、移动和重启均与上级停用互斥。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualityCriterionService implements PageRecords.ReferenceSource {
    private static final String RESOURCE = "qualityCriterion";
    private static final String QUERY = "quality:criterion:query";
    private static final String EXPIRED = "检验参数已变化，请刷新后重试";
    private final QualityCriterionDao dao;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;
    private final DataChangeLogDao logs;
    /** 下级逐项经过新增代理，共享事务并保留独立变更记录。 */
    private final ObjectProvider<QualityCriterionService> self;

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
        require(canSelectItems());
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

    /**
     * 面辅料检验复核关联来源权限。检查查询权 -> 核对类型、名称、上级、启用状态和合格级别。
     * @return 当前执行身份能否选用和查看项目及级别
     */
    public boolean canSelectItems() {
        // 上级关联同时校验名称和类型，规则与选用接口一致。
        return granted(QUERY) && view("parentId") && view("disabledFlag") && view("accepted");
    }

    /**
     * 面辅料检验保存、提交和审核复核启用值域。
     * 复核参数权限 -> 按选择接口顺序锁定启用级别 -> 按项目归组，缺少级别的项目按数值录入。
     * @param itemIds 同一事务已通过 verifyItems 锁定并核验版本的项目
     * @return 仅含已授权的级别名称、合格标志及归属
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<Long, List<QualityCriterionEntity>> verifyLevels(Set<Long> itemIds) {
        // 内部批量调用同样检查来源操作和字段授权。
        require(canSelectItems());
        // 未指定项目时不可扩大到整张参数表。
        check(!itemIds.isEmpty(), EXPIRED);
        // 不将当前人无权查看的说明、人员等内容带出参数领域。
        var levels = Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .select(QualityCriterionEntity::getParentId, QualityCriterionEntity::getName, QualityCriterionEntity::getAccepted)
                .in(QualityCriterionEntity::getParentId, itemIds)
                .eq(QualityCriterionEntity::getKind, CriterionKind.LEVEL.getValue())
                .eq(QualityCriterionEntity::getDisabledFlag, false)
                .orderByAsc(QualityCriterionEntity::getParentId)
                .orderByAsc(view("sortOrder"), QualityCriterionEntity::getSortOrder)
                .orderByAsc(QualityCriterionEntity::getId).last("FOR SHARE");
        // 同一批次的级别不能在复核后、检验事务提交前被停用或改判。
        return dao.selectList(levels).stream().collect(Collectors.groupingBy(QualityCriterionEntity::getParentId));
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

    /** 复核默认项目查看权 -> 读锁同类有效项目 -> 按检验顺序返回受控快照的来源。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public List<QualityCriterionEntity> physicalDefaults(PhysicalType type) {
        // 不能因缺少部分授权而生成不完整的物测模板。
        require(granted(QUERY) && view("kind") && view("disabledFlag") && view("sortOrder") && view("name")
                && view("physicalType") && view("physicalMin") && view("physicalMax"));
        // 读锁持续到转单事务提交，只读取快照所需列；多读一条以识别超过物测单上限的模板。
        var templates = dao.selectList(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .select(QualityCriterionEntity::getId, QualityCriterionEntity::getVersion, QualityCriterionEntity::getName,
                        QualityCriterionEntity::getPhysicalMin, QualityCriterionEntity::getPhysicalMax)
                .eq(QualityCriterionEntity::getKind, CriterionKind.ITEM.getValue())
                .eq(QualityCriterionEntity::getPhysicalType, type.getValue())
                .eq(QualityCriterionEntity::getDisabledFlag, false)
                .orderByAsc(QualityCriterionEntity::getSortOrder, QualityCriterionEntity::getId)
                .last("LIMIT 101 FOR SHARE"));
        // 同类跨上级可能重名，禁止默默合并或截断。
        check(templates.size() <= 100, "同类默认物测项目超过 100 项，请先调整检验项目");
        check(templates.stream().map(QualityCriterionEntity::getName).distinct().count() == templates.size(),
                "同类默认物测项目重名，请先调整检验项目");
        return templates;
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
            // 没有其他上级的查看权时，不能按隐藏关系反查行数。
            under(q, input.getParentId(), view("extraParentIds"));
        }
        var columns = Map.<String, SFunction<QualityCriterionEntity, ?>>of(
                "kind", QualityCriterionEntity::getKind, "name", QualityCriterionEntity::getName,
                "nameEn", QualityCriterionEntity::getNameEn, "remark", QualityCriterionEntity::getRemark,
                "accepted", QualityCriterionEntity::getAccepted, "disabledFlag", QualityCriterionEntity::getDisabledFlag,
                "physicalType", QualityCriterionEntity::getPhysicalType, "physicalMin", QualityCriterionEntity::getPhysicalMin,
                "physicalMax", QualityCriterionEntity::getPhysicalMax,
                "sortOrder", QualityCriterionEntity::getSortOrder);
        PageUtil.applyHeaders(input, q, columns);
        if (view("sortOrder")) q.orderByAsc(QualityCriterionEntity::getSortOrder);
        q.orderByAsc(QualityCriterionEntity::getId);
        return design.restrict(q, RESOURCE, input.getExtensionFilter());
    }

    /** 上级名称和上级标识成对输出，避免借用关联字段恢复已撤销的名称。 */
    private boolean view(String key) {
        if ("extraParentIds".equals(key)) return fields.canView(RESOURCE, key) && view("parentId");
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
            if (!view("extraParentIds")) value.setExtraParentIds(null);
            if (!view("name")) value.setName(null);
            if (!view("nameEn")) value.setNameEn(null);
            if (!view("sortOrder")) value.setSortOrder(null);
            if (!view("accepted")) value.setAccepted(null);
            if (!view("physicalType")) value.setPhysicalType(null);
            if (!view("physicalMin")) value.setPhysicalMin(null);
            if (!view("physicalMax")) value.setPhysicalMax(null);
            if (!view("remark")) value.setRemark(null);
            if (!view("disabledFlag")) value.setDisabledFlag(null);
            if (!view("createBy")) value.setCreateBy(null);
            if (!view("createTime")) value.setCreateTime(null);
            if (!view("updateBy")) value.setUpdateBy(null);
            if (!view("updateTime")) value.setUpdateTime(null);
            return value;
        }).toList();
        // 同批解析已授权的主上级和其他上级，避免逐行加载名称。
        var parents = new HashSet<Long>();
        for (var value : values) {
            if (value.getParentId() != null) parents.add(value.getParentId());
            if (value.getExtraParentIds() != null) parents.addAll(value.getExtraParentIds());
        }
        if (!parents.isEmpty()) {
            var names = dao.selectList(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                    .select(QualityCriterionEntity::getId, QualityCriterionEntity::getName)
                    .in(QualityCriterionEntity::getId, parents)).stream()
                    .collect(Collectors.toMap(QualityCriterionEntity::getId, QualityCriterionEntity::getName));
            for (var value : values) {
                // 失效引用保留位置，禁止使用主键作为名称。
                value.setParentName(names.get(value.getParentId()));
                if (value.getExtraParentIds() != null) {
                    value.setExtraParentNames(value.getExtraParentIds().stream().map(key -> names.getOrDefault(key, "已失效")).toList());
                }
            }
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
            if (row.getExtraParentNames() != null) value.setExtraParentNames(String.join("、", row.getExtraParentNames()));
            if (row.getDisabledFlag() != null) value.setDisabledFlag(row.getDisabledFlag() ? "停用" : "启用");
            if (row.getAccepted() != null) value.setAccepted(row.getAccepted() ? "是" : "否");
            // 授权列按中文类别和十进制原值输出，避免 Excel 丢失有效位。
            if (row.getPhysicalType() != null) value.setPhysicalType(PhysicalType.valueOf(row.getPhysicalType()).getDesc());
            if (row.getPhysicalMin() != null) value.setPhysicalMin(row.getPhysicalMin().toPlainString());
            if (row.getPhysicalMax() != null) value.setPhysicalMax(row.getPhysicalMax().toPlainString());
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
        return input.getCopyTree() == null ? save(input, null) : copyTree(input);
    }

    /** 校验新增范围 -> 锁定并核对整树 -> 按层重建上级，任何一行失败均回滚。 */
    private Long copyTree(QualityCriterionDTO input) {
        check(input.supplied().equals(Set.of("name")) && input.getExtensions() == null,
                "复制整树只能提交新根名称与完整来源版本");
        // 来源只接受标识与版本，业务字段始终从服务器读取。
        var sources = input.getCopyTree();
        check(!sources.isEmpty() && sources.size() <= 200, "请选择一棵不超过 200 项的参数树");
        require(view("disabledFlag"));
        for (var key : List.of("kind", "name", "parentId", "nameEn", "sortOrder", "remark")) require(edit(key, true));
        var versions = new LinkedHashMap<Long, Integer>();
        for (var source : sources) {
            check(source != null && source.id() != null && source.version() != null
                    && versions.putIfAbsent(source.id(), source.version()) == null, "来源参数重复或缺少版本");
        }
        // 在任何新增之前校验全部层级，写入次序独立于提交顺序。
        var rows = lockTree(versions);
        var root = rows.getFirst();
        check(!root.getName().equalsIgnoreCase(StringUtils.strip(input.getName())), "新根名称不能与来源相同");
        // 使用已有查询投影过滤隐藏的公司列，逐行保存时再核对新增授权和必填规则。
        var projected = views(rows);
        var newIds = new HashMap<Long, Long>();
        for (var source : projected) {
            var draft = copyNode(source, newIds);
            if (root.getId().equals(source.getId())) {
                // 本层入口已带新增审计，直接保存，避免根节点重复记账。
                draft.setName(input.getName());
                newIds.put(source.getId(), save(draft, null));
            } else {
                newIds.put(source.getId(), self.getObject().create(draft));
            }
        }
        writable("add");
        return newIds.get(root.getId());
    }

    /** 按主键顺序锁定 -> 校验每条边与来源版本 -> 反查所有下级，防止漏选或并发新增。 */
    private List<QualityCriterionEntity> lockTree(LinkedHashMap<Long, Integer> versions) {
        var rows = dao.selectList(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .in(QualityCriterionEntity::getId, versions.keySet())
                .orderByAsc(QualityCriterionEntity::getId).last("FOR UPDATE"));
        check(rows.size() == versions.size(), EXPIRED);
        // 每条边必须指向同一棵树内的上一层。固定三层结构同时排除自引用、循环和另一棵根。
        var kinds = rows.stream().collect(Collectors.toMap(QualityCriterionEntity::getId, row -> kind(row.getKind())));
        var rootId = versions.firstEntry().getKey();
        var rootKind = kinds.get(rootId);
        check(rootKind == CriterionKind.CATEGORY || rootKind == CriterionKind.CRAFT, "请选择项目类别或工艺节点");
        require(edit(rootKind == CriterionKind.CRAFT ? "extraParentIds" : "accepted", true));
        for (var row : rows) {
            check(Objects.equals(versions.get(row.getId()), row.getVersion()), EXPIRED);
            check(Boolean.FALSE.equals(row.getDisabledFlag()), "来源含停用参数，请启用后再复制");
            var type = kinds.get(row.getId());
            validate(row, type);
            check(rootId.equals(row.getId()) == (type.getParent() == null), "仅可复制一棵完整的参数树");
            if (type.getParent() == null) continue;
            check(kinds.get(row.getParentId()) == type.getParent() && (row.getExtraParentIds() == null
                    || row.getExtraParentIds().stream().allMatch(id -> kinds.get(id) == type.getParent())),
                    "来源含树外上级或层级不符，请检查共享关系");
        }
        // 此时除根以外的每一项都已证明属于集合。新增和移动均须锁上级，数量相等即无漏项。
        check(dao.countChildren(List.copyOf(versions.keySet())) == rows.size() - 1, EXPIRED);
        return rows.stream().sorted(Comparator.comparingInt(row -> switch (kinds.get(row.getId())) {
            case CATEGORY, CRAFT -> 0;
            case ITEM, CONTENT -> 1;
            case LEVEL, BAD -> 2;
        })).toList();
    }

    /** 仅取可见业务字段 -> 替换主上级和共享上级。物测模板跨类别按名称取值，不能复制同名默认项目。 */
    private static QualityCriterionDTO copyNode(QualityCriterionVO source, Map<Long, Long> newIds) {
        var draft = new QualityCriterionDTO();
        draft.setKind(source.getKind());
        draft.setName(source.getName());
        draft.setNameEn(source.getNameEn());
        draft.setSortOrder(source.getSortOrder());
        draft.setRemark(source.getRemark());
        if (source.getAccepted() != null) draft.setAccepted(source.getAccepted());
        if (source.getParentId() != null) draft.setParentId(newIds.get(source.getParentId()));
        if (source.getExtraParentIds() != null) {
            draft.setExtraParentIds(source.getExtraParentIds().stream().map(newIds::get).toList());
        }
        draft.setExtensions(source.getExtensions());
        return draft;
    }

    /** 位置调整和字段编辑共用版本、来源和整单事务。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.QUALITY_CRITERION_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改检验参数")
    public Long update(QualityCriterionDTO input) {
        writable("update");
        check(input.getCopyTree() == null, "仅新增支持复制整树");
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
                case "extraParentIds" -> row.setExtraParentIds(input.getExtraParentIds() == null || input.getExtraParentIds().isEmpty()
                        ? null : List.copyOf(input.getExtraParentIds()));
                case "remark" -> row.setRemark(StringUtils.stripToNull(input.getRemark()));
                case "accepted" -> row.setAccepted(input.getAccepted());
                case "physicalType" -> row.setPhysicalType(input.getPhysicalType() == null ? null : input.getPhysicalType().getValue());
                case "physicalMin" -> row.setPhysicalMin(input.getPhysicalMin());
                case "physicalMax" -> row.setPhysicalMax(input.getPhysicalMax());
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
        // 仅在两段指定关系中允许复用，上级不能重复，也不能指向自己。
        var others = row.getExtraParentIds();
        if (others != null) {
            check(kind == CriterionKind.CONTENT || kind == CriterionKind.BAD, "仅检验内容和不良定义可关联其他上级");
            check(!others.contains(row.getParentId()) && new HashSet<>(others).size() == others.size(),
                    "其他上级不能重复或包含主上级");
            check(row.getId() == null || !others.contains(row.getId()), "不能选用自身作为其他上级");
        }
        check((kind == CriterionKind.LEVEL) == (row.getAccepted() != null), "仅级别值域可以设置且必须指定合格标识");
        // 配置默认物测时必须为检验项目，允许仅指定下限或上限。
        var low = row.getPhysicalMin();
        var high = row.getPhysicalMax();
        check(row.getPhysicalType() == null || kind == CriterionKind.ITEM, "仅检验项目可设置默认物测类别");
        check((row.getPhysicalType() != null) == (low != null || high != null), "默认物测类别与至少一个物测界限须一并设置或清空");
        check(low == null || high == null || low.compareTo(high) <= 0, "物测下限不能高于上限");
        if (kind == CriterionKind.LEVEL) {
            check(row.getName().length() <= 32 && !StringUtils.containsAny(row.getName(), ',', '，'),
                    "级别最多 32 字且不能含逗号");
        }
    }

    /** 锁定上级后重验，避免与停用、移动或同项目并发新增级别发生竞态。 */
    private void verifyParent(QualityCriterionEntity row, CriterionKind kind) {
        if (kind.getParent() == null) return;
        require(view("parentId") && view("disabledFlag"));
        // 多个上级统一按主键升序加锁，阻止其他事务在核对后停用或写入同名子项。
        if (row.getExtraParentIds() != null) {
            var parents = new ArrayList<>(row.getExtraParentIds());
            parents.add(row.getParentId());
            var active = dao.selectList(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                    .select(QualityCriterionEntity::getId)
                    .in(QualityCriterionEntity::getId, parents)
                    .eq(QualityCriterionEntity::getKind, kind.getParent().getValue())
                    .eq(QualityCriterionEntity::getDisabledFlag, false)
                    .orderByAsc(QualityCriterionEntity::getId).last("FOR UPDATE"));
            check(active.size() == parents.size(), "上级不存在、已停用或类型不符");
            check(!dao.nameConflict(row, parents), "同级存在重名记录，请核对已停用项目");
            return;
        }
        var parent = dao.selectOne(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                .eq(QualityCriterionEntity::getId, row.getParentId()).last("FOR UPDATE"));
        check(parent != null && kind.getParent().equalsValue(parent.getKind()) && Boolean.FALSE.equals(parent.getDisabledFlag()),
                "上级不存在、已停用或类型不符");
        if (kind == CriterionKind.CONTENT || kind == CriterionKind.BAD) {
            // 仅选主上级时也要检查其他记录通过共享关系占用的名称。
            check(!dao.nameConflict(row, List.of(row.getParentId())), "同级存在重名记录，请核对已停用项目");
        }
        if (kind != CriterionKind.LEVEL) return;
        // 同一上级已串行化。读取最新启用值域，以 20 项、合并 300 字为上限。
        var others = dao.selectList(children(parent.getId()).select(QualityCriterionEntity::getName)
                .ne(row.getId() != null, QualityCriterionEntity::getId, row.getId()));
        check(others.size() < 20 && others.stream().mapToInt(v -> v.getName().length() + 1).sum()
                + row.getName().length() <= 300, "一个项目最多 20 个启用级别，含分隔符总长不得超过 300 字");
    }

    /** 限定上级归属 -> 合并有权展开的共享关系 -> 其余筛选继续作用于两组。 */
    private void under(LambdaQueryWrapper<QualityCriterionEntity> query, Long id, boolean shared) {
        // 公司级参数统一通过原主表的合法类型和未删除条件回查。
        var extra = shared ? dao.extraChildren(id) : List.<Long>of();
        if (extra.isEmpty()) {
            query.eq(QualityCriterionEntity::getParentId, id);
            return;
        }
        query.and(q -> q.eq(QualityCriterionEntity::getParentId, id).or().in(QualityCriterionEntity::getId, extra));
    }

    /** 反查直接下级，级别等单上级关系不需要查询共享配置。 */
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
        if (input.disabledFlag()) {
            // 停用保护不随操作员的共享关系查看权限而减弱。
            var active = Wrappers.lambdaQuery(QualityCriterionEntity.class).eq(QualityCriterionEntity::getDisabledFlag, false);
            under(active, row.getId(), CriterionKind.CRAFT.equalsValue(row.getKind()) || CriterionKind.CONTENT.equalsValue(row.getKind()));
            check(!dao.exists(active), "仍有启用的下级，请先移动或停用下级");
        }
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

    /**
     * 登记检验项目与工艺不良的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.qualityCriterion);
    }

    /**
     * 验证检验项目与工艺不良主键所属的可见记录。
     * 执行流程：核验检验参数查询权 -> 空请求只校验授权 -> 有键时按公司共享详情的可见范围查询未删除参数。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 检验项目、分类和工艺不良共享查询入口，历史名称及审核状态都不作为关联依据。
        require(module == PageModule.qualityCriterion && granted(QUERY));
        if (ids.isEmpty()) return List.of();
        // 仅返回可查看的参数主键，不查父级、历史或其他检验单。
        return dao.selectList(Wrappers.lambdaQuery(QualityCriterionEntity.class)
                        .select(QualityCriterionEntity::getId).in(QualityCriterionEntity::getId, ids))
                .stream().map(QualityCriterionEntity::getId).toList();
    }
}
